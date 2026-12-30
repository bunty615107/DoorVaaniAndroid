package com.doorvaani.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import androidx.core.content.ContextCompat
import com.doorvaani.domain.InsightGenerator
import com.doorvaani.domain.model.*
import com.doorvaani.domain.repository.FakeContactRepository
import com.doorvaani.domain.repository.FakePreferencesRepository
import com.doorvaani.domain.repository.FakeVaultRepository
import java.io.File
import java.util.*

/**
 * RecordingCoordinator: start/stop capture, encrypt on call end, index in vault.
 */
object RecordingCoordinator {
    private var recordingActiveForCall: String? = null
    private var mediaRecorder: MediaRecorder? = null
    private var currentTempFile: File? = null
    private var currentContext: Context? = null
    private var captureStopped = false

    fun startRecording(number: String, context: Context?) {
        if (context == null) return
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            recordingActiveForCall = null
            return
        }
        recordingActiveForCall = number
        currentContext = context.applicationContext
        captureStopped = false

        try {
            val safeNumber = number.replace(Regex("[^0-9a-zA-Z]"), "_")
            val temp = File(context.cacheDir, "doorvaani_rec_${safeNumber}_${System.currentTimeMillis()}.m4a")
            currentTempFile = temp

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            val started = startWithBestSource(recorder, temp)
            if (started) {
                mediaRecorder = recorder
            } else {
                recorder.release()
            }
        } catch (e: Exception) {
            recordingActiveForCall = number
            android.util.Log.e("RecordingCoordinator", "Failed to start real recorder: ${e.message}")
        }
    }

    fun stopCapture() {
        stopAndReleaseRecorder(deleteTemp = false)
        captureStopped = true
    }

    private fun stopAndReleaseRecorder(deleteTemp: Boolean): File? {
        val file = currentTempFile
        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
        } catch (_: Exception) {
        }
        mediaRecorder = null
        if (deleteTemp) {
            file?.delete()
            currentTempFile = null
        }
        return file
    }

    fun onCallEnded(
        number: String,
        durationSeconds: Int,
        context: Context? = null,
        direction: CallDirection = CallDirection.OUTGOING,
        wasRecording: Boolean = recordingActiveForCall != null
    ) {
        val recordedForThisCall = recordingActiveForCall == number || wasRecording
        recordingActiveForCall = null

        val recordedAudioFile = if (recordedForThisCall) stopAndReleaseRecorder(deleteTemp = false) else null

        val contact = FakeContactRepository.findByPhone(number)
            ?: FakeContactRepository.searchContacts(number).firstOrNull()
        val displayName = contact?.name ?: number

        val isKnownContact = contact != null
        val security = if (isKnownContact) SecurityLevel.Secure else SecurityLevel.Standard
        val source = if (isKnownContact) RecordingSource.Internal else RecordingSource.External

        var record = VaultRecord(
            id = "v-${UUID.randomUUID().toString().take(8)}",
            displayName = displayName,
            phone = number,
            timestamp = System.currentTimeMillis() - (durationSeconds * 1000L),
            durationSeconds = durationSeconds.coerceAtLeast(1),
            direction = direction,
            securityLevel = security,
            source = source,
            encryptedFilePath = "",
            transcriptSummary = if (recordedForThisCall) {
                "Recording captured (${durationSeconds}s). On-device transcription hook ready."
            } else null
        )
        if (FakePreferencesRepository.current().premiumAiEnabled) {
            record = record.copy(aiInsight = InsightGenerator.generate(record))
        }

        val ctx = context ?: currentContext

        if (recordedAudioFile != null && ctx != null && recordedAudioFile.exists()) {
            val encPath = EncryptedVaultStore.saveEncryptedAudio(ctx, record.id, recordedAudioFile)
            record = record.copy(encryptedFilePath = encPath)
        } else {
            recordedAudioFile?.delete()
        }

        FakeVaultRepository.addVaultRecord(record, ctx)

        currentTempFile = null
        currentContext = null
        captureStopped = false
    }

    fun isRecordingFor(number: String): Boolean = recordingActiveForCall == number && !captureStopped

    fun reset() {
        stopAndReleaseRecorder(deleteTemp = true)
        recordingActiveForCall = null
        currentContext = null
        captureStopped = false
    }

    /**
     * Vivo / OriginOS often allows VOICE_CALL only for the default Phone app.
     * Fall back through communication and mic sources when the OEM blocks uplink capture.
     */
    private fun startWithBestSource(recorder: MediaRecorder, temp: File): Boolean {
        val sources = intArrayOf(
            MediaRecorder.AudioSource.VOICE_CALL,
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            MediaRecorder.AudioSource.MIC,
            MediaRecorder.AudioSource.VOICE_RECOGNITION
        )
        for (source in sources) {
            try {
                recorder.reset()
                recorder.setAudioSource(source)
                recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                recorder.setAudioEncodingBitRate(128 * 1000)
                recorder.setAudioSamplingRate(44100)
                recorder.setOutputFile(temp.absolutePath)
                recorder.prepare()
                recorder.start()
                return true
            } catch (_: Exception) {
                try {
                    recorder.reset()
                } catch (_: Exception) {
                }
            }
        }
        return false
    }
}
