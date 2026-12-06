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
import com.mesflit.mesanime.ui.HomeScreen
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

        setContent {
            MesAnimeTheme {
                MesAnimeApp()
            }
        }
    }
}

@Composable
private fun MesAnimeApp(viewModel: MesAnimeViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val storageState by viewModel.storageState.collectAsState()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MesColors.Background
    ) {
        val watch = uiState.activeWatch
        val watchedAnime = watch?.let { w -> uiState.animes.firstOrNull { it.id == w.animeId } }

        if (watch != null && watchedAnime != null) {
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
                onRetryKey = { viewModel.ensureAesKey(forceRefresh = true) }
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
                }
            )
        }

        if (uiState.showSyncDialog) {
            SyncDialog(
                onDismiss = { viewModel.setSyncDialogVisible(false) },
                onExportCode = viewModel::exportSyncCode,
                onImportCode = viewModel::importSyncCode
            )
        }
    }
}
