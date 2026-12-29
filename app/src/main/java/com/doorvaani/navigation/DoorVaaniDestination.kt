package com.doorvaani.navigation

import com.doorvaani.utils.PhoneNumbers

/**
 * Navigation routes for DoorVaani.
 * Phone numbers are URL-encoded so +, spaces, and # survive routing.
 */
sealed class DoorVaaniDestination(val route: String) {
    data object Splash : DoorVaaniDestination("splash")
    data object Home : DoorVaaniDestination("home")
    data object DialPad : DoorVaaniDestination("dialpad") {
        const val ROUTE_WITH_NUMBER = "dialpad/{number}"
        fun createRoute(number: String? = null) =
            if (number.isNullOrBlank()) "dialpad" else "dialpad/${PhoneNumbers.encodeForRoute(number)}"
    }
    data object Contacts : DoorVaaniDestination("contacts")
    data object Recents : DoorVaaniDestination("recents")
    data object Settings : DoorVaaniDestination("settings")
    data object AddContact : DoorVaaniDestination("add_contact") {
        const val ROUTE = "add_contact?number={number}"
        fun createRoute(number: String? = null) =
            if (number.isNullOrBlank()) "add_contact?number=" else "add_contact?number=${PhoneNumbers.encodeForRoute(number)}"
    }
    data object ActiveCall : DoorVaaniDestination("activecall") {
        const val ROUTE = "activecall/{number}"
        fun createRoute(number: String) = "activecall/${PhoneNumbers.encodeForRoute(number)}"
    }
    data object IncomingCall : DoorVaaniDestination("incomingcall") {
        const val ROUTE = "incomingcall/{number}"
        fun createRoute(number: String) = "incomingcall/${PhoneNumbers.encodeForRoute(number)}"
    }
    data object Vault : DoorVaaniDestination("vault")
    data object Shield : DoorVaaniDestination("shield")
    data object ContactDetail : DoorVaaniDestination("contact_detail") {
        const val ROUTE = "contact_detail/{id}"
        fun createRoute(id: String) = "contact_detail/$id"
    }

    companion object {
        val bottomNavDestinations = listOf(Home, DialPad, Contacts, Settings)

        fun hidesBottomNav(route: String?): Boolean {
            if (route == null) return false
            return route == Splash.route ||
                route.startsWith("activecall") ||
                route.startsWith("incomingcall")
        }

        fun isDialPadRoute(route: String?): Boolean {
            if (route == null) return false
            return route == DialPad.route || route.startsWith("dialpad/")
        }
    }
}
