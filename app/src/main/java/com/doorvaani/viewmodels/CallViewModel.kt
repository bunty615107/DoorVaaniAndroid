package com.doorvaani.viewmodels

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.doorvaani.domain.CallStateMachine
import com.doorvaani.domain.model.CallDirection
import com.doorvaani.domain.model.CallState
import com.doorvaani.domain.model.CallStatus
import com.doorvaani.domain.repository.FakeContactRepository
import com.doorvaani.domain.repository.FakePreferencesRepository
import com.doorvaani.domain.repository.FakeRecentsRepository
import com.doorvaani.platform.RecordingCoordinator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Central Call state machine holder.
 * Idle → Dialing → Ringing → Active → Ended, with mute/speaker/hold/record/bluetooth.
 */
class CallViewModel : ViewModel() {
    private val _callState = MutableStateFlow<CallState>(CallState.Idle)
    val callState: StateFlow<CallState> = _callState.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _isSpeaker = MutableStateFlow(false)
    val isSpeaker: StateFlow<Boolean> = _isSpeaker.asStateFlow()

    private val _isOnHold = MutableStateFlow(false)
    val isOnHold: StateFlow<Boolean> = _isOnHold.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _isBluetooth = MutableStateFlow(false)
    val isBluetooth: StateFlow<Boolean> = _isBluetooth.asStateFlow()

    private val _dtmfDigits = MutableStateFlow("")
    val dtmfDigits: StateFlow<String> = _dtmfDigits.asStateFlow()

    private val _conferenceLabel = MutableStateFlow<String?>(null)
    val conferenceLabel: StateFlow<String?> = _conferenceLabel.asStateFlow()

    private var callJob: Job? = null
    private var idleJob: Job? = null
    private var lastDirection: CallDirection = CallDirection.OUTGOING
    private var appContext: Context? = null

    fun startCall(number: String, context: Context? = null) {
        callJob?.cancel()
        idleJob?.cancel()
        appContext = context?.applicationContext ?: appContext
        lastDirection = CallDirection.OUTGOING
        _callState.value = CallStateMachine.startOutgoing(number)
        resetControls()
        maybeAutoRecord(number, context)

        callJob = viewModelScope.launch {
            delay(650)
            val current = _callState.value
            if (current is CallState.Dialing) {
                _callState.value = CallStateMachine.advanceFromDialing(current)
                delay(450)
                if (_callState.value is CallState.Ringing) {
                    _callState.value = CallStateMachine.connect(_callState.value, System.currentTimeMillis())
                }
            }
        }
    }

    fun acceptIncoming(number: String, context: Context? = null) {
        callJob?.cancel()
        idleJob?.cancel()
        appContext = context?.applicationContext ?: appContext
        lastDirection = CallDirection.INCOMING
        _callState.value = CallStateMachine.acceptIncoming(number, System.currentTimeMillis())
        resetControls()
        maybeAutoRecord(number, context)
    }

    fun declineIncoming(number: String) {
        callJob?.cancel()
        FakeRecentsRepository.addCall(
            phone = number,
            durationSeconds = 0,
            direction = CallDirection.MISSED,
            status = CallStatus.REJECTED
        )
        _callState.value = CallState.Idle
        resetControls()
    }

    fun endCall() {
        callJob?.cancel()
        val current = _callState.value
        val wasRecording = _isRecording.value
        val ended = CallStateMachine.end(current, System.currentTimeMillis())
        _callState.value = ended

        if (ended is CallState.Ended) {
            val missed = ended.reason == "cancelled" && lastDirection == CallDirection.INCOMING
            val direction = when {
                missed -> CallDirection.MISSED
                ended.reason == "cancelled" -> CallDirection.OUTGOING
                else -> lastDirection
            }
            val status = if (direction == CallDirection.MISSED) CallStatus.MISSED else CallStatus.COMPLETED
            FakeRecentsRepository.addCall(ended.number, ended.durationSeconds, direction, status)
            if (ended.durationSeconds > 0) {
                RecordingCoordinator.onCallEnded(
                    number = ended.number,
                    durationSeconds = ended.durationSeconds,
                    context = appContext,
                    direction = direction,
                    wasRecording = wasRecording
                )
            } else {
                RecordingCoordinator.reset()
            }
        }

        resetControls()

        idleJob = viewModelScope.launch {
            delay(650)
            if (_callState.value is CallState.Ended) {
                _callState.value = CallState.Idle
            }
        }
    }

    fun toggleMute() {
        _isMuted.value = !_isMuted.value
    }

    fun toggleSpeaker() {
        _isSpeaker.value = !_isSpeaker.value
        if (_isSpeaker.value) _isBluetooth.value = false
    }

    fun toggleBluetooth() {
        _isBluetooth.value = !_isBluetooth.value
        if (_isBluetooth.value) _isSpeaker.value = false
    }

    fun toggleHold() {
        _isOnHold.value = !_isOnHold.value
    }

    fun toggleRecording(context: Context? = null) {
        val currentlyRecording = _isRecording.value
        appContext = context?.applicationContext ?: appContext

        if (!currentlyRecording) {
            val ctx = context ?: appContext
            if (ctx == null || !hasRecordPermission(ctx)) {
                _isRecording.value = false
                return
            }
            _isRecording.value = true
            RecordingCoordinator.startRecording(CallStateMachine.numberOf(_callState.value).ifBlank { "unknown" }, ctx)
        } else {
            _isRecording.value = false
            RecordingCoordinator.stopCapture()
        }
    }

    fun appendDtmf(digit: String) {
        if (digit.isBlank()) return
        _dtmfDigits.value += digit
    }

    fun addCallParticipant(label: String = "Second line") {
        _conferenceLabel.value = label
        _isOnHold.value = true
    }

    fun mergeConference() {
        if (_conferenceLabel.value != null) {
            _conferenceLabel.value = "Conference"
            _isOnHold.value = false
        }
    }

    fun reset() {
        callJob?.cancel()
        idleJob?.cancel()
        _callState.value = CallState.Idle
        resetControls()
        RecordingCoordinator.reset()
    }

    private fun resetControls() {
        _isMuted.value = false
        _isSpeaker.value = false
        _isOnHold.value = false
        _isRecording.value = false
        _isBluetooth.value = false
        _dtmfDigits.value = ""
        _conferenceLabel.value = null
    }

    private fun maybeAutoRecord(number: String, context: Context?) {
        val prefs = FakePreferencesRepository.current()
        val trusted = FakeContactRepository.findByPhone(number) != null
        val ctx = context ?: appContext
        if (prefs.autoRecordTrusted && trusted && ctx != null && hasRecordPermission(ctx)) {
            _isRecording.value = true
            RecordingCoordinator.startRecording(number, ctx)
        }
    }

    private fun hasRecordPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }
}
