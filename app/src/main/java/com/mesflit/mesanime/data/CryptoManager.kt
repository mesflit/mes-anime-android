package com.mesflit.mesanime.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneOffset
import java.util.Base64
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** The site's daily lock: the video secret encrypted with that day's password. */
@Serializable
data class SiteLock(val v: Int, val tur: Int, val kayitlar: List<LockEntry>)

@Serializable
data class LockEntry(val gun: String, val tuz: String, val iv: String, val veri: String)

/** What is remembered after a correct password: that day's derived key, never the password. */
data class LockSession(val gun: String, val tuz: String, val kek: String)

class PasswordRequiredException : IllegalStateException("Günün şifresi gerekli")
class WrongPasswordException : IllegalStateException("Şifre yanlış")

/**
 * Resolves the 16-byte AES-128 key for HLS decryption: SHA-256(VIDEO_SECRET_KEY)[0..15].
 *
 * The site no longer publishes VIDEO_SECRET_KEY. It publishes it locked with the day's password
 * (mes-anime/araclar/kilit.py, assets/js/sifre.js):
 *   kek = PBKDF2-SHA256(password, salt, tur) -> AES-256-GCM(secret, aad = "mes-anime/kilit/v1/<day>")
 * <day> is the Turkish date (UTC+3). After a correct password, that day's kek is kept until the
 * day changes, like the web site. Nothing here may change without changing the site too.
 */
class CryptoManager(
    private val httpClient: OkHttpClient,
    private val siteUrl: String = DEFAULT_SITE_URL,
    private val sessionProvider: () -> LockSession? = { null },
    private val sessionSaver: (LockSession) -> Unit = {},
    private val sessionClearer: () -> Unit = {},
    private val clock: () -> Long = System::currentTimeMillis
) {
    @Volatile
    private var cachedKeyBytes: ByteArray? = null

    @Volatile
    private var cachedDay: String? = null

    /** True when a key is held in memory but belongs to a previous day. */
    fun isExpired(): Boolean = cachedDay != null && cachedDay != trDay(clock())

    /** Returns the key using the saved session; throws [PasswordRequiredException] if there is none. */
    suspend fun getAesKey(forceRefresh: Boolean = false): ByteArray {
        val today = trDay(clock())
        if (!forceRefresh && cachedDay == today) {
            cachedKeyBytes?.let { return it.copyOf() }
        }
        clearMemory()
        val session = sessionProvider()
        if (session == null || session.gun != today) {
            if (session != null) sessionClearer()
            throw PasswordRequiredException()
        }
        val lock = fetchLock()
        val entry = lock.kayitlar.firstOrNull { it.gun == session.gun && it.tuz == session.tuz }
        val secret = entry?.let { decryptEntry(it, decodeB64(session.kek)) }
        if (secret == null) {
            sessionClearer()
            throw PasswordRequiredException()
        }
        return remember(secret, today)
    }

    /** Opens the lock with the day's password; throws [WrongPasswordException] if it is wrong. */
    suspend fun unlock(password: String): ByteArray {
        val lock = fetchLock()
        val today = trDay(clock())
        val opened = withContext(Dispatchers.Default) { unlockWithPassword(lock, password, today) }
            ?: throw WrongPasswordException()
        if (opened.entry.gun == today) {
            sessionSaver(LockSession(opened.entry.gun, opened.entry.tuz, encodeB64(opened.kek)))
        }
        return remember(opened.secret, today)
    }

    /** Forgets the key and the saved session: the password is asked again. */
    fun lock() {
        clearMemory()
        sessionClearer()
    }

    private fun remember(secret: String, today: String): ByteArray {
        val keyBytes = deriveAesKey(secret)
        cachedKeyBytes = keyBytes
        cachedDay = today
        return keyBytes.copyOf()
    }

    private fun clearMemory() {
        cachedKeyBytes?.fill(0)
        cachedKeyBytes = null
        cachedDay = null
    }

    private suspend fun fetchLock(): SiteLock = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(siteUrl)
            .header("Cache-Control", "no-cache")
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Site okunamadı (HTTP ${response.code})")
            }
            parseLockFromHtml(response.body?.string().orEmpty())
                ?: throw IllegalStateException("Sitede kilit bulunamadı")
        }
    }

    class Opened(val entry: LockEntry, val kek: ByteArray, val secret: String)

    companion object {
        const val DEFAULT_SITE_URL = "https://mesflit.github.io/mes-anime/"
        private const val PLACEHOLDER = "__SITE_KILIDI__"
        private const val AAD_PREFIX = "mes-anime/kilit/v1/"
        private const val MIN_ITERATIONS = 100_000
        private val TR_OFFSET: ZoneOffset = ZoneOffset.ofHours(3)
        private val LOCK_REGEX = Regex(
            """<script id="kilit" type="application/json">\s*(.*?)\s*</script>""",
            RegexOption.DOT_MATCHES_ALL
        )
        private val json = Json { ignoreUnknownKeys = true }

        fun deriveAesKey(secret: String): ByteArray {
            val digest = MessageDigest.getInstance("SHA-256")
            return digest.digest(secret.toByteArray(Charsets.UTF_8)).copyOf(16)
        }

        /** Turkish date (UTC+3) as yyyy-MM-dd, same as the site. */
        fun trDay(epochMillis: Long): String =
            Instant.ofEpochMilli(epochMillis).atOffset(TR_OFFSET).toLocalDate().toString()

        /** Case, spaces and dashes are ignored, same as the site. */
        fun normalizePassword(password: String): String =
            password.replace(Regex("""[\s-]"""), "").uppercase(Locale.ROOT)

        fun parseLockFromHtml(html: String): SiteLock? {
            val raw = LOCK_REGEX.find(html)?.groupValues?.get(1)?.trim() ?: return null
            if (raw.isEmpty() || raw == PLACEHOLDER) return null
            val lock = runCatching { json.decodeFromString<SiteLock>(raw) }.getOrNull() ?: return null
            if (lock.v != 1 || lock.tur < MIN_ITERATIONS || lock.kayitlar.isEmpty()) return null
            return lock
        }

        fun deriveKek(password: String, saltB64: String, iterations: Int): ByteArray {
            val chars = normalizePassword(password).toCharArray()
            val spec = PBEKeySpec(chars, decodeB64(saltB64), iterations, 256)
            try {
                return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
                chars.fill('\u0000')
            }
        }

        /** Decrypts one day's entry; null if the key is wrong (GCM tag mismatch). */
        fun decryptEntry(entry: LockEntry, kek: ByteArray): String? = try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(kek, "AES"), GCMParameterSpec(128, decodeB64(entry.iv)))
            cipher.updateAAD((AAD_PREFIX + entry.gun).toByteArray(Charsets.UTF_8))
            String(cipher.doFinal(decodeB64(entry.veri)), Charsets.UTF_8)
        } catch (e: GeneralSecurityException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }

        /** Tries today's entry first, then the others (late nightly deploy / clock skew). */
        fun unlockWithPassword(lock: SiteLock, password: String, today: String): Opened? {
            if (normalizePassword(password).isEmpty()) return null
            val ordered = lock.kayitlar.sortedByDescending { it.gun == today }
            for (entry in ordered) {
                val kek = deriveKek(password, entry.tuz, lock.tur)
                val secret = decryptEntry(entry, kek)
                if (secret != null) return Opened(entry, kek, secret)
            }
            return null
        }

        private fun decodeB64(s: String): ByteArray = Base64.getDecoder().decode(s)
        private fun encodeB64(b: ByteArray): String = Base64.getEncoder().encodeToString(b)
    }
}
