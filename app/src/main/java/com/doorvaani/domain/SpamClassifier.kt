package com.doorvaani.domain

import com.doorvaani.utils.PhoneNumbers

/**
 * Lightweight on-device spam heuristic for Shield of Sangam.
 * Known community numbers stay allowed; repeated unknown short codes and
 * reported numbers are treated as suspicious.
 */
object SpamClassifier {
    data class Verdict(
        val blocked: Boolean,
        val score: Float,
        val reason: String
    )

    fun classify(
        number: String,
        blockedNumbers: Set<String>,
        knownContact: Boolean,
        enhancedProtection: Boolean
    ): Verdict {
        val sanitized = PhoneNumbers.sanitize(number)
        val digits = PhoneNumbers.digitsOnly(sanitized)

        if (blockedNumbers.any { PhoneNumbers.matches(it, sanitized) }) {
            return Verdict(true, 0.95f, "Reported by you or the Sangam community")
        }
        if (knownContact) {
            return Verdict(false, 0.05f, "Known contact")
        }
        if (!enhancedProtection) {
            return Verdict(false, 0.2f, "Enhanced protection is off")
        }
        if (digits.length in 3..6) {
            return Verdict(true, 0.72f, "Short code often used for surveys or fraud")
        }
        if (digits.startsWith("140") || digits.startsWith("1600")) {
            return Verdict(true, 0.8f, "Telemarketing prefix")
        }
        return Verdict(false, 0.35f, "Unknown number")
    }

    fun threatLevel(blockedCount: Int, reports: Int): Float {
        val raw = 0.25f + (blockedCount * 0.04f) + (reports * 0.03f)
        return raw.coerceIn(0.1f, 0.95f)
    }

    fun threatLabel(level: Float): String = when {
        level > 0.7f -> "High"
        level > 0.4f -> "Elevated"
        else -> "Low"
    }
}
