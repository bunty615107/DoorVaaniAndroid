package com.doorvaani.platform

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat
import com.doorvaani.utils.PhoneNumbers

/**
 * Places a live call through Telecom, which is what the default Phone app must do
 * on OriginOS 7. Falls back to ACTION_DIAL when CALL_PHONE is not granted.
 */
object CallIntents {
    fun place(context: Context, rawNumber: String, callPermissionGranted: Boolean) {
        val number = PhoneNumbers.sanitize(rawNumber).ifBlank { rawNumber.trim() }
        if (number.isBlank()) return
        val uri = Uri.fromParts("tel", number, null)
        if (!callPermissionGranted) {
            startDial(context, uri)
            return
        }
        try {
            val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            if (telecom != null &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                telecom.placeCall(uri, Bundle())
                return
            }
        } catch (_: Exception) {
        }
        try {
            context.startActivity(
                Intent(Intent.ACTION_CALL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
            startDial(context, uri)
        }
    }

    private fun startDial(context: Context, uri: Uri) {
        try {
            context.startActivity(
                Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
        }
    }
}
