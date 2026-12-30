package com.doorvaani.platform

import android.Manifest
import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.doorvaani.TestReset
import com.doorvaani.domain.repository.FakePreferencesRepository
import com.doorvaani.viewmodels.CallViewModel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class RecordingPermissionTest {
    private lateinit var app: Application

    @Before
    fun setup() {
        TestReset.all()
        app = ApplicationProvider.getApplicationContext()
        Shadows.shadowOf(app).denyPermissions(Manifest.permission.RECORD_AUDIO)
    }

    @Test
    fun autoRecordDoesNotStartWithoutMicrophonePermission() {
        FakePreferencesRepository.init(app)
        FakePreferencesRepository.toggleAutoRecordTrusted()
        val vm = CallViewModel()
        vm.startCall("+91 98765 43210", app)
        assertFalse(vm.isRecording.value)
        assertFalse(RecordingCoordinator.isRecordingFor("+91 98765 43210"))
        vm.reset()
    }

    @Test
    fun manualRecordToggleStaysOffWithoutPermission() {
        val vm = CallViewModel()
        vm.acceptIncoming("9998887776", app)
        vm.toggleRecording(app)
        assertFalse(vm.isRecording.value)
        vm.reset()
    }

    @Test
    fun coordinatorIgnoresStartWithoutPermission() {
        RecordingCoordinator.startRecording("9876543210", app)
        assertFalse(RecordingCoordinator.isRecordingFor("9876543210"))
        assertNull(app.cacheDir.listFiles()?.firstOrNull { it.name.startsWith("doorvaani_rec_") })
    }
}
