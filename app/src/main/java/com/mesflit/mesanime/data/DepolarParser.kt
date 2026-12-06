package com.mesflit.mesanime.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import java.text.Collator
import java.util.Locale

data class DepoEntry(
    val forcedId: String,
    val repos: List<RepoRef>
)

data class RepoRef(
    val repo: String,
    val branch: String = "main"
) {
    val rawBaseUrl: String
        get() = "https://raw.githubusercontent.com/$repo/$branch"
}

/**
 * Parses data/depolar.txt and each repository's mes.anime manifest with full parity to
 * mes-anime's assets/js/veri.js (including multi-repo merging and episode sorting).
 */
object DepolarParser {
    private val SEASON_REGEX = Regex("""^s(\d+)-""", RegexOption.IGNORE_CASE)
    private val EP_REGEX = Regex("""ep(\d+)$""", RegexOption.IGNORE_CASE)
    private val HTTP_PREFIX = Regex("""^https?://""", RegexOption.IGNORE_CASE)
    private val COMMENT_REGEX = Regex("""#.*""")

    val LANG_LABELS = mapOf(
        "tr" to "Türkçe",
        "en" to "İngilizce",
        "jp" to "Japonca",
        "ja" to "Japonca"
    )

    private val json = Json { ignoreUnknownKeys = true }

    fun seasonOf(episodeId: String): Int =
        SEASON_REGEX.find(episodeId)?.groupValues?.get(1)?.toIntOrNull() ?: 1

    fun episodeNum(episodeId: String): Int? =
        EP_REGEX.find(episodeId)?.groupValues?.get(1)?.toIntOrNull()

    fun cleanPath(path: String): String = path.trim().trim('/')

    fun parseDepolarText(content: String): List<DepoEntry> {
        return content.lineSequence()
            .map { COMMENT_REGEX.replace(it, "").trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { parseLine(it) }
            .toList()
    }

    fun parseLine(line: String): DepoEntry? {
        var forcedId = ""
        var rest = line.trim()
        val eq = rest.indexOf('=')
        if (eq > 0 && !rest.substring(0, eq).contains('/')) {
            forcedId = rest.substring(0, eq).trim()
            rest = rest.substring(eq + 1).trim()
        }
        val repos = rest.split('+')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { token ->
                val parts = token.split('@', limit = 2)
                RepoRef(
                    repo = parts[0].trim(),
                    branch = parts.getOrNull(1)?.trim().orEmpty().ifEmpty { "main" }
                )
            }
        if (repos.isEmpty()) return null
        return DepoEntry(forcedId = forcedId, repos = repos)
    }

    fun parseMesAnimeJson(repoRef: RepoRef, rawJson: String): Anime {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val base = repoRef.rawBaseUrl

        fun resolveUrl(p: String?): String {
            val s = p?.trim().orEmpty()
            if (s.isEmpty()) return ""
            return if (HTTP_PREFIX.containsMatchIn(s)) s else "$base/${s.trimStart('/')}"
        }

        val id = root.str("id").ifEmpty { repoRef.repo.substringAfterLast('/') }
        val title = root.str("title").ifEmpty { repoRef.repo }
        val categoryRaw = root.str("category")
        val genresRaw = root.arr("genres")
            .mapNotNull { it.asPrimitiveString()?.trim() }
            .filter { it.isNotEmpty() }
        val genres = when {
            genresRaw.isNotEmpty() -> genresRaw
            categoryRaw.isNotEmpty() -> listOf(categoryRaw)
            else -> listOf("Anime")
        }
        val category = categoryRaw.ifEmpty { genres.firstOrNull() ?: "Anime" }
        val description = root.str("description")
        val year = root["year"]?.let { (it as? JsonPrimitive)?.intOrNull }
        val score = root["score"]?.let { (it as? JsonPrimitive)?.doubleOrNull }
        val posterUrl = resolveUrl(root.str("poster"))

        val episodes = root.arr("episodes").mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val path = cleanPath(obj.str("path"))
            if (path.isEmpty()) return@mapNotNull null
            val dir = "$base/$path"
            val epId = obj.str("id").ifEmpty { path.replace('/', '-') }
            val epTitle = obj.str("title").ifEmpty { path }
            val bandwidth = obj["bandwidth"]?.let { (it as? JsonPrimitive)?.longOrNull }
            val resolution = obj.str("resolution").ifEmpty { null }

            val variants = obj.arr("variants").mapNotNull { vel ->
                val vobj = vel as? JsonObject ?: return@mapNotNull null
                val vPath = cleanPath(vobj.str("path"))
                if (vPath.isEmpty()) return@mapNotNull null
                val vRes = vobj.str("resolution").ifEmpty { null }
                val vName = vobj.str("name").ifEmpty { vPath }
                val vBw = vobj["bandwidth"]?.let { (it as? JsonPrimitive)?.longOrNull }
                QualityVariant(
                    name = vName,
                    bandwidth = vBw,
                    resolution = vRes,
                    m3u8Url = "$dir/$vPath/index.m3u8"
                )
            }

            val subtitles = obj.arr("subtitles").mapNotNull { sel ->
                when (sel) {
                    is JsonPrimitive -> {
                        val lang = sel.contentOrNull?.trim().orEmpty()
                        if (lang.isEmpty()) return@mapNotNull null
                        SubtitleTrack(
                            lang = lang,
                            label = LANG_LABELS[lang.lowercase(Locale.ROOT)] ?: lang.uppercase(Locale.ROOT),
                            url = "$dir/$lang.vtt"
                        )
                    }
                    is JsonObject -> {
                        val lang = sel.str("lang")
                        val src = resolveUrl(sel.str("src"))
                        if (src.isEmpty()) return@mapNotNull null
                        val label = sel.str("label").ifEmpty {
                            LANG_LABELS[lang.lowercase(Locale.ROOT)] ?: lang.uppercase(Locale.ROOT).ifEmpty { "Altyazı" }
                        }
                        SubtitleTrack(lang = lang.ifEmpty { "tr" }, label = label, url = src)
                    }
                    else -> null
                }
            }

            Episode(
                id = epId,
                title = epTitle,
                m3u8Url = "$dir/index.m3u8",
                bandwidth = bandwidth,
                resolution = resolution,
                variants = variants,
                subtitles = subtitles
            )
        }

        return Anime(
            id = id,
            title = title,
            category = category,
            genres = genres,
            description = description,
            year = year,
            score = score,
            posterUrl = posterUrl,
            episodes = sortEpisodes(episodes)
        )
    }

    fun sortEpisodes(episodes: List<Episode>): List<Episode> {
        val trCollator = Collator.getInstance(Locale("tr", "TR"))
        return episodes.sortedWith { a, b ->
            val sd = seasonOf(a.id) - seasonOf(b.id)
            if (sd != 0) return@sortedWith sd
            val na = episodeNum(a.id)
            val nb = episodeNum(b.id)
            if (na != null && nb != null && na != nb) return@sortedWith na - nb
            trCollator.compare(a.id, b.id)
        }
    }

    fun mergeAnimes(items: List<Anime>, forcedId: String = ""): Anime {
        require(items.isNotEmpty()) { "items cannot be empty" }
        val first = items.first()
        var title = first.title
        var posterUrl = first.posterUrl
        var category = first.category
        var description = first.description
        var year = first.year
        var score = first.score

        val genreSet = linkedSetOf<String>()
        val epMap = linkedMapOf<String, Episode>()

        for (item in items) {
            if (title.isBlank() && item.title.isNotBlank()) title = item.title
            if (posterUrl.isBlank() && item.posterUrl.isNotBlank()) posterUrl = item.posterUrl
            if ((category.isBlank() || category == "Anime") && item.category.isNotBlank()) {
                category = item.category
            }
            if (description.isBlank() && item.description.isNotBlank()) description = item.description
            if (year == null && item.year != null) year = item.year
            if (score == null && item.score != null) score = item.score

            val itemGenres = item.genres.ifEmpty { listOf(item.category) }
            itemGenres.filter { it.isNotBlank() }.forEach { genreSet.add(it) }

            for (ep in item.episodes) {
                if (!epMap.containsKey(ep.id)) {
                    epMap[ep.id] = ep
                }
            }
        }

        val finalGenres = genreSet.toList().ifEmpty { listOf(category.ifEmpty { "Anime" }) }
        return Anime(
            id = forcedId.ifEmpty { first.id },
            title = title,
            category = category.ifEmpty { finalGenres.first() },
            genres = finalGenres,
            description = description,
            year = year,
            score = score,
            posterUrl = posterUrl,
            episodes = sortEpisodes(epMap.values.toList())
        )
    }

    fun deduplicateById(animes: List<Anime>): List<Anime> {
        val byId = linkedMapOf<String, Anime>()
        for (anime in animes) {
            val existing = byId[anime.id]
            byId[anime.id] = if (existing != null) {
                mergeAnimes(listOf(existing, anime), forcedId = anime.id)
            } else {
                anime
            }
        }
        return byId.values.toList()
    }

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

    private fun JsonObject.arr(key: String): JsonArray =
        this[key] as? JsonArray ?: JsonArray(emptyList())

    private fun JsonElement.asPrimitiveString(): String? =
        (this as? JsonPrimitive)?.contentOrNull
}
