package com.doorvaani.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumbersTest {
    @Test
    fun sanitizeKeepsLeadingPlusAndUssd() {
        assertEquals("+919876543210", PhoneNumbers.sanitize("+91 98765 43210"))
        assertEquals("*123#", PhoneNumbers.sanitize("*123#"))
        assertEquals("9876543210", PhoneNumbers.sanitize("98-765-43210"))
    }

    @Test
    fun matchesIgnoresFormattingAndCountryCodeTail() {
        assertTrue(PhoneNumbers.matches("+91 98765 43210", "9876543210"))
        assertTrue(PhoneNumbers.matches("+91 98765 43210", "+919876543210"))
        assertFalse(PhoneNumbers.matches("9876543210", "9123456789"))
    }

    @Test
    fun validForCallRequiresDigitsOrUssd() {
        assertTrue(PhoneNumbers.isValidForCall("123"))
        assertTrue(PhoneNumbers.isValidForCall("*121#"))
        assertFalse(PhoneNumbers.isValidForCall("12"))
        assertFalse(PhoneNumbers.isValidForCall(""))
    }

    @Test
    fun routeEncodingRoundTripPreservesPlusAndSpaces() {
        val raw = "+91 98765 43210"
        val encoded = PhoneNumbers.encodeForRoute(raw)
        assertFalse(encoded.contains(" "))
        assertEquals(raw, PhoneNumbers.decodeFromRoute(encoded))
    }

    @Test
    fun t9MapsLettersToDigits() {
        assertEquals("4878", PhoneNumbers.t9Digits("Guru"))
        assertEquals("2", PhoneNumbers.t9Digits("A"))
    }
}
