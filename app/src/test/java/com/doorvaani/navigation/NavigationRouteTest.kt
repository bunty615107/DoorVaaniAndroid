package com.doorvaani.navigation

import com.doorvaani.utils.PhoneNumbers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationRouteTest {
    @Test
    fun dialPadRouteEncodesPhoneNumbers() {
        val route = DoorVaaniDestination.DialPad.createRoute("+91 98765 43210")
        assertTrue(route.startsWith("dialpad/"))
        assertFalse(route.contains(" "))
        val encoded = route.removePrefix("dialpad/")
        assertEquals("+91 98765 43210", PhoneNumbers.decodeFromRoute(encoded))
    }

    @Test
    fun activeAndIncomingRoutesEncodeNumbers() {
        val number = "+91 22 1234 5678"
        assertEquals(number, PhoneNumbers.decodeFromRoute(DoorVaaniDestination.ActiveCall.createRoute(number).substringAfter("/")))
        assertEquals(number, PhoneNumbers.decodeFromRoute(DoorVaaniDestination.IncomingCall.createRoute(number).substringAfter("/")))
    }

    @Test
    fun bottomNavHiddenOnCallScreens() {
        assertTrue(DoorVaaniDestination.hidesBottomNav("splash"))
        assertTrue(DoorVaaniDestination.hidesBottomNav("activecall/%2B91"))
        assertTrue(DoorVaaniDestination.hidesBottomNav("incomingcall/999"))
        assertFalse(DoorVaaniDestination.hidesBottomNav("home"))
        assertTrue(DoorVaaniDestination.isDialPadRoute("dialpad/%2B9198"))
    }
}
