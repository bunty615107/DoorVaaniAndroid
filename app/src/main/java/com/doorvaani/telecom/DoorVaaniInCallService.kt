package com.doorvaani.telecom

import android.content.Intent
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import com.doorvaani.MainActivity

/**
 * Default-dialer in-call service. Telecom binds this while DoorVaani holds ROLE_DIALER.
 */
class DoorVaaniInCallService : InCallService() {
    private val callback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            CallSession.onCallChanged(call)
            if (state == Call.STATE_RINGING) {
                launchIncomingUi(call)
            }
        }

        override fun onDetailsChanged(call: Call, details: Call.Details) {
            CallSession.onCallChanged(call)
        }
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        CallSession.attach(this)
        call.registerCallback(callback)
        CallSession.onCallAdded(call)
        if (call.state == Call.STATE_RINGING) {
            launchIncomingUi(call)
        } else {
            launchInCallUi()
        }
    }

    override fun onCallRemoved(call: Call) {
        call.unregisterCallback(callback)
        CallSession.onCallRemoved(call)
        super.onCallRemoved(call)
    }

    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        super.onCallAudioStateChanged(audioState)
        CallSession.onAudioChanged(audioState)
    }

    override fun onDestroy() {
        CallSession.detach()
        super.onDestroy()
    }

    private fun launchIncomingUi(call: Call) {
        val number = call.details?.handle?.schemeSpecificPart.orEmpty()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(MainActivity.EXTRA_INCOMING_NUMBER, number)
        }
        startActivity(intent)
    }

    private fun launchInCallUi() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(MainActivity.EXTRA_SHOW_IN_CALL, true)
        }
        startActivity(intent)
    }
}
