package com.mesflit.mesanime.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mesflit.mesanime.data.MesAnimeRepository
import com.mesflit.mesanime.ui.theme.MesColors

/**
 * Episode comments, shared with the mes-anime website: the same Giscus
 * (GitHub Discussions) thread, keyed by "animeId/episodeId".
 */
object GiscusConfig {
    const val REPO = "mesflit/mes-anime"
    const val REPO_ID = "R_kgDOV3yBRQ"
    const val CATEGORY = "General"
    const val CATEGORY_ID = "DIC_kwDOV3yBRc4DMzYd"

    /** Page origin the Giscus widget is hosted under (GitHub login returns here). */
    const val BASE_URL = MesAnimeRepository.SHARE_BASE_URL

    fun termFor(animeId: String, episodeId: String): String = "$animeId/$episodeId"

    private fun attr(value: String): String =
        value.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;")

    fun html(term: String): String = """
        <!DOCTYPE html>
        <html lang="tr">
        <head>
          <meta charset="utf-8">
          <meta name="viewport" content="width=device-width, initial-scale=1">
          <style>
            html, body { margin: 0; padding: 0; background: #0d1117; color: #c9d1d9; font-family: sans-serif; }
            .wrap { padding: 12px; }
          </style>
        </head>
        <body>
          <div class="wrap">
            <script src="https://giscus.app/client.js"
              data-repo="${attr(REPO)}"
              data-repo-id="${attr(REPO_ID)}"
              data-category="${attr(CATEGORY)}"
              data-category-id="${attr(CATEGORY_ID)}"
              data-mapping="specific"
              data-term="${attr(term)}"
              data-strict="0"
              data-reactions-enabled="1"
              data-emit-metadata="0"
              data-input-position="top"
              data-theme="dark_dimmed"
              data-lang="tr"
              crossorigin="anonymous"
              async></script>
          </div>
        </body>
        </html>
    """.trimIndent()

    /**
     * After GitHub login, Giscus sends the browser back to the page origin with a
     * `giscus` session parameter. Returns true for that redirect so the app can
     * reload its own comments page under that URL instead of opening the website.
     */
    fun isLoginReturn(url: Uri): Boolean {
        val base = Uri.parse(BASE_URL)
        return url.host == base.host &&
            (url.path ?: "").startsWith(base.path ?: "/") &&
            !url.getQueryParameter("giscus").isNullOrBlank()
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CommentsSheet(
    title: String,
    term: String,
    onDismiss: () -> Unit
) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    var loading by remember { mutableStateOf(true) }
    val html = remember(term) { GiscusConfig.html(term) }

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                stopLoading()
                destroy()
            }
            webView = null
        }
    }

    Dialog(
        onDismissRequest = {
            val wv = webView
            if (wv != null && wv.canGoBack()) wv.goBack() else onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MesColors.Background)
                .systemBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "💬 Bölüm Yorumları",
                        color = MesColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        text = title,
                        color = MesColors.TextMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Kapat",
                        tint = MesColors.TextPrimary
                    )
                }
            }
            Text(
                text = "Yorum yapmak için GitHub hesabınla giriş yap. Yorumlar web sitesiyle ortak.",
                color = MesColors.TextMuted,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
            )

            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            setBackgroundColor(android.graphics.Color.parseColor("#0d1117"))
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.setSupportMultipleWindows(false)
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                            var clearHistoryOnLoad = false
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView,
                                    request: WebResourceRequest
                                ): Boolean {
                                    if (!request.isForMainFrame) return false
                                    if (GiscusConfig.isLoginReturn(request.url)) {
                                        // Reload our own page under the return URL so Giscus
                                        // can read and store the login session.
                                        clearHistoryOnLoad = true
                                        view.loadDataWithBaseURL(
                                            request.url.toString(), html, "text/html", "utf-8", null
                                        )
                                        return true
                                    }
                                    return false
                                }

                                override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                    loading = true
                                }

                                override fun onPageFinished(view: WebView, url: String?) {
                                    loading = false
                                    if (clearHistoryOnLoad) {
                                        clearHistoryOnLoad = false
                                        view.clearHistory()
                                    }
                                }
                            }
                            loadDataWithBaseURL(GiscusConfig.BASE_URL, html, "text/html", "utf-8", null)
                            webView = this
                        }
                    }
                )
                if (loading) {
                    CircularProgressIndicator(
                        color = MesColors.Accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.align(Alignment.Center).size(32.dp)
                    )
                }
            }
        }
    }
}
