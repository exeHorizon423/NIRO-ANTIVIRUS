package com.niro.antivirus.data.storage

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import com.niro.antivirus.domain.model.ScanTarget
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream

/** A file chosen with the Storage Access Framework (or from a folder tree the user granted). */
class UriScanTarget(
    private val resolver: ContentResolver,
    val uri: Uri,
    override val displayName: String,
    override val sizeBytes: Long,
    override val mimeType: String?,
) : ScanTarget {
    override fun openStream(): InputStream =
        resolver.openInputStream(uri) ?: throw FileNotFoundException("Cannot open $displayName")

    companion object {
        /** Reads name, size and type of a picked document. Falls back to sensible defaults. */
        fun from(resolver: ContentResolver, uri: Uri): UriScanTarget {
            var name = uri.lastPathSegment ?: "file"
            var size = -1L
            runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val s = c.getColumnIndex(OpenableColumns.SIZE)
                        if (n >= 0 && !c.isNull(n)) name = c.getString(n)
                        if (s >= 0 && !c.isNull(s)) size = c.getLong(s)
                    }
                }
            }
            if (size < 0) {
                // Some providers do not report a size; measure it by reading the stream once.
                size = runCatching {
                    resolver.openInputStream(uri)?.use { input ->
                        var total = 0L
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val r = input.read(buf)
                            if (r < 0) break
                            total += r
                        }
                        total
                    } ?: -1L
                }.getOrDefault(-1L)
            }
            return UriScanTarget(resolver, uri, name, size, resolver.getType(uri))
        }
    }
}

/** A plain file reached through direct file access (Android 9 or "all files access"). */
class FileScanTarget(private val file: File, override val mimeType: String? = null) : ScanTarget {
    override val displayName: String get() = file.name
    override val sizeBytes: Long get() = file.length()
    override fun openStream(): InputStream = file.inputStream()
}
