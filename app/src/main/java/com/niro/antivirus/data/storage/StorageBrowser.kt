package com.niro.antivirus.data.storage

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import com.niro.antivirus.core.Formatters
import com.niro.antivirus.domain.model.ScanTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Where the browser currently is: a real directory, or a document inside a user-granted folder tree. */
sealed interface Location {
    data class FilePath(val path: String) : Location
    data class Tree(val tree: Uri, val docId: String) : Location
}

data class BrowserEntry(
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long,
    val mimeType: String?,
    val location: Location,
) {
    val extension: String get() = if (isDirectory) "" else Formatters.extension(name)
}

data class BrowserRoot(val label: String, val location: Location)

/** Lists folders and creates scan targets. Read-only: nothing is ever written, moved or deleted. */
class StorageBrowser(private val context: Context) {
    private val resolver = context.contentResolver

    /** All starting points currently available on this device. */
    fun roots(): List<BrowserRoot> {
        val out = mutableListOf<BrowserRoot>()
        if (StorageAccess.hasDirectAccess(context)) {
            val primary = Environment.getExternalStorageDirectory()
            out += BrowserRoot("Internal storage", Location.FilePath(primary.absolutePath))
            context.getExternalFilesDirs(null).orEmpty().filterNotNull().forEach { dir ->
                val root = dir.absolutePath.substringBefore("/Android/data")
                if (root != primary.absolutePath && File(root).exists()) {
                    out += BrowserRoot("SD card / USB (${File(root).name})", Location.FilePath(root))
                }
            }
        }
        StorageAccess.grantedTrees(context).forEach { tree ->
            val docId = DocumentsContract.getTreeDocumentId(tree)
            out += BrowserRoot(treeLabel(tree, docId), Location.Tree(tree, docId))
        }
        return out
    }

    suspend fun list(location: Location): List<BrowserEntry> = withContext(Dispatchers.IO) {
        when (location) {
            is Location.FilePath -> listFiles(location.path)
            is Location.Tree -> listTree(location.tree, location.docId)
        }
    }

    fun toTarget(entry: BrowserEntry): ScanTarget = when (val l = entry.location) {
        is Location.FilePath -> FileScanTarget(File(l.path), entry.mimeType)
        is Location.Tree -> UriScanTarget(
            resolver,
            DocumentsContract.buildDocumentUriUsingTree(l.tree, l.docId),
            entry.name,
            entry.size,
            entry.mimeType,
        )
    }

    private fun listFiles(path: String): List<BrowserEntry> {
        val children = File(path).listFiles()
            ?: throw IOException("Android does not allow this app to list this folder.")
        return children.map { f ->
            BrowserEntry(
                name = f.name,
                isDirectory = f.isDirectory,
                size = if (f.isDirectory) -1 else f.length(),
                lastModified = f.lastModified(),
                mimeType = guessMime(f.name),
                location = Location.FilePath(f.absolutePath),
            )
        }
    }

    private fun listTree(tree: Uri, docId: String): List<BrowserEntry> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        val out = mutableListOf<BrowserEntry>()
        val cursor = resolver.query(childrenUri, projection, null, null, null)
            ?: throw IOException("This folder could not be opened.")
        cursor.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0) ?: continue
                val name = c.getString(1) ?: id
                val mime = c.getString(2)
                val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                out += BrowserEntry(
                    name = name,
                    isDirectory = isDir,
                    size = if (isDir || c.isNull(3)) -1 else c.getLong(3),
                    lastModified = if (c.isNull(4)) 0 else c.getLong(4),
                    mimeType = mime.takeIf { !isDir },
                    location = Location.Tree(tree, id),
                )
            }
        }
        return out
    }

    private fun treeLabel(tree: Uri, docId: String): String {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(tree, docId)
        return runCatching {
            resolver.query(docUri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: docId.substringAfter(':').ifEmpty { "Folder" }
    }

    private fun guessMime(name: String): String? =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(Formatters.extension(name))
}
