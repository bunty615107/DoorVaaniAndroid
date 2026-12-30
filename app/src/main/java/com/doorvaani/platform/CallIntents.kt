package com.doorvaani.platform

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.doorvaani.utils.PhoneNumbers

/**
 * Places a system call when CALL_PHONE is granted, otherwise opens the dialer.
 * OriginOS and Play policy both expect a user-visible dial path when the permission is denied.
 */
object CallIntents {
    fun place(context: Context, rawNumber: String, callPermissionGranted: Boolean) {
        val number = PhoneNumbers.sanitize(rawNumber).ifBlank { rawNumber.trim() }
        if (number.isBlank()) return
        val uri = Uri.parse("tel:${Uri.encode(number)}")
        val action = if (callPermissionGranted) Intent.ACTION_CALL else Intent.ACTION_DIAL
        try {
            context.startActivity(Intent(action, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            if (callPermissionGranted) {
                try {
                    context.startActivity(Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: Exception) {
                }
            }
        }
    }
}
