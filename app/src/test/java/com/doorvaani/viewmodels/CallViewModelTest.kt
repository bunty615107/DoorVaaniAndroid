package com.doorvaani.viewmodels

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.doorvaani.TestReset
import com.doorvaani.domain.model.CallState
import com.doorvaani.domain.repository.FakeRecentsRepository
import com.doorvaani.domain.repository.FakeVaultRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CallViewModelTest {
    private lateinit var app: Application
    private lateinit var vm: CallViewModel

    @Before
    fun setup() {
        TestReset.all()
        app = ApplicationProvider.getApplicationContext()
        FakeVaultRepository.initWithContext(app)
        vm = CallViewModel()
    }

    @After
    fun tearDown() {
        vm.reset()
    }

    @Test
    fun outgoingCallMovesThroughDialingRingingActive() {
        vm.startCall("9876543210", app)
        assertTrue(vm.callState.value is CallState.Dialing)
        ShadowLooper.shadowMainLooper().idleFor(700, TimeUnit.MILLISECONDS)
        assertTrue(vm.callState.value is CallState.Ringing)
        ShadowLooper.shadowMainLooper().idleFor(500, TimeUnit.MILLISECONDS)
        assertTrue(vm.callState.value is CallState.Active)
    }

    @Test
    fun endingActiveCallWritesRecentsAndVault() {
        val vaultBefore = FakeVaultRepository.getAllRecords(app).size
        val recentsBefore = FakeRecentsRepository.getRecentCalls(50).size
        vm.startCall("+91 98765 43210", app)
        ShadowLooper.shadowMainLooper().idleFor(1200, TimeUnit.MILLISECONDS)
        vm.endCall()
        assertTrue(vm.callState.value is CallState.Ended)
        assertEquals(recentsBefore + 1, FakeRecentsRepository.getRecentCalls(50).size)
        assertEquals(vaultBefore + 1, FakeVaultRepository.getAllRecords(app).size)
        ShadowLooper.shadowMainLooper().idleFor(700, TimeUnit.MILLISECONDS)
        assertTrue(vm.callState.value is CallState.Idle)
    }

    @Test
    fun controlsToggleAndConferenceFlow() {
        vm.acceptIncoming("9998887776", app)
        vm.toggleMute()
        vm.toggleSpeaker()
        vm.toggleBluetooth()
        vm.toggleHold()
        vm.appendDtmf("1")
        vm.appendDtmf("2")
        vm.addCallParticipant()
        vm.mergeConference()
        assertTrue(vm.isMuted.value)
        assertFalse(vm.isSpeaker.value)
        assertTrue(vm.isBluetooth.value)
        assertFalse(vm.isOnHold.value)
        assertEquals("12", vm.dtmfDigits.value)
        assertEquals("Conference", vm.conferenceLabel.value)
    }

    @Test
    fun declineIncomingAddsMissedRecent() {
        val before = FakeRecentsRepository.getRecentCalls(50).size
        vm.declineIncoming("+91 91234 56789")
        assertEquals(before + 1, FakeRecentsRepository.getRecentCalls(50).size)
        assertTrue(vm.callState.value is CallState.Idle)
    }

    @Test
    fun startingANewCallCancelsPreviousTransition() {
        vm.startCall("111", app)
        vm.startCall("222", app)
        ShadowLooper.shadowMainLooper().idleFor(1200, TimeUnit.MILLISECONDS)
        val state = vm.callState.value
        assertTrue(state is CallState.Active)
        assertEquals("222", (state as CallState.Active).number)
    }
}
