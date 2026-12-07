package com.mesflit.mesanime.download

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.Requirements
import com.mesflit.mesanime.BuildConfig
import com.mesflit.mesanime.data.Anime
import com.mesflit.mesanime.data.CryptoManager
import com.mesflit.mesanime.data.Episode
import com.mesflit.mesanime.data.QualityVariant
import com.mesflit.mesanime.player.MesAnimeDataSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * App-wide offline download module built on Media3's DownloadManager.
 *
 * Encrypted HLS segments are stored as-is in a [SimpleCache]; the AES-128 key is served from
 * memory (never fetched from the network during downloads), so a wrong key is never persisted.
 * Subtitles (WebVTT) are saved as plain files next to the cache.
 */
@OptIn(UnstableApi::class)
class MesDownloads private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _items = MutableStateFlow<List<DownloadItem>>(emptyList())
    val items: StateFlow<List<DownloadItem>> = _items.asStateFlow()

    private val _wifiOnly = MutableStateFlow(prefs.getBoolean(KEY_WIFI_ONLY, false))
    val wifiOnly: StateFlow<Boolean> = _wifiOnly.asStateFlow()

    private val _usedBytes = MutableStateFlow(0L)
    val usedBytes: StateFlow<Long> = _usedBytes.asStateFlow()

    private var progressJob: Job? = null

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val rootDir = File(appContext.getExternalFilesDir(null) ?: appContext.filesDir, "downloads")
    private val subtitleDir = File(rootDir, "subs")
    private val databaseProvider = StandaloneDatabaseProvider(appContext)
    private val cache = SimpleCache(File(rootDir, "media"), NoOpCacheEvictor(), databaseProvider)

    /** AES key for downloads; updated by the ViewModel whenever a key is resolved. */
    @Volatile
    var aesKey: ByteArray? = seedAesKey()

    private val downloadUpstreamFactory: DataSource.Factory = MesAnimeDataSource.Factory(
        upstreamFactory = DefaultDataSource.Factory(appContext, httpFactory(httpClient)),
        aesKeyProvider = { aesKey?.copyOf() ?: throw IOException("Video anahtarı henüz hazır değil") },
        masterPlaylistProvider = { null }
    )

    val downloadManager: DownloadManager = DownloadManager(
        appContext,
        databaseProvider,
        cache,
        downloadUpstreamFactory,
        Executors.newFixedThreadPool(3)
    ).apply {
        maxParallelDownloads = 2
        minRetryCount = 3
        addListener(object : DownloadManager.Listener {
            override fun onInitialized(downloadManager: DownloadManager) = refresh()
            override fun onDownloadChanged(
                downloadManager: DownloadManager,
                download: Download,
                finalException: Exception?
            ) = refresh()
            override fun onDownloadRemoved(downloadManager: DownloadManager, download: Download) {
                deleteSubtitles(download.request.id)
                refresh()
            }
            override fun onDownloadsPausedChanged(downloadManager: DownloadManager, downloadsPaused: Boolean) = refresh()
            override fun onRequirementsStateChanged(
                downloadManager: DownloadManager,
                requirements: Requirements,
                notMetRequirements: Int
            ) = refresh()
        })
    }

    init {
        // Set after construction: the setter may notify listeners synchronously.
        downloadManager.requirements = requirementsFor(_wifiOnly.value)
        refresh()
    }

    /** Data source for playback: reads downloaded data from the cache, streams the rest. */
    fun playbackDataSourceFactory(
        client: OkHttpClient,
        aesKeyProvider: () -> ByteArray?,
        masterPlaylistProvider: (Uri) -> String?
    ): DataSource.Factory {
        val cacheFactory = CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(DefaultDataSource.Factory(appContext, httpFactory(client)))
            .setCacheWriteDataSinkFactory(null) // streaming never fills the download cache
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        return MesAnimeDataSource.Factory(cacheFactory, aesKeyProvider, masterPlaylistProvider)
    }

    fun completedMeta(animeId: String, episodeId: String): DownloadMeta? =
        _items.value.firstOrNull { it.id == DownloadMeta.idFor(animeId, episodeId) && it.isCompleted }?.meta

    fun itemFor(animeId: String, episodeId: String): DownloadItem? =
        _items.value.firstOrNull { it.id == DownloadMeta.idFor(animeId, episodeId) }

    /** Saves subtitles and queues the HLS download. */
    suspend fun enqueue(anime: Anime, episode: Episode, quality: QualityVariant): Result<Unit> = runCatching {
        if (aesKey == null) throw IllegalStateException("Video anahtarı alınamadı. İnternet bağlantını kontrol et.")
        val id = DownloadMeta.idFor(anime.id, episode.id)
        val subs = withContext(Dispatchers.IO) { downloadSubtitles(id, episode) }
        val meta = DownloadMeta(
            animeId = anime.id,
            animeTitle = anime.title,
            category = anime.category,
            posterUrl = anime.posterUrl,
            episodeId = episode.id,
            episodeTitle = episode.title,
            episodeOrder = anime.episodes.indexOfFirst { it.id == episode.id }.coerceAtLeast(0),
            qualityLabel = quality.heightPx.takeIf { it > 0 }?.let { "${it}p" } ?: quality.name,
            mediaUri = quality.m3u8Url,
            subtitles = subs
        )
        val request = DownloadRequest.Builder(id, Uri.parse(quality.m3u8Url))
            .setMimeType(MimeTypes.APPLICATION_M3U8)
            .setData(meta.toBytes())
            .build()
        DownloadService.sendAddDownload(appContext, MesDownloadService::class.java, request, false)
    }

    fun pause(id: String) =
        DownloadService.sendSetStopReason(appContext, MesDownloadService::class.java, id, STOP_REASON_USER, false)

    fun resume(id: String) =
        DownloadService.sendSetStopReason(appContext, MesDownloadService::class.java, id, Download.STOP_REASON_NONE, false)

    fun retry(id: String) {
        val download = downloadManager.downloadIndex.getDownload(id) ?: return
        DownloadService.sendAddDownload(appContext, MesDownloadService::class.java, download.request, false)
    }

    fun remove(id: String) =
        DownloadService.sendRemoveDownload(appContext, MesDownloadService::class.java, id, false)

    fun removeAll() =
        DownloadService.sendRemoveAllDownloads(appContext, MesDownloadService::class.java, false)

    fun setWifiOnly(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_WIFI_ONLY, enabled).apply()
        _wifiOnly.value = enabled
        DownloadService.sendSetRequirements(
            appContext, MesDownloadService::class.java, requirementsFor(enabled), false
        )
    }

    private fun refresh() {
        val manager = downloadManager
        val notMet = manager.notMetRequirements
        val current = manager.currentDownloads.associateBy { it.request.id }
        val all = mutableListOf<Download>()
        runCatching {
            manager.downloadIndex.getDownloads().use { cursor ->
                while (cursor.moveToNext()) all += cursor.download
            }
        }
        val list = all.mapNotNull { stored ->
            val d = current[stored.request.id] ?: stored
            val meta = DownloadMeta.fromBytes(d.request.data) ?: return@mapNotNull null
            DownloadItem(
                id = d.request.id,
                meta = meta,
                status = statusOf(d, notMet, manager.downloadsPaused),
                percent = if (d.state == Download.STATE_COMPLETED) 100f else d.percentDownloaded,
                bytesDownloaded = d.bytesDownloaded,
                updatedAt = d.updateTimeMs
            )
        }.sortedWith(compareBy<DownloadItem>({ it.meta.animeTitle.lowercase() }, { it.meta.episodeOrder }))
        _items.value = list
        _usedBytes.value = runCatching { cache.cacheSpace }.getOrDefault(0L) + subtitleDir.walkBottomUp()
            .filter { it.isFile }.sumOf { it.length() }

        if (list.any { it.status == DownloadStatus.DOWNLOADING }) startProgressTicker() else stopProgressTicker()
    }

    private fun startProgressTicker() {
        if (progressJob?.isActive == true) return
        progressJob = scope.launch {
            while (isActive) {
                delay(1_000)
                refresh()
            }
        }
    }

    private fun stopProgressTicker() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun downloadSubtitles(id: String, episode: Episode): List<OfflineSubtitle> {
        if (episode.subtitles.isEmpty()) return emptyList()
        val dir = File(subtitleDir, safeName(id)).apply { mkdirs() }
        return episode.subtitles.mapNotNull { sub ->
            runCatching {
                val file = File(dir, "${safeName(sub.lang)}.vtt")
                val request = Request.Builder().url(sub.url).header("User-Agent", USER_AGENT).build()
                httpClient.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                    val body = resp.body ?: throw IOException("Boş altyazı")
                    file.outputStream().use { out -> body.byteStream().copyTo(out) }
                }
                OfflineSubtitle(sub.lang, sub.label, file.absolutePath)
            }.getOrNull()
        }
    }

    private fun deleteSubtitles(id: String) {
        File(subtitleDir, safeName(id)).deleteRecursively()
    }

    private fun seedAesKey(): ByteArray? {
        val build = BuildConfig.VIDEO_SECRET_KEY.trim()
        val secret = build.takeIf { it.isNotEmpty() && it != "__VIDEO_SECRET_KEY__" }
            ?: appContext.getSharedPreferences("mes_anime_internal", Context.MODE_PRIVATE)
                .getString("cached_video_secret", null)?.trim()?.takeIf { it.isNotEmpty() }
            ?: return null
        return CryptoManager.deriveAesKey(secret)
    }

    companion object {
        const val USER_AGENT = "MesAnime-Android/1.0"
        const val STOP_REASON_USER = 1
        private const val PREFS_NAME = "mes_anime_downloads"
        private const val KEY_WIFI_ONLY = "wifi_only"

        @Volatile
        private var instance: MesDownloads? = null

        fun get(context: Context): MesDownloads =
            instance ?: synchronized(this) {
                instance ?: MesDownloads(context).also { instance = it }
            }

        private fun httpFactory(client: OkHttpClient): OkHttpDataSource.Factory =
            OkHttpDataSource.Factory(client).setUserAgent(USER_AGENT)

        private fun requirementsFor(wifiOnly: Boolean): Requirements =
            Requirements(if (wifiOnly) Requirements.NETWORK_UNMETERED else Requirements.NETWORK)

        private fun safeName(raw: String): String = raw.replace(Regex("[^A-Za-z0-9._-]"), "_")

        internal fun statusOf(d: Download, notMetRequirements: Int, paused: Boolean): DownloadStatus = when (d.state) {
            Download.STATE_COMPLETED -> DownloadStatus.COMPLETED
            Download.STATE_FAILED -> DownloadStatus.FAILED
            Download.STATE_REMOVING -> DownloadStatus.REMOVING
            Download.STATE_STOPPED -> DownloadStatus.PAUSED
            Download.STATE_DOWNLOADING -> DownloadStatus.DOWNLOADING
            else -> when {
                paused -> DownloadStatus.PAUSED
                notMetRequirements != 0 -> DownloadStatus.WAITING_NETWORK
                else -> DownloadStatus.QUEUED
            }
        }
    }
}
