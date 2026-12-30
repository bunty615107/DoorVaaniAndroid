package com.doorvaani.platform

import android.Manifest
import android.app.Application
import android.provider.CallLog
import androidx.test.core.app.ApplicationProvider
import com.doorvaani.TestReset
import com.doorvaani.domain.model.CallDirection
import com.doorvaani.domain.model.CallStatus
import com.doorvaani.domain.repository.FakeRecentsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class DeviceCallLogTest {
    private lateinit var app: Application

    @Before
    fun setup() {
        TestReset.all()
        app = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun mapsVivoCallLogTypes() {
        assertEquals(CallDirection.INCOMING to CallStatus.COMPLETED, DeviceCallLog.mapType(CallLog.Calls.INCOMING_TYPE))
        assertEquals(CallDirection.OUTGOING to CallStatus.COMPLETED, DeviceCallLog.mapType(CallLog.Calls.OUTGOING_TYPE))
        assertEquals(CallDirection.MISSED to CallStatus.MISSED, DeviceCallLog.mapType(CallLog.Calls.MISSED_TYPE))
        assertEquals(CallDirection.MISSED to CallStatus.REJECTED, DeviceCallLog.mapType(CallLog.Calls.REJECTED_TYPE))
    }

    @Test
    fun callLogIsHiddenWithoutPermission() {
        Shadows.shadowOf(app).denyPermissions(Manifest.permission.READ_CALL_LOG)
        assertNull(DeviceCallLog.load(app))
        FakeRecentsRepository.refreshFromDevice(app)
        assertTrue(FakeRecentsRepository.getRecentCalls(10).any { it.id == "r1" })
    }

    @Test
    fun vivoRecordingPathsAreRecognized() {
        assertTrue(VivoCallRecordingImporter.looksLikeCallRecording("call_98765.m4a", "Record/Call/"))
        assertTrue(VivoCallRecordingImporter.looksLikeCallRecording("note.m4a", "Recordings/Call Recordings/"))
        assertTrue(VivoDialerPackages.phoneAndContacts.contains("com.google.android.dialer"))
        assertTrue(VivoDialerPackages.phoneAndContacts.contains("com.android.dialer"))
    }
}
