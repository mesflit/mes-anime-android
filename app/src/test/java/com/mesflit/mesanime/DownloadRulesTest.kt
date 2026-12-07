package com.mesflit.mesanime

import com.mesflit.mesanime.data.QualityVariant
import com.mesflit.mesanime.download.DownloadItem
import com.mesflit.mesanime.download.DownloadMeta
import com.mesflit.mesanime.download.DownloadRules
import com.mesflit.mesanime.download.DownloadStatus
import com.mesflit.mesanime.download.OfflineSubtitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DownloadRulesTest {

    private fun q(h: Int) = QualityVariant("${h}p", null, "x$h", "https://cdn/$h/index.m3u8")

    @Test
    fun pickQuality_prefersExactThenLowerThenLowest() {
        val levels = listOf(q(480), q(1080), q(720))
        assertEquals(1080, DownloadRules.pickQuality(levels, 0)?.heightPx)
        assertEquals(720, DownloadRules.pickQuality(levels, 720)?.heightPx)
        assertEquals(720, DownloadRules.pickQuality(levels, 900)?.heightPx)
        assertEquals(480, DownloadRules.pickQuality(levels, 360)?.heightPx)
        assertNull(DownloadRules.pickQuality(emptyList(), 720))
    }

    @Test
    fun meta_roundTripsThroughBytes() {
        val meta = DownloadMeta(
            animeId = "opm", animeTitle = "One Punch", episodeId = "s1e2", episodeTitle = "Bölüm 2",
            episodeOrder = 1, qualityLabel = "720p", mediaUri = "https://cdn/720/index.m3u8",
            subtitles = listOf(OfflineSubtitle("tr", "Türkçe", "/tmp/x.vtt"))
        )
        assertEquals(meta, DownloadMeta.fromBytes(meta.toBytes()))
        assertNull(DownloadMeta.fromBytes("bozuk".toByteArray()))
        assertNull(DownloadMeta.fromBytes(null))
    }

    @Test
    fun offlineAnimes_groupsCompletedAndOrdersEpisodes() {
        val sub = File.createTempFile("sub", ".vtt").apply { writeText("WEBVTT"); deleteOnExit() }
        fun item(ep: String, order: Int, status: DownloadStatus, subs: List<OfflineSubtitle> = emptyList()) = DownloadItem(
            id = DownloadMeta.idFor("opm", ep),
            meta = DownloadMeta(
                animeId = "opm", animeTitle = "One Punch", episodeId = ep, episodeTitle = ep,
                episodeOrder = order, mediaUri = "https://cdn/$ep.m3u8", subtitles = subs
            ),
            status = status, percent = 100f, bytesDownloaded = 1L, updatedAt = 0L
        )
        val result = DownloadRules.offlineAnimes(
            listOf(
                item("e3", 2, DownloadStatus.COMPLETED),
                item("e1", 0, DownloadStatus.COMPLETED, listOf(
                    OfflineSubtitle("tr", "Türkçe", sub.absolutePath),
                    OfflineSubtitle("en", "English", "/does/not/exist.vtt")
                )),
                item("e2", 1, DownloadStatus.DOWNLOADING)
            )
        )
        assertEquals(1, result.size)
        assertEquals(listOf("e1", "e3"), result[0].episodes.map { it.id })
        val subs = result[0].episodes[0].subtitles
        assertEquals(1, subs.size)
        assertTrue(subs[0].url.startsWith("file:"))
    }

    @Test
    fun formatBytes() {
        assertEquals("0 MB", DownloadRules.formatBytes(0))
        assertEquals("150 MB", DownloadRules.formatBytes(150L * 1024 * 1024))
        assertEquals("1.50 GB", DownloadRules.formatBytes(1536L * 1024 * 1024))
    }
}
