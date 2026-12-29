package com.doorvaani.domain

import com.doorvaani.domain.model.SecurityLevel
import com.doorvaani.domain.model.VaultRecord

/**
 * Deterministic on-device insight generator used by Vault premium AI.
 * Pure Kotlin so unit tests can cover themes, mantras, and duration notes.
 */
object InsightGenerator {
    fun generate(record: VaultRecord): String {
        val theme = if (record.securityLevel == SecurityLevel.Secure) {
            "Spiritual guidance and deep presence"
        } else {
            "Practical daily connection"
        }
        val mantra = if (isSpiritualContact(record.displayName)) {
            "ॐ शान्ति — Be the calm in the call."
        } else {
            "The impediment to action advances action. What stands in the way becomes the way."
        }
        val durationNote = if (record.durationSeconds > 300) {
            "Extended exchange — prioritize reflection."
        } else {
            "Brief but purposeful contact."
        }
        return "Premium AI (local): $theme. $durationNote Suggested mantra: $mantra (for ${record.displayName})"
    }

    fun isSpiritualContact(name: String): Boolean {
        return name.contains("Guru", ignoreCase = true) ||
            name.contains("Ji", ignoreCase = true) ||
            name.contains("Temple", ignoreCase = true)
    }
}
