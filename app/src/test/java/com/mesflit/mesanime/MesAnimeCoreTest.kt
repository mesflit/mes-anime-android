package com.mesflit.mesanime

import com.mesflit.mesanime.data.Anime
import com.mesflit.mesanime.data.CryptoManager
import com.mesflit.mesanime.data.DepolarParser
import com.mesflit.mesanime.data.Episode
import com.mesflit.mesanime.data.EpisodeProgress
import com.mesflit.mesanime.data.QualityVariant
import com.mesflit.mesanime.data.RepoRef
import com.mesflit.mesanime.data.StorageState
import com.mesflit.mesanime.data.SyncCodec
import com.mesflit.mesanime.player.MasterPlaylistBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MesAnimeCoreTest {

    @Test
    fun parseDepolarText_handlesCommentsBranchesAndMultiRepoMerge() {
        val input = """
            # Comment line
            mesflit/opm
            mesflit/deathnote@dev # inline comment
            bleach = mesflit/bleach-s1 + mesflit/bleach-s2@main
        """.trimIndent()

        val entries = DepolarParser.parseDepolarText(input)
        assertEquals(3, entries.size)

        assertEquals("", entries[0].forcedId)
        assertEquals(listOf(RepoRef("mesflit/opm", "main")), entries[0].repos)

        assertEquals("", entries[1].forcedId)
        assertEquals(listOf(RepoRef("mesflit/deathnote", "dev")), entries[1].repos)

        assertEquals("bleach", entries[2].forcedId)
        assertEquals(
            listOf(RepoRef("mesflit/bleach-s1", "main"), RepoRef("mesflit/bleach-s2", "main")),
            entries[2].repos
        )
    }

    @Test
    fun parseMesAnimeJson_parsesEpisodesSubtitlesVariantsAndSorts() {
        val raw = """
            {
              "title": "One Punch Man",
              "category": "Aksiyon",
              "genres": ["Aksiyon", "Komedi"],
              "year": 2015,
              "score": 8.2,
              "description": "Saitama hikayesi.",
              "poster": "poster.jpg",
              "episodes": [
                {"path": "s1/ep10", "title": "1. Sezon 10. Bölüm", "subtitles": ["tr", "en"]},
                {"path": "s2/ep1", "title": "2. Sezon 1. Bölüm", "subtitles": ["tr"]},
                {
                  "path": "s1/ep2",
                  "title": "1. Sezon 2. Bölüm",
                  "subtitles": ["tr", "en"],
                  "bandwidth": 1906892,
                  "resolution": "1920x1080",
                  "variants": [{"name": "480p", "path": "480p", "bandwidth": 528134, "resolution": "854x480"}]
                }
              ]
            }
        """.trimIndent()

        val anime = DepolarParser.parseMesAnimeJson(RepoRef("mesflit/opm", "main"), raw)
        assertEquals("opm", anime.id)
        assertEquals("One Punch Man", anime.title)
        assertEquals("https://raw.githubusercontent.com/mesflit/opm/main/poster.jpg", anime.posterUrl)
        assertEquals(listOf("s1-ep2", "s1-ep10", "s2-ep1"), anime.episodes.map { it.id })
        assertEquals(listOf(1, 2), anime.seasons)
        assertTrue(anime.hasTurkishSubtitle)

        val ep2 = anime.episodes.first()
        assertEquals("https://raw.githubusercontent.com/mesflit/opm/main/s1/ep2/index.m3u8", ep2.m3u8Url)
        assertEquals(2, ep2.subtitles.size)
        assertEquals("Türkçe", ep2.subtitles[0].label)
        assertEquals("https://raw.githubusercontent.com/mesflit/opm/main/s1/ep2/tr.vtt", ep2.subtitles[0].url)
        assertEquals(1, ep2.variants.size)
        assertEquals(480, ep2.variants[0].heightPx)
        assertEquals(1080, ep2.originalHeightPx)
    }

    @Test
    fun mergeAnimes_combinesEpisodesWithoutDuplicates() {
        val part1 = Anime(
            id = "bleach-s1",
            title = "Bleach",
            category = "Aksiyon",
            genres = listOf("Aksiyon"),
            description = "Desc",
            year = 2004,
            score = 8.0,
            posterUrl = "https://example.com/p.jpg",
            episodes = listOf(
                Episode(id = "s1-ep1", title = "S1E1", m3u8Url = "https://a/1.m3u8")
            )
        )
        val part2 = Anime(
            id = "bleach-s2",
            title = "",
            category = "Fantastik",
            genres = listOf("Fantastik"),
            description = "",
            year = null,
            score = null,
            posterUrl = "",
            episodes = listOf(
                Episode(id = "s1-ep1", title = "Duplicate", m3u8Url = "https://b/1.m3u8"),
                Episode(id = "s2-ep1", title = "S2E1", m3u8Url = "https://b/2.m3u8")
            )
        )

        val merged = DepolarParser.mergeAnimes(listOf(part1, part2), forcedId = "bleach")
        assertEquals("bleach", merged.id)
        assertEquals("Bleach", merged.title)
        assertEquals(listOf("Aksiyon", "Fantastik"), merged.genres)
        assertEquals(listOf("s1-ep1", "s2-ep1"), merged.episodes.map { it.id })
        assertEquals("S1E1", merged.episodes[0].title)
    }

    @Test
    fun cryptoManager_derivesFirst16BytesOfSha256() {
        // SHA-256("test") = 9f86d081884c7d659a2feaa0c55ad015...
        val key = CryptoManager.deriveAesKey("test")
        assertEquals(16, key.size)
        val hex = key.joinToString("") { "%02x".format(it) }
        assertEquals("9f86d081884c7d659a2feaa0c55ad015", hex)
    }

    // Produced by mes-anime/araclar/kilit.py: kilitle("testvideo123", "a" * 64, ["2026-12-08", "2026-12-09"]).
    // Passwords: gunluk_sifre("a" * 64, day).
    private val lockHtml =
        "<script id=\"kilit\" type=\"application/json\">$LOCK_JSON</script>"

    @Test
    fun cryptoManager_parsesSiteLockAndRejectsPlaceholderAndOldFormat() {
        val lock = CryptoManager.parseLockFromHtml(lockHtml)
        assertNotNull(lock)
        assertEquals(listOf("2026-12-08", "2026-12-09"), lock!!.kayitlar.map { it.gun })
        assertNull(CryptoManager.parseLockFromHtml("""<script id="kilit" type="application/json">__SITE_KILIDI__</script>"""))
        assertNull(CryptoManager.parseLockFromHtml("""<script>const SECRET_KEY = "my-secret-123";</script>"""))
    }

    @Test
    fun cryptoManager_unlocksWithDailyPasswordLikeTheSite() {
        val lock = CryptoManager.parseLockFromHtml(lockHtml)!!
        val today = CryptoManager.unlockWithPassword(lock, "6wgh 3g74 ez9y psdc", "2026-12-08")
        assertNotNull(today)
        assertEquals("testvideo123", today!!.secret)
        assertEquals("2026-12-08", today.entry.gun)
        // Tomorrow's password also opens (late nightly deploy), but from its own entry
        val tomorrow = CryptoManager.unlockWithPassword(lock, "EQF4-8BHF-DCGV-ZK5W", "2026-12-08")
        assertEquals("2026-12-09", tomorrow!!.entry.gun)
        assertNull(CryptoManager.unlockWithPassword(lock, "AAAA-BBBB-CCCC-DDDD", "2026-12-08"))
        assertNull(CryptoManager.unlockWithPassword(lock, "", "2026-12-08"))
        // Saved session key reopens the same entry without the password
        assertEquals("testvideo123", CryptoManager.decryptEntry(today.entry, today.kek))
    }

    @Test
    fun cryptoManager_usesTurkishDate() {
        // 2026-12-08 21:30 UTC is already 2026-12-09 00:30 in Turkey
        assertEquals("2026-12-09", CryptoManager.trDay(1_796_765_400_000L))
        assertEquals("2026-12-08", CryptoManager.trDay(1_796_758_200_000L))
    }

    @Test
    fun masterPlaylistBuilder_includesOriginalAndVariants() {
        val ep = Episode(
            id = "s1-ep1",
            title = "1. Sezon 1. Bölüm",
            m3u8Url = "https://example.com/s1/ep1/index.m3u8",
            bandwidth = 2_000_000L,
            resolution = "1920x1080",
            variants = listOf(
                QualityVariant(
                    name = "480p",
                    bandwidth = 500_000L,
                    resolution = "854x480",
                    m3u8Url = "https://example.com/s1/ep1/480p/index.m3u8"
                )
            )
        )

        val m3u8 = MasterPlaylistBuilder.build(ep)
        assertTrue(m3u8.startsWith("#EXTM3U"))
        assertTrue(m3u8.contains("BANDWIDTH=2000000,RESOLUTION=1920x1080"))
        assertTrue(m3u8.contains("https://example.com/s1/ep1/index.m3u8"))
        assertTrue(m3u8.contains("BANDWIDTH=500000,RESOLUTION=854x480"))
        assertTrue(m3u8.contains("https://example.com/s1/ep1/480p/index.m3u8"))
    }

    @Test
    fun syncCodec_roundTripsWebCompatibleMa1Code() {
        val original = mapOf(
            "ma:favs" to """["opm","deathnote"]""",
            "ma:last:opm" to """"s1-ep3"""",
            "ma:p:opm:s1-ep3" to """{"t":312.5,"d":1420.0,"at":1700000000000}"""
        )

        val code = SyncCodec.encode(original)
        assertTrue(code.startsWith("MA1:"))

        val decoded = SyncCodec.decode(code)
        assertEquals(original, decoded)
    }

    @Test
    fun storageState_tracksContinueWatchingAndWatchedThreshold() {
        val ep1 = Episode(id = "s1-ep1", title = "Ep 1", m3u8Url = "https://x/1.m3u8")
        val ep2 = Episode(id = "s1-ep2", title = "Ep 2", m3u8Url = "https://x/2.m3u8")
        val anime = Anime(
            id = "opm",
            title = "OPM",
            category = "Aksiyon",
            genres = listOf("Aksiyon"),
            description = "",
            year = 2015,
            score = 8.2,
            posterUrl = "",
            episodes = listOf(ep1, ep2)
        )

        val state = StorageState(
            progressByKey = mapOf(
                "p:opm:s1-ep1" to EpisodeProgress(t = 1350.0, d = 1400.0, at = 100L), // 96% -> watched, not in-progress
                "p:opm:s1-ep2" to EpisodeProgress(t = 400.0, d = 1400.0, at = 200L)   // 28% -> in-progress
            )
        )

        assertTrue(state.isWatched("opm", "s1-ep1"))
        assertFalse(state.isWatched("opm", "s1-ep2"))
        assertEquals(1, state.watchedCount(anime))

        val cw = state.continueWatching(listOf(anime))
        assertEquals(1, cw.size)
        assertNotNull(cw.first())
        assertEquals("s1-ep2", cw.first().episode.id)
        assertEquals(1, cw.first().episodeIndex)
    }
}

private const val LOCK_JSON =
    """{"v":1,"tur":600000,"kayitlar":[{"gun":"2026-12-08","tuz":"lwLNJkyl7sjoryejqc9fyw==","iv":"NDvJGTnYqm3OIrcM","veri":"9zk6UJIjKyaFJ0xIRZaGPr+79eCORLFfIgFOUg=="},{"gun":"2026-12-09","tuz":"Ny3wdZj8znrIdzJNnqDovA==","iv":"j5PjLZZ69PZYXT8b","veri":"MVmulJHgmq/CgRdqesWmfzCia9upeiarjjtVSg=="}]}"""
