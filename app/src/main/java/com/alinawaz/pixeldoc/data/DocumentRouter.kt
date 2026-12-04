package com.alinawaz.pixeldoc.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.security.MessageDigest

enum class DocKind { PDF, DOCX, XLSX, PPTX, CSV, UNKNOWN }

data class OpenDoc(
    val uri: Uri,
    val displayName: String,
    val kind: DocKind,
    /** Stable key for resume state: hash of URI + display name. */
    val stateKey: String
)

object DocumentRouter {

    private val MIME_TO_KIND = mapOf(
        "application/pdf" to DocKind.PDF,
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document" to DocKind.DOCX,
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" to DocKind.XLSX,
        "application/vnd.openxmlformats-officedocument.presentationml.presentation" to DocKind.PPTX,
        "text/csv" to DocKind.CSV,
        "text/comma-separated-values" to DocKind.CSV
    )

    private val EXT_TO_KIND = mapOf(
        "pdf" to DocKind.PDF,
        "docx" to DocKind.DOCX,
        "xlsx" to DocKind.XLSX,
        "xlsm" to DocKind.XLSX,
        "pptx" to DocKind.PPTX,
        "csv" to DocKind.CSV
    )

    /**
     * Route by MIME first, then by filename extension. Files shared from
     * WhatsApp/Telegram often arrive as application/octet-stream, so the
     * extension from OpenableColumns.DISPLAY_NAME is the deciding signal.
     */
    fun route(context: Context, uri: Uri): OpenDoc {
        val resolver = context.contentResolver
        val name = queryDisplayName(context, uri)
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "document"
        val mime = runCatching { resolver.getType(uri) }.getOrNull()
        val byMime = mime?.let { MIME_TO_KIND[it.lowercase()] }
        val ext = name.substringAfterLast('.', "").lowercase()
        val kind = byMime ?: EXT_TO_KIND[ext] ?: DocKind.UNKNOWN
        return OpenDoc(uri = uri, displayName = name, kind = kind, stateKey = stateKey(uri, name))
    }

    fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }

    fun stateKey(uri: Uri, displayName: String): String {
        val raw = uri.toString() + "|" + displayName
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    /** MIME types offered to the SAF picker. */
    val PICKER_MIMES = arrayOf(
        "application/pdf",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "text/csv",
        "text/comma-separated-values",
        "application/octet-stream"
    )
}
