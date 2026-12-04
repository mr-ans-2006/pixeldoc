package com.alinawaz.pixeldoc.ui.reader

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alinawaz.pixeldoc.data.OpenDoc
import com.alinawaz.pixeldoc.data.ReadingStateStore
import com.alinawaz.pixeldoc.ui.theme.JetBrainsMono
import com.alinawaz.pixeldoc.ui.theme.LocalRetro
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

enum class NightMode { OFF, INVERT, SEPIA }

fun nightColorFilter(mode: NightMode): ColorFilter? = when (mode) {
    NightMode.OFF -> null
    NightMode.INVERT -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
    NightMode.SEPIA -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                0.39f, 0.77f, 0.19f, 0f, 0f,
                0.35f, 0.69f, 0.17f, 0f, 0f,
                0.27f, 0.53f, 0.13f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
}

/**
 * Native PDF engine: PdfRenderer pages in a virtualized LazyColumn.
 * Only visible pages are rendered; bitmaps live in a small LruCache.
 * PdfRenderer is not thread-safe, so every render is synchronized.
 */
class PdfEngine(private val context: android.content.Context, private val uri: Uri) {
    private var fd: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null
    private val lock = Any()
    // ~24 MB of page bitmaps, sized in KB.
    private val cache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    var pageCount: Int = 0
        private set

    fun open(): Boolean = synchronized(lock) {
        runCatching {
            fd = context.contentResolver.openFileDescriptor(uri, "r")
            renderer = PdfRenderer(fd!!)
            pageCount = renderer!!.pageCount
            true
        }.getOrDefault(false)
    }

    fun renderPage(index: Int, targetWidth: Int): Bitmap? = synchronized(lock) {
        val r = renderer ?: return null
        if (index !in 0 until r.pageCount) return null
        val key = "$index@$targetWidth"
        cache.get(key)?.let { return it }
        return runCatching {
            r.openPage(index).use { page ->
                val w = max(64, targetWidth)
                val h = max(64, (page.height.toFloat() / page.width * w).toInt())
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(android.graphics.Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                cache.put(key, bmp)
                bmp
            }
        }.getOrNull()
    }

    /** High-res render of one page for PNG export. */
    fun renderPageHiRes(index: Int, targetWidth: Int = 1600): Bitmap? = synchronized(lock) {
        val r = renderer ?: return null
        if (index !in 0 until r.pageCount) return null
        return runCatching {
            r.openPage(index).use { page ->
                val h = max(64, (page.height.toFloat() / page.width * targetWidth).toInt())
                val bmp = Bitmap.createBitmap(targetWidth, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(android.graphics.Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            }
        }.getOrNull()
    }

    /**
     * Text extraction exists only on API 35+ (Mainline PDF APIs).
     * Called reflectively so the app still compiles/runs on SDK 34.
     * Returns null when unavailable.
     */
    fun pageText(index: Int): String? {
        if (Build.VERSION.SDK_INT < 35) return null
        return synchronized(lock) {
            val r = renderer ?: return null
            if (index !in 0 until r.pageCount) return null
            runCatching {
                r.openPage(index).use { page ->
                    val contents = page.javaClass.getMethod("getTextContents").invoke(page) as? List<*>
                        ?: return null
                    contents.joinToString("\n") { item ->
                        item?.javaClass?.getMethod("getText")?.invoke(item)?.toString() ?: ""
                    }
                }
            }.getOrNull()
        }
    }

    fun close() = synchronized(lock) {
        runCatching { renderer?.close() }
        runCatching { fd?.close() }
        renderer = null
        fd = null
        cache.evictAll()
    }
}

@Composable
fun PdfViewerScreen(
    doc: OpenDoc,
    nightMode: NightMode,
    searchQuery: String,
    searchTrigger: Int,
    onSearchResult: (String) -> Unit,
    onPageChanged: (Int) -> Unit,
    registerActions: (PdfActions) -> Unit
) {
    val context = LocalContext.current
    val store = remember { ReadingStateStore(context) }
    val scope = rememberCoroutineScope()
    val engine = remember(doc.stateKey) { PdfEngine(context, doc.uri) }
    var opened by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var currentPage by remember { mutableIntStateOf(0) }
    val listState = rememberLazyListState()

    DisposableEffect(doc.stateKey) {
        onDispose { engine.close() }
    }

    LaunchedEffect(doc.stateKey) {
        val ok = withContext(Dispatchers.IO) { engine.open() }
        if (!ok) {
            error = "Could not open this PDF."
        } else {
            val saved = store.load(doc.stateKey)
            zoom = saved.zoom.coerceIn(1f, 4f)
            val start = saved.page.coerceIn(0, max(0, engine.pageCount - 1))
            currentPage = start
            opened = true
            if (start > 0) listState.scrollToItem(start)
        }
    }

    // Track visible page + persist resume state.
    LaunchedEffect(listState, opened) {
        if (!opened) return@LaunchedEffect
        snapshotFlow { listState.firstVisibleItemIndex }.collect { page ->
            currentPage = page
            onPageChanged(page)
            store.savePage(doc.stateKey, page, zoom)
        }
    }

    // In-document search (API 35+ text; graceful message below that).
    LaunchedEffect(searchTrigger) {
        if (searchTrigger == 0 || searchQuery.isBlank() || !opened) return@LaunchedEffect
        val result = withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT < 35) {
                "PDF text search needs Android 15+ on this device."
            } else {
                var found = -1
                for (i in 0 until engine.pageCount) {
                    val text = engine.pageText(i) ?: continue
                    if (text.contains(searchQuery, ignoreCase = true)) { found = i; break }
                }
                if (found >= 0) {
                    scope.launch { listState.scrollToItem(found) }
                    "Found on page ${found + 1}."
                } else "Not found in this PDF."
            }
        }
        onSearchResult(result)
    }

    LaunchedEffect(opened) {
        if (opened) {
            registerActions(
                PdfActions(
                    exportCurrentPagePng = { onDone ->
                        scope.launch {
                            val file = withContext(Dispatchers.IO) {
                                val bmp = engine.renderPageHiRes(currentPage) ?: return@withContext null
                                val dir = File(context.cacheDir, "shared_pages").apply { mkdirs() }
                                val f = File(dir, "pixeldoc_page_${currentPage + 1}.png")
                                FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                                f
                            }
                            onDone(file)
                        }
                    },
                    copyCurrentPageText = { onDone ->
                        scope.launch {
                            val text = withContext(Dispatchers.IO) { engine.pageText(currentPage) }
                            onDone(text?.replace("-\n", "")?.replace("\n", " ")?.trim())
                        }
                    }
                )
            )
        }
    }

    if (error != null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(error!!, fontFamily = JetBrainsMono, fontSize = 14.sp)
        }
        return
    }
    if (!opened) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("[ LOADING... ]", fontFamily = JetBrainsMono, fontSize = 14.sp)
        }
        return
    }

    val transformState = rememberTransformableState { zoomChange, _, _ ->
        zoom = (zoom * zoomChange).coerceIn(1f, 4f)
    }
    val filter = nightColorFilter(nightMode)
    val retro = LocalRetro.current
    val scheme = MaterialTheme.colorScheme

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .transformable(transformState)
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = {
                        zoom = if (zoom > 1.5f) 1f else 2f
                    })
                }
        ) {
            items((0 until engine.pageCount).toList()) { index ->
                PdfPageImage(engine, index, zoom, filter)
            }
        }

        // Floating page scrubber pill: [ 84 / 200 ]
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 8.dp)
                .clip(CircleShape)
                .background(scheme.surface)
                .border(1.dp, retro.borderActive, CircleShape)
                .pointerInput(engine.pageCount) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val frac = (change.position.y / size.height).coerceIn(0f, 1f)
                        val target = min(engine.pageCount - 1, (frac * engine.pageCount).toInt())
                        scope.launch { listState.scrollToItem(max(0, target)) }
                    }
                }
                .padding(horizontal = 10.dp, vertical = 14.dp)
        ) {
            Text(
                text = "[ ${currentPage + 1} / ${engine.pageCount} ]",
                fontFamily = JetBrainsMono,
                fontSize = 12.sp,
                color = scheme.onSurface
            )
        }
    }
}

@Composable
private fun PdfPageImage(engine: PdfEngine, index: Int, zoom: Float, filter: ColorFilter?) {
    var bitmap by remember(index) { mutableStateOf<Bitmap?>(null) }
    // Render at 2x screen width so pinch-zoom stays crisp; cap at 2048px.
    val targetWidth = 1440
    LaunchedEffect(index) {
        bitmap = withContext(Dispatchers.IO) { engine.renderPage(index, targetWidth) }
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = "Page ${index + 1}",
            contentScale = ContentScale.FillWidth,
            colorFilter = filter,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .graphicsLayer(scaleX = zoom, scaleY = zoom)
        )
    } else {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            Text("[ PAGE ${index + 1} ]", fontFamily = JetBrainsMono, fontSize = 12.sp)
        }
    }
}

data class PdfActions(
    val exportCurrentPagePng: ((File?) -> Unit) -> Unit,
    val copyCurrentPageText: ((String?) -> Unit) -> Unit
)
