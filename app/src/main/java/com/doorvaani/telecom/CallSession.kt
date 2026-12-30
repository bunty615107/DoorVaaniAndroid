package com.doorvaani.telecom

import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.telecom.VideoProfile
import com.doorvaani.domain.model.CallDirection
import com.doorvaani.domain.model.CallState
import com.doorvaani.utils.PhoneNumbers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Live Telecom call state shared by [DoorVaaniInCallService] and the Compose UI.
 */
object CallSession {
    data class Snapshot(
        val callState: CallState = CallState.Idle,
        val direction: CallDirection = CallDirection.OUTGOING,
        val ringing: Boolean = false,
        val muted: Boolean = false,
        val speaker: Boolean = false,
        val bluetooth: Boolean = false,
        val held: Boolean = false
    )

    private val _snapshot = MutableStateFlow(Snapshot())
    val snapshot: StateFlow<Snapshot> = _snapshot.asStateFlow()

    @Volatile
    private var service: InCallService? = null

    @Volatile
    private var activeCall: Call? = null

    private var activeStartedAt: Long = 0L

    fun attach(inCallService: InCallService) {
        service = inCallService
    }

    fun detach() {
        service = null
        activeCall = null
        _snapshot.value = Snapshot()
    }

    fun onCallAdded(call: Call) {
        activeCall = call
        publish(call)
    }

    fun onCallRemoved(call: Call) {
        if (activeCall == call) {
            val number = numberOf(call)
            val duration = if (activeStartedAt > 0L) {
                ((System.currentTimeMillis() - activeStartedAt) / 1000).toInt().coerceAtLeast(0)
            } else {
                0
            }
            val reason = if (_snapshot.value.callState is CallState.Active) "" else "cancelled"
            _snapshot.value = _snapshot.value.copy(
                callState = CallState.Ended(number, duration, reason),
                ringing = false
            )
            activeCall = null
            activeStartedAt = 0L
        }
    }

    fun onCallChanged(call: Call) {
        if (activeCall == null || activeCall == call) {
            activeCall = call
            publish(call)
        }
    }

    fun onAudioChanged(audioState: CallAudioState?) {
        if (audioState == null) return
        _snapshot.value = _snapshot.value.copy(
            muted = audioState.isMuted,
            speaker = audioState.route == CallAudioState.ROUTE_SPEAKER,
            bluetooth = audioState.route == CallAudioState.ROUTE_BLUETOOTH
        )
    }

    fun answer() {
        activeCall?.answer(VideoProfile.STATE_AUDIO_ONLY)
    }

    fun reject() {
        activeCall?.reject(false, null)
    }

    fun disconnect() {
        activeCall?.disconnect()
    }

    fun hold(held: Boolean) {
        val call = activeCall ?: return
        if (held) call.hold() else call.unhold()
    }

    fun playDtmf(digit: Char) {
        activeCall?.playDtmfTone(digit)
        activeCall?.stopDtmfTone()
    }

    fun setMuted(muted: Boolean) {
        service?.setMuted(muted)
    }

    fun setSpeaker(enabled: Boolean) {
        val route = if (enabled) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_EARPIECE
        service?.setAudioRoute(route)
    }

    fun setBluetooth(enabled: Boolean) {
        val route = if (enabled) CallAudioState.ROUTE_BLUETOOTH else CallAudioState.ROUTE_EARPIECE
        service?.setAudioRoute(route)
    }

    fun currentNumber(): String = activeCall?.let { numberOf(it) }.orEmpty()

    fun resetForTesting() {
        detach()
    }

    private fun publish(call: Call) {
        val number = numberOf(call)
        val incoming = call.details?.callDirection == Call.Details.DIRECTION_INCOMING
        val direction = if (incoming) CallDirection.INCOMING else CallDirection.OUTGOING
        val state = when (call.state) {
            Call.STATE_NEW, Call.STATE_CONNECTING, Call.STATE_DIALING, Call.STATE_SELECT_PHONE_ACCOUNT ->
                CallState.Dialing(number)
            Call.STATE_RINGING -> CallState.Ringing(number)
            Call.STATE_ACTIVE, Call.STATE_HOLDING -> {
                if (activeStartedAt == 0L) activeStartedAt = System.currentTimeMillis()
                CallState.Active(number, activeStartedAt)
            }
            Call.STATE_DISCONNECTED, Call.STATE_DISCONNECTING -> {
                val duration = if (activeStartedAt > 0L) {
                    ((System.currentTimeMillis() - activeStartedAt) / 1000).toInt().coerceAtLeast(0)
                } else {
                    0
                }
                CallState.Ended(number, duration)
            }
            else -> _snapshot.value.callState
        }
        _snapshot.value = _snapshot.value.copy(
            callState = state,
            direction = direction,
            ringing = call.state == Call.STATE_RINGING,
            held = call.state == Call.STATE_HOLDING
        )
    }

    private fun numberOf(call: Call): String {
        val raw = call.details?.handle?.schemeSpecificPart.orEmpty()
        return PhoneNumbers.sanitize(raw).ifBlank { raw }
    }
}
