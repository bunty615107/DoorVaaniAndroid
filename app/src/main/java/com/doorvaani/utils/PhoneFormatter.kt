package com.doorvaani.utils

/**
 * Reusable phone number formatter.
 * Preserves a leading + and USSD characters while grouping digits for display.
 */
object PhoneFormatter {
    fun format(raw: String): String {
        if (raw.isBlank()) return ""
        val sanitized = PhoneNumbers.sanitize(raw)
        if (sanitized.isEmpty()) return raw.trim()

        val hasPlus = sanitized.startsWith("+")
        val body = if (hasPlus) sanitized.drop(1) else sanitized
        val digitsAndUssd = body.filter { it.isDigit() || it == '*' || it == '#' }

        val grouped = when {
            digitsAndUssd.length <= 3 -> digitsAndUssd
            digitsAndUssd.length <= 6 -> "${digitsAndUssd.substring(0, 3)} ${digitsAndUssd.substring(3)}"
            digitsAndUssd.length <= 10 -> {
                "${digitsAndUssd.substring(0, 3)} ${digitsAndUssd.substring(3, 6)} ${digitsAndUssd.substring(6)}"
            }
            digitsAndUssd.length == 12 && digitsAndUssd.startsWith("91") -> {
                "+91 ${digitsAndUssd.substring(2, 7)} ${digitsAndUssd.substring(7)}"
            }
            else -> digitsAndUssd.chunked(3).joinToString(" ")
        }

        return when {
            hasPlus && !grouped.startsWith("+") -> "+$grouped"
            else -> grouped
        }
    }

    fun isValidForCall(raw: String): Boolean = PhoneNumbers.isValidForCall(raw)
}
