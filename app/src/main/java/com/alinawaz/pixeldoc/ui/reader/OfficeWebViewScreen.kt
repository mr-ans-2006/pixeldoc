package com.alinawaz.pixeldoc.ui.reader

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import com.alinawaz.pixeldoc.data.DocKind
import com.alinawaz.pixeldoc.data.OpenDoc
import com.alinawaz.pixeldoc.data.ReadingStateStore
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream

private const val ASSET_HOST = "appassets.androidplatform.net"

/**
 * Sandboxed Office engine: one offline-locked WebView.
 * - No network: blockNetworkLoads = true, no INTERNET permission in the app.
 * - Local JS libraries (jszip, docx-preview, xlsx.mini) are served from
 *   assets/ through WebViewAssetLoader — never from a CDN.
 * - The document bytes are streamed to the page through a virtual
 *   /doc/file path handled here, so nothing is copied to storage.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OfficeWebViewScreen(
    doc: OpenDoc,
    nightMode: NightMode,
    searchQuery: String,
    searchTrigger: Int,
    onSearchResult: (String) -> Unit,
    registerActions: (OfficeActions) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val store = remember { ReadingStateStore(context) }
    val scope = rememberCoroutineScope()

    val webView = remember(doc.stateKey) {
        val assetLoader = WebViewAssetLoader.Builder()
            .setDomain(ASSET_HOST)
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
            .addPathHandler("/doc/") { path ->
                if (path == "file") {
                    val mime = when (doc.kind) {
                        DocKind.DOCX -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                        DocKind.XLSX -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        DocKind.PPTX -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                        DocKind.CSV -> "text/csv"
                        else -> "application/octet-stream"
                    }
                    val stream = runCatching {
                        context.contentResolver.openInputStream(doc.uri)
                    }.getOrNull() ?: ByteArrayInputStream(ByteArray(0))
                    WebResourceResponse(mime, null, stream)
                } else null
            }
            .build()

        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.blockNetworkLoads = true
            settings.domStorageEnabled = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false

            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView,
                    request: WebResourceRequest
                ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)

                override fun onPageFinished(view: WebView, url: String) {
                    // Restore scroll + apply night filter after load.
                    scope.launch {
                        val saved = store.load(doc.stateKey)
                        if (saved.scrollY > 0) {
                            view.evaluateJavascript(
                                "window.__restoreScroll && window.__restoreScroll(${saved.scrollY});",
                                null
                            )
                        }
                        view.evaluateJavascript(
                            "window.__setNight && window.__setNight('${nightMode.name.lowercase()}');",
                            null
                        )
                    }
                }
            }

            val kindParam = when (doc.kind) {
                DocKind.DOCX -> "docx"
                DocKind.XLSX -> "xlsx"
                DocKind.PPTX -> "pptx"
                DocKind.CSV -> "csv"
                else -> "unknown"
            }
            loadUrl("https://$ASSET_HOST/assets/office.html?kind=$kindParam")
        }
    }

    // Save scroll position when leaving this tab / screen.
    DisposableEffect(doc.stateKey) {
        onDispose {
            webView.evaluateJavascript("window.scrollY") { value ->
                val y = value?.trim('"')?.toFloatOrNull()?.toInt() ?: 0
                if (y > 0) scope.launch { store.saveScroll(doc.stateKey, y) }
            }
            webView.stopLoading()
            webView.destroy()
        }
    }

    // Night filter independent of the app chrome theme.
    LaunchedEffect(nightMode) {
        webView.evaluateJavascript(
            "window.__setNight && window.__setNight('${nightMode.name.lowercase()}');",
            null
        )
    }

    // In-document search for Office formats.
    LaunchedEffect(searchTrigger) {
        if (searchTrigger == 0 || searchQuery.isBlank()) return@LaunchedEffect
        webView.findAllAsync(searchQuery)
        webView.setFindListener { _, numberOfMatches, isDoneCounting ->
            if (isDoneCounting) {
                onSearchResult(
                    if (numberOfMatches > 0) "$numberOfMatches match(es) found."
                    else "Not found in this document."
                )
            }
        }
    }

    LaunchedEffect(doc.stateKey) {
        registerActions(
            OfficeActions(
                copyAllText = { onDone ->
                    webView.evaluateJavascript(
                        "(function(){var t=document.body.innerText||'';return t;})()"
                    ) { value ->
                        val text = value
                            ?.removeSurrounding("\"")
                            ?.replace("\\n", "\n")
                            ?.replace("\\\"", "\"")
                            ?.replace("-\\n", "")
                            ?.trim()
                        onDone(text)
                    }
                }
            )
        )
    }

    AndroidView(factory = { webView }, modifier = modifier)
}

data class OfficeActions(
    val copyAllText: ((String?) -> Unit) -> Unit
)
