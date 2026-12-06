package com.mesflit.mesanime.player

import com.mesflit.mesanime.data.Episode

/**
 * Generates an HLS multivariant master playlist when an episode provides additional
 * quality variants (e.g. 480p alongside 1080p original), mirroring mes-anime/assets/js/oynatici.js.
 */
object MasterPlaylistBuilder {
    const val SCHEME = "mesanime"
    const val HOST = "master"

    fun masterUriFor(episodeId: String): String = "$SCHEME://$HOST/$episodeId.m3u8"

    fun build(episode: Episode): String {
        val levels = episode.allQualityLevels()
        return buildString {
            appendLine("#EXTM3U")
            appendLine("#EXT-X-VERSION:3")
            for (level in levels) {
                val bw = level.bandwidth ?: 5_000_000L
                val resPart = level.resolution?.takeIf { it.isNotBlank() }
                    ?.let { ",RESOLUTION=$it" }
                    .orEmpty()
                appendLine("#EXT-X-STREAM-INF:BANDWIDTH=$bw$resPart")
                appendLine(level.m3u8Url)
            }
        }
    }
}
