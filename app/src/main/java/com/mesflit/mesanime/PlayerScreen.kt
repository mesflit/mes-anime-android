package com.mesflit.mesanime

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(hlsUrl: String, vttUrl: String?) {
    val context = LocalContext.current

    val exoPlayer = remember(hlsUrl, vttUrl) {
        ExoPlayer.Builder(context).build().apply {
            val mediaItemBuilder = MediaItem.Builder()
                .setUri(Uri.parse(hlsUrl))
                .setMimeType(MimeTypes.APPLICATION_M3U8)

            if (!vttUrl.isNullOrBlank()) {
                val subtitle = MediaItem.SubtitleConfiguration.Builder(Uri.parse(vttUrl))
                    .setMimeType(MimeTypes.TEXT_VTT)
                    .setLanguage("tr")
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
                mediaItemBuilder.setSubtitleConfigurations(listOf(subtitle))
            }

            setMediaItem(mediaItemBuilder.build())
            prepare()
            playWhenReady = true
        }
    }

    DisposableEffect(Unit) {
        onDispose { exoPlayer.release() }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                player = exoPlayer
                keepScreenOn = true
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}
