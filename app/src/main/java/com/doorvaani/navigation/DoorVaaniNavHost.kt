package com.doorvaani.navigation

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.doorvaani.domain.model.CallState
import com.doorvaani.domain.repository.FakeContactRepository
import com.doorvaani.domain.repository.FakeRecentsRepository
import com.doorvaani.domain.repository.FakeVaultRepository
import com.doorvaani.platform.DefaultDialerRole
import com.doorvaani.platform.TelecomRuntime
import com.doorvaani.platform.VivoCallRecordingImporter
import com.doorvaani.platform.rememberPermissionHelper
import com.doorvaani.telecom.CallSession
import com.doorvaani.ui.screens.*
import com.doorvaani.utils.PhoneNumbers
import com.doorvaani.viewmodels.CallViewModel
import com.doorvaani.viewmodels.SimpleHomeViewModel
import android.app.Activity

/**
 * Root NavHost + Scaffold with BottomNav.
 * Call flow, recents, contact create/detail, vault, and shield are wired here.
 */
@Composable
fun DoorVaaniNavHost(
    modifier: Modifier = Modifier,
    startInSplash: Boolean = true,
    initialDialNumber: String = "",
    incomingNumber: String = "",
    showInCall: Boolean = false
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val context = LocalContext.current
    val permissionHelper = rememberPermissionHelper()
    val session by CallSession.snapshot.collectAsState()

    LaunchedEffect(Unit) {
        FakeVaultRepository.initWithContext(context)
        permissionHelper.requestDialerPermissions {
            FakeContactRepository.refreshDeviceContacts(context)
            FakeRecentsRepository.refreshFromDevice(context)
            VivoCallRecordingImporter.importAvailable(context)
        }
        (context as? Activity)?.let { activity ->
            if (TelecomRuntime.useRealCalls(context) && !DefaultDialerRole.isHeld(context)) {
                DefaultDialerRole.request(activity)
            }
        }
    }

    val callViewModel: CallViewModel = viewModel()
    val callState by callViewModel.callState.collectAsState()
    val homeViewModel: SimpleHomeViewModel = viewModel()
    val prefs by homeViewModel.prefs.collectAsState()
    val recentCalls by homeViewModel.recentCalls.collectAsState()
    val weeklyFlow by homeViewModel.weeklyFlow.collectAsState()

    val showBottomNav = !DoorVaaniDestination.hidesBottomNav(currentDestination?.route)

    LaunchedEffect(incomingNumber, session.ringing, session.callState, showInCall) {
        val ringingNumber = when {
            incomingNumber.isNotBlank() -> incomingNumber
            session.ringing -> CallSession.currentNumber()
            else -> ""
        }
        if (ringingNumber.isNotBlank() && (session.ringing || incomingNumber.isNotBlank())) {
            callViewModel.bindIncomingFromTelecom(ringingNumber, context)
            navController.navigate(DoorVaaniDestination.IncomingCall.createRoute(ringingNumber)) {
                launchSingleTop = true
            }
        } else if (showInCall || session.callState is CallState.Active || session.callState is CallState.Dialing) {
            val number = CallSession.currentNumber().ifBlank {
                (session.callState as? CallState.Active)?.number
                    ?: (session.callState as? CallState.Dialing)?.number
                    ?: ""
            }
            if (number.isNotBlank()) {
                navController.navigate(DoorVaaniDestination.ActiveCall.createRoute(number)) {
                    launchSingleTop = true
                }
            }
        }
    }

    fun placeCall(number: String) {
        permissionHelper.requestCallPermission { granted ->
            if (!granted) {
                com.doorvaani.platform.CallIntents.place(context, number, false)
                return@requestCallPermission
            }
            val real = TelecomRuntime.useRealCalls(context)
            val ownsInCallUi = real && DefaultDialerRole.isHeld(context)
            if (real && !ownsInCallUi) {
                // System Phone / Vivo dialer shows the live in-call UI until DoorVaani is default.
                com.doorvaani.platform.CallIntents.place(context, number, true)
                return@requestCallPermission
            }
            callViewModel.startCall(number, context)
            navController.navigate(DoorVaaniDestination.ActiveCall.createRoute(number))
        }
    }

    fun openSms(phone: String) {
        try {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("smsto:${Uri.encode(phone)}")
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (showBottomNav) {
                DoorVaaniBottomNavBar(
                    navController = navController,
                    currentDestination = currentDestination,
                    onTabSelected = { }
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = when {
                initialDialNumber.isNotBlank() -> DoorVaaniDestination.DialPad.createRoute(initialDialNumber)
                startInSplash -> DoorVaaniDestination.Splash.route
                else -> DoorVaaniDestination.Home.route
            },
            modifier = modifier.padding(innerPadding)
        ) {
            composable(DoorVaaniDestination.Splash.route) {
                SplashScreen(
                    onFinished = {
                        navController.navigate(DoorVaaniDestination.Home.route) {
                            popUpTo(DoorVaaniDestination.Splash.route) { inclusive = true }
                        }
                    }
                )
            }

            composable(DoorVaaniDestination.Home.route) {
                HomeDashboardScreen(
                    prefs = prefs,
                    onToggleDharma = { homeViewModel.toggleDharma() },
                    onToggleVastu = { homeViewModel.toggleVastu() },
                    onOpenKeypad = {
                        navController.navigate(DoorVaaniDestination.DialPad.route)
                    },
                    onQuickCall = { number ->
                        navController.navigate(DoorVaaniDestination.DialPad.createRoute(number))
                    },
                    onNavigateToContacts = {
                        navController.navigate(DoorVaaniDestination.Contacts.route)
                    },
                    onViewAllRecents = {
                        navController.navigate(DoorVaaniDestination.Recents.route)
                    },
                    onSimulateIncoming = { number ->
                        navController.navigate(DoorVaaniDestination.IncomingCall.createRoute(number))
                    },
                    recentCalls = recentCalls,
                    weeklyFlow = weeklyFlow
                )
            }

            composable(DoorVaaniDestination.Recents.route) {
                RecentsScreen(
                    recentCalls = recentCalls,
                    onCall = { number -> placeCall(number) },
                    onOpenDialPad = { number ->
                        navController.navigate(DoorVaaniDestination.DialPad.createRoute(number))
                    }
                )
            }

            composable(
                route = DoorVaaniDestination.DialPad.ROUTE_WITH_NUMBER,
                arguments = listOf(navArgument("number") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                })
            ) { backStackEntry ->
                val prefilled = PhoneNumbers.decodeFromRoute(backStackEntry.arguments?.getString("number"))
                DialPadScreen(
                    initialNumber = prefilled,
                    onCall = { number -> placeCall(number) },
                    onAddContact = { number ->
                        navController.navigate(DoorVaaniDestination.AddContact.createRoute(number))
                    },
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(DoorVaaniDestination.DialPad.route) {
                DialPadScreen(
                    initialNumber = "",
                    onCall = { number -> placeCall(number) },
                    onAddContact = { number ->
                        navController.navigate(DoorVaaniDestination.AddContact.createRoute(number))
                    },
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(DoorVaaniDestination.Contacts.route) {
                ContactsScreen(
                    onCallContact = { contact -> placeCall(contact.phone) },
                    onMessageContact = { contact -> openSms(contact.phone) },
                    onOpenDetail = { id ->
                        navController.navigate(DoorVaaniDestination.ContactDetail.createRoute(id))
                    },
                    onAddContact = {
                        navController.navigate(DoorVaaniDestination.AddContact.createRoute())
                    }
                )
            }

            composable(
                route = DoorVaaniDestination.AddContact.ROUTE,
                arguments = listOf(navArgument("number") {
                    type = NavType.StringType
                    defaultValue = ""
                })
            ) { backStackEntry ->
                val number = PhoneNumbers.decodeFromRoute(backStackEntry.arguments?.getString("number"))
                AddContactScreen(
                    initialNumber = number,
                    onSaved = { contact ->
                        navController.navigate(DoorVaaniDestination.ContactDetail.createRoute(contact.id)) {
                            popUpTo(DoorVaaniDestination.Contacts.route)
                        }
                    },
                    onCancel = { navController.popBackStack() }
                )
            }

            composable(DoorVaaniDestination.Settings.route) {
                SettingsScreen(
                    currentPrefs = prefs,
                    onThemeToggle = { isSangam -> homeViewModel.setTheme(isSangam) },
                    onDharmaToggle = { homeViewModel.toggleDharma() },
                    onVastuToggle = { homeViewModel.toggleVastu() },
                    onCloudSyncToggle = { homeViewModel.toggleCloudSync() },
                    onCommunityFederationToggle = { homeViewModel.toggleCommunityFederation() },
                    onPremiumAiToggle = { homeViewModel.togglePremiumAi() },
                    onAutoRecordToggle = { homeViewModel.toggleAutoRecordTrusted() },
                    onNavigateToVault = { navController.navigate(DoorVaaniDestination.Vault.route) },
                    onNavigateToShield = { navController.navigate(DoorVaaniDestination.Shield.route) }
                )
            }

            composable(
                route = DoorVaaniDestination.ActiveCall.ROUTE,
                arguments = listOf(navArgument("number") {
                    type = NavType.StringType
                    defaultValue = ""
                })
            ) { backStackEntry ->
                val number = PhoneNumbers.decodeFromRoute(backStackEntry.arguments?.getString("number"))
                val isMuted by callViewModel.isMuted.collectAsState()
                val isSpeaker by callViewModel.isSpeaker.collectAsState()
                val isOnHold by callViewModel.isOnHold.collectAsState()
                val isRecording by callViewModel.isRecording.collectAsState()
                val isBluetooth by callViewModel.isBluetooth.collectAsState()
                val dtmfDigits by callViewModel.dtmfDigits.collectAsState()
                val conferenceLabel by callViewModel.conferenceLabel.collectAsState()
                val contactName = FakeContactRepository.findByPhone(number)?.name

                BackHandler {
                    callViewModel.endCall()
                    navController.popBackStack(DoorVaaniDestination.Home.route, false)
                }
                ActiveCallScreen(
                    number = number,
                    contactName = contactName,
                    callState = callState,
                    onEndCall = {
                        callViewModel.endCall()
                        navController.popBackStack(DoorVaaniDestination.Home.route, false)
                    },
                    onToggleMute = { callViewModel.toggleMute() },
                    onToggleSpeaker = { callViewModel.toggleSpeaker() },
                    onToggleHold = { callViewModel.toggleHold() },
                    onToggleRecord = { callViewModel.toggleRecording(context) },
                    onToggleBluetooth = { callViewModel.toggleBluetooth() },
                    onDtmf = { callViewModel.appendDtmf(it) },
                    onAddCall = { callViewModel.addCallParticipant() },
                    onMerge = { callViewModel.mergeConference() },
                    isMuted = isMuted,
                    isSpeaker = isSpeaker,
                    isOnHold = isOnHold,
                    isRecording = isRecording,
                    isBluetooth = isBluetooth,
                    dtmfDigits = dtmfDigits,
                    conferenceLabel = conferenceLabel
                )
            }

            composable(
                route = DoorVaaniDestination.IncomingCall.ROUTE,
                arguments = listOf(navArgument("number") {
                    type = NavType.StringType
                    defaultValue = ""
                })
            ) { backStackEntry ->
                val number = PhoneNumbers.decodeFromRoute(backStackEntry.arguments?.getString("number"))
                val contact = FakeContactRepository.findByPhone(number)
                BackHandler {
                    callViewModel.declineIncoming(number)
                    navController.popBackStack(DoorVaaniDestination.Home.route, false)
                }
                IncomingCallScreen(
                    number = number,
                    contactName = contact?.name ?: "Unknown",
                    location = contact?.role ?: "Unknown location",
                    onAccept = {
                        callViewModel.acceptIncoming(number, context)
                        navController.navigate(DoorVaaniDestination.ActiveCall.createRoute(number)) {
                            popUpTo(DoorVaaniDestination.IncomingCall.ROUTE) { inclusive = true }
                        }
                    },
                    onDecline = {
                        callViewModel.declineIncoming(number)
                        navController.popBackStack(DoorVaaniDestination.Home.route, false)
                    }
                )
            }

            composable(DoorVaaniDestination.Vault.route) {
                VaultScreen(premiumAiEnabled = prefs.premiumAiEnabled)
            }

            composable(DoorVaaniDestination.Shield.route) {
                ShieldScreen(
                    federationEnabled = prefs.communityFederationEnabled,
                    enhancedProtectionEnabled = prefs.enhancedProtectionEnabled,
                    onToggleFederation = { homeViewModel.toggleCommunityFederation() },
                    onToggleEnhanced = { homeViewModel.setEnhancedProtection(it) }
                )
            }

            composable(
                route = DoorVaaniDestination.ContactDetail.ROUTE,
                arguments = listOf(navArgument("id") { defaultValue = "" })
            ) { backStackEntry ->
                val id = backStackEntry.arguments?.getString("id") ?: ""
                ContactDetailScreen(
                    contactId = id,
                    onCall = { phone -> placeCall(phone) },
                    onMessage = { phone -> openSms(phone) },
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
