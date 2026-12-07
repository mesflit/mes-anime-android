package com.mesflit.mesanime.ui

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil.compose.AsyncImage
import com.mesflit.mesanime.data.Anime
import com.mesflit.mesanime.data.Episode
import com.mesflit.mesanime.data.MesAnimeRepository
import com.mesflit.mesanime.data.StorageState
import com.mesflit.mesanime.data.AppSettings
import com.mesflit.mesanime.download.DownloadItem
import com.mesflit.mesanime.download.DownloadMeta
import com.mesflit.mesanime.download.DownloadStatus
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import com.mesflit.mesanime.player.MesAnimePlayer
import com.mesflit.mesanime.ui.theme.MesColors
import okhttp3.OkHttpClient
import java.util.Locale

private val TR_LOCALE = Locale("tr", "TR")

@Composable
fun WatchScreen(
    anime: Anime,
    episodeIndex: Int,
    storageState: StorageState,
    aesKey: ByteArray?,
    keyError: String?,
    httpClient: OkHttpClient,
    onSelectEpisode: (Int) -> Unit,
    onBackToHome: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleWatched: (String, String, Boolean) -> Unit,
    onSelectSubtitleLang: (String) -> Unit,
    onSelectQualityHeight: (Int) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onToggleAutoNext: (Boolean) -> Unit,
    onSaveProgress: (String, String, Double, Double) -> Unit,
    onRetryKey: () -> Unit,
    settings: AppSettings = AppSettings(),
    downloadItems: List<DownloadItem> = emptyList(),
    onDownloadEpisodes: (episodes: List<Episode>, targetHeight: Int) -> Unit = { _, _ -> },
    onOpenDownloads: () -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val safeIndex = episodeIndex.coerceIn(0, (anime.episodes.size - 1).coerceAtLeast(0))
    val episode = anime.episodes.getOrNull(safeIndex) ?: return
    val nextEpisode = anime.episodes.getOrNull(safeIndex + 1)

    var manualFullscreen by rememberSaveable { mutableStateOf(false) }
    val isFullscreen = manualFullscreen || isLandscape

    var currentSeason by rememberSaveable(anime.id) { mutableIntStateOf(episode.seasonNumber) }
    var episodeQuery by rememberSaveable(anime.id) { mutableStateOf("") }
    var isGridView by rememberSaveable { mutableStateOf(false) }
    var infoExpanded by rememberSaveable(anime.id) { mutableStateOf(false) }
    var livePositionSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(episode.id) {
        currentSeason = episode.seasonNumber
        livePositionSec = 0
    }

    // Apply immersive system bars when fullscreen
    DisposableEffect(isFullscreen, activity) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isFullscreen) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Restore unspecified orientation on leaving WatchScreen
    DisposableEffect(Unit) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    fun toggleFullscreen() {
        val targetFullscreen = !isFullscreen
        manualFullscreen = targetFullscreen
        activity?.requestedOrientation = if (targetFullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    fun handleBack() {
        if (isFullscreen) {
            manualFullscreen = false
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else {
            onBackToHome()
        }
    }

    BackHandler(onBack = ::handleBack)

    val downloadById = remember(downloadItems) { downloadItems.associateBy { it.id } }
    fun downloadOf(ep: Episode): DownloadItem? = downloadById[DownloadMeta.idFor(anime.id, ep.id)]
    val currentDownload = downloadOf(episode)
    val offlineMeta = currentDownload?.takeIf { it.isCompleted }?.meta

    // Episodes waiting for a quality choice before downloading
    var pendingDownload by remember { mutableStateOf<List<Episode>?>(null) }
    var showComments by rememberSaveable(anime.id, episode.id) { mutableStateOf(false) }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Downloads work either way; the permission only shows progress notifications. */ }

    fun requestDownload(episodes: List<Episode>) {
        val targets = episodes.filter { ep ->
            val st = downloadOf(ep)?.status
            st == null || st == DownloadStatus.FAILED
        }
        if (targets.isEmpty()) {
            onOpenDownloads()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val heights = targets.flatMap { ep -> ep.allQualityLevels().map { it.heightPx } }
            .filter { it > 0 }.distinct()
        if (heights.size <= 1) {
            onDownloadEpisodes(targets, 0)
        } else {
            pendingDownload = targets
        }
    }

    val isFav = storageState.isFavorite(anime.id)
    val isWatched = storageState.isWatched(anime.id, episode.id)
    val savedProgress = storageState.progressOf(anime.id, episode.id)
    val seasons = remember(anime.id) { anime.seasons }

    val visibleEpisodes = remember(anime.id, currentSeason, episodeQuery) {
        val q = episodeQuery.trim().lowercase(TR_LOCALE)
        anime.episodes.mapIndexed { idx, ep -> idx to ep }.filter { (_, ep) ->
            if (seasons.size > 1 && ep.seasonNumber != currentSeason) return@filter false
            if (q.isEmpty()) return@filter true
            ep.title.lowercase(TR_LOCALE).contains(q) || ep.id.lowercase(TR_LOCALE).contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MesColors.Background)
    ) {
        // Video Player (Full screen or 16:9 top)
        MesAnimePlayer(
            animeTitle = anime.title,
            episode = episode,
            nextEpisodeTitle = nextEpisode?.title,
            hasPrev = safeIndex > 0,
            hasNext = safeIndex < anime.episodes.lastIndex,
            savedProgress = savedProgress,
            aesKey = aesKey,
            keyError = keyError,
            httpClient = httpClient,
            subtitleLang = storageState.subtitleLang,
            preferredQualityHeight = storageState.preferredQualityHeight,
            playbackSpeed = storageState.playbackSpeed,
            autoNext = storageState.autoNext,
            isFullscreen = isFullscreen,
            onBack = ::handleBack,
            onToggleFullscreen = ::toggleFullscreen,
            onPrevEpisode = { if (safeIndex > 0) onSelectEpisode(safeIndex - 1) },
            onNextEpisode = { if (safeIndex < anime.episodes.lastIndex) onSelectEpisode(safeIndex + 1) },
            onSelectSubtitleLang = onSelectSubtitleLang,
            onSelectQualityHeight = onSelectQualityHeight,
            onSelectSpeed = onSelectSpeed,
            onSaveProgress = { pos, dur -> onSaveProgress(anime.id, episode.id, pos, dur) },
            onPositionChanged = { sec -> livePositionSec = sec },
            onRetryKey = onRetryKey,
            seekSeconds = settings.seekSeconds,
            autoNextCountdown = settings.autoNextCountdown,
            resumePlayback = settings.resumePlayback,
            offlineMeta = offlineMeta,
            modifier = if (isFullscreen) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .aspectRatio(16f / 9f)
            }
        )

        if (!isFullscreen) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                // Episode Title & Metadata
                item {
                    Column {
                        Text(
                            text = "${anime.title} — ${episode.title}",
                            color = MesColors.TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val subtitleInfo = if (episode.subtitles.isNotEmpty()) {
                            "Altyazı: " + episode.subtitles.joinToString(", ") { it.label }
                        } else {
                            "Altyazı yok"
                        }
                        val qualityInfo = if (episode.variants.isNotEmpty()) {
                            " · " + episode.allQualityLevels()
                                .mapNotNull { it.heightPx.takeIf { h -> h > 0 }?.let { h -> "${h}p" } }
                                .joinToString("/")
                        } else ""
                        Text(
                            text = "${anime.category} · $subtitleInfo$qualityInfo",
                            color = MesColors.TextMuted,
                            fontSize = 12.sp
                        )
                    }
                }

                // Action Bar (Prev, Next, Favorite, Watched, Share)
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            ActionPill(
                                text = "Önceki",
                                icon = Icons.Default.SkipPrevious,
                                enabled = safeIndex > 0,
                                onClick = { if (safeIndex > 0) onSelectEpisode(safeIndex - 1) }
                            )
                        }
                        item {
                            ActionPill(
                                text = "Sonraki",
                                icon = Icons.Default.SkipNext,
                                enabled = safeIndex < anime.episodes.lastIndex,
                                onClick = { if (safeIndex < anime.episodes.lastIndex) onSelectEpisode(safeIndex + 1) }
                            )
                        }
                        item {
                            ActionPill(
                                text = if (isFav) "Favoride" else "Favori",
                                icon = if (isFav) Icons.Default.Star else Icons.Outlined.StarOutline,
                                accentColor = if (isFav) MesColors.Gold else null,
                                onClick = { onToggleFavorite(anime.id) }
                            )
                        }
                        item {
                            ActionPill(
                                text = if (isWatched) "İzlendi" else "İzlendi yap",
                                icon = if (isWatched) Icons.Default.CheckCircle else Icons.Outlined.CheckCircle,
                                accentColor = if (isWatched) MesColors.OkGreen else null,
                                onClick = { onToggleWatched(anime.id, episode.id, !isWatched) }
                            )
                        }
                        item {
                            val (dlText, dlIcon, dlColor) = when (currentDownload?.status) {
                                DownloadStatus.COMPLETED -> Triple("İndirildi", Icons.Default.DownloadDone, MesColors.OkGreen)
                                DownloadStatus.DOWNLOADING -> Triple(
                                    "%${(currentDownload?.percent ?: 0f).coerceAtLeast(0f).toInt()}",
                                    Icons.Default.Download, MesColors.Accent
                                )
                                DownloadStatus.QUEUED, DownloadStatus.WAITING_NETWORK ->
                                    Triple("Sırada", Icons.Default.Schedule, MesColors.Accent)
                                DownloadStatus.PAUSED -> Triple("Duraklatıldı", Icons.Default.PauseCircle, null)
                                DownloadStatus.FAILED -> Triple("Tekrar indir", Icons.Default.ErrorOutline, Color(0xFFFF6B6B))
                                else -> Triple("İndir", Icons.Default.Download, null)
                            }
                            ActionPill(
                                text = dlText,
                                icon = dlIcon,
                                accentColor = dlColor,
                                onClick = { requestDownload(listOf(episode)) }
                            )
                        }
                        if (visibleEpisodes.size > 1) {
                            item {
                                ActionPill(
                                    text = if (seasons.size > 1) "Sezonu indir" else "Tümünü indir",
                                    icon = Icons.Default.Download,
                                    onClick = { requestDownload(visibleEpisodes.map { it.second }) }
                                )
                            }
                        }
                        item {
                            ActionPill(
                                text = "Yorumlar",
                                icon = Icons.Default.Forum,
                                onClick = { showComments = true }
                            )
                        }
                        item {
                            ActionPill(
                                text = "Paylaş",
                                icon = Icons.Default.Share,
                                onClick = {
                                    val timeSuffix = if (livePositionSec >= 5) "?t=$livePositionSec" else ""
                                    val url = "${MesAnimeRepository.SHARE_BASE_URL}#/izle/${anime.id}/${episode.id}$timeSuffix"
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "${anime.title} — ${episode.title}")
                                        putExtra(Intent.EXTRA_TEXT, "${anime.title} — ${episode.title}\n$url")
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Bölümü Paylaş"))
                                }
                            )
                        }
                    }
                }

                // Auto-next switch row
                item {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MesColors.Card,
                        border = BorderStroke(1.dp, MesColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Otomatik sonraki bölüm (${settings.autoNextCountdown} sn geri sayım)",
                                color = MesColors.TextMuted,
                                fontSize = 13.sp
                            )
                            Switch(
                                checked = storageState.autoNext,
                                onCheckedChange = onToggleAutoNext,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = MesColors.Accent,
                                    uncheckedThumbColor = MesColors.TextMuted,
                                    uncheckedTrackColor = MesColors.CardElevated
                                )
                            )
                        }
                    }
                }

                // Anime Info Card
                if (anime.description.isNotBlank() || anime.score != null || anime.year != null || anime.genres.size > 1) {
                    item {
                        AnimeInfoCard(
                            anime = anime,
                            expanded = infoExpanded,
                            onToggleExpand = { infoExpanded = !infoExpanded }
                        )
                    }
                }

                // Season Tabs
                if (seasons.size > 1) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(seasons) { season ->
                                val selected = season == currentSeason
                                FilterChip(
                                    selected = selected,
                                    onClick = { currentSeason = season },
                                    label = {
                                        Text(
                                            text = "$season. Sezon",
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MesColors.Card,
                                        labelColor = MesColors.TextMuted,
                                        selectedContainerColor = MesColors.Accent,
                                        selectedLabelColor = Color.White
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = MesColors.Border,
                                        selectedBorderColor = MesColors.Accent
                                    )
                                )
                            }
                        }
                    }
                }

                // Episodes Header + Search + List/Grid Toggle
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Bölümler (${visibleEpisodes.size})",
                                color = MesColors.TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { isGridView = !isGridView }) {
                                Icon(
                                    imageVector = if (isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                                    contentDescription = if (isGridView) "Liste görünümü" else "Izgara görünümü",
                                    tint = MesColors.TextPrimary
                                )
                            }
                        }

                        if (anime.episodes.size > 8) {
                            OutlinedTextField(
                                value = episodeQuery,
                                onValueChange = { episodeQuery = it },
                                placeholder = {
                                    Text("Bölüm ara...", color = MesColors.TextMuted, fontSize = 13.sp)
                                },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = null,
                                        tint = MesColors.TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = {
                                    if (episodeQuery.isNotEmpty()) {
                                        IconButton(onClick = { episodeQuery = "" }) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Temizle",
                                                tint = MesColors.TextMuted
                                            )
                                        }
                                    }
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MesColors.Accent,
                                    unfocusedBorderColor = MesColors.Border,
                                    focusedTextColor = MesColors.TextPrimary,
                                    unfocusedTextColor = MesColors.TextPrimary,
                                    focusedContainerColor = MesColors.Card,
                                    unfocusedContainerColor = MesColors.Card,
                                    cursorColor = MesColors.Accent
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Episodes List or Grid
                if (isGridView) {
                    val rows = visibleEpisodes.chunked(4)
                    items(rows) { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { (idx, ep) ->
                                val active = idx == safeIndex
                                val epProg = storageState.progressOf(anime.id, ep.id)
                                val epWatched = epProg?.isWatched == true
                                EpisodeGridTile(
                                    episode = ep,
                                    index = idx,
                                    isActive = active,
                                    isWatched = epWatched,
                                    progressPercent = epProg?.percent ?: 0,
                                    isDownloaded = downloadOf(ep)?.isCompleted == true,
                                    onClick = { onSelectEpisode(idx) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(4 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    items(visibleEpisodes, key = { (_, ep) -> ep.id }) { (idx, ep) ->
                        val active = idx == safeIndex
                        val epProg = storageState.progressOf(anime.id, ep.id)
                        EpisodeListCard(
                            episode = ep,
                            isActive = active,
                            isWatched = epProg?.isWatched == true,
                            progressPercent = epProg?.percent ?: 0,
                            download = downloadOf(ep),
                            onDownload = { requestDownload(listOf(ep)) },
                            onClick = { onSelectEpisode(idx) }
                        )
                    }
                }
            }
        }
    }

    if (showComments) {
        CommentsSheet(
            title = "${anime.title} — ${episode.title}",
            term = GiscusConfig.termFor(anime.id, episode.id),
            onDismiss = { showComments = false }
        )
    }

    pendingDownload?.let { targets ->
        DownloadQualityDialog(
            episodes = targets,
            preferredHeight = storageState.preferredQualityHeight,
            onDismiss = { pendingDownload = null },
            onConfirm = { height ->
                pendingDownload = null
                onDownloadEpisodes(targets, height)
            }
        )
    }
}

@Composable
private fun DownloadQualityDialog(
    episodes: List<Episode>,
    preferredHeight: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val heights = remember(episodes) {
        episodes.flatMap { ep -> ep.allQualityLevels().map { it.heightPx } }
            .filter { it > 0 }.distinct().sortedDescending()
    }
    var selected by remember {
        mutableIntStateOf(heights.firstOrNull { it == preferredHeight } ?: heights.firstOrNull() ?: 0)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MesColors.Card,
        title = {
            Text(
                text = if (episodes.size == 1) "Bölümü indir" else "${episodes.size} bölümü indir",
                color = MesColors.TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Kalite seç. Yüksek kalite daha fazla yer kaplar.",
                    color = MesColors.TextMuted,
                    fontSize = 13.sp
                )
                heights.forEach { h ->
                    val isSel = h == selected
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSel) MesColors.Accent.copy(alpha = 0.18f) else MesColors.CardElevated,
                        border = BorderStroke(1.dp, if (isSel) MesColors.Accent else MesColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selected = h }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${h}p",
                                color = MesColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = when {
                                    h >= 1080 -> "Full HD"
                                    h >= 720 -> "HD"
                                    else -> "Az yer kaplar"
                                },
                                color = MesColors.TextMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selected) }) {
                Text("İndir", color = MesColors.Accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Vazgeç", color = MesColors.TextMuted)
            }
        }
    )
}

@Composable
private fun DownloadIndicator(download: DownloadItem?, onDownload: () -> Unit) {
    when (download?.status) {
        DownloadStatus.COMPLETED -> Icon(
            imageVector = Icons.Default.DownloadDone,
            contentDescription = "İndirildi",
            tint = MesColors.OkGreen,
            modifier = Modifier.padding(start = 8.dp).size(20.dp)
        )
        DownloadStatus.DOWNLOADING -> {
            val p = download?.percent ?: -1f
            if (p >= 0f) {
                CircularProgressIndicator(
                    progress = { p / 100f },
                    color = MesColors.Accent,
                    trackColor = MesColors.ProgressTrack,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.padding(start = 8.dp).size(20.dp)
                )
            } else {
                CircularProgressIndicator(
                    color = MesColors.Accent,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.padding(start = 8.dp).size(20.dp)
                )
            }
        }
        DownloadStatus.QUEUED, DownloadStatus.WAITING_NETWORK, DownloadStatus.REMOVING -> Icon(
            imageVector = Icons.Default.Schedule,
            contentDescription = "Sırada",
            tint = MesColors.TextMuted,
            modifier = Modifier.padding(start = 8.dp).size(20.dp)
        )
        DownloadStatus.PAUSED -> Icon(
            imageVector = Icons.Default.PauseCircle,
            contentDescription = "Duraklatıldı",
            tint = MesColors.TextMuted,
            modifier = Modifier.padding(start = 8.dp).size(20.dp)
        )
        DownloadStatus.FAILED, null -> IconButton(onClick = onDownload, modifier = Modifier.size(32.dp)) {
            Icon(
                imageVector = if (download == null) Icons.Default.Download else Icons.Default.ErrorOutline,
                contentDescription = "İndir",
                tint = if (download == null) MesColors.TextMuted else Color(0xFFFF6B6B),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ActionPill(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean = true,
    accentColor: Color? = null,
    onClick: () -> Unit
) {
    val contentColor = when {
        !enabled -> MesColors.TextMuted.copy(alpha = 0.4f)
        accentColor != null -> accentColor
        else -> MesColors.TextPrimary
    }
    val borderColor = when {
        !enabled -> MesColors.Border.copy(alpha = 0.4f)
        accentColor != null -> accentColor
        else -> MesColors.Border
    }

    Surface(
        shape = RoundedCornerShape(9.dp),
        color = MesColors.Card,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = text,
                color = contentColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun AnimeInfoCard(
    anime: Anime,
    expanded: Boolean,
    onToggleExpand: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MesColors.Card,
        border = BorderStroke(1.dp, MesColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleExpand)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (anime.posterUrl.isNotEmpty()) {
                AsyncImage(
                    model = anime.posterUrl,
                    contentDescription = anime.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(68.dp)
                        .height(100.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    anime.score?.let {
                        Surface(
                            color = MesColors.Gold.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "★ ${"%.1f".format(it)}",
                                color = MesColors.Gold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    anime.year?.let {
                        Surface(
                            color = MesColors.CardElevated,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "$it",
                                color = MesColors.TextMuted,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Surface(
                        color = MesColors.CardElevated,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        val seasonPart = if (anime.seasons.size > 1) " · ${anime.seasons.size} Sezon" else ""
                        Text(
                            text = "${anime.episodes.size} Bölüm$seasonPart",
                            color = MesColors.TextMuted,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                if (anime.genres.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = anime.genres.joinToString(" · "),
                        color = MesColors.TextMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (anime.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = anime.description,
                        color = MesColors.TextPrimary.copy(alpha = 0.88f),
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        maxLines = if (expanded) 20 else 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EpisodeListCard(
    episode: Episode,
    isActive: Boolean,
    isWatched: Boolean,
    progressPercent: Int,
    download: DownloadItem?,
    onDownload: () -> Unit,
    onClick: () -> Unit
) {
    val borderColor = when {
        isActive -> MesColors.Accent
        isWatched -> MesColors.OkGreen.copy(alpha = 0.45f)
        else -> MesColors.Border
    }
    val bgColor = if (isActive) MesColors.Accent.copy(alpha = 0.14f) else MesColors.Card

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isWatched) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "İzlendi",
                        tint = MesColors.OkGreen,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(18.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = episode.title,
                        color = if (isActive) Color.White else MesColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (episode.subtitles.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = episode.subtitles.joinToString(" · ") { it.label },
                            color = MesColors.TextMuted,
                            fontSize = 11.5.sp
                        )
                    }
                }

                if (isActive) {
                    Surface(
                        color = MesColors.Accent,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "OYNATILIYOR",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                } else if (progressPercent in 1..89) {
                    Text(
                        text = "%$progressPercent",
                        color = MesColors.TextMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                DownloadIndicator(download = download, onDownload = onDownload)
            }

            if (progressPercent > 0) {
                LinearProgressIndicator(
                    progress = { progressPercent / 100f },
                    color = if (isWatched) MesColors.OkGreen else MesColors.Accent,
                    trackColor = MesColors.ProgressTrack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                )
            }
        }
    }
}

@Composable
private fun EpisodeGridTile(
    episode: Episode,
    index: Int,
    isActive: Boolean,
    isWatched: Boolean,
    progressPercent: Int,
    isDownloaded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = episode.episodeNumber?.toString() ?: (index + 1).toString()
    val bgColor = when {
        isActive -> MesColors.Accent
        isWatched -> MesColors.OkGreen.copy(alpha = 0.16f)
        else -> MesColors.Card
    }
    val borderColor = when {
        isActive -> MesColors.Accent
        isWatched -> MesColors.OkGreen.copy(alpha = 0.6f)
        else -> MesColors.Border
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .height(50.dp)
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Text(
                text = label,
                color = if (isActive) Color.White else MesColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center)
            )
            if (isWatched && !isActive) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "İzlendi",
                    tint = MesColors.OkGreen,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(12.dp)
                )
            }
            if (isDownloaded) {
                Icon(
                    imageVector = Icons.Default.DownloadDone,
                    contentDescription = "İndirildi",
                    tint = if (isActive) Color.White else MesColors.OkGreen,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .size(12.dp)
                )
            }
            if (progressPercent > 0 && !isActive) {
                LinearProgressIndicator(
                    progress = { progressPercent / 100f },
                    color = if (isWatched) MesColors.OkGreen else MesColors.Accent,
                    trackColor = MesColors.ProgressTrack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.BottomCenter)
                )
            }
        }
    }
}
