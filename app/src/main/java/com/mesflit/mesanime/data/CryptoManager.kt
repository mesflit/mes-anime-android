package com.mesflit.mesanime.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest

/**
 * Derives the 16-byte AES-128 key for HLS decryption: SHA-256(VIDEO_SECRET_KEY)[0..15].
 * Mirrors mes-anime/assets/js/sifre.js and mes-anime/araclar/ayar.py.
 */
class CryptoManager(
    private val httpClient: OkHttpClient,
    private val buildTimeSecret: String,
    private val siteUrl: String = DEFAULT_SITE_URL,
    private val cachedSecretProvider: () -> String? = { null },
    private val cachedSecretSaver: (String) -> Unit = {}
) {
    @Volatile
    private var cachedKeyBytes: ByteArray? = null

    suspend fun getAesKey(forceRefresh: Boolean = false): ByteArray {
        if (!forceRefresh) {
            cachedKeyBytes?.let { return it.copyOf() }
        }

        val secret = resolveSecret(forceRefresh)
        val keyBytes = deriveAesKey(secret)
        cachedKeyBytes = keyBytes
        return keyBytes.copyOf()
    }

    private suspend fun resolveSecret(forceRefresh: Boolean): String {
        val buildSecret = buildTimeSecret.trim()
        if (buildSecret.isNotEmpty() && buildSecret != PLACEHOLDER) {
            return buildSecret
        }

        if (!forceRefresh) {
            val saved = cachedSecretProvider()?.trim().orEmpty()
            if (saved.isNotEmpty() && saved != PLACEHOLDER) {
                return saved
            }
        }

        val fetched = fetchSecretFromLiveSite()
        if (fetched.isNotEmpty() && fetched != PLACEHOLDER) {
            cachedSecretSaver(fetched)
            return fetched
        }

        return cachedSecretProvider()?.trim().orEmpty()
    }

    private suspend fun fetchSecretFromLiveSite(): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(siteUrl)
            .header("Cache-Control", "no-cache")
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Anahtar sitesi okunamadı (HTTP ${response.code})")
            }
            val html = response.body?.string().orEmpty()
            extractSecretFromHtml(html)
                ?: throw IllegalStateException("Yayındaki sayfada video anahtarı bulunamadı")
        }
    }

    companion object {
        const val DEFAULT_SITE_URL = "https://mesflit.github.io/mes-anime/"
        private const val PLACEHOLDER = "__VIDEO_SECRET_KEY__"
        private val SECRET_REGEX = Regex("""const\s+SECRET_KEY\s*=\s*"([^"]*)"""")

        fun deriveAesKey(secret: String): ByteArray {
            val digest = MessageDigest.getInstance("SHA-256")
            return digest.digest(secret.toByteArray(Charsets.UTF_8)).copyOf(16)
        }

        fun extractSecretFromHtml(html: String): String? {
            val match = SECRET_REGEX.find(html) ?: return null
            val value = match.groupValues[1].trim()
            if (value.isEmpty() || value == PLACEHOLDER) return null
            return value
        }
    }
}
