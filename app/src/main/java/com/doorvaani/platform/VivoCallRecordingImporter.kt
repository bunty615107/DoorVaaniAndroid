package com.doorvaani.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.doorvaani.domain.model.CallDirection
import com.doorvaani.domain.model.RecordingSource
import com.doorvaani.domain.model.SecurityLevel
import com.doorvaani.domain.model.VaultRecord
import com.doorvaani.domain.repository.FakeContactRepository
import com.doorvaani.domain.repository.FakeVaultRepository
import java.io.File

/**
 * Imports call recordings that the Vivo Phone app already saved under Record/Call
 * and similar OriginOS folders, then encrypts them into the DoorVaani vault.
 */
object VivoCallRecordingImporter {
    fun audioPermission(): String {
        return if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    fun hasPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(context, audioPermission()) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun importAvailable(context: Context): Int {
        if (!hasPermission(context)) return 0
        FakeVaultRepository.initWithContext(context)
        val existing = FakeVaultRepository.getAllRecords(context)
            .mapNotNull { it.transcriptSummary }
            .toSet()
        var imported = 0
        try {
            val cursor = context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                arrayOf(
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.DISPLAY_NAME,
                    MediaStore.Audio.Media.RELATIVE_PATH,
                    MediaStore.Audio.Media.DATE_ADDED,
                    MediaStore.Audio.Media.DURATION
                ),
                null,
                null,
                MediaStore.Audio.Media.DATE_ADDED + " DESC"
            )
            cursor?.use {
                val idIdx = it.getColumnIndex(MediaStore.Audio.Media._ID)
                val nameIdx = it.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val pathIdx = it.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                val dateIdx = it.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val durIdx = it.getColumnIndex(MediaStore.Audio.Media.DURATION)
                while (it.moveToNext() && imported < 50) {
                    val name = if (nameIdx >= 0) it.getString(nameIdx).orEmpty() else ""
                    val relative = if (pathIdx >= 0) it.getString(pathIdx).orEmpty() else ""
                    if (!looksLikeCallRecording(name, relative)) continue
                    val marker = "vivo-import:$relative/$name"
                    if (existing.contains(marker)) continue
                    val id = if (idIdx >= 0) it.getLong(idIdx) else continue
                    val uri = android.content.ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val temp = File(context.cacheDir, "vivo_call_$id.audio")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        temp.outputStream().use { output -> input.copyTo(output) }
                    } ?: continue
                    val phone = extractPhone(name)
                    val contact = phone?.let { number -> FakeContactRepository.findByPhone(number) }
                    val recordId = "vivo_$id"
                    val encPath = EncryptedVaultStore.saveEncryptedAudio(context, recordId, temp)
                    temp.delete()
                    val durationMs = if (durIdx >= 0) it.getLong(durIdx) else 0L
                    FakeVaultRepository.addVaultRecord(
                        VaultRecord(
                            id = recordId,
                            displayName = contact?.name ?: phone ?: name,
                            phone = phone,
                            timestamp = if (dateIdx >= 0) it.getLong(dateIdx) * 1000L else System.currentTimeMillis(),
                            durationSeconds = (durationMs / 1000L).toInt().coerceAtLeast(1),
                            direction = CallDirection.INCOMING,
                            securityLevel = if (contact != null) SecurityLevel.Secure else SecurityLevel.Standard,
                            source = RecordingSource.External,
                            encryptedFilePath = encPath,
                            transcriptSummary = marker
                        ),
                        context
                    )
                    imported++
                }
            }
        } catch (_: Exception) {
        }
        return imported
    }

    fun looksLikeCallRecording(displayName: String, relativePath: String): Boolean {
        val haystack = "$relativePath/$displayName".lowercase()
        return VivoDialerPackages.recordingPathHints.any { hint -> haystack.contains(hint) } ||
            haystack.contains("call") && (haystack.contains("record") || haystack.contains("rec"))
    }

    private fun extractPhone(displayName: String): String? {
        val digits = Regex("(\\+?\\d[\\d\\s-]{6,}\\d)").find(displayName)?.value ?: return null
        return digits.trim()
    }
}
