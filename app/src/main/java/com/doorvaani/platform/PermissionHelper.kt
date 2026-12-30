package com.doorvaani.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * Platform permission helper (pure Compose, no extra libs).
 * Declared in AndroidManifest (CALL_PHONE, READ_CONTACTS, RECORD_AUDIO).
 * Runtime request on first use. Callbacks are queued so overlapping requests do not drop results.
 */
@Composable
fun rememberPermissionHelper(): PermissionHelper {
    val context = LocalContext.current
    val pending = remember { ArrayDeque<(Map<String, Boolean>) -> Unit>() }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val callback = pending.removeFirstOrNull()
        callback?.invoke(results)
    }

    return remember {
        PermissionHelper(context, launcher, pending)
    }
}

class PermissionHelper(
    private val context: Context,
    private val launcher: androidx.activity.result.ActivityResultLauncher<Array<String>>,
    private val pending: ArrayDeque<(Map<String, Boolean>) -> Unit>
) {
    fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    fun hasCallPermission() = hasPermission(Manifest.permission.CALL_PHONE)
    fun hasContactsPermission() = hasPermission(Manifest.permission.READ_CONTACTS)
    fun hasRecordPermission() = hasPermission(Manifest.permission.RECORD_AUDIO)

    fun requestCallPermission(onResult: (Boolean) -> Unit) {
        request(arrayOf(Manifest.permission.CALL_PHONE), onResult)
    }

    fun requestRecordPermission(onResult: (Boolean) -> Unit) {
        request(arrayOf(Manifest.permission.RECORD_AUDIO), onResult)
    }

    fun requestContactsPermission(onResult: (Boolean) -> Unit) {
        request(arrayOf(Manifest.permission.READ_CONTACTS), onResult)
    }

    private fun request(permissions: Array<String>, onResult: (Boolean) -> Unit) {
        val needed = permissions.filter { !hasPermission(it) }.toTypedArray()
        if (needed.isEmpty()) {
            onResult(true)
            return
        }
        pending.addLast { results ->
            onResult(needed.all { results[it] == true })
        }
        launcher.launch(needed)
    }
}
