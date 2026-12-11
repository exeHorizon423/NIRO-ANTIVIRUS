package com.niro.antivirus.feature.storage

import android.Manifest
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.niro.antivirus.data.storage.StorageAccess

/** Launches the storage flow that is right for the running Android version. */
class StorageRequester(
    /** Android 9: permission dialog. Android 10: folder picker. Android 11+: "All files access" settings page. */
    val requestAccess: () -> Unit,
    /** Opens the folder picker (Storage Access Framework) on every Android version. */
    val pickFolder: () -> Unit,
    /** Opens this app's system settings page, for when a permission was denied permanently. */
    val openAppSettings: () -> Unit,
)

@Composable
fun rememberStorageRequester(onResult: () -> Unit): StorageRequester {
    val context = LocalContext.current
    val callback = rememberUpdatedState(onResult)

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        callback.value()
    }
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.data?.let { StorageAccess.persistFolderGrant(context, it) }
        callback.value()
    }

    return remember(context) {
        val pick = {
            try {
                folderLauncher.launch(StorageAccess.folderPickerIntent())
            } catch (e: ActivityNotFoundException) {
                callback.value()
            }
        }
        StorageRequester(
            requestAccess = {
                when (StorageAccess.mode()) {
                    StorageAccess.Mode.LEGACY_PERMISSION -> permissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
                    StorageAccess.Mode.SCOPED_FOLDERS -> pick()
                    StorageAccess.Mode.ALL_FILES -> {
                        for (intent in StorageAccess.allFilesAccessIntents(context)) {
                            try {
                                context.startActivity(intent)
                                break
                            } catch (e: ActivityNotFoundException) {
                                // try the next, more generic settings page
                            }
                        }
                    }
                }
            },
            pickFolder = pick,
            openAppSettings = {
                try {
                    context.startActivity(StorageAccess.appDetailsIntent(context))
                } catch (e: ActivityNotFoundException) {
                    // nothing else we can open
                }
            },
        )
    }
}
