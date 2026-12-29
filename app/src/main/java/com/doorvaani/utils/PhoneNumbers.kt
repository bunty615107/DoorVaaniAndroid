package com.doorvaani.utils

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Phone-number helpers used by dialing, search, navigation, and spam checks.
 * Keeps +, *, and # so USSD / international numbers survive formatting and routing.
 */
object PhoneNumbers {
    private val ALLOWED = setOf('+', '*', '#')

    fun sanitize(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val builder = StringBuilder()
        trimmed.forEachIndexed { index, ch ->
            when {
                ch.isDigit() -> builder.append(ch)
                ch == '+' && index == 0 -> builder.append(ch)
                ch in ALLOWED && ch != '+' -> builder.append(ch)
            }
        }
        return builder.toString()
    }

    fun digitsOnly(raw: String): String = raw.filter { it.isDigit() }

    fun lastSignificantDigits(raw: String, count: Int = 10): String {
        val digits = digitsOnly(raw)
        return if (digits.length <= count) digits else digits.takeLast(count)
    }

    fun matches(a: String, b: String): Boolean {
        val left = lastSignificantDigits(a)
        val right = lastSignificantDigits(b)
        if (left.isEmpty() || right.isEmpty()) return false
        return left == right || left.endsWith(right) || right.endsWith(left)
    }

    fun isValidForCall(raw: String): Boolean {
        val sanitized = sanitize(raw)
        if (sanitized.startsWith("*") || sanitized.startsWith("#")) {
            return sanitized.length >= 2
        }
        return digitsOnly(sanitized).length >= 3
    }

    fun encodeForRoute(raw: String): String {
        return URLEncoder.encode(raw, StandardCharsets.UTF_8.name()).replace("+", "%20")
    }

    fun decodeFromRoute(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return try {
            URLDecoder.decode(raw, StandardCharsets.UTF_8.name())
        } catch (_: Exception) {
            raw
        }
    }

    fun t9Digits(text: String): String {
        val map = mapOf(
            'a' to '2', 'b' to '2', 'c' to '2',
            'd' to '3', 'e' to '3', 'f' to '3',
            'g' to '4', 'h' to '4', 'i' to '4',
            'j' to '5', 'k' to '5', 'l' to '5',
            'm' to '6', 'n' to '6', 'o' to '6',
            'p' to '7', 'q' to '7', 'r' to '7', 's' to '7',
            't' to '8', 'u' to '8', 'v' to '8',
            'w' to '9', 'x' to '9', 'y' to '9', 'z' to '9'
        )
        return text.lowercase().mapNotNull { ch ->
            when {
                ch.isDigit() -> ch
                else -> map[ch]
            }
        }.joinToString("")
    }
}
