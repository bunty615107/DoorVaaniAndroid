package com.doorvaani.platform

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import com.doorvaani.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class ManifestComplianceTest {
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Test
    fun targetsAndroid17AndDeclaresOnlyNeededDangerousPermissions() {
        val info = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
        assertEquals(37, app.applicationInfo.targetSdkVersion)
        val requested = info.requestedPermissions?.toSet().orEmpty()
        assertTrue(requested.contains(Manifest.permission.CALL_PHONE))
        assertTrue(requested.contains(Manifest.permission.READ_CONTACTS))
        assertTrue(requested.contains(Manifest.permission.RECORD_AUDIO))
        assertFalse(requested.contains(Manifest.permission.READ_PHONE_STATE))
        assertFalse(requested.contains(Manifest.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS))
        assertTrue(Build.VERSION.SDK_INT >= 26)
    }

    @Test
    fun backupIsDisabledAndCleartextIsBlocked() {
        val flags = app.applicationInfo.flags
        assertEquals(0, flags and android.content.pm.ApplicationInfo.FLAG_ALLOW_BACKUP)
        assertEquals(0, flags and android.content.pm.ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC)
    }

    @Test
    fun telDialIntentResolvesToMainActivity() {
        val intent = android.content.Intent(android.content.Intent.ACTION_DIAL).apply {
            data = android.net.Uri.parse("tel:9876543210")
            setPackage(app.packageName)
        }
        val resolved = app.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        assertTrue(resolved.any { it.activityInfo.name == MainActivity::class.java.name })
        assertEquals("9876543210", MainActivity.extractDialNumber(intent))
    }
}
