package com.mesflit.mesanime.ui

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mesflit.mesanime.download.DownloadItem
import com.mesflit.mesanime.download.DownloadRules
import com.mesflit.mesanime.download.DownloadStatus
import com.mesflit.mesanime.ui.theme.MesColors

private val DangerRed = Color(0xFFFF6B6B)

@Composable
fun DownloadsScreen(
    items: List<DownloadItem>,
    usedBytes: Long,
    wifiOnly: Boolean,
    onBack: () -> Unit,
    onPlay: (DownloadItem) -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onRetry: (String) -> Unit,
    onRemove: (String) -> Unit,
    onRemoveAll: () -> Unit
) {
    BackHandler(onBack = onBack)
    var confirmRemove by remember { mutableStateOf<DownloadItem?>(null) }
    var confirmRemoveAll by remember { mutableStateOf(false) }

    val groups = remember(items) { items.groupBy { it.meta.animeId } }
    val completedCount = items.count { it.isCompleted }
    val activeCount = items.count { it.isActive }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MesColors.Background)
    ) {
        ScreenTopBar(title = "İndirilenler", onBack = onBack)

        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("📥", fontSize = 48.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "Henüz indirilen bölüm yok",
                        color = MesColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Bir bölümü açıp \"İndir\"e dokun; internet olmadan da izleyebilirsin.",
                        color = MesColors.TextMuted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
            return@Column
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            item {
                SettingsCard {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "$completedCount bölüm hazır" + if (activeCount > 0) " · $activeCount sürüyor" else "",
                                color = MesColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                "Kullanılan alan: ${DownloadRules.formatBytes(usedBytes)}" +
                                    if (wifiOnly) " · Yalnızca Wi-Fi" else "",
                                color = MesColors.TextMuted,
                                fontSize = 12.sp
                            )
                        }
                        TextButton(onClick = { confirmRemoveAll = true }) {
                            Text("Tümünü sil", color = DangerRed, fontSize = 13.sp)
                        }
                    }
                }
            }

            groups.forEach { (_, group) ->
                item(key = "header:${group.first().meta.animeId}") {
                    Text(
                        text = group.first().meta.animeTitle,
                        color = MesColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(start = 2.dp, top = 8.dp)
                    )
                }
                items(group, key = { it.id }) { item ->
                    DownloadRow(
                        item = item,
                        onPlay = { onPlay(item) },
                        onPause = { onPause(item.id) },
                        onResume = { onResume(item.id) },
                        onRetry = { onRetry(item.id) },
                        onRemove = { confirmRemove = item }
                    )
                }
            }
        }
    }

    confirmRemove?.let { item ->
        ConfirmDialog(
            title = "İndirme silinsin mi?",
            message = "${item.meta.animeTitle} — ${item.meta.episodeTitle} cihazından silinecek.",
            onDismiss = { confirmRemove = null },
            onConfirm = {
                onRemove(item.id)
                confirmRemove = null
            }
        )
    }
    if (confirmRemoveAll) {
        ConfirmDialog(
            title = "Tüm indirmeler silinsin mi?",
            message = "${items.size} indirme ve ${DownloadRules.formatBytes(usedBytes)} veri silinecek.",
            onDismiss = { confirmRemoveAll = false },
            onConfirm = {
                onRemoveAll()
                confirmRemoveAll = false
            }
        )
    }
}

@Composable
private fun DownloadRow(
    item: DownloadItem,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MesColors.Card,
        border = BorderStroke(1.dp, if (item.isCompleted) MesColors.Border else MesColors.Accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = item.isCompleted, onClick = onPlay)
    ) {
        Column {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = item.meta.posterUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 46.dp, height = 64.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MesColors.CardElevated)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.meta.episodeTitle,
                        color = MesColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = statusText(item),
                        color = when (item.status) {
                            DownloadStatus.COMPLETED -> MesColors.OkGreen
                            DownloadStatus.FAILED -> DangerRed
                            else -> MesColors.TextMuted
                        },
                        fontSize = 12.sp
                    )
                }
                when (item.status) {
                    DownloadStatus.COMPLETED -> RowIcon(Icons.Default.PlayArrow, "Oynat", MesColors.Accent, onPlay)
                    DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED, DownloadStatus.WAITING_NETWORK ->
                        RowIcon(Icons.Default.Pause, "Duraklat", MesColors.TextPrimary, onPause)
                    DownloadStatus.PAUSED -> RowIcon(Icons.Default.PlayArrow, "Devam et", MesColors.TextPrimary, onResume)
                    DownloadStatus.FAILED -> RowIcon(Icons.Default.Refresh, "Tekrar dene", MesColors.TextPrimary, onRetry)
                    DownloadStatus.REMOVING -> Unit
                }
                if (item.status != DownloadStatus.REMOVING) {
                    RowIcon(Icons.Default.Delete, "Sil", MesColors.TextMuted, onRemove)
                }
            }
            if (!item.isCompleted && item.status != DownloadStatus.FAILED) {
                if (item.percent >= 0f) {
                    LinearProgressIndicator(
                        progress = { item.percent / 100f },
                        color = MesColors.Accent,
                        trackColor = MesColors.ProgressTrack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                } else {
                    LinearProgressIndicator(
                        color = MesColors.Accent,
                        trackColor = MesColors.ProgressTrack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RowIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    tint: Color,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Icon(imageVector = icon, contentDescription = description, tint = tint, modifier = Modifier.size(22.dp))
    }
}

private fun statusText(item: DownloadItem): String {
    val size = DownloadRules.formatBytes(item.bytesDownloaded)
    val quality = item.meta.qualityLabel.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
    return when (item.status) {
        DownloadStatus.COMPLETED -> "✓ İndirildi · $size$quality"
        DownloadStatus.DOWNLOADING ->
            if (item.percent >= 0f) "İndiriliyor %${item.percent.toInt()} · $size" else "İndiriliyor · $size"
        DownloadStatus.QUEUED -> "Sırada bekliyor$quality"
        DownloadStatus.WAITING_NETWORK -> "Bağlantı bekleniyor (Wi-Fi?)"
        DownloadStatus.PAUSED -> "Duraklatıldı · $size"
        DownloadStatus.FAILED -> "İndirilemedi — tekrar dene"
        DownloadStatus.REMOVING -> "Siliniyor…"
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MesColors.Card,
        icon = { Icon(Icons.Default.DownloadDone, contentDescription = null, tint = MesColors.TextMuted) },
        title = { Text(title, color = MesColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = { Text(message, color = MesColors.TextMuted) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Sil", color = DangerRed, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Vazgeç", color = MesColors.TextMuted)
            }
        }
    )
}
