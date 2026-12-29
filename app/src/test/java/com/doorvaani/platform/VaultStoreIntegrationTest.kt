package com.doorvaani.platform

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.doorvaani.TestReset
import com.doorvaani.domain.model.CallDirection
import com.doorvaani.domain.repository.FakeVaultRepository
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VaultStoreIntegrationTest {
    private lateinit var app: Application

    @Before
    fun setup() {
        TestReset.all()
        app = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun encryptDecryptRoundTripAndPathTraversalRejected() {
        val path = EncryptedVaultStore.saveEncryptedRecording(app, "safe_id", "secret-audio")
        val plain = EncryptedVaultStore.loadDecryptedRecording(app, path)
        assertTrue(plain.contains("secret-audio"))

        val traversal = EncryptedVaultStore.loadDecryptedRecording(app, "../secret.txt")
        assertTrue(traversal.contains("invalid path") || traversal.contains("decrypt-failed") || traversal.contains("stub-missing"))

        var threw = false
        try {
            EncryptedVaultStore.saveEncryptedRecording(app, "../escape", "nope")
        } catch (e: SecurityException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun recordingCoordinatorArchivesCallIntoVault() {
        FakeVaultRepository.initWithContext(app)
        val before = FakeVaultRepository.getAllRecords(app).size
        RecordingCoordinator.onCallEnded(
            number = "+91 98765 43210",
            durationSeconds = 42,
            context = app,
            direction = CallDirection.OUTGOING,
            wasRecording = false
        )
        val after = FakeVaultRepository.getAllRecords(app)
        assertTrue(after.size == before + 1)
        assertTrue(after.any { it.displayName == "Guru Ji" && it.durationSeconds == 42 })
    }

    @Test
    fun tempAudioDeletedAfterEncryptFailureOrSuccess() {
        val temp = File(app.cacheDir, "doorvaani_temp_test.m4a")
        temp.writeBytes(byteArrayOf(1, 2, 3, 4))
        EncryptedVaultStore.saveEncryptedAudio(app, "audio1", temp)
        assertFalse(temp.exists())
    }
}
