package com.doorvaani.domain.repository

import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.doorvaani.domain.CallLogFormatter
import com.doorvaani.domain.model.*
import com.doorvaani.platform.EncryptedVaultStore
import com.doorvaani.platform.TelecomRuntime
import com.doorvaani.utils.PhoneNumbers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * In-memory + device-backed repositories for the DoorVaani prototype.
 * Contacts merge local seeds with the device address book when permission is granted.
 * Recents, preferences, vault, and blocked numbers are observable.
 */
object FakeContactRepository {
    private val seedContacts = listOf(
        Contact("c1", "Guru Ji", "+91 98765 43210", "Spiritual Guide", "G", 1, notes = "Prefers morning calls.", isFavorite = true, savedMantra = "Om Shanti"),
        Contact("c2", "Temple Trust", "+91 22 1234 5678", "Community Temple", "T", 2, isFavorite = true, savedMantra = "Lokah Samastah Sukhino Bhavantu"),
        Contact("c3", "Aravind Sharma", "+91 99887 76655", "Vedic Astrologer", "A", 0),
        Contact("c4", "Meera Patel", "+91 98712 34567", "Yoga Instructor", "M", 3),
        Contact("c5", "Rajiv Desai", "+91 98123 45678", "Family Priest", "R", 4),
        Contact("c6", "Sanya Gupta", "+91 99000 11223", "Meditation Guide", "S", 5)
    )

    private val _contacts = MutableStateFlow(seedContacts)
    val contacts: Flow<List<Contact>> = _contacts.asStateFlow()
    @Volatile
    private var deviceContacts: List<Contact> = emptyList()
    @Volatile
    private var deviceAddressBookActive = false
    private val localAdded = mutableListOf<Contact>()

    fun getAllContacts(): List<Contact> = visibleContacts()

    fun getById(id: String): Contact? =
        visibleContacts().firstOrNull { it.id == id }
            ?: _contacts.value.firstOrNull { it.id == id }
            ?: deviceContacts.firstOrNull { it.id == id }

    fun refreshDeviceContacts(context: Context?) {
        val loaded = loadDeviceContacts(context)
        deviceContacts = loaded
        val granted = context != null && ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (granted && !TelecomRuntime.isRobolectric()) {
            deviceAddressBookActive = true
        }
        publishContacts()
    }

    fun cacheDeviceContactsForTesting(contacts: List<Contact>) {
        deviceContacts = contacts
        publishContacts()
    }

    fun findByPhone(phone: String): Contact? =
        visibleContacts().firstOrNull { PhoneNumbers.matches(it.phone, phone) }
            ?: _contacts.value.firstOrNull { PhoneNumbers.matches(it.phone, phone) }
            ?: deviceContacts.firstOrNull { PhoneNumbers.matches(it.phone, phone) }

    fun searchContacts(query: String, context: Context? = null): List<Contact> {
        if (context != null) {
            refreshDeviceContacts(context)
        }
        val merged = visibleContacts()
        if (query.isBlank()) return merged
        val q = query.trim().lowercase()
        val digits = PhoneNumbers.digitsOnly(query)
        val t9 = PhoneNumbers.t9Digits(query)
        return merged.filter { contact ->
            contact.name.lowercase().contains(q) ||
                contact.role.lowercase().contains(q) ||
                contact.notes.lowercase().contains(q) ||
                contact.phone.contains(query) ||
                (digits.isNotBlank() && PhoneNumbers.digitsOnly(contact.phone).contains(digits)) ||
                (t9.length >= 2 && PhoneNumbers.t9Digits(contact.name).contains(t9))
        }
    }

    fun addContact(name: String, phone: String, role: String = "", notes: String = ""): Contact {
        val trimmedName = name.trim().ifBlank { "Unknown" }
        val contact = Contact(
            id = "c_${UUID.randomUUID().toString().take(8)}",
            name = trimmedName,
            phone = phone.trim(),
            role = role.trim().ifBlank { "Contact" },
            avatarInitial = trimmedName.take(1).uppercase(),
            avatarColorSeed = _contacts.value.size % 6,
            notes = notes.trim()
        )
        localAdded += contact
        publishContacts()
        return contact
    }

    fun updateContact(updated: Contact) {
        val localIndex = localAdded.indexOfFirst { it.id == updated.id }
        if (localIndex >= 0) localAdded[localIndex] = updated
        _contacts.value = _contacts.value.map { if (it.id == updated.id) updated else it }
        deviceContacts = deviceContacts.map { if (it.id == updated.id) updated else it }
        publishContacts()
    }

    fun toggleFavorite(id: String) {
        fun flip(contact: Contact) = if (contact.id == id) contact.copy(isFavorite = !contact.isFavorite) else contact
        localAdded.replaceAll(::flip)
        deviceContacts = deviceContacts.map(::flip)
        _contacts.value = _contacts.value.map(::flip)
        publishContacts()
    }

    fun favorites(): List<Contact> = visibleContacts().filter { it.isFavorite }

    fun resetForTesting() {
        _contacts.value = seedContacts
        deviceContacts = emptyList()
        deviceAddressBookActive = false
        localAdded.clear()
    }

    private fun visibleContacts(): List<Contact> {
        return if (deviceAddressBookActive) {
            mergeContacts(localAdded, deviceContacts)
        } else {
            mergeContacts(_contacts.value.filter { seed -> localAdded.none { it.id == seed.id } } + localAdded, deviceContacts)
                .let { merged ->
                    if (merged.isEmpty()) seedContacts else merged
                }
        }
    }

    private fun publishContacts() {
        _contacts.value = visibleContacts()
    }

    private fun mergeContacts(local: List<Contact>, device: List<Contact>): List<Contact> {
        if (device.isEmpty()) return local
        val extras = device.filter { deviceContact ->
            local.none { PhoneNumbers.matches(it.phone, deviceContact.phone) }
        }
        return local + extras
    }

    private fun loadDeviceContacts(context: Context?): List<Contact> {
        if (context == null) return emptyList()
        val granted = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return emptyList()
        return try {
            val real = mutableListOf<Contact>()
            val cursor = context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null,
                null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
            )
            cursor?.use {
                val idIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (it.moveToNext()) {
                    val name = it.getString(nameIdx) ?: "Unknown"
                    val phone = it.getString(numIdx) ?: ""
                    val contactId = if (idIdx >= 0) it.getLong(idIdx) else real.size.toLong()
                    if (phone.isNotBlank()) {
                        real += Contact(
                            id = "real_${contactId}_${PhoneNumbers.digitsOnly(phone).ifBlank { real.size.toString() }}",
                            name = name,
                            phone = phone,
                            role = "Contact",
                            avatarInitial = name.take(1).uppercase().ifBlank { "?" },
                            avatarColorSeed = real.size % 6
                        )
                    }
                }
            }
            real
        } catch (_: Exception) {
            emptyList()
        }
    }
}

object FakeRecentsRepository {
    private val seedTime = System.currentTimeMillis()

    private val seedRecents = listOf(
        RecentCall(
            id = "r1",
            contact = FakeContactRepository.getById("c1"),
            displayName = "Guru Ji",
            phone = "+91 98765 43210",
            timestamp = seedTime - (1000 * 60 * 30),
            durationSeconds = 480,
            direction = CallDirection.OUTGOING,
            status = CallStatus.COMPLETED
        ),
        RecentCall(
            id = "r2",
            contact = FakeContactRepository.getById("c2"),
            displayName = "Temple Trust",
            phone = "+91 22 1234 5678",
            timestamp = seedTime - (1000 * 60 * 60 * 20),
            durationSeconds = 0,
            direction = CallDirection.MISSED,
            status = CallStatus.MISSED
        ),
        RecentCall(
            id = "r3",
            contact = null,
            displayName = "Unknown Number",
            phone = "+91 91234 56789",
            timestamp = seedTime - (1000 * 60 * 60 * 3),
            durationSeconds = 12,
            direction = CallDirection.INCOMING,
            status = CallStatus.COMPLETED
        )
    )

    private val _recents = MutableStateFlow(seedRecents)
    val recents: Flow<List<RecentCall>> = _recents.asStateFlow()
    @Volatile
    private var deviceCallLogActive = false

    fun refreshFromDevice(context: Context?) {
        if (context == null) return
        val loaded = com.doorvaani.platform.DeviceCallLog.load(context) ?: return
        if (com.doorvaani.platform.TelecomRuntime.isRobolectric()) return
        deviceCallLogActive = true
        _recents.value = loaded
    }

    fun getRecentCalls(limit: Int = 10, filter: RecentsFilter = RecentsFilter.ALL): List<RecentCall> {
        return _recents.value
            .sortedByDescending { it.timestamp }
            .filter { matchesFilter(it, filter) }
            .take(limit)
    }

    fun addCall(
        phone: String,
        durationSeconds: Int,
        direction: CallDirection,
        status: CallStatus = if (direction == CallDirection.MISSED) CallStatus.MISSED else CallStatus.COMPLETED
    ): RecentCall {
        val contact = FakeContactRepository.findByPhone(phone)
        val recent = RecentCall(
            id = "r_${UUID.randomUUID().toString().take(8)}",
            contact = contact,
            displayName = contact?.name ?: phone,
            phone = phone,
            timestamp = System.currentTimeMillis(),
            durationSeconds = durationSeconds,
            direction = direction,
            status = status
        )
        if (!deviceCallLogActive) {
            _recents.value = listOf(recent) + _recents.value
        }
        return recent
    }

    fun getWeeklyFlowCount(now: Long = System.currentTimeMillis()): Int {
        val weekAgo = now - (7L * 24 * 60 * 60 * 1000)
        return _recents.value.count {
            it.timestamp >= weekAgo && it.status == CallStatus.COMPLETED && it.durationSeconds > 0
        }
    }

    fun resetForTesting() {
        _recents.value = seedRecents
        deviceCallLogActive = false
    }

    private fun matchesFilter(call: RecentCall, filter: RecentsFilter): Boolean = when (filter) {
        RecentsFilter.ALL -> true
        RecentsFilter.MISSED -> call.direction == CallDirection.MISSED || call.status == CallStatus.MISSED
        RecentsFilter.INCOMING -> call.direction == CallDirection.INCOMING
        RecentsFilter.OUTGOING -> call.direction == CallDirection.OUTGOING
    }
}

object FakePreferencesRepository {
    private const val PREFS_NAME = "doorvaani_user_prefs"
    private var appContext: Context? = null

    private val defaults = UserPreferences()
    private val _prefs = MutableStateFlow(defaults)
    val preferences: Flow<UserPreferences> = _prefs.asStateFlow()

    fun init(context: Context) {
        appContext = context.applicationContext
        val stored = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _prefs.value = UserPreferences(
            themeIsSangam = stored.getBoolean("themeIsSangam", defaults.themeIsSangam),
            dharmaModeEnabled = stored.getBoolean("dharmaModeEnabled", defaults.dharmaModeEnabled),
            vastuDialingEnabled = stored.getBoolean("vastuDialingEnabled", defaults.vastuDialingEnabled),
            autoRecordTrusted = stored.getBoolean("autoRecordTrusted", defaults.autoRecordTrusted),
            cloudSyncEnabled = stored.getBoolean("cloudSyncEnabled", defaults.cloudSyncEnabled),
            communityFederationEnabled = stored.getBoolean("communityFederationEnabled", defaults.communityFederationEnabled),
            premiumAiEnabled = stored.getBoolean("premiumAiEnabled", defaults.premiumAiEnabled),
            enhancedProtectionEnabled = stored.getBoolean("enhancedProtectionEnabled", defaults.enhancedProtectionEnabled),
            displayName = stored.getString("displayName", defaults.displayName) ?: defaults.displayName
        )
    }

    fun current(): UserPreferences = _prefs.value

    fun update(block: (UserPreferences) -> UserPreferences) {
        _prefs.value = block(_prefs.value)
        persist(_prefs.value)
    }

    fun toggleDharmaMode() = update { it.copy(dharmaModeEnabled = !it.dharmaModeEnabled) }
    fun toggleVastuDialing() = update { it.copy(vastuDialingEnabled = !it.vastuDialingEnabled) }
    fun setThemeSangam(isSangam: Boolean) = update { it.copy(themeIsSangam = isSangam) }
    fun setDharmaMode(enabled: Boolean) = update { it.copy(dharmaModeEnabled = enabled) }
    fun setVastuDialing(enabled: Boolean) = update { it.copy(vastuDialingEnabled = enabled) }
    fun toggleCloudSync() = update { it.copy(cloudSyncEnabled = !it.cloudSyncEnabled) }
    fun toggleCommunityFederation() = update { it.copy(communityFederationEnabled = !it.communityFederationEnabled) }
    fun togglePremiumAi() = update { it.copy(premiumAiEnabled = !it.premiumAiEnabled) }
    fun toggleAutoRecordTrusted() = update { it.copy(autoRecordTrusted = !it.autoRecordTrusted) }
    fun setEnhancedProtection(enabled: Boolean) = update { it.copy(enhancedProtectionEnabled = enabled) }
    fun setDisplayName(name: String) = update { it.copy(displayName = name.trim().ifBlank { defaults.displayName }) }

    fun resetForTesting() {
        appContext = null
        _prefs.value = defaults
    }

    private fun persist(prefs: UserPreferences) {
        val ctx = appContext ?: return
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("themeIsSangam", prefs.themeIsSangam)
            .putBoolean("dharmaModeEnabled", prefs.dharmaModeEnabled)
            .putBoolean("vastuDialingEnabled", prefs.vastuDialingEnabled)
            .putBoolean("autoRecordTrusted", prefs.autoRecordTrusted)
            .putBoolean("cloudSyncEnabled", prefs.cloudSyncEnabled)
            .putBoolean("communityFederationEnabled", prefs.communityFederationEnabled)
            .putBoolean("premiumAiEnabled", prefs.premiumAiEnabled)
            .putBoolean("enhancedProtectionEnabled", prefs.enhancedProtectionEnabled)
            .putString("displayName", prefs.displayName)
            .apply()
    }
}

object FakeBlockedNumberRepository {
    private val seed = listOf(
        BlockedNumber("+91 98765 00000", "Telemarketing"),
        BlockedNumber("+1 555 123 0000", "Fraud Alert"),
        BlockedNumber("Unknown", "Survey")
    )
    private val _blocked = MutableStateFlow(seed)
    val blocked: Flow<List<BlockedNumber>> = _blocked.asStateFlow()

    fun getAll(): List<BlockedNumber> = _blocked.value

    fun isBlocked(phone: String): Boolean =
        _blocked.value.any { PhoneNumbers.matches(it.phone, phone) || it.phone.equals(phone, ignoreCase = true) }

    fun report(phone: String, label: String = "Reported spam"): BlockedNumber {
        val entry = BlockedNumber(phone.trim(), label.trim().ifBlank { "Reported spam" })
        _blocked.value = listOf(entry) + _blocked.value.filterNot { PhoneNumbers.matches(it.phone, phone) }
        return entry
    }

    fun unblock(phone: String) {
        _blocked.value = _blocked.value.filterNot { PhoneNumbers.matches(it.phone, phone) || it.phone == phone }
    }

    fun resetForTesting() {
        _blocked.value = seed
    }
}

/**
 * Vault repository backed by EncryptedVaultStore when a Context is available.
 */
object FakeVaultRepository {
    private var appContext: Context? = null
    private val _records = mutableListOf<VaultRecord>()
    private val _recordsFlow = MutableStateFlow<List<VaultRecord>>(emptyList())
    val records: Flow<List<VaultRecord>> = _recordsFlow.asStateFlow()
    private var initialized = false
    private var lastBackup: List<VaultRecord> = emptyList()

    private fun publish() {
        _recordsFlow.value = _records.toList().sortedByDescending { it.timestamp }
    }

    private fun ensureInit(context: Context? = null) {
        if (context != null) appContext = context.applicationContext
        if (initialized) return
        initialized = true

        val ctx = appContext
        if (ctx != null) {
            val loaded = EncryptedVaultStore.loadEncryptedIndex(ctx)
            if (loaded.isNotEmpty()) {
                _records.clear()
                _records.addAll(loaded)
                publish()
                return
            }
        }

        val now = System.currentTimeMillis()
        _records.addAll(
            listOf(
                VaultRecord(
                    id = "v1",
                    displayName = "Guru Ji",
                    phone = "+91 98765 43210",
                    timestamp = now - (1000 * 60 * 30),
                    durationSeconds = 492,
                    direction = CallDirection.OUTGOING,
                    securityLevel = SecurityLevel.Secure,
                    source = RecordingSource.Internal,
                    encryptedFilePath = "vault/v1.enc"
                ),
                VaultRecord(
                    id = "v2",
                    displayName = "Temple Trust",
                    phone = "+91 22 1234 5678",
                    timestamp = now - (1000 * 60 * 60 * 20),
                    durationSeconds = 0,
                    direction = CallDirection.MISSED,
                    securityLevel = SecurityLevel.Standard,
                    source = RecordingSource.External,
                    encryptedFilePath = "vault/v2.enc"
                ),
                VaultRecord(
                    id = "v3",
                    displayName = "Aravind Sharma",
                    phone = "+91 99887 76655",
                    timestamp = now - (1000 * 60 * 60 * 4),
                    durationSeconds = 245,
                    direction = CallDirection.INCOMING,
                    securityLevel = SecurityLevel.Secure,
                    source = RecordingSource.Internal,
                    encryptedFilePath = "vault/v3.enc"
                )
            )
        )

        if (ctx != null) {
            _records.forEach { r ->
                EncryptedVaultStore.saveEncryptedRecording(ctx, r.id, "STUB_ENC_AUDIO_FOR_${r.displayName}")
            }
            EncryptedVaultStore.saveEncryptedIndex(ctx, _records)
        }
        publish()
    }

    fun initWithContext(context: Context) {
        ensureInit(context)
    }

    fun getAllRecords(context: Context? = null): List<VaultRecord> {
        ensureInit(context)
        return _records.toList().sortedByDescending { it.timestamp }
    }

    fun getFilteredRecords(
        context: Context? = null,
        sourceFilter: RecordingSource? = null,
        securityFilter: SecurityLevel? = null,
        query: String = ""
    ): List<VaultRecord> {
        ensureInit(context)
        val q = query.trim()
        return _records.filter { r ->
            (sourceFilter == null || r.source == sourceFilter) &&
                (securityFilter == null || r.securityLevel == securityFilter) &&
                (q.isBlank() ||
                    r.displayName.contains(q, ignoreCase = true) ||
                    (r.phone?.contains(q, ignoreCase = true) == true) ||
                    (r.transcriptSummary?.contains(q, ignoreCase = true) == true) ||
                    (r.aiInsight?.contains(q, ignoreCase = true) == true))
        }.sortedByDescending { it.timestamp }
    }

    fun getDateGroupedRecords(
        context: Context? = null,
        sourceFilter: RecordingSource? = null,
        query: String = ""
    ): Map<String, List<VaultRecord>> {
        ensureInit(context)
        val filtered = getFilteredRecords(context, sourceFilter, query = query)
        val groups = linkedMapOf<String, MutableList<VaultRecord>>()
        filtered.forEach { r ->
            val g = CallLogFormatter.relativeDayLabel(r.timestamp)
            groups.getOrPut(g) { mutableListOf() }.add(r)
        }
        return groups
    }

    fun addVaultRecord(record: VaultRecord, context: Context? = null) {
        ensureInit(context)
        val ctx = appContext ?: context
        val withPath = if (record.encryptedFilePath.isNotBlank()) {
            record
        } else if (ctx != null) {
            val path = EncryptedVaultStore.saveEncryptedRecording(ctx, record.id)
            record.copy(encryptedFilePath = path)
        } else record
        _records.removeAll { it.id == withPath.id }
        _records.add(0, withPath)
        if (ctx != null) {
            if (record.encryptedFilePath.isBlank()) {
                EncryptedVaultStore.saveEncryptedRecording(ctx, withPath.id, "STUB_ENC_AUDIO_FOR_${withPath.displayName}")
            }
            EncryptedVaultStore.saveEncryptedIndex(ctx, _records)
        }
        publish()
    }

    fun updateRecord(record: VaultRecord, context: Context? = null) {
        ensureInit(context)
        val index = _records.indexOfFirst { it.id == record.id }
        if (index >= 0) {
            _records[index] = record
            val ctx = appContext ?: context
            if (ctx != null) EncryptedVaultStore.saveEncryptedIndex(ctx, _records)
            publish()
        }
    }

    fun deleteRecord(id: String, context: Context? = null): Boolean {
        ensureInit(context)
        val removed = _records.removeAll { it.id == id }
        if (removed) {
            val ctx = appContext ?: context
            if (ctx != null) {
                EncryptedVaultStore.deleteRecording(ctx, id)
                EncryptedVaultStore.saveEncryptedIndex(ctx, _records)
            }
            publish()
        }
        return removed
    }

    fun playRecord(record: VaultRecord, context: Context? = null): String {
        ensureInit(context)
        val ctx = appContext ?: context
        return if (ctx != null) {
            EncryptedVaultStore.loadDecryptedRecording(ctx, record.encryptedFilePath)
        } else {
            "[decrypted-stub: ${record.id} for ${record.displayName} - no ctx]"
        }
    }

    fun exportEncryptedBundle(context: Context? = null): String {
        ensureInit(context)
        val ctx = appContext ?: context
        lastBackup = _records.toList()
        if (ctx != null) {
            EncryptedVaultStore.saveEncryptedIndex(ctx, _records)
            EncryptedVaultStore.saveBackupSnapshot(ctx, _records)
        }
        return "Encrypted export bundle created: ${_records.size} records • AES-256 (Keystore) + manifest. Path: internal/vault/backup.bundle.enc."
    }

    fun restoreFromBundle(context: Context? = null): String {
        ensureInit(context)
        val ctx = appContext ?: context
        val restored = when {
            ctx != null -> EncryptedVaultStore.loadBackupSnapshot(ctx).ifEmpty { lastBackup }
            else -> lastBackup
        }
        if (restored.isEmpty()) {
            return "No encrypted backup marker found. Create a backup before restoring."
        }
        _records.clear()
        _records.addAll(restored)
        if (ctx != null) {
            EncryptedVaultStore.saveEncryptedIndex(ctx, _records)
        }
        publish()
        return "Restore complete from encrypted archive. ${_records.size} records re-indexed."
    }

    fun exportJournal(context: Context? = null): String {
        ensureInit(context)
        val records = getAllRecords(context)
        val body = records.joinToString("\n") { record ->
            "- ${record.displayName} (${record.durationSeconds}s): ${record.aiInsight ?: record.transcriptSummary ?: "No insight yet"}"
        }
        return "Journal exported: ${records.size} entries.\n$body"
    }

    fun clearForTesting() {
        _records.clear()
        initialized = false
        lastBackup = emptyList()
        appContext = null
        publish()
    }
}
