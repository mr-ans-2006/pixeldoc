package com.alinawaz.pixeldoc

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.alinawaz.pixeldoc.data.DocKind
import com.alinawaz.pixeldoc.data.DocumentRouter
import com.alinawaz.pixeldoc.data.OpenDoc
import com.alinawaz.pixeldoc.ui.reader.NightMode
import com.alinawaz.pixeldoc.ui.reader.OfficeActions
import com.alinawaz.pixeldoc.ui.reader.OfficeWebViewScreen
import com.alinawaz.pixeldoc.ui.reader.PdfActions
import com.alinawaz.pixeldoc.ui.reader.PdfViewerScreen
import com.alinawaz.pixeldoc.ui.theme.BracketButton
import com.alinawaz.pixeldoc.ui.theme.DocTab
import com.alinawaz.pixeldoc.ui.theme.JetBrainsMono
import com.alinawaz.pixeldoc.ui.theme.LocalRetro
import com.alinawaz.pixeldoc.ui.theme.PixelDocTheme
import com.alinawaz.pixeldoc.ui.theme.PressStart
import com.alinawaz.pixeldoc.ui.theme.RetroDivider
import com.alinawaz.pixeldoc.ui.theme.SystemAlertBox
import com.alinawaz.pixeldoc.ui.theme.TickRuler
import com.alinawaz.pixeldoc.ui.theme.Vt323
import com.alinawaz.pixeldoc.ui.theme.WindowTitleBar

class MainActivity : ComponentActivity() {

    // Observed by the composition; onNewIntent updates it without
    // recreating the UI, so open tabs survive opening another file.
    private val incomingUri = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incomingUri.value = intent?.data
        setContent {
            PixelDocApp(
                initialUri = incomingUri.value,
                onUriConsumed = { incomingUri.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingUri.value = intent.data
    }
}

@Composable
private fun PixelDocApp(initialUri: Uri?, onUriConsumed: () -> Unit) {
    val context = LocalContext.current
    var darkChrome by remember { mutableStateOf(false) }

    PixelDocTheme(darkChrome = darkChrome) {
        val scheme = MaterialTheme.colorScheme
        val retro = LocalRetro.current

        val tabs = remember { mutableStateListOf<OpenDoc>() }
        var activeIndex by remember { mutableIntStateOf(-1) }
        var nightMode by remember { mutableStateOf(NightMode.OFF) }
        var showSearch by remember { mutableStateOf(false) }
        var searchQuery by remember { mutableStateOf("") }
        var searchTrigger by remember { mutableIntStateOf(0) }
        var statusLine by remember { mutableStateOf<String?>(null) }
        var showAbout by remember { mutableStateOf(false) }
        var pdfActions by remember { mutableStateOf<PdfActions?>(null) }
        var officeActions by remember { mutableStateOf<OfficeActions?>(null) }

        fun openUri(uri: Uri) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val doc = DocumentRouter.route(context, uri)
            if (doc.kind == DocKind.UNKNOWN) {
                statusLine = "Unsupported file: ${doc.displayName}"
                return
            }
            val existing = tabs.indexOfFirst { it.stateKey == doc.stateKey }
            if (existing >= 0) {
                activeIndex = existing
            } else {
                tabs.add(doc)
                activeIndex = tabs.lastIndex
            }
            statusLine = null
        }

        val picker = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri -> if (uri != null) openUri(uri) }

        androidx.compose.runtime.LaunchedEffect(initialUri) {
            if (initialUri != null) {
                openUri(initialUri)
                onUriConsumed()
            }
        }

        val activeDoc = tabs.getOrNull(activeIndex)

        Column(
            Modifier
                .fillMaxSize()
                .background(scheme.background)
        ) {
            // Header
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PIXELDOC",
                    fontFamily = PressStart,
                    fontSize = 13.sp,
                    color = scheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                BracketButton("OPEN", onClick = { picker.launch(DocumentRouter.PICKER_MIMES) })
                Spacer(Modifier.width(4.dp))
                BracketButton("SEARCH", onClick = { showSearch = !showSearch }, active = showSearch)
                Spacer(Modifier.width(4.dp))
                BracketButton(
                    label = when (nightMode) {
                        NightMode.OFF -> "NIGHT"
                        NightMode.INVERT -> "INVERT"
                        NightMode.SEPIA -> "SEPIA"
                    },
                    onClick = {
                        nightMode = when (nightMode) {
                            NightMode.OFF -> NightMode.INVERT
                            NightMode.INVERT -> NightMode.SEPIA
                            NightMode.SEPIA -> NightMode.OFF
                        }
                    },
                    active = nightMode != NightMode.OFF
                )
                Spacer(Modifier.width(4.dp))
                BracketButton("THEME", onClick = { darkChrome = !darkChrome }, active = darkChrome)
                Spacer(Modifier.width(4.dp))
                BracketButton("ABOUT", onClick = { showAbout = true })
            }
            TickRuler(Modifier.fillMaxWidth().height(8.dp))
            RetroDivider()

            // Search bar
            if (showSearch) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .weight(1f)
                            .border(1.dp, retro.borderActive)
                            .background(scheme.surface)
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                "[ Search text... ]",
                                fontFamily = JetBrainsMono,
                                fontSize = 13.sp,
                                color = scheme.onSurfaceVariant
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = JetBrainsMono,
                                fontSize = 13.sp,
                                color = scheme.onSurface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    BracketButton("FIND", onClick = { searchTrigger++ })
                }
                RetroDivider()
            }

            // Tab strip
            if (tabs.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEachIndexed { index, doc ->
                        DocTab(
                            label = doc.displayName,
                            active = index == activeIndex,
                            onClick = { activeIndex = index },
                            onClose = {
                                tabs.removeAt(index)
                                if (activeIndex >= tabs.size) activeIndex = tabs.lastIndex
                                if (tabs.isEmpty()) activeIndex = -1
                            }
                        )
                    }
                }
                RetroDivider()
            }

            // Reader area (only the active tab is composed; inactive tabs
            // keep only their saved page/scroll state, never bitmaps).
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    activeDoc == null -> EmptyState(onOpen = { picker.launch(DocumentRouter.PICKER_MIMES) })
                    activeDoc.kind == DocKind.PDF -> PdfViewerScreen(
                        doc = activeDoc,
                        nightMode = nightMode,
                        searchQuery = searchQuery,
                        searchTrigger = searchTrigger,
                        onSearchResult = { statusLine = it },
                        onPageChanged = { },
                        registerActions = { pdfActions = it }
                    )
                    else -> OfficeWebViewScreen(
                        doc = activeDoc,
                        nightMode = nightMode,
                        searchQuery = searchQuery,
                        searchTrigger = searchTrigger,
                        onSearchResult = { statusLine = it },
                        registerActions = { officeActions = it },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (showAbout) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(scheme.background.copy(alpha = 0.85f))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        SystemAlertBox(
                            title = "System Alert // Privacy",
                            body = "0 PERMISSIONS | 0 NETWORK CALLS | 100% OFFLINE\n\n" +
                                "PixelDoc asks for no permissions at all. Files open " +
                                "only through the system picker or when another app " +
                                "hands a file to PixelDoc. Nothing leaves this phone.\n\n" +
                                "Formats: PDF, DOCX, XLSX/CSV, PPTX (view-only).",
                            onClose = { showAbout = false }
                        )
                    }
                }
            }

            // Status line
            if (statusLine != null) {
                RetroDivider()
                Text(
                    text = statusLine!!,
                    fontFamily = JetBrainsMono,
                    fontSize = 12.sp,
                    color = scheme.onBackground,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }

            // Strip & Share bar
            if (activeDoc != null) {
                RetroDivider()
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activeDoc.kind.name,
                        fontFamily = Vt323,
                        fontSize = 20.sp,
                        color = scheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    BracketButton("COPY TEXT", onClick = {
                        val done: (String?) -> Unit = { text ->
                            if (text.isNullOrBlank()) {
                                statusLine = "No text available to copy here."
                            } else {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("PixelDoc", text))
                                statusLine = "Clean text copied."
                            }
                        }
                        if (activeDoc.kind == DocKind.PDF) pdfActions?.copyCurrentPageText(done)
                        else officeActions?.copyAllText(done)
                    })
                    Spacer(Modifier.width(4.dp))
                    BracketButton(
                        label = "SHARE PAGE",
                        enabled = activeDoc.kind == DocKind.PDF,
                        onClick = {
                            pdfActions?.exportCurrentPagePng { file ->
                                if (file == null) {
                                    statusLine = "Page export failed."
                                } else {
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "com.alinawaz.pixeldoc.fileprovider",
                                        file
                                    )
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/png"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(share, "Share page"))
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyState(onOpen: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TickRuler(Modifier.fillMaxWidth().height(12.dp))
        Spacer(Modifier.height(32.dp))
        Text(
            text = "NO DOCUMENT OPEN",
            fontFamily = PressStart,
            fontSize = 14.sp,
            color = scheme.onBackground
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "PDF  |  DOCX  |  XLSX/CSV  |  PPTX\n0 PERMISSIONS | 0 NETWORK | OFFLINE",
            fontFamily = JetBrainsMono,
            fontSize = 13.sp,
            color = scheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        BracketButton("OPEN FILE", onClick = onOpen, active = true)
        Spacer(Modifier.height(32.dp))
        TickRuler(Modifier.fillMaxWidth().height(12.dp))
    }
}
