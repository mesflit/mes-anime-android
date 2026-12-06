package com.mesflit.mesanime.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mesflit.mesanime.BuildConfig
import com.mesflit.mesanime.data.Anime
import com.mesflit.mesanime.data.CatalogResult
import com.mesflit.mesanime.data.CryptoManager
import com.mesflit.mesanime.data.MesAnimeRepository
import com.mesflit.mesanime.data.MesAnimeStorage
import com.mesflit.mesanime.data.StorageState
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

data class MainUiState(
    val animes: List<Anime> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val searchQuery: String = "",
    val activeFilter: String = "all",
    val activeWatch: ActiveWatch? = null,
    val aesKey: ByteArray? = null,
    val keyError: String? = null,
    val showSyncDialog: Boolean = false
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
        buildTimeSecret = BuildConfig.VIDEO_SECRET_KEY,
        cachedSecretProvider = { storage.getCachedSecretKey() },
        cachedSecretSaver = { storage.saveCachedSecretKey(it) }
    )

    private val repository = MesAnimeRepository(
        httpClient = httpClient,
        cryptoManager = cryptoManager
    )

    val storageState: StateFlow<StorageState> = storage.state

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        loadCatalog()
        ensureAesKey(forceRefresh = false)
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
                    _uiState.update { it.copy(aesKey = key, keyError = null) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            keyError = err.message ?: "Video şifre anahtarı alınamadı."
                        )
                    }
                }
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onFilterChange(filter: String) {
        _uiState.update { it.copy(activeFilter = filter) }
    }

    fun openAnime(anime: Anime, episodeIndex: Int) {
        if (anime.episodes.isEmpty()) return
        val safeIdx = episodeIndex.coerceIn(0, anime.episodes.lastIndex)
        storage.setLastEpisode(anime.id, anime.episodes[safeIdx].id)
        _uiState.update { it.copy(activeWatch = ActiveWatch(anime.id, safeIdx)) }
        if (_uiState.value.aesKey == null) {
            ensureAesKey(forceRefresh = false)
        }
    }

    fun selectEpisode(episodeIndex: Int) {
        val watch = _uiState.value.activeWatch ?: return
        val anime = _uiState.value.animes.firstOrNull { it.id == watch.animeId } ?: return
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
}
