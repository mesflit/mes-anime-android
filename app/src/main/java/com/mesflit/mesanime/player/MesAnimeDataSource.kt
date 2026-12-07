package com.mesflit.mesanime.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener

/**
 * Custom Media3 DataSource that intercepts:
 * 1. HLS AES-128 key requests ending in "enc.key" -> serves the 16-byte SHA-256 derived key from memory
 *    (when the provider returns null, the request falls through to upstream, e.g. the offline cache).
 * 2. Synthetic multivariant master playlist URIs ("mesanime://master/...") -> serves the in-memory #EXTM3U.
 *
 * All other requests (.m3u8 media playlists, .ts segments, .vtt subtitles) are delegated to the upstream HTTP DataSource.
 */
@OptIn(UnstableApi::class)
class MesAnimeDataSource(
    private val upstream: DataSource,
    private val aesKeyProvider: () -> ByteArray?,
    private val masterPlaylistProvider: (Uri) -> String?
) : DataSource {

    private var activeSource: DataSource? = null
    private val listeners = mutableListOf<TransferListener>()

    override fun addTransferListener(transferListener: TransferListener) {
        listeners.add(transferListener)
        upstream.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val uri = dataSpec.uri
        val memoryKey = if (isEncryptionKeyUri(uri)) aesKeyProvider() else null
        val delegate: DataSource = when {
            memoryKey != null -> {
                ByteArrayDataSource(memoryKey).also { ds ->
                    listeners.forEach { ds.addTransferListener(it) }
                }
            }
            uri.scheme == MasterPlaylistBuilder.SCHEME && uri.host == MasterPlaylistBuilder.HOST -> {
                val content = masterPlaylistProvider(uri)
                    ?: throw IllegalStateException("Master playlist bulunamadı: $uri")
                ByteArrayDataSource(content.toByteArray(Charsets.UTF_8)).also { ds ->
                    listeners.forEach { ds.addTransferListener(it) }
                }
            }
            else -> upstream
        }
        activeSource = delegate
        return delegate.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        return activeSource?.read(buffer, offset, length) ?: -1
    }

    override fun getUri(): Uri? = activeSource?.uri

    override fun getResponseHeaders(): Map<String, List<String>> =
        activeSource?.responseHeaders ?: emptyMap()

    override fun close() {
        try {
            activeSource?.close()
        } finally {
            activeSource = null
        }
    }

    class Factory(
        private val upstreamFactory: DataSource.Factory,
        private val aesKeyProvider: () -> ByteArray?,
        private val masterPlaylistProvider: (Uri) -> String?
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = MesAnimeDataSource(
            upstream = upstreamFactory.createDataSource(),
            aesKeyProvider = aesKeyProvider,
            masterPlaylistProvider = masterPlaylistProvider
        )
    }

    companion object {
        fun isEncryptionKeyUri(uri: Uri): Boolean {
            val path = uri.path ?: return false
            return path == "enc.key" || path.endsWith("/enc.key")
        }
    }
}
