package com.mesflit.mesanime.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mesflit.mesanime.BuildConfig
import com.mesflit.mesanime.data.AppSettings
import com.mesflit.mesanime.data.EasterEgg
import com.mesflit.mesanime.data.StorageState
import com.mesflit.mesanime.ui.theme.MesColors
import kotlinx.coroutines.launch

private const val VERSION_TAPS_FOR_EGG = 7

private val LIBRARIES = listOf(
    "Jetpack Compose & Material 3",
    "AndroidX Media3 (ExoPlayer + HLS)",
    "OkHttp",
    "Coil",
    "Kotlinx Serialization & Coroutines"
)

@Composable
fun AboutScreen(
    settings: AppSettings,
    storageState: StorageState,
    animeCount: Int,
    episodeCount: Int,
    onBack: () -> Unit,
    onVersionEgg: () -> Unit,
    onLogoLongPress: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var versionTaps by remember { mutableIntStateOf(0) }
    var lastTapAt by remember { mutableLongStateOf(0L) }
    val logoRotation = remember { Animatable(0f) }

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            Toast.makeText(context, "Bağlantı açılamadı", Toast.LENGTH_SHORT).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MesColors.Background)
    ) {
        ScreenTopBar(title = "Hakkında", onBack = onBack)

        LazyColumn(
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            // Hero
            item {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .rotate(logoRotation.value)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Brush.linearGradient(listOf(MesColors.Accent, MesColors.AccentDark)))
                            .longPressable {
                                scope.launch {
                                    logoRotation.animateTo(logoRotation.value + 720f, tween(900))
                                }
                                onLogoLongPress()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "MesAnime",
                            tint = Color.White,
                            modifier = Modifier.size(54.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = MesColors.TextPrimary, fontWeight = FontWeight.ExtraBold)) { append("mes") }
                            withStyle(SpanStyle(color = MesColors.Accent, fontWeight = FontWeight.ExtraBold)) { append("anime") }
                        },
                        fontSize = 28.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Türkçe altyazılı anime izlemenin en sade hâli.",
                        color = MesColors.TextMuted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Uygulama bilgisi
            item { SectionHeader("📱  Uygulama") }
            item {
                SettingsCard {
                    ActionRow(
                        title = "Sürüm",
                        trailing = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        onClick = {
                            val now = System.currentTimeMillis()
                            versionTaps = if (now - lastTapAt < 1_500L) versionTaps + 1 else 1
                            lastTapAt = now
                            val left = VERSION_TAPS_FOR_EGG - versionTaps
                            when {
                                left <= 0 -> {
                                    versionTaps = 0
                                    onVersionEgg()
                                }
                                left <= 3 && !settings.isUnlocked(EasterEgg.SAKURA) ->
                                    Toast.makeText(context, "Bir sırra $left adım kaldı… 🌱", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    RowDivider()
                    ActionRow(title = "Yapımcı", trailing = "mesflit", onClick = null)
                    RowDivider()
                    ActionRow(title = "Platform", trailing = "Android ${android.os.Build.VERSION.RELEASE}", onClick = null)
                }
            }

            // İstatistikler
            item { SectionHeader("📊  İstatistiklerin") }
            item {
                SettingsCard {
                    ActionRow(title = "Katalogdaki anime", trailing = "$animeCount", onClick = null)
                    RowDivider()
                    ActionRow(title = "Toplam bölüm", trailing = "$episodeCount", onClick = null)
                    RowDivider()
                    ActionRow(title = "Favorilerin", trailing = "${storageState.favorites.size}", onClick = null)
                    RowDivider()
                    ActionRow(title = "İzlenen bölüm", trailing = "${storageState.totalWatchedEpisodes}", onClick = null)
                    RowDivider()
                    ActionRow(
                        title = "Toplam izleme süresi",
                        trailing = formatWatchTime(storageState.totalWatchSeconds),
                        onClick = null
                    )
                    RowDivider()
                    ActionRow(
                        title = "Otaku seviyen",
                        trailing = otakuRank(storageState.totalWatchedEpisodes),
                        onClick = null
                    )
                }
            }

            // Sırlar
            item {
                SectionHeader("🥚  Sırlar (${settings.unlockedEggs.size}/${EasterEgg.entries.size})")
            }
            item {
                SettingsCard {
                    EasterEgg.entries.forEachIndexed { idx, egg ->
                        if (idx > 0) RowDivider()
                        val found = settings.isUnlocked(egg)
                        ActionRow(
                            title = if (found) "✅ ${egg.title}" else "🔒 ???",
                            subtitle = if (found) egg.description else "İpucu: ${egg.hint}",
                            onClick = null
                        )
                    }
                }
            }

            // Bağlantılar
            item { SectionHeader("🔗  Bağlantılar") }
            item {
                SettingsCard {
                    ActionRow(title = "Web sitesi", subtitle = WEB_SITE_URL, onClick = { openUrl(WEB_SITE_URL) })
                    RowDivider()
                    ActionRow(title = "Android kaynak kodu", subtitle = "GitHub · mes-anime-android", onClick = { openUrl(APP_REPO_URL) })
                    RowDivider()
                    ActionRow(title = "Web kaynak kodu", subtitle = "GitHub · mes-anime", onClick = { openUrl(WEB_REPO_URL) })
                    RowDivider()
                    ActionRow(
                        title = "Hata bildir / öneri gönder",
                        subtitle = "GitHub Issues",
                        onClick = { openUrl("$APP_REPO_URL/issues") }
                    )
                }
            }

            // Kütüphaneler
            item { SectionHeader("📚  Açık kaynak kütüphaneler") }
            item {
                SettingsCard {
                    Column(modifier = Modifier.padding(14.dp)) {
                        LIBRARIES.forEach { lib ->
                            Row(modifier = Modifier.padding(vertical = 3.dp)) {
                                Text("•", color = MesColors.Accent, fontSize = 13.sp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(lib, color = MesColors.TextPrimary, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Animeye sevgiyle yapıldı ❤️\nTüm içerikler hak sahiplerine aittir.",
                    color = MesColors.TextMuted,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp)
                )
            }
        }
    }
}

internal fun formatWatchTime(totalSec: Long): String {
    val hours = totalSec / 3600
    val minutes = (totalSec % 3600) / 60
    return when {
        hours >= 24 -> "${hours / 24} gün ${hours % 24} sa"
        hours > 0 -> "$hours sa $minutes dk"
        else -> "$minutes dk"
    }
}

internal fun otakuRank(watched: Int): String = when {
    watched >= 500 -> "Kami-sama 🔥"
    watched >= 100 -> "Efsane 🏆"
    watched >= 50 -> "Senpai ⭐"
    watched >= 10 -> "Çaylak 🌱"
    watched >= 1 -> "Yeni başlayan 🍙"
    else -> "Henüz başlamadın 💤"
}
