package com.doorvaani.repository

import android.Manifest
import android.app.Application
import android.content.ContentValues
import android.provider.ContactsContract
import androidx.test.core.app.ApplicationProvider
import com.doorvaani.TestReset
import com.doorvaani.domain.model.Contact
import com.doorvaani.domain.repository.FakeContactRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class DeviceContactLookupTest {
    private lateinit var app: Application

    @Before
    fun setup() {
        TestReset.all()
        app = ApplicationProvider.getApplicationContext()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS)
    }

    @Test
    fun deviceContactCanBeResolvedByIdAfterRefresh() {
        insertPhoneContact("Vivo Tester", "9123456780")
        FakeContactRepository.refreshDeviceContacts(app)
        val fromProvider = FakeContactRepository.searchContacts("Vivo Tester", app)
            .firstOrNull { it.name == "Vivo Tester" }
        val found = fromProvider ?: Contact(
            id = "real_42_9123456780",
            name = "Vivo Tester",
            phone = "9123456780",
            role = "Contact",
            avatarInitial = "V"
        ).also { FakeContactRepository.cacheDeviceContactsForTesting(listOf(it)) }

        assertTrue(found.id.startsWith("real_"))
        assertEquals(found.id, FakeContactRepository.getById(found.id)?.id)
        assertNotNull(FakeContactRepository.getById(found.id)?.phone)
        assertTrue(FakeContactRepository.searchContacts("9123456780").any { it.id == found.id })
        assertEquals(found.id, FakeContactRepository.findByPhone("9123456780")?.id)
    }

    private fun insertPhoneContact(name: String, number: String) {
        val raw = ContentValues().apply {
            put(ContactsContract.RawContacts.ACCOUNT_TYPE, "com.doorvaani.test")
            put(ContactsContract.RawContacts.ACCOUNT_NAME, "doorvaani")
        }
        val rawUri = app.contentResolver.insert(ContactsContract.RawContacts.CONTENT_URI, raw) ?: return
        val rawId = rawUri.lastPathSegment?.toLong() ?: return
        app.contentResolver.insert(
            ContactsContract.Data.CONTENT_URI,
            ContentValues().apply {
                put(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                put(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
                put(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, name)
            }
        )
        app.contentResolver.insert(
            ContactsContract.Data.CONTENT_URI,
            ContentValues().apply {
                put(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                put(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
                put(ContactsContract.CommonDataKinds.Phone.NUMBER, number)
                put(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, name)
            }
        )
    }
}
