package com.doorvaani.domain

import com.doorvaani.domain.model.CallState

/**
 * Pure call lifecycle transitions used by CallViewModel and unit tests.
 */
object CallStateMachine {
    fun startOutgoing(number: String): CallState = CallState.Dialing(number)

    fun advanceFromDialing(current: CallState): CallState {
        return if (current is CallState.Dialing) CallState.Ringing(current.number) else current
    }

    fun connect(current: CallState, now: Long): CallState {
        return when (current) {
            is CallState.Dialing -> CallState.Active(current.number, now)
            is CallState.Ringing -> CallState.Active(current.number, now)
            else -> current
        }
    }

    fun acceptIncoming(number: String, now: Long): CallState = CallState.Active(number, now)

    fun end(current: CallState, now: Long): CallState {
        return when (current) {
            is CallState.Active -> {
                val duration = ((now - current.startTimeMillis) / 1000).toInt().coerceAtLeast(1)
                CallState.Ended(current.number, duration)
            }
            is CallState.Dialing -> CallState.Ended(current.number, 0, "cancelled")
            is CallState.Ringing -> CallState.Ended(current.number, 0, "cancelled")
            is CallState.Ended -> current
            CallState.Idle -> CallState.Idle
        }
    }

    fun numberOf(state: CallState): String = when (state) {
        is CallState.Dialing -> state.number
        is CallState.Ringing -> state.number
        is CallState.Active -> state.number
        is CallState.Ended -> state.number
        CallState.Idle -> ""
    }
}
