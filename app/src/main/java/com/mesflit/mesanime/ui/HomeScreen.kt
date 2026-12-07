package com.mesflit.mesanime.ui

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mesflit.mesanime.data.Anime
import com.mesflit.mesanime.data.ContinueWatchingItem
import com.mesflit.mesanime.data.StorageState
import com.mesflit.mesanime.data.AppSettings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.rotate
import com.mesflit.mesanime.ui.theme.MesColors
import java.util.Locale

private val TR_LOCALE = Locale("tr", "TR")

@Composable
fun HomeScreen(
    animes: List<Anime>,
    isLoading: Boolean,
    errorMessage: String?,
    storageState: StorageState,
    searchQuery: String,
    activeFilter: String,
    onSearchQueryChange: (String) -> Unit,
    onFilterChange: (String) -> Unit,
    onOpenAnime: (Anime, Int) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onRemoveContinueWatching: (String, String) -> Unit,
    onOpenSync: () -> Unit,
    onRefresh: () -> Unit,
    settings: AppSettings = AppSettings(),
    logoSpinSeq: Int = 0,
    onOpenSettings: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
    activeDownloadCount: Int = 0,
    onLogoLongPress: () -> Unit = {}
) {
    val logoRotation = remember { Animatable(0f) }
    LaunchedEffect(logoSpinSeq) {
        if (logoSpinSeq > 0) {
            logoRotation.animateTo(logoRotation.value + 360f, tween(700))
        }
    }

    var searchOpen by remember { mutableStateOf(searchQuery.isNotEmpty()) }

    val continueItems = remember(animes, storageState) {
        storageState.continueWatching(animes)
    }

    val allGenres = remember(animes) {
        animes.flatMap { it.genres.ifEmpty { listOf(it.category) } }
            .filter { it.isNotBlank() }
            .distinct()
    }

    val favCount = remember(animes, storageState.favorites) {
        animes.count { it.id in storageState.favorites }
    }

    val effectiveFilter = remember(activeFilter, allGenres) {
        if (activeFilter == "all" || activeFilter == "fav" || activeFilter in allGenres) {
            activeFilter
        } else {
            "all"
        }
    }

    val filteredAnimes = remember(animes, effectiveFilter, searchQuery, storageState.favorites) {
        val q = searchQuery.trim().lowercase(TR_LOCALE)
        animes.filter { anime ->
            when (effectiveFilter) {
                "fav" -> if (anime.id !in storageState.favorites) return@filter false
                "all" -> Unit
                else -> {
                    val genres = anime.genres.ifEmpty { listOf(anime.category) }
                    if (effectiveFilter !in genres && anime.category != effectiveFilter) return@filter false
                }
            }
            if (q.isEmpty()) return@filter true
            val haystack = (listOf(anime.title, anime.category) + anime.genres)
                .joinToString(" ")
                .lowercase(TR_LOCALE)
            haystack.contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MesColors.Background)
    ) {
        // Sticky Header Bar
        Surface(
            color = MesColors.Background.copy(alpha = 0.96f),
            border = BorderStroke(0.5.dp, MesColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // MesAnime Logo
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.longPressable(onLogoLongPress)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .rotate(logoRotation.value)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(MesColors.Accent, MesColors.AccentDark)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = MesColors.TextPrimary, fontWeight = FontWeight.ExtraBold)) {
                                    append("mes")
                                }
                                withStyle(SpanStyle(color = MesColors.Accent, fontWeight = FontWeight.ExtraBold)) {
                                    append("anime")
                                }
                            },
                            fontSize = 21.sp,
                            letterSpacing = (-0.5).sp
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    IconButton(
                        onClick = {
                            searchOpen = !searchOpen
                            if (!searchOpen) onSearchQueryChange("")
                        }
                    ) {
                        Icon(
                            imageVector = if (searchOpen) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = "Ara",
                            tint = if (searchOpen) MesColors.Accent else MesColors.TextPrimary
                        )
                    }

                    IconButton(onClick = onOpenDownloads) {
                        BadgedBox(
                            badge = {
                                if (activeDownloadCount > 0) {
                                    Badge(containerColor = MesColors.Accent) {
                                        Text("$activeDownloadCount", color = Color.White, fontSize = 9.sp)
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = "İndirilenler",
                                tint = MesColors.TextPrimary
                            )
                        }
                    }

                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Yenile",
                            tint = MesColors.TextPrimary
                        )
                    }

                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Ayarlar",
                            tint = MesColors.TextPrimary
                        )
                    }
                }

                if (searchOpen) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = {
                            Text("Anime veya tür ara...", color = MesColors.TextMuted, fontSize = 14.sp)
                        },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MesColors.TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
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

        when {
            isLoading && animes.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = MesColors.Accent)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text("Animeler yükleniyor...", color = MesColors.TextMuted, fontSize = 14.sp)
                    }
                }
            }

            errorMessage != null && animes.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = errorMessage,
                            color = MesColors.TextMuted,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onRefresh,
                            colors = ButtonDefaults.buttonColors(containerColor = MesColors.Accent)
                        ) {
                            Text("Tekrar Dene", color = Color.White)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = onOpenDownloads) {
                            Text("📥 İndirilenleri izle", color = MesColors.TextPrimary)
                        }
                    }
                }
            }

            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = settings.gridSize.minCardDp.dp),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Continue Watching Section
                    if (settings.showContinueWatching && continueItems.isNotEmpty() && searchQuery.isBlank() && effectiveFilter == "all") {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column {
                                Text(
                                    text = "İzlemeye Devam Et",
                                    color = MesColors.TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(bottom = 10.dp)
                                )
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(
                                        items = continueItems,
                                        key = { "${it.anime.id}:${it.episode.id}" }
                                    ) { item ->
                                        ContinueWatchingCard(
                                            item = item,
                                            onClick = { onOpenAnime(item.anime, item.episodeIndex) },
                                            onRemove = {
                                                onRemoveContinueWatching(item.anime.id, item.episode.id)
                                            }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }
                    }

                    // Filter Chips Row
                    if (animes.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            val chips = buildList {
                                add("all" to "Tümü")
                                val favLabel = if (favCount > 0) "★ Favorilerim ($favCount)" else "★ Favorilerim"
                                add("fav" to favLabel)
                                allGenres.forEach { add(it to it) }
                            }
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(chips, key = { it.first }) { (key, label) ->
                                    val selected = effectiveFilter == key
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onFilterChange(key) },
                                        label = {
                                            Text(
                                                text = label,
                                                fontSize = 13.sp,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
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

                    // Empty Filter State
                    if (filteredAnimes.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            val emptyMsg = when {
                                animes.isEmpty() -> "Henüz anime eklenmemiş."
                                effectiveFilter == "fav" -> "Henüz favori anime eklemedin. Kartlardaki ☆ simgesine dokunarak ekleyebilirsin."
                                else -> "Sonuç bulunamadı."
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp, horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = emptyMsg,
                                    color = MesColors.TextMuted,
                                    fontSize = 14.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        // Anime Poster Cards
                        items(filteredAnimes, key = { it.id }) { anime ->
                            val lastEpId = storageState.lastEpisodeId(anime.id)
                            val openIdx = lastEpId?.let { id ->
                                anime.episodes.indexOfFirst { it.id == id }.takeIf { it >= 0 }
                            } ?: 0
                            val watchedCount = storageState.watchedCount(anime)
                            AnimeGridCard(
                                anime = anime,
                                isFavorite = storageState.isFavorite(anime.id),
                                watchedCount = watchedCount,
                                onClick = { onOpenAnime(anime, openIdx) },
                                onToggleFavorite = { onToggleFavorite(anime.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    item: ContinueWatchingItem,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MesColors.Card,
        border = BorderStroke(1.dp, MesColors.Border),
        modifier = Modifier
            .width(220.dp)
            .clickable(onClick = onClick)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(MesColors.CardElevated)
            ) {
                if (item.anime.posterUrl.isNotEmpty()) {
                    AsyncImage(
                        model = item.anime.posterUrl,
                        contentDescription = item.anime.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.25f),
                                    Color.Black.copy(alpha = 0.72f)
                                )
                            )
                        )
                )

                // Play badge
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MesColors.Accent.copy(alpha = 0.9f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Devam et",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Remove button
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Kaldır",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }

                // Percent pill
                Surface(
                    color = Color.Black.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "%${item.progress.percent}",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                // Bottom progress bar
                LinearProgressIndicator(
                    progress = { item.progress.percent / 100f },
                    color = MesColors.Accent,
                    trackColor = MesColors.ProgressTrack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.BottomCenter)
                )
            }

            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                Text(
                    text = item.anime.title,
                    color = MesColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.episode.title,
                    color = MesColors.TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AnimeGridCard(
    anime: Anime,
    isFavorite: Boolean,
    watchedCount: Int,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val seasonsCount = anime.seasons.size
    val totalEps = anime.episodes.size
    val progressRatio = if (totalEps > 0) watchedCount.toFloat() / totalEps.toFloat() else 0f

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MesColors.Card,
        border = BorderStroke(1.dp, MesColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .background(MesColors.CardElevated)
            ) {
                if (anime.posterUrl.isNotEmpty()) {
                    AsyncImage(
                        model = anime.posterUrl,
                        contentDescription = anime.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Bottom scrim
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                            )
                        )
                )

                // Top-left badges (Score + TR)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    anime.score?.let { score ->
                        Surface(
                            color = Color.Black.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "★ ${"%.1f".format(score)}",
                                color = MesColors.Gold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (anime.hasTurkishSubtitle) {
                        Surface(
                            color = MesColors.Accent.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "TR",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Top-right favorite star
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable(onClick = onToggleFavorite),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Default.Star else Icons.Outlined.StarOutline,
                        contentDescription = if (isFavorite) "Favorilerden çıkar" else "Favorilere ekle",
                        tint = if (isFavorite) MesColors.Gold else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Bottom episode/season label
                val meta = buildString {
                    append("$totalEps Bölüm")
                    if (seasonsCount > 1) append(" · $seasonsCount Sezon")
                }
                Text(
                    text = meta,
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )

                if (watchedCount > 0) {
                    LinearProgressIndicator(
                        progress = { progressRatio.coerceIn(0f, 1f) },
                        color = if (watchedCount >= totalEps) MesColors.OkGreen else MesColors.Accent,
                        trackColor = MesColors.ProgressTrack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .align(Alignment.BottomCenter)
                    )
                }
            }

            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
                Text(
                    text = anime.title,
                    color = MesColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val subtitleLine = buildString {
                    append(anime.category)
                    anime.year?.let { append(" · $it") }
                }
                Text(
                    text = subtitleLine,
                    color = MesColors.TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
