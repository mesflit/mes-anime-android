package com.mesflit.mesanime.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Card size on the home grid. */
enum class GridSize(val key: String, val label: String, val minCardDp: Int) {
    SMALL("small", "Küçük", 118),
    NORMAL("normal", "Normal", 155),
    LARGE("large", "Büyük", 200);

    companion object {
        fun fromKey(key: String?): GridSize = entries.firstOrNull { it.key == key } ?: NORMAL
    }
}

/** Selectable accent colors. Locked ones are unlocked via easter eggs. */
enum class AccentTheme(
    val key: String,
    val label: String,
    val main: Long,
    val dark: Long,
    val requiresEgg: EasterEgg? = null
) {
    RED("red", "Klasik Kırmızı", 0xFFE50914, 0xFFC4000C),
    PURPLE("purple", "Gece Moru", 0xFF8B5CF6, 0xFF6D28D9),
    BLUE("blue", "Okyanus Mavisi", 0xFF3B82F6, 0xFF1D4ED8),
    GREEN("green", "Matcha Yeşili", 0xFF22C55E, 0xFF15803D),
    ORANGE("orange", "Gün Batımı", 0xFFF97316, 0xFFC2410C),
    SAKURA("sakura", "Sakura 🌸", 0xFFF472B6, 0xFFDB2777, EasterEgg.SAKURA),
    GOLD("gold", "Efsanevi Altın ✨", 0xFFF5C542, 0xFFCA8A04, EasterEgg.LEGEND);

    companion object {
        fun fromKey(key: String?): AccentTheme = entries.firstOrNull { it.key == key } ?: RED
    }
}

/** Hidden surprises scattered around the app. */
enum class EasterEgg(val key: String, val title: String, val hint: String, val description: String) {
    SAKURA(
        "sakura", "Sakura Mevsimi",
        "Hakkında sayfasında sürüm numarası çok sabırlı birini bekliyor…",
        "Sürüme 7 kez dokundun; Sakura teması ve yaprak yağmuru açıldı."
    ),
    SPIN(
        "spin", "Baş Döndürücü",
        "Logo biraz ilgi istiyor. Uzun uzun.",
        "Logoya uzun bastın ve onu döndürdün."
    ),
    NANI(
        "nani", "NANI?!",
        "Arama kutusuna en meşhur şaşkınlık nidasını yaz.",
        "Arama kutusunda şaşkınlığını haykırdın."
    ),
    DEV(
        "dev", "Yapımcıyı Buldun",
        "Arama kutusunda bu uygulamayı yapanı ara.",
        "Geliştiricinin adını aradın. Merhaba! 👋"
    ),
    NIGHT_OWL(
        "night_owl", "Gece Kuşu",
        "Herkes uyurken bir bölüm daha…",
        "Gece 02:00 ile 05:00 arasında bölüm açtın."
    ),
    LEGEND(
        "legend", "Efsane Otaku",
        "Çok, ama çok bölüm izle.",
        "100 bölüm izledin; Efsanevi Altın tema açıldı."
    );

    companion object {
        fun fromKey(key: String): EasterEgg? = entries.firstOrNull { it.key == key }
    }
}

data class AppSettings(
    val seekSeconds: Int = 10,
    val autoNextCountdown: Int = 5,
    val resumePlayback: Boolean = true,
    val showContinueWatching: Boolean = true,
    val gridSize: GridSize = GridSize.NORMAL,
    val accent: AccentTheme = AccentTheme.RED,
    val sakuraRain: Boolean = false,
    val unlockedEggs: Set<EasterEgg> = emptySet()
) {
    fun isUnlocked(egg: EasterEgg): Boolean = egg in unlockedEggs

    fun isAccentAvailable(theme: AccentTheme): Boolean =
        theme.requiresEgg == null || theme.requiresEgg in unlockedEggs

    companion object {
        val SEEK_OPTIONS = listOf(5, 10, 15, 30)
        val COUNTDOWN_OPTIONS = listOf(3, 5, 10, 15)
    }
}

/**
 * App-only preferences (kept apart from the web-compatible "ma:" keys so they are
 * not pushed into MA1: transfer codes).
 */
class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(read())
    val state: StateFlow<AppSettings> = _state.asStateFlow()

    fun setSeekSeconds(value: Int) = edit { putInt(K_SEEK, value) }
    fun setAutoNextCountdown(value: Int) = edit { putInt(K_COUNTDOWN, value) }
    fun setResumePlayback(value: Boolean) = edit { putBoolean(K_RESUME, value) }
    fun setShowContinueWatching(value: Boolean) = edit { putBoolean(K_CONTINUE, value) }
    fun setGridSize(value: GridSize) = edit { putString(K_GRID, value.key) }
    fun setSakuraRain(value: Boolean) = edit { putBoolean(K_SAKURA_RAIN, value) }

    fun setAccent(value: AccentTheme) {
        if (!_state.value.isAccentAvailable(value)) return
        edit { putString(K_ACCENT, value.key) }
    }

    /** @return true if the egg was newly unlocked. */
    fun unlockEgg(egg: EasterEgg): Boolean {
        val current = _state.value.unlockedEggs
        if (egg in current) return false
        val updated = (current + egg).map { it.key }.toSet()
        edit { putStringSet(K_EGGS, updated) }
        return true
    }

    fun resetSettings() {
        val eggs = prefs.getStringSet(K_EGGS, emptySet())?.toSet()
        prefs.edit().clear().putStringSet(K_EGGS, eggs).apply()
        _state.value = read()
    }

    private inline fun edit(block: SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(block).apply()
        _state.value = read()
    }

    private fun read(): AppSettings {
        val eggs = prefs.getStringSet(K_EGGS, emptySet())?.toSet()
            .orEmpty()
            .mapNotNull { EasterEgg.fromKey(it) }
            .toSet()
        val base = AppSettings(unlockedEggs = eggs)
        val accent = AccentTheme.fromKey(prefs.getString(K_ACCENT, null))
        return base.copy(
            seekSeconds = prefs.getInt(K_SEEK, 10).takeIf { it in AppSettings.SEEK_OPTIONS } ?: 10,
            autoNextCountdown = prefs.getInt(K_COUNTDOWN, 5)
                .takeIf { it in AppSettings.COUNTDOWN_OPTIONS } ?: 5,
            resumePlayback = prefs.getBoolean(K_RESUME, true),
            showContinueWatching = prefs.getBoolean(K_CONTINUE, true),
            gridSize = GridSize.fromKey(prefs.getString(K_GRID, null)),
            accent = if (base.isAccentAvailable(accent)) accent else AccentTheme.RED,
            sakuraRain = prefs.getBoolean(K_SAKURA_RAIN, false) && EasterEgg.SAKURA in eggs
        )
    }

    companion object {
        private const val PREFS_NAME = "mes_anime_settings"
        private const val K_SEEK = "seek_seconds"
        private const val K_COUNTDOWN = "auto_next_countdown"
        private const val K_RESUME = "resume_playback"
        private const val K_CONTINUE = "show_continue_watching"
        private const val K_GRID = "grid_size"
        private const val K_ACCENT = "accent"
        private const val K_SAKURA_RAIN = "sakura_rain"
        private const val K_EGGS = "unlocked_eggs"
    }
}

/** Pure helpers for easter-egg triggers (unit-testable). */
object EasterEggRules {
    const val LEGEND_EPISODES = 100

    fun eggForSearch(query: String): EasterEgg? {
        val q = query.trim().lowercase(java.util.Locale.ROOT).trimEnd('!', '?', '.')
        return when (q) {
            "nani", "なに", "何" -> EasterEgg.NANI
            "mesflit", "geliştirici", "gelistirici" -> EasterEgg.DEV
            else -> null
        }
    }

    fun isNightOwlHour(hour: Int): Boolean = hour in 2..4
}
