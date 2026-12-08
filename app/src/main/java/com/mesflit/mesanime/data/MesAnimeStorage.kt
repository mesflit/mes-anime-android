package com.mesflit.mesanime.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import java.time.Instant
import java.util.Base64

data class StorageState(
    val favorites: Set<String> = emptySet(),
    val progressByKey: Map<String, EpisodeProgress> = emptyMap(),
    val lastEpisodeByAnime: Map<String, String> = emptyMap(),
    val subtitleLang: String = "tr",
    val autoNext: Boolean = true,
    val preferredQualityHeight: Int = 0, // 0 = Otomatik
    val playbackSpeed: Float = 1.0f
) {
    fun progressOf(animeId: String, episodeId: String): EpisodeProgress? =
        progressByKey["p:$animeId:$episodeId"]

    fun isWatched(animeId: String, episodeId: String): Boolean =
        progressOf(animeId, episodeId)?.isWatched == true

    fun isFavorite(animeId: String): Boolean = animeId in favorites

    fun lastEpisodeId(animeId: String): String? = lastEpisodeByAnime[animeId]

    /** Total number of episodes marked as watched (≥90%), across all animes. */
    val totalWatchedEpisodes: Int
        get() = progressByKey.values.count { it.isWatched }

    /** Approximate total watch time in seconds (sum of saved positions). */
    val totalWatchSeconds: Long
        get() = progressByKey.values.sumOf { it.t.coerceAtMost(it.d).toLong() }

    fun watchedCount(anime: Anime): Int =
        anime.episodes.count { isWatched(anime.id, it.id) }

    fun continueWatching(animes: List<Anime>): List<ContinueWatchingItem> {
        val items = mutableListOf<ContinueWatchingItem>()
        for (anime in animes) {
            var bestEp: Episode? = null
            var bestIdx = -1
            var bestProg: EpisodeProgress? = null
            anime.episodes.forEachIndexed { idx, ep ->
                val prog = progressOf(anime.id, ep.id) ?: return@forEachIndexed
                if (prog.isInProgress) {
                    if (bestProg == null || prog.at > bestProg!!.at) {
                        bestEp = ep
                        bestIdx = idx
                        bestProg = prog
                    }
                }
            }
            if (bestEp != null && bestProg != null) {
                items.add(ContinueWatchingItem(anime, bestEp!!, bestIdx, bestProg!!))
            }
        }
        return items.sortedByDescending { it.progress.at }
    }
}

/**
 * Pure Kotlin codec for web-compatible "MA1:" transfer codes and raw JSON backups.
 * Compatible with mes-anime/assets/js/aktarim.js & kayit.js.
 */
object SyncCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(data: Map<String, String>): String {
        val payload = SyncPayload(
            v = 1,
            exportedAt = Instant.now().toString(),
            data = data
        )
        val raw = json.encodeToString(payload)
        val encoded = Base64.getEncoder().encodeToString(raw.toByteArray(Charsets.UTF_8))
        return "MA1:$encoded"
    }

    fun decode(rawInput: String): Map<String, String> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            throw IllegalArgumentException("Lütfen bir aktarım kodu veya JSON yapıştır.")
        }
        val jsonText = if (trimmed.startsWith("MA1:")) {
            val bytes = Base64.getDecoder().decode(trimmed.removePrefix("MA1:").trim())
            String(bytes, Charsets.UTF_8)
        } else {
            trimmed
        }

        val root = json.parseToJsonElement(jsonText).jsonObject
        val srcObj: JsonObject = (root["data"] as? JsonObject) ?: root

        val result = linkedMapOf<String, String>()
        for ((k, v) in srcObj) {
            if (!k.startsWith("ma:")) continue
            val valueStr = if (v is JsonPrimitive && v.isString) {
                v.contentOrNull ?: ""
            } else {
                v.toString()
            }
            result[k] = valueStr
        }
        if (result.isEmpty()) {
            throw IllegalArgumentException("Yedekte mes-anime verisi bulunamadı.")
        }
        return result
    }
}

/**
 * Stores watch progress, favorites, and player preferences using the exact same
 * "ma:" key format as the MesAnime web app for seamless MA1: sync compatibility.
 */
class MesAnimeStorage(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val internalPrefs: SharedPreferences =
        context.getSharedPreferences(INTERNAL_PREFS_NAME, Context.MODE_PRIVATE)

    private val json = Json { ignoreUnknownKeys = true }

    private val _state = MutableStateFlow(readSnapshot())
    val state: StateFlow<StorageState> = _state.asStateFlow()

    init {
        // Older versions kept the video secret forever; the daily password replaces it.
        internalPrefs.edit().remove(KEY_SECRET_CACHE).apply()
    }

    fun getLockSession(): LockSession? {
        val gun = internalPrefs.getString(KEY_LOCK_DAY, null) ?: return null
        val tuz = internalPrefs.getString(KEY_LOCK_SALT, null) ?: return null
        val kek = internalPrefs.getString(KEY_LOCK_KEK, null) ?: return null
        return LockSession(gun, tuz, kek)
    }

    fun saveLockSession(session: LockSession) {
        internalPrefs.edit()
            .putString(KEY_LOCK_DAY, session.gun)
            .putString(KEY_LOCK_SALT, session.tuz)
            .putString(KEY_LOCK_KEK, session.kek)
            .apply()
    }

    fun clearLockSession() {
        internalPrefs.edit().remove(KEY_LOCK_DAY).remove(KEY_LOCK_SALT).remove(KEY_LOCK_KEK).apply()
    }

    fun saveProgress(animeId: String, episodeId: String, positionSec: Double, durationSec: Double) {
        if (durationSec <= 0.0) return
        val progress = EpisodeProgress(
            t = positionSec.coerceAtLeast(0.0),
            d = durationSec,
            at = System.currentTimeMillis()
        )
        putMa("p:$animeId:$episodeId", json.encodeToString(progress))
    }

    fun setWatched(animeId: String, episodeId: String, watched: Boolean) {
        val key = "p:$animeId:$episodeId"
        if (watched) {
            val existing = _state.value.progressOf(animeId, episodeId)
            val d = existing?.d?.takeIf { it > 0.0 } ?: 1.0
            val progress = EpisodeProgress(t = d, d = d, at = System.currentTimeMillis())
            putMa(key, json.encodeToString(progress))
        } else {
            removeMa(key)
        }
    }

    fun removeProgress(animeId: String, episodeId: String) {
        removeMa("p:$animeId:$episodeId")
    }

    fun setLastEpisode(animeId: String, episodeId: String) {
        putMa("last:$animeId", json.encodeToString(episodeId))
    }

    fun toggleFavorite(animeId: String): Boolean {
        val current = _state.value.favorites.toMutableSet()
        val added = if (animeId in current) {
            current.remove(animeId)
            false
        } else {
            current.add(animeId)
            true
        }
        putMa("favs", json.encodeToString(current.toList()))
        return added
    }

    fun setSubtitleLang(lang: String) {
        putMa("subLang", json.encodeToString(lang))
    }

    fun setAutoNext(enabled: Boolean) {
        putMa("autoNext", json.encodeToString(enabled))
    }

    fun setPreferredQualityHeight(height: Int) {
        putMa("quality", json.encodeToString(height))
    }

    fun setPlaybackSpeed(speed: Float) {
        putMa("speed", json.encodeToString(speed))
    }

    /** Removes all watch progress and "last episode" markers. */
    fun clearHistory() {
        val editor = prefs.edit()
        prefs.all.keys
            .filter { it.startsWith("ma:p:") || it.startsWith("ma:last:") }
            .forEach { editor.remove(it) }
        editor.apply()
        _state.value = readSnapshot()
    }

    fun clearFavorites() {
        removeMa("favs")
    }

    /** Resets player preferences shared with the web app (subtitle, quality, speed, auto-next). */
    fun resetPlayerPreferences() {
        prefs.edit()
            .remove("ma:subLang")
            .remove("ma:quality")
            .remove("ma:speed")
            .remove("ma:autoNext")
            .apply()
        _state.value = readSnapshot()
    }

    fun exportSyncCode(): Pair<String, Int> {
        val maData = prefs.all
            .filterKeys { it.startsWith("ma:") }
            .mapValues { it.value?.toString().orEmpty() }
        return SyncCodec.encode(maData) to maData.size
    }

    fun importSyncCode(raw: String): Int {
        val entries = SyncCodec.decode(raw)
        val editor = prefs.edit()
        for ((k, v) in entries) {
            editor.putString(k, v)
        }
        editor.apply()
        _state.value = readSnapshot()
        return entries.size
    }

    private fun putMa(shortKey: String, jsonValue: String) {
        prefs.edit().putString("ma:$shortKey", jsonValue).apply()
        _state.value = readSnapshot()
    }

    private fun removeMa(shortKey: String) {
        prefs.edit().remove("ma:$shortKey").apply()
        _state.value = readSnapshot()
    }

    private fun readSnapshot(): StorageState {
        val all = prefs.all
        val favs = all["ma:favs"]?.toString()?.let { raw ->
            runCatching { json.decodeFromString<List<String>>(raw).toSet() }.getOrNull()
        } ?: emptySet()

        val progressMap = mutableMapOf<String, EpisodeProgress>()
        val lastMap = mutableMapOf<String, String>()

        for ((fullKey, value) in all) {
            val raw = value?.toString() ?: continue
            when {
                fullKey.startsWith("ma:p:") -> {
                    val shortKey = fullKey.removePrefix("ma:")
                    runCatching { json.decodeFromString<EpisodeProgress>(raw) }
                        .getOrNull()
                        ?.let { progressMap[shortKey] = it }
                }
                fullKey.startsWith("ma:last:") -> {
                    val animeId = fullKey.removePrefix("ma:last:")
                    val epId = runCatching { json.decodeFromString<String>(raw) }
                        .getOrElse { raw.trim('"') }
                    if (epId.isNotEmpty()) lastMap[animeId] = epId
                }
            }
        }

        val subLang = all["ma:subLang"]?.toString()?.let { raw ->
            runCatching { json.decodeFromString<String>(raw) }.getOrNull()
        } ?: "tr"

        val autoNext = all["ma:autoNext"]?.toString()?.let { raw ->
            runCatching { json.decodeFromString<Boolean>(raw) }.getOrNull()
        } ?: true

        val quality = all["ma:quality"]?.toString()?.let { raw ->
            runCatching { json.decodeFromString<Int>(raw) }.getOrNull()
        } ?: 0

        val speed = all["ma:speed"]?.toString()?.let { raw ->
            runCatching { json.decodeFromString<Float>(raw) }.getOrNull()
        } ?: 1.0f

        return StorageState(
            favorites = favs,
            progressByKey = progressMap,
            lastEpisodeByAnime = lastMap,
            subtitleLang = subLang,
            autoNext = autoNext,
            preferredQualityHeight = quality,
            playbackSpeed = speed
        )
    }

    companion object {
        private const val PREFS_NAME = "mes_anime_store"
        private const val INTERNAL_PREFS_NAME = "mes_anime_internal"
        private const val KEY_SECRET_CACHE = "cached_video_secret"
        private const val KEY_LOCK_DAY = "lock_day"
        private const val KEY_LOCK_SALT = "lock_salt"
        private const val KEY_LOCK_KEK = "lock_kek"
    }
}
