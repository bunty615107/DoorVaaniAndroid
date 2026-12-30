package com.doorvaani.platform

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Basic local encrypted store stub for Vault / Knowledge Vault (Phase 1 foundation).
 * 
 * - Master AES-256 key generated/stored in Android Keystore (enclave, never exported).
 * - AES/GCM/NoPadding for confidentiality + integrity (IV random per op, prepended).
 * - Recordings stored as encrypted blobs in app-private filesDir/vault/ (no plaintext ever on disk).
 * - Metadata index also encrypted (simple delimited format to avoid extra serialization deps).
 * - Strict privacy: zero plaintext leakage. Matches PRD §6, §9, Agent C charter, call_recording_center goldens.
 * - Note: Full Room + SQLCipher or proper file-per-record + manifest for prod; this is working stub.
 * - Backup/restore will use encrypted bundles + manifest verification (future).
 *
 * References:
 * - call_recording_center_archive_vault/code.html (Secure/Standard, local-first)
 * - PRD: "Local-first AES-256 + key in enclave/Keystore", "encrypted export bundles + manifest"
 * - F QA gap: "need for real encrypted storage"
 */
object EncryptedVaultStore {
    private const val KEY_ALIAS = "doorvaani_vault_master_key"
    private const val VAULT_DIR = "vault"
    private const val INDEX_FILE = "vault_index.enc"
    private const val BACKUP_FILE = "backup.bundle.enc"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val TAG_LEN = 128  // bits
    private const val FIELD_SEP = "|"
    @Volatile
    private var fallbackKey: SecretKey? = null

    private fun getOrCreateSecretKey(): SecretKey {
        return try {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        } catch (error: Exception) {
            // Process-local AES is only for Robolectric, which has no AndroidKeyStore.
            // Production devices must keep the master key in the hardware-backed keystore.
            if (!isRobolectricRuntime()) {
                throw error
            }
            fallbackKey ?: synchronized(this) {
                fallbackKey ?: KeyGenerator.getInstance("AES").apply { init(256) }.generateKey().also {
                    fallbackKey = it
                }
            }
        }
    }

    private fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val key = getOrCreateSecretKey()
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plain)
        // Prepend IV (12 bytes typical for GCM) + ciphertext
        return iv + cipherText
    }

    private fun decrypt(cipherWithIv: ByteArray): ByteArray {
        if (cipherWithIv.size < 12) return ByteArray(0)
        val iv = cipherWithIv.copyOfRange(0, 12)
        val cipherText = cipherWithIv.copyOfRange(12, cipherWithIv.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val key = getOrCreateSecretKey()
        val spec = GCMParameterSpec(TAG_LEN, iv)
        cipher.init(Cipher.DECRYPT_MODE, key, spec)
        return cipher.doFinal(cipherText)
    }

    private fun getVaultDir(context: Context): File {
        val dir = File(context.filesDir, VAULT_DIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /** Save encrypted stub recording file for a record (legacy / non-recorded calls). Returns relative path. */
    fun saveEncryptedRecording(context: Context, recordId: String, stubContent: String = "DOORVAANI_STUB_ENCRYPTED_RECORDING"): String {
        val dir = getVaultDir(context)
        val file = File(dir, "$recordId.enc")
        // Prevent Path Traversal
        if (!file.canonicalPath.startsWith(dir.canonicalPath + File.separator)) {
            throw SecurityException("Invalid record ID: potential path traversal")
        }
        val plain = (stubContent + "\nID=$recordId\nTS=${System.currentTimeMillis()}").toByteArray(Charsets.UTF_8)
        val enc = encrypt(plain)
        writeAtomically(file, enc)
        return "vault/$recordId.enc"
    }

    /**
     * Production: Encrypt a real audio recording file (from MediaRecorder temp) and store as .enc in private vault.
     * Deletes the original temp plaintext audio file after successful encryption (zero plaintext leakage).
     * Returns the relative encrypted path for the VaultRecord.
     */
    fun saveEncryptedAudio(context: Context, recordId: String, audioFile: File): String {
        val dir = getVaultDir(context)
        val encFile = File(dir, "$recordId.enc")
        // Prevent Path Traversal
        if (!encFile.canonicalPath.startsWith(dir.canonicalPath + File.separator)) {
            throw SecurityException("Invalid record ID: potential path traversal")
        }
        return try {
            if (!audioFile.exists()) return saveEncryptedRecording(context, recordId)
            val plainBytes = audioFile.readBytes()
            val enc = encrypt(plainBytes)
            writeAtomically(encFile, enc)
            "vault/$recordId.enc"
        } catch (e: Exception) {
            // Fallback: at least don't lose the record
            saveEncryptedRecording(context, recordId, "AUDIO_ENCRYPT_FAILED:${e.message}")
        } finally {
            // Privacy: ALWAYS remove raw temp audio immediately, even if encryption fails
            if (audioFile.exists()) {
                audioFile.delete()
            }
        }
    }

    /** Load (decrypt) stub for playback verification (returns plaintext only in memory). */
    fun loadDecryptedRecording(context: Context, relativePath: String): String {
        return try {
            val file = File(context.filesDir, relativePath)
            // Prevent Path Traversal
            if (!file.canonicalPath.startsWith(context.filesDir.canonicalPath + File.separator)) {
                return "[decrypt-failed: invalid path]"
            }
            if (!file.exists()) return "[stub-missing]"
            val enc = file.readBytes()
            val plain = decrypt(enc)
            val asText = String(plain, Charsets.UTF_8)
            if (asText.any { it.code < 9 }) {
                "[encrypted audio ${plain.size} bytes, in-memory only]"
            } else {
                asText
            }
        } catch (e: Exception) {
            "[decrypt-failed: ${e.message}]"
        }
    }

    fun deleteRecording(context: Context, recordId: String): Boolean {
        val dir = getVaultDir(context)
        val file = File(dir, "$recordId.enc")
        if (!file.canonicalPath.startsWith(dir.canonicalPath + File.separator)) {
            throw SecurityException("Invalid record ID: potential path traversal")
        }
        return !file.exists() || file.delete()
    }

    fun saveBackupSnapshot(context: Context, records: List<com.doorvaani.domain.model.VaultRecord>) {
        val dir = getVaultDir(context)
        val backup = File(dir, BACKUP_FILE)
        writeAtomically(backup, encrypt(serializeIndex(records).toByteArray(Charsets.UTF_8)))
    }

    fun loadBackupSnapshot(context: Context): List<com.doorvaani.domain.model.VaultRecord> {
        return try {
            val dir = getVaultDir(context)
            val backup = File(dir, BACKUP_FILE)
            if (!backup.exists()) return emptyList()
            parseIndex(String(decrypt(backup.readBytes()), Charsets.UTF_8))
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Persist the entire index (list of metadata rows) as encrypted file. Simple | delimited to avoid deps. */
    fun saveEncryptedIndex(context: Context, records: List<com.doorvaani.domain.model.VaultRecord>) {
        val dir = getVaultDir(context)
        val indexFile = File(dir, INDEX_FILE)
        val enc = encrypt(serializeIndex(records).toByteArray(Charsets.UTF_8))
        writeAtomically(indexFile, enc)
    }

    private fun writeAtomically(target: File, bytes: ByteArray) {
        val temp = File(target.parentFile, "${target.name}.tmp")
        temp.writeBytes(bytes)
        if (target.exists() && !target.delete()) {
            temp.delete()
            throw IllegalStateException("Unable to replace ${target.name}")
        }
        if (!temp.renameTo(target)) {
            temp.copyTo(target, overwrite = true)
            temp.delete()
        }
    }

    private fun isRobolectricRuntime(): Boolean {
        val fingerprint = Build.FINGERPRINT.orEmpty()
        return fingerprint.contains("robolectric", ignoreCase = true) ||
            System.getProperty("robolectric.offline") != null
    }

    /** Load index (decrypt) or empty. */
    fun loadEncryptedIndex(context: Context): List<com.doorvaani.domain.model.VaultRecord> {
        return try {
            val dir = getVaultDir(context)
            val indexFile = File(dir, INDEX_FILE)
            if (!indexFile.exists()) return emptyList()
            val enc = indexFile.readBytes()
            parseIndex(String(decrypt(enc), Charsets.UTF_8))
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializeIndex(records: List<com.doorvaani.domain.model.VaultRecord>): String {
        return records.joinToString("\n") { r ->
            listOf(
                r.id,
                r.displayName.replace(FIELD_SEP, "_"),
                r.phone ?: "",
                r.timestamp.toString(),
                r.durationSeconds.toString(),
                r.direction.ordinal.toString(),
                r.securityLevel.ordinal.toString(),
                r.source.ordinal.toString(),
                r.encryptedFilePath,
                (r.aiInsight ?: "").replace(FIELD_SEP, "_"),
                (r.transcriptSummary ?: "").replace(FIELD_SEP, "_")
            ).joinToString(FIELD_SEP)
        }
    }

    private fun parseIndex(plain: String): List<com.doorvaani.domain.model.VaultRecord> {
        if (plain.isBlank()) return emptyList()
        return plain.lines().filter { it.isNotBlank() }.mapNotNull { line ->
            val p = line.split(FIELD_SEP)
            if (p.size < 9) return@mapNotNull null
            com.doorvaani.domain.model.VaultRecord(
                id = p[0],
                displayName = p[1],
                phone = p[2].ifBlank { null },
                timestamp = p[3].toLongOrNull() ?: 0L,
                durationSeconds = p[4].toIntOrNull() ?: 0,
                direction = com.doorvaani.domain.model.CallDirection.entries.getOrElse(p[5].toIntOrNull() ?: 0) { com.doorvaani.domain.model.CallDirection.OUTGOING },
                securityLevel = com.doorvaani.domain.model.SecurityLevel.entries.getOrElse(p[6].toIntOrNull() ?: 0) { com.doorvaani.domain.model.SecurityLevel.Standard },
                source = com.doorvaani.domain.model.RecordingSource.entries.getOrElse(p[7].toIntOrNull() ?: 0) { com.doorvaani.domain.model.RecordingSource.External },
                encryptedFilePath = p[8],
                aiInsight = p.getOrNull(9)?.ifBlank { null },
                transcriptSummary = p.getOrNull(10)?.ifBlank { null }
            )
        }
    }
}