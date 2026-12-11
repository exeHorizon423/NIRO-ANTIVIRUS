package com.niro.antivirus.data.storage

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Android-version aware storage access helper.
 *
 * - Android 9 and below: runtime `READ_EXTERNAL_STORAGE` gives direct (read-only) file access.
 * - Android 10: scoped storage is enforced and `requestLegacyExternalStorage` is not available to apps that
 *   target a newer SDK, so broad browsing is done through folders the user grants with the Storage Access Framework.
 * - Android 11+: "All files access" (`MANAGE_EXTERNAL_STORAGE`) enables direct browsing; folder grants stay available.
 *
 * In every case the system file picker keeps working without any special access.
 */
object StorageAccess {
    enum class Mode { LEGACY_PERMISSION, SCOPED_FOLDERS, ALL_FILES }

    fun mode(): Mode = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> Mode.ALL_FILES
        Build.VERSION.SDK_INT == Build.VERSION_CODES.Q -> Mode.SCOPED_FOLDERS
        else -> Mode.LEGACY_PERMISSION
    }

    /** True when the app can browse shared storage with plain file APIs. */
    fun hasDirectAccess(context: Context): Boolean = when (mode()) {
        Mode.ALL_FILES -> Environment.isExternalStorageManager()
        Mode.LEGACY_PERMISSION ->
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        Mode.SCOPED_FOLDERS -> false
    }

    /** Folder trees the user granted through the system folder picker (still valid, read access). */
    fun grantedTrees(context: Context): List<Uri> =
        context.contentResolver.persistedUriPermissions
            .filter { it.isReadPermission && DocumentsContract.isTreeUri(it.uri) }
            .map { it.uri }

    fun hasFolderGrant(context: Context): Boolean = grantedTrees(context).isNotEmpty()

    /**
     * The condition that completes the onboarding storage step on this Android version:
     * direct access on 9 and 11+, a granted folder on 10.
     */
    fun isOnboardingSatisfied(context: Context): Boolean = when (mode()) {
        Mode.SCOPED_FOLDERS -> hasFolderGrant(context)
        else -> hasDirectAccess(context)
    }

    /** Intent that opens the system page where the user can allow "all files access" for this app. */
    fun allFilesAccessIntents(context: Context): List<Intent> = listOf(
        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}")),
        Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
        appDetailsIntent(context),
    )

    fun appDetailsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))

    /** System folder picker (SAF). Grants persistable read access to a folder tree. */
    fun folderPickerIntent(): Intent =
        Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PREFIX_URI_PERMISSION,
            )
            putExtra(
                DocumentsContract.EXTRA_INITIAL_URI,
                DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:"),
            )
        }

    fun persistFolderGrant(context: Context, uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun releaseFolderGrants(context: Context) {
        grantedTrees(context).forEach {
            runCatching { context.contentResolver.releasePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
    }

    /** Short human readable status used in Settings. */
    fun statusText(context: Context): String {
        val folders = grantedTrees(context).size
        val folderText = if (folders > 0) " · $folders folder${if (folders == 1) "" else "s"} granted" else ""
        return when (mode()) {
            Mode.ALL_FILES ->
                (if (hasDirectAccess(context)) "All files access: allowed" else "All files access: not allowed") + folderText
            Mode.LEGACY_PERMISSION ->
                (if (hasDirectAccess(context)) "Storage permission: granted" else "Storage permission: not granted") + folderText
            Mode.SCOPED_FOLDERS ->
                (if (folders > 0) "Folder access granted ($folders)" else "No folder access granted (scoped storage)")
        }
    }
}
