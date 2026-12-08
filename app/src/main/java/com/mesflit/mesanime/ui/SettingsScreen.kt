package com.mesflit.mesanime.ui

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mesflit.mesanime.data.AccentTheme
import com.mesflit.mesanime.data.AppSettings
import com.mesflit.mesanime.data.GridSize
import com.mesflit.mesanime.data.StorageState
import com.mesflit.mesanime.download.DownloadRules
import com.mesflit.mesanime.ui.theme.MesColors

private val SPEED_OPTIONS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
private val QUALITY_OPTIONS = listOf(0 to "Otomatik", 1080 to "1080p", 720 to "720p", 480 to "480p")
private val SUBTITLE_OPTIONS = listOf("tr" to "Türkçe", "en" to "İngilizce", "off" to "Kapalı")

private data class PendingConfirm(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val action: () -> Unit
)

@Composable
fun SettingsScreen(
    settings: AppSettings,
    storageState: StorageState,
    onBack: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenSync: () -> Unit,
    onSelectSubtitleLang: (String) -> Unit,
    onSelectQualityHeight: (Int) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onToggleAutoNext: (Boolean) -> Unit,
    onSetAutoNextCountdown: (Int) -> Unit,
    onSetSeekSeconds: (Int) -> Unit,
    onSetResumePlayback: (Boolean) -> Unit,
    onSetShowContinueWatching: (Boolean) -> Unit,
    onSetGridSize: (GridSize) -> Unit,
    onSetAccent: (AccentTheme) -> Unit,
    onSetSakuraRain: (Boolean) -> Unit,
    onClearImageCache: (onDone: () -> Unit) -> Unit,
    onClearHistory: () -> Unit,
    onClearFavorites: () -> Unit,
    onRefreshKey: () -> Unit,
    onLock: () -> Unit,
    onResetSettings: () -> Unit,
    wifiOnlyDownloads: Boolean = false,
    downloadBytes: Long = 0L,
    downloadCount: Int = 0,
    onSetWifiOnlyDownloads: (Boolean) -> Unit = {},
    onOpenDownloads: () -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var pendingConfirm by remember { mutableStateOf<PendingConfirm?>(null) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MesColors.Background)
    ) {
        ScreenTopBar(title = "Ayarlar", onBack = onBack)

        LazyColumn(
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            // ---------------- Oynatıcı ----------------
            item { SectionHeader("🎬  Oynatıcı") }
            item {
                SettingsCard {
                    ChoiceRow(
                        title = "Varsayılan altyazı",
                        options = SUBTITLE_OPTIONS,
                        selected = storageState.subtitleLang,
                        onSelect = onSelectSubtitleLang
                    )
                    RowDivider()
                    ChoiceRow(
                        title = "Varsayılan kalite",
                        options = QUALITY_OPTIONS,
                        selected = storageState.preferredQualityHeight,
                        onSelect = onSelectQualityHeight
                    )
                    RowDivider()
                    ChoiceRow(
                        title = "Oynatma hızı",
                        options = SPEED_OPTIONS.map { it to formatSpeed(it) },
                        selected = storageState.playbackSpeed,
                        onSelect = onSelectSpeed
                    )
                    RowDivider()
                    ChoiceRow(
                        title = "Çift dokunarak sarma",
                        subtitle = "Videonun sağına/soluna çift dokununca atlanacak süre",
                        options = AppSettings.SEEK_OPTIONS.map { it to "$it sn" },
                        selected = settings.seekSeconds,
                        onSelect = onSetSeekSeconds
                    )
                    RowDivider()
                    SwitchRow(
                        title = "Kaldığın yerden devam et",
                        subtitle = "Yarım kalan bölümler son konumdan başlar",
                        checked = settings.resumePlayback,
                        onCheckedChange = onSetResumePlayback
                    )
                    RowDivider()
                    SwitchRow(
                        title = "Otomatik sonraki bölüm",
                        subtitle = "Bölüm bitince sıradakine geç",
                        checked = storageState.autoNext,
                        onCheckedChange = onToggleAutoNext
                    )
                    if (storageState.autoNext) {
                        RowDivider()
                        ChoiceRow(
                            title = "Geri sayım süresi",
                            options = AppSettings.COUNTDOWN_OPTIONS.map { it to "$it sn" },
                            selected = settings.autoNextCountdown,
                            onSelect = onSetAutoNextCountdown
                        )
                    }
                }
            }

            // ---------------- Görünüm ----------------
            item { SectionHeader("🎨  Görünüm") }
            item {
                SettingsCard {
                    AccentPicker(
                        settings = settings,
                        onSelect = onSetAccent,
                        onLockedTap = { toast("🔒 Bu renk gizli bir sırla açılıyor…") }
                    )
                    RowDivider()
                    ChoiceRow(
                        title = "Kart boyutu",
                        options = GridSize.entries.map { it to it.label },
                        selected = settings.gridSize,
                        onSelect = onSetGridSize
                    )
                    RowDivider()
                    SwitchRow(
                        title = "\"İzlemeye Devam Et\" bölümü",
                        subtitle = "Ana sayfada yarım kalan bölümleri göster",
                        checked = settings.showContinueWatching,
                        onCheckedChange = onSetShowContinueWatching
                    )
                    if (settings.isUnlocked(com.mesflit.mesanime.data.EasterEgg.SAKURA)) {
                        RowDivider()
                        SwitchRow(
                            title = "Sakura yaprakları 🌸",
                            subtitle = "Ana sayfada süzülen yapraklar",
                            checked = settings.sakuraRain,
                            onCheckedChange = onSetSakuraRain
                        )
                    }
                }
            }

            // ---------------- İndirmeler ----------------
            item { SectionHeader("📥  İndirmeler") }
            item {
                SettingsCard {
                    ActionRow(
                        title = "İndirilenler",
                        subtitle = "$downloadCount indirme · ${DownloadRules.formatBytes(downloadBytes)}",
                        onClick = onOpenDownloads
                    )
                    RowDivider()
                    SwitchRow(
                        title = "Yalnızca Wi-Fi ile indir",
                        subtitle = "Mobil veride indirmeler bekletilir",
                        checked = wifiOnlyDownloads,
                        onCheckedChange = onSetWifiOnlyDownloads
                    )
                }
            }

            // ---------------- Veri ----------------
            item { SectionHeader("💾  Veri ve Senkronizasyon") }
            item {
                SettingsCard {
                    ActionRow(
                        title = "İlerlemeyi aktar / içe aktar",
                        subtitle = "Web sitesiyle uyumlu MA1: kodu",
                        onClick = onOpenSync
                    )
                    RowDivider()
                    ActionRow(
                        title = "Görsel önbelleğini temizle",
                        subtitle = "Kapak resimleri yeniden indirilir",
                        onClick = { onClearImageCache { toast("Önbellek temizlendi") } }
                    )
                    RowDivider()
                    ActionRow(
                        title = "Video anahtarını yenile",
                        subtitle = "Oynatma hatası alıyorsan dene",
                        onClick = {
                            onRefreshKey()
                            toast("Anahtar yenileniyor…")
                        }
                    )
                    RowDivider()
                    ActionRow(
                        title = "Kilitle",
                        subtitle = "Bu cihazda oturumu kapat, günün şifresi tekrar sorulur",
                        onClick = onLock
                    )
                    RowDivider()
                    ActionRow(
                        title = "İzleme geçmişini temizle",
                        subtitle = "${storageState.progressByKey.size} kayıtlı ilerleme",
                        destructive = true,
                        onClick = {
                            pendingConfirm = PendingConfirm(
                                "İzleme geçmişi silinsin mi?",
                                "Tüm izleme ilerlemen ve \"İzlemeye Devam Et\" listen silinecek. Bu işlem geri alınamaz.",
                                "Sil"
                            ) {
                                onClearHistory()
                                toast("İzleme geçmişi temizlendi")
                            }
                        }
                    )
                    RowDivider()
                    ActionRow(
                        title = "Favorileri temizle",
                        subtitle = "${storageState.favorites.size} favori",
                        destructive = true,
                        onClick = {
                            pendingConfirm = PendingConfirm(
                                "Favoriler silinsin mi?",
                                "Favori listen tamamen boşaltılacak.",
                                "Sil"
                            ) {
                                onClearFavorites()
                                toast("Favoriler temizlendi")
                            }
                        }
                    )
                    RowDivider()
                    ActionRow(
                        title = "Ayarları sıfırla",
                        subtitle = "İzleme geçmişi ve favoriler korunur",
                        destructive = true,
                        onClick = {
                            pendingConfirm = PendingConfirm(
                                "Ayarlar sıfırlansın mı?",
                                "Tüm tercihler varsayılana döner. Bulduğun sırlar korunur. 😉",
                                "Sıfırla"
                            ) {
                                onResetSettings()
                                toast("Ayarlar sıfırlandı")
                            }
                        }
                    )
                }
            }

            // ---------------- Diğer ----------------
            item { SectionHeader("ℹ️  Diğer") }
            item {
                SettingsCard {
                    ActionRow(
                        title = "Uygulamayı paylaş",
                        subtitle = "Arkadaşlarına MesAnime'yi öner",
                        onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "MesAnime ile animeleri Türkçe altyazılı izle! 🍿\n$APP_REPO_URL"
                                )
                            }
                            context.startActivity(Intent.createChooser(send, "Paylaş"))
                        }
                    )
                    RowDivider()
                    ActionRow(
                        title = "Hakkında",
                        subtitle = "Sürüm, istatistikler ve… belki birkaç sır",
                        onClick = onOpenAbout
                    )
                }
            }
        }
    }

    pendingConfirm?.let { confirm ->
        AlertDialog(
            onDismissRequest = { pendingConfirm = null },
            containerColor = MesColors.Card,
            title = { Text(confirm.title, color = MesColors.TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text(confirm.message, color = MesColors.TextMuted) },
            confirmButton = {
                TextButton(onClick = {
                    confirm.action()
                    pendingConfirm = null
                }) {
                    Text(confirm.confirmLabel, color = MesColors.Accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirm = null }) {
                    Text("Vazgeç", color = MesColors.TextMuted)
                }
            }
        )
    }
}

private fun formatSpeed(speed: Float): String =
    if (speed == speed.toInt().toFloat()) "${speed.toInt()}x" else "${speed}x"

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccentPicker(
    settings: AppSettings,
    onSelect: (AccentTheme) -> Unit,
    onLockedTap: () -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text("Vurgu rengi", color = MesColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(settings.accent.label, color = MesColors.TextMuted, fontSize = 12.sp)
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AccentTheme.entries.forEach { theme ->
                val available = settings.isAccentAvailable(theme)
                val selected = settings.accent == theme
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (available) Color(theme.main) else MesColors.CardElevated)
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) Color.White else MesColors.Border,
                            shape = CircleShape
                        )
                        .clickable { if (available) onSelect(theme) else onLockedTap() },
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        selected -> Icon(Icons.Default.Check, contentDescription = theme.label, tint = Color.White, modifier = Modifier.size(18.dp))
                        !available -> Icon(Icons.Default.Lock, contentDescription = "Kilitli", tint = MesColors.TextMuted, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

// ---------------- Shared building blocks (also used by AboutScreen) ----------------

@Composable
internal fun ScreenTopBar(title: String, onBack: () -> Unit) {
    Surface(
        color = MesColors.Background.copy(alpha = 0.96f),
        border = BorderStroke(0.5.dp, MesColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Geri",
                    tint = MesColors.TextPrimary
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(title, color = MesColors.TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun SectionHeader(text: String) {
    Text(
        text = text,
        color = MesColors.TextMuted,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 4.dp)
    )
}

@Composable
internal fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MesColors.Card,
        border = BorderStroke(1.dp, MesColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(content = content)
    }
}

@Composable
internal fun RowDivider() {
    HorizontalDivider(color = MesColors.Border, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 14.dp))
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = MesColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) Text(subtitle, color = MesColors.TextMuted, fontSize = 12.sp)
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MesColors.Accent,
                uncheckedThumbColor = MesColors.TextMuted,
                uncheckedTrackColor = MesColors.CardElevated,
                uncheckedBorderColor = MesColors.Border
            )
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChoiceRow(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    subtitle: String? = null
) {
    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
        Text(title, color = MesColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        if (subtitle != null) Text(subtitle, color = MesColors.TextMuted, fontSize = 12.sp)
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (value, label) ->
                val isSelected = value == selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelect(value) },
                    label = { Text(label, fontSize = 13.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MesColors.CardElevated,
                        labelColor = MesColors.TextPrimary,
                        selectedContainerColor = MesColors.Accent,
                        selectedLabelColor = Color.White
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = MesColors.Border,
                        selectedBorderColor = MesColors.Accent
                    )
                )
            }
        }
    }
}

@Composable
internal fun ActionRow(
    title: String,
    subtitle: String? = null,
    destructive: Boolean = false,
    trailing: String? = null,
    onClick: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                color = if (destructive) Color(0xFFFF6B6B) else MesColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (subtitle != null) Text(subtitle, color = MesColors.TextMuted, fontSize = 12.sp)
        }
        if (trailing != null) {
            Text(trailing, color = MesColors.TextMuted, fontSize = 13.sp)
        } else if (onClick != null) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MesColors.TextMuted
            )
        }
    }
}

internal const val APP_REPO_URL = "https://github.com/mesflit/mes-anime-android"
internal const val WEB_REPO_URL = "https://github.com/mesflit/mes-anime"
internal const val WEB_SITE_URL = "https://mesflit.github.io/mes-anime/"
