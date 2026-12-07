package com.mesflit.mesanime.download

import com.mesflit.mesanime.data.Anime
import com.mesflit.mesanime.data.Episode
import com.mesflit.mesanime.data.QualityVariant
import com.mesflit.mesanime.data.SubtitleTrack
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class OfflineSubtitle(
    val lang: String,
    val label: String,
    val path: String
)

/** Metadata stored inside each Media3 DownloadRequest (as JSON in `request.data`). */
@Serializable
data class DownloadMeta(
    val animeId: String,
    val animeTitle: String,
    val category: String = "",
    val posterUrl: String = "",
    val episodeId: String,
    val episodeTitle: String,
    val episodeOrder: Int = 0,
    val qualityLabel: String = "",
    val mediaUri: String,
    val subtitles: List<OfflineSubtitle> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toBytes(): ByteArray = JSON.encodeToString(this).toByteArray(Charsets.UTF_8)

    /** Episode that plays the downloaded media playlist with local subtitle files. */
    fun toOfflineEpisode(): Episode = Episode(
        id = episodeId,
        title = episodeTitle,
        m3u8Url = mediaUri,
        subtitles = subtitles
            .filter { File(it.path).exists() }
            .map { SubtitleTrack(lang = it.lang, label = it.label, url = File(it.path).toURI().toString()) }
    )

    companion object {
        private val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = true }

        fun fromBytes(bytes: ByteArray?): DownloadMeta? {
            if (bytes == null || bytes.isEmpty()) return null
            return runCatching { JSON.decodeFromString<DownloadMeta>(String(bytes, Charsets.UTF_8)) }.getOrNull()
        }

        fun idFor(animeId: String, episodeId: String): String = "$animeId::$episodeId"
    }
}

enum class DownloadStatus { QUEUED, DOWNLOADING, PAUSED, WAITING_NETWORK, COMPLETED, FAILED, REMOVING }

data class DownloadItem(
    val id: String,
    val meta: DownloadMeta,
    val status: DownloadStatus,
    /** 0..100, or -1 when unknown. */
    val percent: Float,
    val bytesDownloaded: Long,
    val updatedAt: Long
) {
    val isCompleted: Boolean get() = status == DownloadStatus.COMPLETED
    val isActive: Boolean
        get() = status == DownloadStatus.QUEUED || status == DownloadStatus.DOWNLOADING ||
            status == DownloadStatus.WAITING_NETWORK
}

object DownloadRules {
    /**
     * Picks the quality to download: exact match for [targetHeight], else the best one not above it,
     * else the lowest available. [targetHeight] <= 0 means "highest".
     */
    fun pickQuality(levels: List<QualityVariant>, targetHeight: Int): QualityVariant? {
        if (levels.isEmpty()) return null
        val sorted = levels.sortedByDescending { it.heightPx }
        if (targetHeight <= 0) return sorted.first()
        return sorted.firstOrNull { it.heightPx == targetHeight }
            ?: sorted.firstOrNull { it.heightPx in 1 until targetHeight }
            ?: sorted.last()
    }

    /** Builds playable offline animes from completed downloads (used when the catalog is unavailable). */
    fun offlineAnimes(items: List<DownloadItem>): List<Anime> =
        items.filter { it.isCompleted }
            .groupBy { it.meta.animeId }
            .map { (animeId, group) ->
                val first = group.first().meta
                Anime(
                    id = animeId,
                    title = first.animeTitle,
                    category = first.category.ifBlank { "İndirilenler" },
                    genres = emptyList(),
                    description = "",
                    year = null,
                    score = null,
                    posterUrl = first.posterUrl,
                    episodes = group.map { it.meta }
                        .sortedBy { it.episodeOrder }
                        .map { it.toOfflineEpisode() }
                )
            }
            .sortedBy { it.title.lowercase() }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0) return "0 MB"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024) String.format(java.util.Locale.ROOT, "%.2f GB", mb / 1024.0)
        else String.format(java.util.Locale.ROOT, "%.0f MB", mb)
    }
}
