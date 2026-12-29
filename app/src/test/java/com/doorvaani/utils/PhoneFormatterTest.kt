package com.doorvaani.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneFormatterTest {
    @Test
    fun formatsTenDigitIndianLocalNumber() {
        assertEquals("987 654 3210", PhoneFormatter.format("9876543210"))
    }

    @Test
    fun preservesCountryCode() {
        val formatted = PhoneFormatter.format("+91 98765 43210")
        assertTrue(formatted.startsWith("+"))
        assertTrue(formatted.contains("98765"))
    }

    @Test
    fun shortNumbersStayReadable() {
        assertEquals("12", PhoneFormatter.format("12"))
        assertEquals("123 4", PhoneFormatter.format("1234"))
    }

    @Test
    fun validationDelegatesToPhoneNumbers() {
        assertTrue(PhoneFormatter.isValidForCall("999"))
    }
}
