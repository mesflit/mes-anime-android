package com.mesflit.mesanime.data

import kotlinx.serialization.Serializable

data class QualityVariant(
    val name: String,
    val bandwidth: Long?,
    val resolution: String?,
    val m3u8Url: String
) {
    val heightPx: Int
        get() = parseHeight(resolution, name)

    companion object {
        private val RES_HEIGHT = Regex("""x(\d+)$""")
        private val NAME_HEIGHT = Regex("""(\d+)p$""", RegexOption.IGNORE_CASE)

        fun parseHeight(resolution: String?, name: String?): Int {
            resolution?.let { RES_HEIGHT.find(it)?.groupValues?.get(1)?.toIntOrNull() }?.let { return it }
            name?.let { NAME_HEIGHT.find(it)?.groupValues?.get(1)?.toIntOrNull() }?.let { return it }
            return 0
        }
    }
}

data class SubtitleTrack(
    val lang: String,
    val label: String,
    val url: String
)

data class Episode(
    val id: String,
    val title: String,
    val m3u8Url: String,
    val bandwidth: Long? = null,
    val resolution: String? = null,
    val variants: List<QualityVariant> = emptyList(),
    val subtitles: List<SubtitleTrack> = emptyList()
) {
    val seasonNumber: Int
        get() = DepolarParser.seasonOf(id)

    val episodeNumber: Int?
        get() = DepolarParser.episodeNum(id)

    val originalHeightPx: Int
        get() = QualityVariant.parseHeight(resolution, null)

    fun allQualityLevels(): List<QualityVariant> {
        val origName = if (originalHeightPx > 0) "${originalHeightPx}p" else "Orijinal"
        val base = QualityVariant(
            name = origName,
            bandwidth = bandwidth,
            resolution = resolution,
            m3u8Url = m3u8Url
        )
        return (listOf(base) + variants).sortedByDescending { it.heightPx }
    }
}

data class Anime(
    val id: String,
    val title: String,
    val category: String,
    val genres: List<String>,
    val description: String,
    val year: Int?,
    val score: Double?,
    val posterUrl: String,
    val episodes: List<Episode>
) {
    val hasTurkishSubtitle: Boolean
        get() = episodes.any { ep -> ep.subtitles.any { it.lang.equals("tr", ignoreCase = true) } }

    val seasons: List<Int>
        get() = episodes.map { it.seasonNumber }.distinct().sorted()
}

@Serializable
data class EpisodeProgress(
    val t: Double,
    val d: Double,
    val at: Long = System.currentTimeMillis()
) {
    val percent: Int
        get() = if (d > 0.0) ((t / d) * 100.0).toInt().coerceIn(0, 100) else 0

    val isWatched: Boolean
        get() = percent >= 90

    val isInProgress: Boolean
        get() = t > 10.0 && percent < 95
}

data class ContinueWatchingItem(
    val anime: Anime,
    val episode: Episode,
    val episodeIndex: Int,
    val progress: EpisodeProgress
)

@Serializable
data class SyncPayload(
    val v: Int = 1,
    val exportedAt: String = "",
    val data: Map<String, String> = emptyMap()
)
