package com.mesflit.mesanime

import com.mesflit.mesanime.data.AccentTheme
import com.mesflit.mesanime.data.AppSettings
import com.mesflit.mesanime.data.EasterEgg
import com.mesflit.mesanime.data.EasterEggRules
import com.mesflit.mesanime.data.EpisodeProgress
import com.mesflit.mesanime.data.GridSize
import com.mesflit.mesanime.data.StorageState
import com.mesflit.mesanime.ui.formatWatchTime
import com.mesflit.mesanime.ui.otakuRank
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsAndEggsTest {

    @Test
    fun searchEggs_matchCaseInsensitiveAndIgnorePunctuation() {
        assertEquals(EasterEgg.NANI, EasterEggRules.eggForSearch("NANI?!"))
        assertEquals(EasterEgg.NANI, EasterEggRules.eggForSearch("  nani "))
        assertEquals(EasterEgg.DEV, EasterEggRules.eggForSearch("Mesflit"))
        assertNull(EasterEggRules.eggForSearch("mes"))
        assertNull(EasterEggRules.eggForSearch("naruto"))
    }

    @Test
    fun nightOwlHours() {
        assertFalse(EasterEggRules.isNightOwlHour(1))
        assertTrue(EasterEggRules.isNightOwlHour(2))
        assertTrue(EasterEggRules.isNightOwlHour(4))
        assertFalse(EasterEggRules.isNightOwlHour(5))
    }

    @Test
    fun lockedAccentsRequireEgg() {
        val locked = AppSettings()
        assertTrue(locked.isAccentAvailable(AccentTheme.PURPLE))
        assertFalse(locked.isAccentAvailable(AccentTheme.SAKURA))
        assertFalse(locked.isAccentAvailable(AccentTheme.GOLD))
        val unlocked = AppSettings(unlockedEggs = setOf(EasterEgg.SAKURA))
        assertTrue(unlocked.isAccentAvailable(AccentTheme.SAKURA))
        assertFalse(unlocked.isAccentAvailable(AccentTheme.GOLD))
    }

    @Test
    fun enumKeysRoundTrip() {
        AccentTheme.entries.forEach { assertEquals(it, AccentTheme.fromKey(it.key)) }
        GridSize.entries.forEach { assertEquals(it, GridSize.fromKey(it.key)) }
        EasterEgg.entries.forEach { assertEquals(it, EasterEgg.fromKey(it.key)) }
        assertEquals(AccentTheme.RED, AccentTheme.fromKey("bogus"))
        assertEquals(GridSize.NORMAL, GridSize.fromKey(null))
    }

    @Test
    fun storageStats() {
        val state = StorageState(
            progressByKey = mapOf(
                "p:a:1" to EpisodeProgress(t = 1400.0, d = 1440.0),
                "p:a:2" to EpisodeProgress(t = 600.0, d = 1440.0),
                "p:b:1" to EpisodeProgress(t = 2000.0, d = 1440.0)
            )
        )
        assertEquals(2, state.totalWatchedEpisodes)
        assertEquals(1400L + 600L + 1440L, state.totalWatchSeconds)
    }

    @Test
    fun watchTimeAndRankFormatting() {
        assertEquals("5 dk", formatWatchTime(300))
        assertEquals("2 sa 3 dk", formatWatchTime(2 * 3600 + 180))
        assertEquals("1 gün 2 sa", formatWatchTime(26 * 3600))
        assertTrue(otakuRank(0).startsWith("Henüz"))
        assertTrue(otakuRank(150).startsWith("Efsane"))
    }
}
