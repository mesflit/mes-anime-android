package com.mesflit.mesanime.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

sealed interface CatalogResult {
    data class Success(val animes: List<Anime>) : CatalogResult
    data class Error(val message: String) : CatalogResult
}

class MesAnimeRepository(
    private val httpClient: OkHttpClient,
    private val cryptoManager: CryptoManager,
    private val depolarUrl: String = DEFAULT_DEPOLAR_URL
) {
    suspend fun loadCatalog(): CatalogResult = withContext(Dispatchers.IO) {
        val entries = try {
            val text = fetchText("$depolarUrl?t=${System.currentTimeMillis()}")
            DepolarParser.parseDepolarText(text)
        } catch (e: Exception) {
            return@withContext CatalogResult.Error(
                "Anime listesi yüklenemedi. İnternet bağlantını kontrol edip tekrar dene."
            )
        }

        if (entries.isEmpty()) {
            return@withContext CatalogResult.Success(emptyList())
        }

        val loaded = coroutineScope {
            entries.map { entry ->
                async {
                    loadEntry(entry)
                }
            }.awaitAll().filterNotNull()
        }

        val deduplicated = DepolarParser.deduplicateById(loaded)
        if (deduplicated.isEmpty()) {
            CatalogResult.Error("Animeler yüklenemedi. İnternet bağlantını kontrol edip tekrar dene.")
        } else {
            CatalogResult.Success(deduplicated)
        }
    }

    suspend fun getAesKey(forceRefresh: Boolean = false): ByteArray =
        cryptoManager.getAesKey(forceRefresh)

    private suspend fun loadEntry(entry: DepoEntry): Anime? = coroutineScope {
        val results = entry.repos.map { repoRef ->
            async {
                runCatching {
                    val raw = fetchText("${repoRef.rawBaseUrl}/mes.anime?t=${System.currentTimeMillis()}")
                    DepolarParser.parseMesAnimeJson(repoRef, raw)
                }.getOrNull()
            }
        }.awaitAll().filterNotNull()

        if (results.isEmpty()) return@coroutineScope null
        if (results.size == 1 && entry.forcedId.isEmpty()) {
            results.first()
        } else {
            DepolarParser.mergeAnimes(results, forcedId = entry.forcedId)
        }
    }

    private fun fetchText(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Cache-Control", "no-cache")
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}: $url")
            }
            return response.body?.string() ?: throw IOException("Boş yanıt: $url")
        }
    }

    companion object {
        const val DEFAULT_DEPOLAR_URL =
            "https://raw.githubusercontent.com/mesflit/mes-anime/master/data/depolar.txt"
        const val SHARE_BASE_URL = "https://mesflit.github.io/mes-anime/"
    }
}
