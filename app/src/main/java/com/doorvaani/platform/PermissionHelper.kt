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
    fun hasCallLogPermission() = hasPermission(Manifest.permission.READ_CALL_LOG)

    fun requestCallPermission(onResult: (Boolean) -> Unit) {
        request(arrayOf(Manifest.permission.CALL_PHONE), onResult)
    }

    fun requestRecordPermission(onResult: (Boolean) -> Unit) {
        request(arrayOf(Manifest.permission.RECORD_AUDIO), onResult)
    }

    fun requestContactsPermission(onResult: (Boolean) -> Unit) {
        request(
            arrayOf(
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.WRITE_CONTACTS
            ),
            onResult
        )
    }

    fun requestDialerPermissions(onResult: (Boolean) -> Unit) {
        val permissions = mutableListOf(
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.WRITE_CONTACTS,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.WRITE_CALL_LOG,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_PHONE_NUMBERS,
            Manifest.permission.ANSWER_PHONE_CALLS,
            VivoCallRecordingImporter.audioPermission()
        )
        request(permissions.toTypedArray()) { granted ->
            onResult(granted || hasCallPermission())
        }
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
