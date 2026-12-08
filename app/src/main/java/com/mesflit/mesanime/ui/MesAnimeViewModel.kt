package com.mesflit.mesanime.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mesflit.mesanime.data.Anime
import com.mesflit.mesanime.data.CatalogResult
import com.mesflit.mesanime.data.CryptoManager
import com.mesflit.mesanime.data.PasswordRequiredException
import com.mesflit.mesanime.data.WrongPasswordException
import com.mesflit.mesanime.data.MesAnimeRepository
import com.mesflit.mesanime.data.MesAnimeStorage
import com.mesflit.mesanime.data.StorageState
import com.mesflit.mesanime.data.AccentTheme
import com.mesflit.mesanime.data.AppSettings
import com.mesflit.mesanime.data.EasterEgg
import com.mesflit.mesanime.data.EasterEggRules
import com.mesflit.mesanime.data.GridSize
import com.mesflit.mesanime.data.SettingsStore
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Calendar
import android.widget.Toast
import com.mesflit.mesanime.data.Episode
import com.mesflit.mesanime.download.DownloadItem
import com.mesflit.mesanime.download.DownloadRules
import com.mesflit.mesanime.download.MesDownloads
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

data class ActiveWatch(
    val animeId: String,
    val episodeIndex: Int
)

enum class AppScreen { HOME, SETTINGS, ABOUT, DOWNLOADS }

/** A short celebratory popup shown when an easter egg fires. */
data class EggPopup(
    val emoji: String,
    val title: String,
    val message: String,
    val seq: Long = System.nanoTime()
)

data class MainUiState(
    val animes: List<Anime> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val searchQuery: String = "",
    val activeFilter: String = "all",
    val activeWatch: ActiveWatch? = null,
    val aesKey: ByteArray? = null,
    val keyError: String? = null,
    /** The day's password is needed before anything online can play. */
    val needsPassword: Boolean = false,
    val unlocking: Boolean = false,
    val passwordError: String? = null,
    val showSyncDialog: Boolean = false,
    val screen: AppScreen = AppScreen.HOME,
    val eggPopup: EggPopup? = null,
    val logoSpinSeq: Int = 0
)

class MesAnimeViewModel(application: Application) : AndroidViewModel(application) {

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val storage = MesAnimeStorage(application)

    private val cryptoManager = CryptoManager(
        httpClient = httpClient,
        sessionProvider = { storage.getLockSession() },
        sessionSaver = { storage.saveLockSession(it) },
        sessionClearer = { storage.clearLockSession() }
    )

    private var wrongPasswordCount = 0

    private val repository = MesAnimeRepository(
        httpClient = httpClient,
        cryptoManager = cryptoManager
    )

    val storageState: StateFlow<StorageState> = storage.state

    private val settingsStore = SettingsStore(application)
    val settings: StateFlow<AppSettings> = settingsStore.state

    private var nightOwlShownThisSession = false

    val downloads: MesDownloads = MesDownloads.get(application)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        loadCatalog()
        ensureAesKey(forceRefresh = false)
        viewModelScope.launch {
            storage.state.collect { state ->
                if (state.totalWatchedEpisodes >= EasterEggRules.LEGEND_EPISODES &&
                    settingsStore.unlockEgg(EasterEgg.LEGEND)
                ) {
                    showPopup(
                        EggPopup(
                            "🏆", "Efsane Otaku!",
                            "${EasterEggRules.LEGEND_EPISODES} bölüm izledin. Efsanevi Altın tema artık Ayarlar'da seni bekliyor."
                        )
                    )
                }
            }
        }
    }

    fun loadCatalog() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = repository.loadCatalog()) {
                is CatalogResult.Success -> {
                    _uiState.update {
                        it.copy(
                            animes = result.animes,
                            isLoading = false,
                            errorMessage = null
                        )
                    }
                }
                is CatalogResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun ensureAesKey(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(keyError = null) }
            runCatching { repository.getAesKey(forceRefresh = forceRefresh) }
                .onSuccess { key ->
                    downloads.aesKey = key.copyOf()
                    _uiState.update { it.copy(aesKey = key, keyError = null, needsPassword = false) }
                }
                .onFailure { err ->
                    if (err is PasswordRequiredException) {
                        downloads.aesKey = null
                        // Downloaded episodes still play offline (their key is in the download cache)
                        _uiState.update {
                            it.copy(aesKey = null, needsPassword = true, keyError = "Günün şifresi gerekli. Ana ekrandan şifreyi gir.")
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                keyError = err.message ?: "Video şifre anahtarı alınamadı."
                            )
                        }
                    }
                }
        }
    }

    /** Opens the site's lock with the day's password (same password as the web site). */
    fun unlock(password: String) {
        if (_uiState.value.unlocking) return
        viewModelScope.launch {
            _uiState.update { it.copy(unlocking = true, passwordError = null) }
            runCatching { cryptoManager.unlock(password) }
                .onSuccess { key ->
                    wrongPasswordCount = 0
                    downloads.aesKey = key.copyOf()
                    _uiState.update {
                        it.copy(aesKey = key, keyError = null, needsPassword = false, unlocking = false, passwordError = null)
                    }
                }
                .onFailure { err ->
                    if (err is WrongPasswordException) {
                        // Each wrong try doubles the wait (max 30 s), like the web site
                        wrongPasswordCount++
                        val waitSec = minOf(30, 1 shl minOf(wrongPasswordCount - 1, 5))
                        _uiState.update { it.copy(passwordError = "Şifre yanlış. $waitSec sn sonra tekrar dene.") }
                        delay(waitSec * 1000L)
                        _uiState.update { it.copy(unlocking = false, passwordError = "Şifre yanlış.") }
                    } else {
                        _uiState.update {
                            it.copy(unlocking = false, passwordError = err.message ?: "Site okunamadı. İnternet bağlantını kontrol et.")
                        }
                    }
                }
        }
    }

    /** Forgets the day's key on this device; the password is asked again. */
    fun lock() {
        cryptoManager.lock()
        downloads.aesKey = null
        _uiState.update {
            it.copy(aesKey = null, needsPassword = true, activeWatch = null, screen = AppScreen.HOME, passwordError = null)
        }
    }

    /** Called when the app comes back to the foreground: a new day asks for the new password. */
    fun checkDayChange() {
        if (cryptoManager.isExpired()) {
            downloads.aesKey = null
            _uiState.update { it.copy(aesKey = null) }
            ensureAesKey(forceRefresh = false)
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        when (EasterEggRules.eggForSearch(query)) {
            EasterEgg.NANI -> {
                settingsStore.unlockEgg(EasterEgg.NANI)
                showPopup(EggPopup("😱", "NANI?!", "Omae wa mou… aramaya devam ediyorsun."))
            }
            EasterEgg.DEV -> {
                settingsStore.unlockEgg(EasterEgg.DEV)
                showPopup(EggPopup("👨‍💻", "Yapımcıyı buldun!", "mesflit selam söylüyor. İyi seyirler! 🍿"))
            }
            else -> Unit
        }
    }

    fun onFilterChange(filter: String) {
        _uiState.update { it.copy(activeFilter = filter) }
    }

    fun openAnime(anime: Anime, episodeIndex: Int) {
        if (anime.episodes.isEmpty()) return
        val safeIdx = episodeIndex.coerceIn(0, anime.episodes.lastIndex)
        storage.setLastEpisode(anime.id, anime.episodes[safeIdx].id)
        _uiState.update { it.copy(activeWatch = ActiveWatch(anime.id, safeIdx)) }
        checkNightOwl()
        if (_uiState.value.aesKey == null || cryptoManager.isExpired()) {
            ensureAesKey(forceRefresh = false)
        }
    }

    fun selectEpisode(episodeIndex: Int) {
        val watch = _uiState.value.activeWatch ?: return
        val anime = findAnime(watch.animeId) ?: return
        if (anime.episodes.isEmpty()) return
        val safeIdx = episodeIndex.coerceIn(0, anime.episodes.lastIndex)
        storage.setLastEpisode(anime.id, anime.episodes[safeIdx].id)
        _uiState.update { it.copy(activeWatch = ActiveWatch(anime.id, safeIdx)) }
    }

    fun closeWatch() {
        _uiState.update { it.copy(activeWatch = null) }
    }

    fun toggleFavorite(animeId: String) {
        storage.toggleFavorite(animeId)
    }

    fun setWatched(animeId: String, episodeId: String, watched: Boolean) {
        storage.setWatched(animeId, episodeId, watched)
    }

    fun removeProgress(animeId: String, episodeId: String) {
        storage.removeProgress(animeId, episodeId)
    }

    fun saveProgress(animeId: String, episodeId: String, positionSec: Double, durationSec: Double) {
        storage.saveProgress(animeId, episodeId, positionSec, durationSec)
    }

    fun setSubtitleLang(lang: String) {
        storage.setSubtitleLang(lang)
    }

    fun setPreferredQualityHeight(height: Int) {
        storage.setPreferredQualityHeight(height)
    }

    fun setPlaybackSpeed(speed: Float) {
        storage.setPlaybackSpeed(speed)
    }

    fun setAutoNext(enabled: Boolean) {
        storage.setAutoNext(enabled)
    }

    fun setSyncDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showSyncDialog = visible) }
    }

    fun exportSyncCode(): Pair<String, Int> = storage.exportSyncCode()

    fun importSyncCode(raw: String): Result<Int> = runCatching {
        storage.importSyncCode(raw)
    }

    // ---- Downloads ----

    /** Catalog anime if available, otherwise one rebuilt from completed downloads (offline). */
    fun findAnime(animeId: String): Anime? =
        _uiState.value.animes.firstOrNull { it.id == animeId }
            ?: DownloadRules.offlineAnimes(downloads.items.value).firstOrNull { it.id == animeId }

    fun downloadEpisodes(anime: Anime, episodes: List<Episode>, targetHeight: Int) {
        viewModelScope.launch {
            if (downloads.aesKey == null) {
                runCatching { repository.getAesKey(forceRefresh = false) }
                    .onSuccess { downloads.aesKey = it.copyOf() }
            }
            var failed: String? = null
            var queued = 0
            for (ep in episodes) {
                val quality = DownloadRules.pickQuality(ep.allQualityLevels(), targetHeight) ?: continue
                downloads.enqueue(anime, ep, quality)
                    .onSuccess { queued++ }
                    .onFailure { failed = it.message }
            }
            val msg = when {
                failed != null && queued == 0 -> "İndirme başlatılamadı: $failed"
                queued == 1 -> "İndirme başladı"
                else -> "$queued bölüm indirme sırasına eklendi"
            }
            Toast.makeText(getApplication<Application>(), msg, Toast.LENGTH_SHORT).show()
        }
    }

    fun playDownload(item: DownloadItem) {
        val anime = findAnime(item.meta.animeId) ?: return
        val idx = anime.episodes.indexOfFirst { it.id == item.meta.episodeId }
        if (idx < 0) return
        _uiState.update { it.copy(screen = AppScreen.DOWNLOADS) }
        openAnime(anime, idx)
    }

    // ---- Navigation ----

    fun navigate(screen: AppScreen) {
        _uiState.update { it.copy(screen = screen) }
    }

    // ---- App settings ----

    fun setSeekSeconds(value: Int) = settingsStore.setSeekSeconds(value)
    fun setAutoNextCountdown(value: Int) = settingsStore.setAutoNextCountdown(value)
    fun setResumePlayback(value: Boolean) = settingsStore.setResumePlayback(value)
    fun setShowContinueWatching(value: Boolean) = settingsStore.setShowContinueWatching(value)
    fun setGridSize(value: GridSize) = settingsStore.setGridSize(value)
    fun setAccent(value: AccentTheme) = settingsStore.setAccent(value)
    fun setSakuraRain(value: Boolean) = settingsStore.setSakuraRain(value)

    fun resetAllSettings() {
        settingsStore.resetSettings()
        storage.resetPlayerPreferences()
    }

    fun clearHistory() = storage.clearHistory()

    fun clearFavorites() = storage.clearFavorites()

    @OptIn(ExperimentalCoilApi::class)
    fun clearImageCache(onDone: () -> Unit) {
        val loader = getApplication<Application>().imageLoader
        loader.memoryCache?.clear()
        viewModelScope.launch {
            withContext(Dispatchers.IO) { loader.diskCache?.clear() }
            onDone()
        }
    }

    // ---- Easter eggs ----

    fun onVersionTappedEnough() {
        if (settingsStore.unlockEgg(EasterEgg.SAKURA)) {
            settingsStore.setSakuraRain(true)
            showPopup(EggPopup("🌸", "Sakura mevsimi başladı!", "Sakura teması ve yaprak yağmuru açıldı. Ayarlar > Görünüm'den yönetebilirsin."))
        } else {
            showPopup(EggPopup("🌸", "Zaten açık!", "Sakura mevsimi hâlâ sürüyor."))
        }
    }

    fun onLogoLongPress() {
        _uiState.update { it.copy(logoSpinSeq = it.logoSpinSeq + 1) }
        val first = settingsStore.unlockEgg(EasterEgg.SPIN)
        val quote = ANIME_QUOTES.random()
        showPopup(EggPopup(if (first) "🌀" else "💬", if (first) "Baş döndürücü!" else "Günün sözü", quote))
    }

    private fun checkNightOwl() {
        if (nightOwlShownThisSession) return
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (!EasterEggRules.isNightOwlHour(hour)) return
        nightOwlShownThisSession = true
        settingsStore.unlockEgg(EasterEgg.NIGHT_OWL)
        showPopup(EggPopup("🦉", "Gece Kuşu", "Saat epey geç oldu… \"Sadece bir bölüm daha\" dediğini duyar gibiyiz."))
    }

    private fun showPopup(popup: EggPopup) {
        _uiState.update { it.copy(eggPopup = popup) }
    }

    fun dismissPopup() {
        _uiState.update { it.copy(eggPopup = null) }
    }

    companion object {
        val ANIME_QUOTES = listOf(
            "Bir bölüm daha izlemek bir karar değil, bir yaşam tarzıdır.",
            "Gerçek güç, sezon finalini beklemeye dayanabilmektir.",
            "Filler bölümler de yolculuğun bir parçası.",
            "Altyazı okurken göz kırpmak yasak.",
            "Kahraman her zaman son dakikada güç kazanır. Sen de uykunu son dakikada kazan.",
            "Openingi atlamak mı? Asla. …Belki bazen.",
            "Her yeni sezon, yeni bir başlangıçtır.",
            "Arkadaşlığın gücü + iyi bir internet bağlantısı = yenilmezlik.",
            "Dinlenmek de antrenmanın bir parçasıdır.",
            "Önce mangayı okumadın, değil mi?"
        )
    }
}
