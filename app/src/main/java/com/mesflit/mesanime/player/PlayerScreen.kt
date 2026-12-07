package com.mesflit.mesanime.player

import android.graphics.Color as AndroidColor
import android.net.Uri
import android.util.TypedValue
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ClosedCaptionDisabled
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Forward30
import androidx.compose.material.icons.filled.Forward5
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Replay30
import androidx.compose.material.icons.filled.Replay5
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.mesflit.mesanime.data.Episode
import com.mesflit.mesanime.download.DownloadMeta
import com.mesflit.mesanime.download.MesDownloads
import com.mesflit.mesanime.data.EpisodeProgress
import com.mesflit.mesanime.ui.theme.MesColors
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

private val PLAYBACK_SPEEDS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

@OptIn(UnstableApi::class)
@Composable
fun MesAnimePlayer(
    animeTitle: String,
    episode: Episode,
    nextEpisodeTitle: String?,
    hasPrev: Boolean,
    hasNext: Boolean,
    savedProgress: EpisodeProgress?,
    aesKey: ByteArray?,
    keyError: String?,
    httpClient: OkHttpClient,
    subtitleLang: String,
    preferredQualityHeight: Int,
    playbackSpeed: Float,
    autoNext: Boolean,
    isFullscreen: Boolean,
    onBack: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onPrevEpisode: () -> Unit,
    onNextEpisode: () -> Unit,
    onSelectSubtitleLang: (String) -> Unit,
    onSelectQualityHeight: (Int) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSaveProgress: (positionSec: Double, durationSec: Double) -> Unit,
    onPositionChanged: (positionSec: Int) -> Unit,
    onRetryKey: () -> Unit,
    modifier: Modifier = Modifier,
    seekSeconds: Int = 10,
    autoNextCountdown: Int = 5,
    resumePlayback: Boolean = true,
    offlineMeta: DownloadMeta? = null
) {
    val isOffline = offlineMeta != null
    // Offline episodes can play from the cached key even when the live key is unavailable.
    val effectiveKeyError = if (isOffline) null else keyError
    val latestSeekMs by rememberUpdatedState(seekSeconds * 1000L)
    val latestCountdown by rememberUpdatedState(autoNextCountdown)
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val latestSaveProgress by rememberUpdatedState(onSaveProgress)
    val latestPositionChanged by rememberUpdatedState(onPositionChanged)
    val latestNextEpisode by rememberUpdatedState(onNextEpisode)
    val latestAutoNext by rememberUpdatedState(autoNext)
    val latestHasNext by rememberUpdatedState(hasNext)
    val latestSubtitleLang by rememberUpdatedState(subtitleLang)
    val latestQualityHeight by rememberUpdatedState(preferredQualityHeight)

    val aesKeyRef = remember { AtomicReference<ByteArray?>(null) }
    val masterPlaylists = remember { ConcurrentHashMap<String, String>() }

    LaunchedEffect(aesKey) {
        if (aesKey != null) {
            aesKeyRef.set(aesKey.copyOf())
        }
    }

    val exoPlayer = remember {
        val dataSourceFactory = MesDownloads.get(context).playbackDataSourceFactory(
            client = httpClient,
            aesKeyProvider = { aesKeyRef.get()?.copyOf() },
            masterPlaylistProvider = { uri -> masterPlaylists[uri.toString()] }
        )
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
    }

    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var bufferedPositionMs by remember { mutableLongStateOf(0L) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isSeeking by remember { mutableStateOf(false) }
    var sliderPositionMs by remember { mutableFloatStateOf(0f) }

    var showSubtitleMenu by remember { mutableStateOf(false) }
    var showQualityMenu by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }

    // Double-tap seek feedback ("-10 sn" / "+10 sn")
    var seekFeedbackText by remember { mutableStateOf<String?>(null) }
    var seekFeedbackRight by remember { mutableStateOf(true) }
    var seekFeedbackSeq by remember { mutableIntStateOf(0) }

    // 5-second auto-next countdown state
    var countdownSec by remember { mutableStateOf<Int?>(null) }

    // Helper to apply subtitle and quality track selection
    fun applyTrackPreferences(player: ExoPlayer, ep: Episode, subPref: String, qualityHeight: Int) {
        val builder = player.trackSelectionParameters.buildUpon()

        // Subtitles
        if (subPref == "off" || ep.subtitles.isEmpty()) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            val chosenLang = ep.subtitles.firstOrNull { it.lang.equals(subPref, ignoreCase = true) }?.lang
                ?: ep.subtitles.firstOrNull { it.lang.equals("tr", ignoreCase = true) }?.lang
                ?: ep.subtitles.first().lang
            builder.setPreferredTextLanguage(chosenLang)
        }

        // Video Quality
        builder.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        if (qualityHeight <= 0) {
            builder.clearVideoSizeConstraints()
        } else {
            var matched = false
            for (group in player.currentTracks.groups) {
                if (group.type == C.TRACK_TYPE_VIDEO) {
                    for (i in 0 until group.length) {
                        if (group.getTrackFormat(i).height == qualityHeight) {
                            builder.addOverride(TrackSelectionOverride(group.mediaTrackGroup, i))
                            matched = true
                            break
                        }
                    }
                }
                if (matched) break
            }
            if (!matched) {
                builder.setMaxVideoSize(Int.MAX_VALUE, qualityHeight)
            }
        }

        player.trackSelectionParameters = builder.build()
    }

    // Load episode whenever episode or AES key changes
    LaunchedEffect(episode.id, aesKey, offlineMeta?.mediaUri) {
        if (aesKey == null && !isOffline) return@LaunchedEffect
        aesKeyRef.set(aesKey?.copyOf())
        playerError = null
        countdownSec = null
        isBuffering = true

        val streamUri = if (offlineMeta != null) {
            Uri.parse(offlineMeta.mediaUri)
        } else if (episode.variants.isNotEmpty()) {
            val masterUri = MasterPlaylistBuilder.masterUriFor(episode.id)
            masterPlaylists[masterUri] = MasterPlaylistBuilder.build(episode)
            Uri.parse(masterUri)
        } else {
            Uri.parse(episode.m3u8Url)
        }

        val subtitleSource = offlineMeta?.toOfflineEpisode()?.subtitles ?: episode.subtitles
        val subtitles = subtitleSource.map { sub ->
            val isDefault = sub.lang.equals(subtitleLang, ignoreCase = true)
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                .setId(sub.lang)
                .setMimeType(MimeTypes.TEXT_VTT)
                .setLanguage(sub.lang)
                .setLabel(sub.label)
                .setSelectionFlags(if (isDefault) C.SELECTION_FLAG_DEFAULT else 0)
                .build()
        }

        val mediaItem = MediaItem.Builder()
            .setUri(streamUri)
            .setMimeType(MimeTypes.APPLICATION_M3U8)
            .setSubtitleConfigurations(subtitles)
            .build()

        val resumeMs = savedProgress?.let { prog ->
            if (resumePlayback && prog.isInProgress) (prog.t * 1000.0).toLong() else 0L
        } ?: 0L

        exoPlayer.stop()
        exoPlayer.setMediaItem(mediaItem, resumeMs)
        applyTrackPreferences(exoPlayer, episode, subtitleLang, preferredQualityHeight)
        exoPlayer.setPlaybackSpeed(playbackSpeed)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    // React to subtitle / quality / speed preference changes while playing
    LaunchedEffect(subtitleLang, preferredQualityHeight, episode.id) {
        applyTrackPreferences(exoPlayer, episode, subtitleLang, preferredQualityHeight)
    }

    LaunchedEffect(playbackSpeed) {
        exoPlayer.setPlaybackSpeed(playbackSpeed)
    }

    // Player listener
    DisposableEffect(exoPlayer, episode.id) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) countdownSec = null
            }

            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    playerError = null
                } else if (state == Player.STATE_ENDED) {
                    val durSec = (exoPlayer.duration.coerceAtLeast(1000L)) / 1000.0
                    latestSaveProgress(durSec, durSec)
                    if (latestAutoNext && latestHasNext) {
                        countdownSec = latestCountdown
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                if (latestQualityHeight > 0 || latestSubtitleLang != "tr") {
                    applyTrackPreferences(exoPlayer, episode, latestSubtitleLang, latestQualityHeight)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playerError = when (error.errorCode) {
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                        "İnternet bağlantısı kurulamadı. Bağlantını kontrol edip tekrar dene."
                    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                    PlaybackException.ERROR_CODE_DECODING_FAILED ->
                        "Video şifresi çözülemedi veya akış bozuk. Anahtarı yenileyip tekrar dene."
                    else ->
                        "Oynatma hatası: ${error.localizedMessage ?: error.errorCodeName}"
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            val posSec = exoPlayer.currentPosition / 1000.0
            val durSec = exoPlayer.duration / 1000.0
            if (durSec > 1.0 && posSec > 2.0) {
                latestSaveProgress(posSec, durSec)
            }
            exoPlayer.removeListener(listener)
        }
    }

    // Lifecycle pause & final release
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    val posSec = exoPlayer.currentPosition / 1000.0
                    val durSec = exoPlayer.duration / 1000.0
                    if (durSec > 1.0 && posSec > 2.0) {
                        latestSaveProgress(posSec, durSec)
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    exoPlayer.pause()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.release()
        }
    }

    // Position ticker + periodic save every 5 seconds
    LaunchedEffect(exoPlayer, episode.id) {
        var lastSavedSec = -10.0
        while (true) {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration.coerceAtLeast(0L)
            val buf = exoPlayer.bufferedPosition.coerceAtLeast(0L)
            currentPositionMs = pos
            if (dur > 0L) durationMs = dur
            bufferedPositionMs = buf
            if (!isSeeking) {
                sliderPositionMs = pos.toFloat()
            }
            val posSec = pos / 1000.0
            latestPositionChanged(posSec.toInt())
            if (dur > 1000L && kotlin.math.abs(posSec - lastSavedSec) >= 5.0 && exoPlayer.isPlaying) {
                lastSavedSec = posSec
                latestSaveProgress(posSec, dur / 1000.0)
            }
            delay(500L)
        }
    }

    // Auto-hide controls while playing
    LaunchedEffect(controlsVisible, isPlaying, showSubtitleMenu, showQualityMenu, showSpeedMenu) {
        if (controlsVisible && isPlaying && !showSubtitleMenu && !showQualityMenu && !showSpeedMenu) {
            delay(3500L)
            controlsVisible = false
        }
    }

    // Double-tap feedback auto-clear
    LaunchedEffect(seekFeedbackSeq) {
        if (seekFeedbackText != null) {
            delay(650L)
            seekFeedbackText = null
        }
    }

    // 5-second Auto-Next countdown ticker
    LaunchedEffect(countdownSec) {
        val left = countdownSec ?: return@LaunchedEffect
        if (left <= 0) {
            countdownSec = null
            latestNextEpisode()
        } else {
            delay(1000L)
            if (countdownSec == left) {
                countdownSec = left - 1
            }
        }
    }

    val qualityLevels = remember(episode.id) { episode.allQualityLevels() }

    Box(
        modifier = modifier
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        controlsVisible = !controlsVisible
                    },
                    onDoubleTap = { offset ->
                        countdownSec = null
                        val forward = offset.x >= size.width / 2f
                        val deltaMs = if (forward) latestSeekMs else -latestSeekMs
                        val target = (exoPlayer.currentPosition + deltaMs)
                            .coerceIn(0L, exoPlayer.duration.coerceAtLeast(0L))
                        exoPlayer.seekTo(target)
                        currentPositionMs = target
                        sliderPositionMs = target.toFloat()
                        seekFeedbackRight = forward
                        val secs = latestSeekMs / 1000L
                        seekFeedbackText = if (forward) "+$secs sn" else "-$secs sn"
                        seekFeedbackSeq++
                    }
                )
            }
    ) {
        // Video surface + crisp WebVTT captions
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    keepScreenOn = true
                    subtitleView?.apply {
                        setStyle(
                            CaptionStyleCompat(
                                AndroidColor.WHITE,
                                AndroidColor.TRANSPARENT,
                                AndroidColor.TRANSPARENT,
                                CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                                AndroidColor.BLACK,
                                null
                            )
                        )
                        setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, if (isFullscreen) 19f else 15f)
                        setBottomPaddingFraction(0.08f)
                    }
                }
            },
            update = { view ->
                view.subtitleView?.setFixedTextSize(
                    TypedValue.COMPLEX_UNIT_SP,
                    if (isFullscreen) 19f else 15f
                )
            },
            modifier = Modifier.fillMaxSize()
        )

        // Double-tap seek pill feedback
        AnimatedVisibility(
            visible = seekFeedbackText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(if (seekFeedbackRight) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(horizontal = 32.dp)
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
            ) {
                Text(
                    text = seekFeedbackText.orEmpty(),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }

        // Loading spinner while fetching key or buffering
        if ((aesKey == null && !isOffline && keyError == null) || (isBuffering && playerError == null && countdownSec == null)) {
            CircularProgressIndicator(
                color = MesColors.Accent,
                strokeWidth = 3.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(44.dp)
            )
        }

        // Custom controls overlay
        AnimatedVisibility(
            visible = controlsVisible && playerError == null && effectiveKeyError == null && countdownSec == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.75f),
                                Color.Black.copy(alpha = 0.25f),
                                Color.Black.copy(alpha = 0.82f)
                            )
                        )
                    )
            ) {
                // Top Bar: Back + Title + Subtitles + Quality + Speed
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Geri",
                            tint = Color.White
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = animeTitle,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = episode.title,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Subtitle picker
                    if (episode.subtitles.isNotEmpty()) {
                        Box {
                            IconButton(onClick = { showSubtitleMenu = true }) {
                                Icon(
                                    imageVector = if (subtitleLang == "off") {
                                        Icons.Default.ClosedCaptionDisabled
                                    } else {
                                        Icons.Default.ClosedCaption
                                    },
                                    contentDescription = "Altyazı",
                                    tint = if (subtitleLang == "off") Color.White.copy(alpha = 0.6f) else MesColors.Accent
                                )
                            }
                            DropdownMenu(
                                expanded = showSubtitleMenu,
                                onDismissRequest = { showSubtitleMenu = false },
                                containerColor = MesColors.Card
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (subtitleLang == "off") "✓ Kapalı" else "Kapalı",
                                            color = if (subtitleLang == "off") MesColors.Accent else MesColors.TextPrimary
                                        )
                                    },
                                    onClick = {
                                        showSubtitleMenu = false
                                        onSelectSubtitleLang("off")
                                    }
                                )
                                episode.subtitles.forEach { sub ->
                                    val selected = subtitleLang.equals(sub.lang, ignoreCase = true)
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (selected) "✓ ${sub.label}" else sub.label,
                                                color = if (selected) MesColors.Accent else MesColors.TextPrimary
                                            )
                                        },
                                        onClick = {
                                            showSubtitleMenu = false
                                            onSelectSubtitleLang(sub.lang)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Quality picker (shown when variants exist)
                    if (episode.variants.isNotEmpty()) {
                        Box {
                            IconButton(onClick = { showQualityMenu = true }) {
                                Icon(
                                    imageVector = Icons.Default.HighQuality,
                                    contentDescription = "Kalite",
                                    tint = if (preferredQualityHeight > 0) MesColors.Accent else Color.White
                                )
                            }
                            DropdownMenu(
                                expanded = showQualityMenu,
                                onDismissRequest = { showQualityMenu = false },
                                containerColor = MesColors.Card
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (preferredQualityHeight == 0) "✓ Otomatik" else "Otomatik",
                                            color = if (preferredQualityHeight == 0) MesColors.Accent else MesColors.TextPrimary
                                        )
                                    },
                                    onClick = {
                                        showQualityMenu = false
                                        onSelectQualityHeight(0)
                                    }
                                )
                                qualityLevels.forEach { level ->
                                    val h = level.heightPx
                                    if (h > 0) {
                                        val selected = preferredQualityHeight == h
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = if (selected) "✓ ${h}p" else "${h}p",
                                                    color = if (selected) MesColors.Accent else MesColors.TextPrimary
                                                )
                                            },
                                            onClick = {
                                                showQualityMenu = false
                                                onSelectQualityHeight(h)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Playback speed picker
                    Box {
                        IconButton(onClick = { showSpeedMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = "Oynatma Hızı",
                                tint = if (playbackSpeed != 1.0f) MesColors.Accent else Color.White
                            )
                        }
                        DropdownMenu(
                            expanded = showSpeedMenu,
                            onDismissRequest = { showSpeedMenu = false },
                            containerColor = MesColors.Card
                        ) {
                            PLAYBACK_SPEEDS.forEach { sp ->
                                val label = if (sp == 1.0f) "Normal (1x)" else "${sp}x"
                                val selected = playbackSpeed == sp
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (selected) "✓ $label" else label,
                                            color = if (selected) MesColors.Accent else MesColors.TextPrimary
                                        )
                                    },
                                    onClick = {
                                        showSpeedMenu = false
                                        onSelectSpeed(sp)
                                    }
                                )
                            }
                        }
                    }
                }

                // Center Play / Pause / ±10s controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            val t = (exoPlayer.currentPosition - seekSeconds * 1000L).coerceAtLeast(0L)
                            exoPlayer.seekTo(t)
                            currentPositionMs = t
                            sliderPositionMs = t.toFloat()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                    ) {
                        Icon(
                            imageVector = when (seekSeconds) {
                                5 -> Icons.Default.Replay5
                                10 -> Icons.Default.Replay10
                                30 -> Icons.Default.Replay30
                                else -> Icons.Default.FastRewind
                            },
                            contentDescription = "$seekSeconds sn geri",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                                exoPlayer.seekTo(0L)
                                exoPlayer.playWhenReady = true
                            } else if (exoPlayer.isPlaying) {
                                exoPlayer.pause()
                            } else {
                                exoPlayer.play()
                            }
                        },
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(MesColors.Accent.copy(alpha = 0.92f))
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Duraklat" else "Oynat",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            val t = (exoPlayer.currentPosition + seekSeconds * 1000L)
                                .coerceAtMost(exoPlayer.duration.coerceAtLeast(0L))
                            exoPlayer.seekTo(t)
                            currentPositionMs = t
                            sliderPositionMs = t.toFloat()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                    ) {
                        Icon(
                            imageVector = when (seekSeconds) {
                                5 -> Icons.Default.Forward5
                                10 -> Icons.Default.Forward10
                                30 -> Icons.Default.Forward30
                                else -> Icons.Default.FastForward
                            },
                            contentDescription = "$seekSeconds sn ileri",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                // Bottom Bar: Scrubber + Time + Prev/Next + Fullscreen
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    val safeMax = durationMs.coerceAtLeast(1L).toFloat()
                    Slider(
                        value = sliderPositionMs.coerceIn(0f, safeMax),
                        onValueChange = { value ->
                            isSeeking = true
                            sliderPositionMs = value
                        },
                        onValueChangeFinished = {
                            exoPlayer.seekTo(sliderPositionMs.toLong())
                            currentPositionMs = sliderPositionMs.toLong()
                            isSeeking = false
                        },
                        valueRange = 0f..safeMax,
                        colors = SliderDefaults.colors(
                            thumbColor = MesColors.Accent,
                            activeTrackColor = MesColors.Accent,
                            inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${formatMillis(if (isSeeking) sliderPositionMs.toLong() else currentPositionMs)} / ${formatMillis(durationMs)}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )

                        Spacer(modifier = Modifier.weight(1f))

                        if (hasPrev) {
                            IconButton(onClick = onPrevEpisode, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    imageVector = Icons.Default.SkipPrevious,
                                    contentDescription = "Önceki bölüm",
                                    tint = Color.White
                                )
                            }
                        }

                        if (hasNext) {
                            IconButton(onClick = onNextEpisode, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    imageVector = Icons.Default.SkipNext,
                                    contentDescription = "Sonraki bölüm",
                                    tint = Color.White
                                )
                            }
                        }

                        IconButton(onClick = onToggleFullscreen, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = if (isFullscreen) {
                                    Icons.Default.FullscreenExit
                                } else {
                                    Icons.Default.Fullscreen
                                },
                                contentDescription = if (isFullscreen) "Tam ekrandan çık" else "Tam ekran",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }

        // 5-Second Auto-Next Countdown Overlay
        countdownSec?.let { left ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.78f))
                    .clickable(enabled = true) {},
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MesColors.Card,
                    border = BorderStroke(1.dp, MesColors.Border),
                    modifier = Modifier
                        .padding(24.dp)
                        .fillMaxWidth(0.88f)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Sonraki bölüm $left sn içinde başlıyor",
                            color = MesColors.TextMuted,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = nextEpisodeTitle.orEmpty(),
                            color = MesColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = {
                                val total = autoNextCountdown.coerceAtLeast(1)
                                (total - left).coerceIn(0, total) / total.toFloat()
                            },
                            color = MesColors.Accent,
                            trackColor = MesColors.ProgressTrack,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { countdownSec = null },
                                border = BorderStroke(1.dp, MesColors.Border)
                            ) {
                                Text("İptal", color = MesColors.TextPrimary)
                            }
                            Button(
                                onClick = {
                                    countdownSec = null
                                    onNextEpisode()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MesColors.Accent)
                            ) {
                                Text("Şimdi Geç →", color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Error overlay (Key error or Playback error)
        val displayedError = effectiveKeyError ?: playerError
        if (displayedError != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(20.dp)
                ) {
                    Text(
                        text = displayedError,
                        color = MesColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            playerError = null
                            onRetryKey()
                            exoPlayer.prepare()
                            exoPlayer.playWhenReady = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MesColors.Accent)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tekrar Dene", color = Color.White)
                    }
                }
            }
        }
    }
}

fun formatMillis(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) {
        "%d:%02d:%02d".format(h, m, s)
    } else {
        "%d:%02d".format(m, s)
    }
}
