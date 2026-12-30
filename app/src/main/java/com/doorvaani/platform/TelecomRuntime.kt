package com.doorvaani.platform

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/**
 * Distinguishes a real phone from Robolectric so unit tests keep the simulated call flow
 * while a Vivo X200T places live Telecom calls.
 */
object TelecomRuntime {
    fun isRobolectric(): Boolean {
        val fingerprint = Build.FINGERPRINT.orEmpty()
        val model = Build.MODEL.orEmpty()
        return fingerprint.contains("robolectric", ignoreCase = true) ||
            model.contains("robolectric", ignoreCase = true)
    }

    fun useRealCalls(context: Context?): Boolean {
        if (context == null || isRobolectric()) return false
        return context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
    }
}
