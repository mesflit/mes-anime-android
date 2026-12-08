package com.mesflit.mesanime

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mesflit.mesanime.data.SettingsStore
import androidx.compose.runtime.SideEffect
import com.mesflit.mesanime.ui.AboutScreen
import com.mesflit.mesanime.ui.AppScreen
import com.mesflit.mesanime.ui.EggPopupHost
import com.mesflit.mesanime.ui.HomeScreen
import com.mesflit.mesanime.ui.LockScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.mesflit.mesanime.ui.SakuraRain
import com.mesflit.mesanime.ui.SettingsScreen
import com.mesflit.mesanime.ui.DownloadsScreen
import com.mesflit.mesanime.download.DownloadRules
import androidx.compose.runtime.remember
import com.mesflit.mesanime.ui.MesAnimeViewModel
import com.mesflit.mesanime.ui.SyncDialog
import com.mesflit.mesanime.ui.WatchScreen
import com.mesflit.mesanime.ui.theme.MesAnimeTheme
import com.mesflit.mesanime.ui.theme.MesColors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        // Apply the saved accent before the first frame to avoid a color flash.
        MesColors.accentTheme = SettingsStore(this).state.value.accent

        setContent {
            MesAnimeApp()
        }
    }
}

@Composable
private fun MesAnimeApp(viewModel: MesAnimeViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val storageState by viewModel.storageState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val downloadItems by viewModel.downloads.items.collectAsState()
    val downloadBytes by viewModel.downloads.usedBytes.collectAsState()
    val wifiOnly by viewModel.downloads.wifiOnly.collectAsState()

    SideEffect { MesColors.accentTheme = settings.accent }

    // Coming back on a new day asks for the new day's password
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.checkDayChange() }

    MesAnimeTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MesColors.Background
        ) {
            val watch = uiState.activeWatch
            val offlineAnimes = remember(downloadItems) { DownloadRules.offlineAnimes(downloadItems) }
            val watchedAnime = watch?.let { w ->
                uiState.animes.firstOrNull { it.id == w.animeId }
                    ?: offlineAnimes.firstOrNull { it.id == w.animeId }
            }

            if (uiState.needsPassword && watch == null && uiState.screen != AppScreen.DOWNLOADS) {
                LockScreen(
                    unlocking = uiState.unlocking,
                    errorMessage = uiState.passwordError,
                    onUnlock = viewModel::unlock,
                    onOpenDownloads = { viewModel.navigate(AppScreen.DOWNLOADS) }
                )
            } else if (watch != null && watchedAnime != null) {
                WatchScreen(
                    anime = watchedAnime,
                    episodeIndex = watch.episodeIndex,
                    storageState = storageState,
                    aesKey = uiState.aesKey,
                    keyError = uiState.keyError,
                    httpClient = viewModel.httpClient,
                    onSelectEpisode = viewModel::selectEpisode,
                    onBackToHome = viewModel::closeWatch,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onToggleWatched = viewModel::setWatched,
                    onSelectSubtitleLang = viewModel::setSubtitleLang,
                    onSelectQualityHeight = viewModel::setPreferredQualityHeight,
                    onSelectSpeed = viewModel::setPlaybackSpeed,
                    onToggleAutoNext = viewModel::setAutoNext,
                    onSaveProgress = viewModel::saveProgress,
                    onRetryKey = { viewModel.ensureAesKey(forceRefresh = true) },
                    settings = settings,
                    downloadItems = downloadItems,
                    onDownloadEpisodes = { episodes, height ->
                        viewModel.downloadEpisodes(watchedAnime, episodes, height)
                    },
                    onOpenDownloads = {
                        viewModel.closeWatch()
                        viewModel.navigate(AppScreen.DOWNLOADS)
                    }
                )
            } else if (uiState.screen == AppScreen.DOWNLOADS) {
                DownloadsScreen(
                    items = downloadItems,
                    usedBytes = downloadBytes,
                    wifiOnly = wifiOnly,
                    onBack = { viewModel.navigate(AppScreen.HOME) },
                    onPlay = viewModel::playDownload,
                    onPause = viewModel.downloads::pause,
                    onResume = viewModel.downloads::resume,
                    onRetry = viewModel.downloads::retry,
                    onRemove = viewModel.downloads::remove,
                    onRemoveAll = viewModel.downloads::removeAll
                )
            } else if (uiState.screen == AppScreen.SETTINGS) {
                SettingsScreen(
                    settings = settings,
                    storageState = storageState,
                    onBack = { viewModel.navigate(AppScreen.HOME) },
                    onOpenAbout = { viewModel.navigate(AppScreen.ABOUT) },
                    onOpenSync = { viewModel.setSyncDialogVisible(true) },
                    onSelectSubtitleLang = viewModel::setSubtitleLang,
                    onSelectQualityHeight = viewModel::setPreferredQualityHeight,
                    onSelectSpeed = viewModel::setPlaybackSpeed,
                    onToggleAutoNext = viewModel::setAutoNext,
                    onSetAutoNextCountdown = viewModel::setAutoNextCountdown,
                    onSetSeekSeconds = viewModel::setSeekSeconds,
                    onSetResumePlayback = viewModel::setResumePlayback,
                    onSetShowContinueWatching = viewModel::setShowContinueWatching,
                    onSetGridSize = viewModel::setGridSize,
                    onSetAccent = viewModel::setAccent,
                    onSetSakuraRain = viewModel::setSakuraRain,
                    onClearImageCache = viewModel::clearImageCache,
                    onClearHistory = viewModel::clearHistory,
                    onClearFavorites = viewModel::clearFavorites,
                    onRefreshKey = { viewModel.ensureAesKey(forceRefresh = true) },
                    onLock = viewModel::lock,
                    onResetSettings = viewModel::resetAllSettings,
                    wifiOnlyDownloads = wifiOnly,
                    downloadBytes = downloadBytes,
                    downloadCount = downloadItems.size,
                    onSetWifiOnlyDownloads = viewModel.downloads::setWifiOnly,
                    onOpenDownloads = { viewModel.navigate(AppScreen.DOWNLOADS) }
                )
            } else if (uiState.screen == AppScreen.ABOUT) {
                AboutScreen(
                    settings = settings,
                    storageState = storageState,
                    animeCount = uiState.animes.size,
                    episodeCount = uiState.animes.sumOf { it.episodes.size },
                    onBack = { viewModel.navigate(AppScreen.SETTINGS) },
                    onVersionEgg = viewModel::onVersionTappedEnough,
                    onLogoLongPress = viewModel::onLogoLongPress
                )
            } else {
                HomeScreen(
                    animes = uiState.animes,
                    isLoading = uiState.isLoading,
                    errorMessage = uiState.errorMessage,
                    storageState = storageState,
                    searchQuery = uiState.searchQuery,
                    activeFilter = uiState.activeFilter,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onFilterChange = viewModel::onFilterChange,
                    onOpenAnime = viewModel::openAnime,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onRemoveContinueWatching = viewModel::removeProgress,
                    onOpenSync = { viewModel.setSyncDialogVisible(true) },
                    onRefresh = {
                        viewModel.loadCatalog()
                        viewModel.ensureAesKey(forceRefresh = false)
                    },
                    settings = settings,
                    logoSpinSeq = uiState.logoSpinSeq,
                    onOpenSettings = { viewModel.navigate(AppScreen.SETTINGS) },
                    onOpenDownloads = { viewModel.navigate(AppScreen.DOWNLOADS) },
                    activeDownloadCount = downloadItems.count { it.isActive },
                    onLogoLongPress = viewModel::onLogoLongPress
                )
            }

            // Easter egg: falling sakura petals (not over the video player)
            if (settings.sakuraRain && watch == null) {
                SakuraRain()
            }

            if (uiState.showSyncDialog) {
                SyncDialog(
                    onDismiss = { viewModel.setSyncDialogVisible(false) },
                    onExportCode = viewModel::exportSyncCode,
                    onImportCode = viewModel::importSyncCode
                )
            }

            EggPopupHost(popup = uiState.eggPopup, onDismiss = viewModel::dismissPopup)
        }
    }
}
