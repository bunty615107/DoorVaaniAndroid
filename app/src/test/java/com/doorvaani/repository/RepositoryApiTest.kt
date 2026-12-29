package com.doorvaani.repository

import android.Manifest
import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.doorvaani.TestReset
import com.doorvaani.domain.model.CallDirection
import com.doorvaani.domain.model.CallStatus
import com.doorvaani.domain.model.RecordingSource
import com.doorvaani.domain.model.RecentsFilter
import com.doorvaani.domain.model.SecurityLevel
import com.doorvaani.domain.model.VaultRecord
import com.doorvaani.domain.repository.FakeBlockedNumberRepository
import com.doorvaani.domain.repository.FakeContactRepository
import com.doorvaani.domain.repository.FakePreferencesRepository
import com.doorvaani.domain.repository.FakeRecentsRepository
import com.doorvaani.domain.repository.FakeVaultRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RepositoryApiTest {
    private lateinit var app: Application

    @Before
    fun setup() {
        TestReset.all()
        app = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun contactSearchMatchesNameRolePhoneAndT9() {
        assertTrue(FakeContactRepository.searchContacts("Guru").any { it.name == "Guru Ji" })
        assertTrue(FakeContactRepository.searchContacts("Yoga").any { it.name == "Meera Patel" })
        assertTrue(FakeContactRepository.searchContacts("98765").any { it.name == "Guru Ji" })
        assertTrue(FakeContactRepository.searchContacts("487").any { it.name == "Guru Ji" })
        assertTrue(FakeContactRepository.searchContacts("zzzz-nope").isEmpty())
    }

    @Test
    fun contactCrudAndFavorites() {
        val created = FakeContactRepository.addContact("Kiran", "90000 11111", "Student", "Evening calls")
        assertEquals("Kiran", FakeContactRepository.getById(created.id)?.name)
        FakeContactRepository.toggleFavorite(created.id)
        assertTrue(FakeContactRepository.favorites().any { it.id == created.id })
        FakeContactRepository.updateContact(created.copy(role = "Guide"))
        assertEquals("Guide", FakeContactRepository.getById(created.id)?.role)
        assertNotNull(FakeContactRepository.findByPhone("9000011111"))
    }

    @Test
    fun deviceContactsAreIgnoredWithoutPermission() {
        Shadows.shadowOf(app).denyPermissions(Manifest.permission.READ_CONTACTS)
        val results = FakeContactRepository.searchContacts("", app)
        assertTrue(results.any { it.id == "c1" })
        assertTrue(results.none { it.id.startsWith("real_") })
    }

    @Test
    fun recentsAddFilterAndWeeklyFlow() {
        val before = FakeRecentsRepository.getRecentCalls(50).size
        FakeRecentsRepository.addCall("+91 98765 43210", 30, CallDirection.OUTGOING)
        FakeRecentsRepository.addCall("+91 90000 00000", 0, CallDirection.MISSED, CallStatus.MISSED)
        val all = FakeRecentsRepository.getRecentCalls(50)
        assertEquals(before + 2, all.size)
        assertTrue(FakeRecentsRepository.getRecentCalls(50, RecentsFilter.MISSED).all {
            it.direction == CallDirection.MISSED || it.status == CallStatus.MISSED
        })
        assertTrue(FakeRecentsRepository.getWeeklyFlowCount() >= 1)
        assertEquals("Guru Ji", all.first { it.phone.contains("98765") }.displayName)
    }

    @Test
    fun preferencesPersistAndToggle() {
        FakePreferencesRepository.init(app)
        FakePreferencesRepository.setThemeSangam(true)
        FakePreferencesRepository.setDharmaMode(true)
        FakePreferencesRepository.togglePremiumAi()
        FakePreferencesRepository.toggleAutoRecordTrusted()
        FakePreferencesRepository.setDisplayName("Meera")

        FakePreferencesRepository.resetForTesting()
        FakePreferencesRepository.init(app)
        val loaded = FakePreferencesRepository.current()
        assertTrue(loaded.themeIsSangam)
        assertTrue(loaded.dharmaModeEnabled)
        assertTrue(loaded.premiumAiEnabled)
        assertTrue(loaded.autoRecordTrusted)
        assertEquals("Meera", loaded.displayName)
    }

    @Test
    fun vaultFilterSearchBackupRestoreAndDelete() {
        FakeVaultRepository.clearForTesting()
        FakeVaultRepository.initWithContext(app)
        val seeded = FakeVaultRepository.getAllRecords(app)
        assertTrue(seeded.size >= 3)

        val internal = FakeVaultRepository.getFilteredRecords(app, sourceFilter = RecordingSource.Internal)
        assertTrue(internal.all { it.source == RecordingSource.Internal })

        val search = FakeVaultRepository.getFilteredRecords(app, query = "Guru")
        assertTrue(search.any { it.displayName.contains("Guru") })

        val grouped = FakeVaultRepository.getDateGroupedRecords(app)
        assertTrue(grouped.isNotEmpty())

        val added = VaultRecord(
            id = "v-test",
            displayName = "Test Caller",
            phone = "999",
            timestamp = System.currentTimeMillis(),
            durationSeconds = 9,
            direction = CallDirection.INCOMING,
            securityLevel = SecurityLevel.Standard,
            source = RecordingSource.External,
            encryptedFilePath = ""
        )
        FakeVaultRepository.addVaultRecord(added, app)
        assertTrue(FakeVaultRepository.getAllRecords(app).any { it.id == "v-test" })
        val played = FakeVaultRepository.playRecord(FakeVaultRepository.getAllRecords(app).first { it.id == "v-test" }, app)
        assertTrue(played.isNotBlank())

        val backupMsg = FakeVaultRepository.exportEncryptedBundle(app)
        assertTrue(backupMsg.contains("Encrypted export"))
        FakeVaultRepository.deleteRecord("v-test", app)
        assertFalse(FakeVaultRepository.getAllRecords(app).any { it.id == "v-test" })
        val restoreMsg = FakeVaultRepository.restoreFromBundle(app)
        assertTrue(restoreMsg.contains("Restore complete"))
        assertTrue(FakeVaultRepository.getAllRecords(app).any { it.id == "v-test" })
        assertTrue(FakeVaultRepository.exportJournal(app).contains("Journal exported"))
    }

    @Test
    fun blockedNumberReportAndUnblock() {
        FakeBlockedNumberRepository.report("1401234567", "Telemarketing")
        assertTrue(FakeBlockedNumberRepository.isBlocked("1401234567"))
        FakeBlockedNumberRepository.unblock("1401234567")
        assertFalse(FakeBlockedNumberRepository.isBlocked("1401234567"))
    }
}
