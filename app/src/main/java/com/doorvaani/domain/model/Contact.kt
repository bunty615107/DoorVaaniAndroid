package com.doorvaani.domain.model

/**
 * Core Contact entity (LLD §9).
 */
data class Contact(
    val id: String,
    val name: String,
    val phone: String,
    val role: String = "",
    val avatarInitial: String = name.take(1).uppercase().ifBlank { "?" },
    val avatarColorSeed: Int = 0,
    val lastContacted: Long? = null,
    val notes: String = "",
    val isFavorite: Boolean = false,
    val savedMantra: String = ""
)

/**
 * Recent call / channel for Home "Recent Channels" and the full recents list.
 */
data class RecentCall(
    val id: String,
    val contact: Contact? = null,
    val displayName: String,
    val phone: String,
    val timestamp: Long,
    val durationSeconds: Int = 0,
    val direction: CallDirection,
    val status: CallStatus = CallStatus.COMPLETED
)

enum class CallDirection {
    OUTGOING, INCOMING, MISSED
}

enum class CallStatus {
    COMPLETED, MISSED, REJECTED
}

enum class RecentsFilter {
    ALL, MISSED, INCOMING, OUTGOING
}

/**
 * User preferences (focus modes, theme, privacy, shield).
 */
data class UserPreferences(
    val themeIsSangam: Boolean = false,
    val dharmaModeEnabled: Boolean = false,
    val vastuDialingEnabled: Boolean = true,
    val autoRecordTrusted: Boolean = false,
    val cloudSyncEnabled: Boolean = false,
    val communityFederationEnabled: Boolean = false,
    val premiumAiEnabled: Boolean = false,
    val enhancedProtectionEnabled: Boolean = true,
    val displayName: String = "Aravind"
)

/**
 * Call state machine (Agent D full lifecycle).
 */
sealed interface CallState {
    data object Idle : CallState
    data class Dialing(val number: String) : CallState
    data class Ringing(val number: String) : CallState
    data class Active(val number: String, val startTimeMillis: Long) : CallState
    data class Ended(val number: String, val durationSeconds: Int, val reason: String = "") : CallState
}

/**
 * Vault / Archive Recording entity.
 */
data class VaultRecord(
    val id: String,
    val displayName: String,
    val phone: String? = null,
    val timestamp: Long,
    val durationSeconds: Int,
    val direction: CallDirection,
    val securityLevel: SecurityLevel,
    val source: RecordingSource,
    val encryptedFilePath: String,
    val aiInsight: String? = null,
    val transcriptSummary: String? = null
)

enum class SecurityLevel {
    Secure,
    Standard
}

enum class RecordingSource {
    Internal,
    External
}

data class BlockedNumber(
    val phone: String,
    val label: String,
    val reportedAt: Long = System.currentTimeMillis()
)
