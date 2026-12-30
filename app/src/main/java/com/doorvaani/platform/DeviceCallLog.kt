package com.doorvaani.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import androidx.core.content.ContextCompat
import com.doorvaani.domain.model.CallDirection
import com.doorvaani.domain.model.CallStatus
import com.doorvaani.domain.model.RecentCall
import com.doorvaani.domain.repository.FakeContactRepository

/**
 * Reads the device call history that Phone by Google and the Vivo dialer share
 * through [CallLog.Calls].
 */
object DeviceCallLog {
    fun hasPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALL_LOG
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Returns null when the call-log permission is missing, otherwise the device history.
     */
    fun load(context: Context, limit: Int = 500): List<RecentCall>? {
        if (!hasPermission(context)) return null
        return try {
            val calls = mutableListOf<RecentCall>()
            val cursor = context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(
                    CallLog.Calls._ID,
                    CallLog.Calls.NUMBER,
                    CallLog.Calls.CACHED_NAME,
                    CallLog.Calls.DATE,
                    CallLog.Calls.DURATION,
                    CallLog.Calls.TYPE
                ),
                null,
                null,
                CallLog.Calls.DATE + " DESC"
            )
            cursor?.use {
                val idIdx = it.getColumnIndex(CallLog.Calls._ID)
                val numIdx = it.getColumnIndex(CallLog.Calls.NUMBER)
                val nameIdx = it.getColumnIndex(CallLog.Calls.CACHED_NAME)
                val dateIdx = it.getColumnIndex(CallLog.Calls.DATE)
                val durIdx = it.getColumnIndex(CallLog.Calls.DURATION)
                val typeIdx = it.getColumnIndex(CallLog.Calls.TYPE)
                while (it.moveToNext() && calls.size < limit) {
                    val phone = if (numIdx >= 0) it.getString(numIdx).orEmpty() else ""
                    if (phone.isBlank()) continue
                    val type = if (typeIdx >= 0) it.getInt(typeIdx) else CallLog.Calls.OUTGOING_TYPE
                    val mapped = mapType(type)
                    val cachedName = if (nameIdx >= 0) it.getString(nameIdx) else null
                    val contact = FakeContactRepository.findByPhone(phone)
                    val id = if (idIdx >= 0) it.getLong(idIdx).toString() else calls.size.toString()
                    calls += RecentCall(
                        id = "log_$id",
                        contact = contact,
                        displayName = contact?.name
                            ?: cachedName?.takeIf { name -> name.isNotBlank() }
                            ?: phone,
                        phone = phone,
                        timestamp = if (dateIdx >= 0) it.getLong(dateIdx) else 0L,
                        durationSeconds = if (durIdx >= 0) it.getInt(durIdx) else 0,
                        direction = mapped.first,
                        status = mapped.second
                    )
                }
            }
            calls
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun mapType(type: Int): Pair<CallDirection, CallStatus> = when (type) {
        CallLog.Calls.INCOMING_TYPE -> CallDirection.INCOMING to CallStatus.COMPLETED
        CallLog.Calls.OUTGOING_TYPE -> CallDirection.OUTGOING to CallStatus.COMPLETED
        CallLog.Calls.MISSED_TYPE -> CallDirection.MISSED to CallStatus.MISSED
        CallLog.Calls.REJECTED_TYPE -> CallDirection.MISSED to CallStatus.REJECTED
        CallLog.Calls.BLOCKED_TYPE -> CallDirection.MISSED to CallStatus.REJECTED
        else -> CallDirection.INCOMING to CallStatus.COMPLETED
    }
}
