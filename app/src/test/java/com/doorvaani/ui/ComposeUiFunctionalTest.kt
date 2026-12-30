package com.doorvaani.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.doorvaani.TestReset
import com.doorvaani.domain.model.CallState
import com.doorvaani.domain.model.RecentCall
import com.doorvaani.domain.model.UserPreferences
import com.doorvaani.domain.repository.FakeContactRepository
import com.doorvaani.domain.repository.FakeRecentsRepository
import com.doorvaani.ui.screens.ActiveCallScreen
import com.doorvaani.ui.screens.AddContactScreen
import com.doorvaani.ui.screens.ContactDetailScreen
import com.doorvaani.ui.screens.ContactsScreen
import com.doorvaani.ui.screens.DialPadScreen
import com.doorvaani.ui.screens.HomeDashboardScreen
import com.doorvaani.ui.screens.IncomingCallScreen
import com.doorvaani.ui.screens.RecentsScreen
import com.doorvaani.ui.screens.SettingsScreen
import com.doorvaani.ui.screens.ShieldScreen
import com.doorvaani.ui.screens.VaultScreen
import com.doorvaani.ui.theme.DoorVaaniTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w411dp-h891dp")
class ComposeUiFunctionalTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setup() {
        TestReset.all()
    }

    private fun setDoorVaaniContent(content: @Composable () -> Unit) {
        composeRule.setContent {
            DoorVaaniTheme(reduceMotion = true, content = content)
        }
    }

    @Test
    fun dialPadTypesNumberAndPlacesCall() {
        var called: String? = null
        setDoorVaaniContent {
            DialPadScreen(onCall = { called = it })
        }
        composeRule.onNodeWithContentDescription("9 WXYZ").performClick()
        composeRule.onNodeWithContentDescription("9 WXYZ").performClick()
        composeRule.onNodeWithContentDescription("9 WXYZ").performClick()
        composeRule.onNodeWithText("CALL").performClick()
        assertEquals("999", called)
    }

    @Test
    fun contactsSearchFiltersCards() {
        setDoorVaaniContent {
            ContactsScreen(onCallContact = {}, onMessageContact = {}, onOpenDetail = {})
        }
        composeRule.onNodeWithText("Guru Ji").assertIsDisplayed()
        composeRule.onNode(hasSetTextAction()).performTextInput("Yoga")
        composeRule.onNodeWithText("Meera Patel").assertIsDisplayed()
    }

    @Test
    fun homeShowsGreetingAndOpensKeypad() {
        var opened = false
        setDoorVaaniContent {
            HomeDashboardScreen(
                prefs = UserPreferences(),
                onToggleDharma = {},
                onToggleVastu = {},
                onOpenKeypad = { opened = true },
                onQuickCall = {},
                recentCalls = FakeRecentsRepository.getRecentCalls(3),
                weeklyFlow = 2
            )
        }
        composeRule.onNodeWithText("Namaste, Aravind").assertIsDisplayed()
        composeRule.onNodeWithText("Open Keypad").performClick()
        assertTrue(opened)
        composeRule.onNodeWithText("Guru Ji").assertIsDisplayed()
    }

    @Test
    fun settingsThemeAndVaultNavigation() {
        var sangam = false
        var vault = false
        setDoorVaaniContent {
            SettingsScreen(
                currentPrefs = UserPreferences(),
                onThemeToggle = { sangam = it },
                onDharmaToggle = {},
                onVastuToggle = {},
                onNavigateToVault = { vault = true }
            )
        }
        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        composeRule.onNodeWithText("DoorVaani (Light)").assertIsDisplayed()
        composeRule.onNodeWithText("Knowledge Vault").performScrollTo().performClick()
        assertTrue(vault)
        assertTrue(!sangam)
        composeRule.onNodeWithText("Open Autostart settings").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun incomingCallAcceptAndDeclineCallbacks() {
        var accepted = false
        var declined = false
        setDoorVaaniContent {
            IncomingCallScreen(
                number = "+91 99887 76655",
                contactName = "Aravind Sharma",
                onAccept = { accepted = true },
                onDecline = { declined = true }
            )
        }
        composeRule.onNodeWithText("Aravind Sharma").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Accept").performClick()
        assertTrue(accepted)
        composeRule.onNodeWithContentDescription("Decline").performClick()
        assertTrue(declined)
    }

    @Test
    fun activeCallMuteHoldAndEnd() {
        var muted = false
        var held = false
        var ended = false
        setDoorVaaniContent {
            ActiveCallScreen(
                number = "+91 98765 43210",
                contactName = "Guru Ji",
                callState = CallState.Active("+91 98765 43210", System.currentTimeMillis()),
                onEndCall = { ended = true },
                onToggleMute = { muted = true },
                onToggleHold = { held = true }
            )
        }
        composeRule.onNodeWithText("Guru Ji").assertIsDisplayed()
        composeRule.onNodeWithText("MUTE").performClick()
        composeRule.onNodeWithText("HOLD").performClick()
        composeRule.onNodeWithContentDescription("End call").performClick()
        assertTrue(muted && held && ended)
    }

    @Test
    fun addContactSavesAndReturnsContact() {
        var savedName: String? = null
        setDoorVaaniContent {
            AddContactScreen(
                initialNumber = "9000011111",
                onSaved = { savedName = it.name },
                onCancel = {}
            )
        }
        composeRule.onAllNodes(hasSetTextAction())[0].performTextInput("Kiran")
        composeRule.onNodeWithText("Save").performClick()
        assertEquals("Kiran", savedName)
        assertTrue(FakeContactRepository.searchContacts("Kiran").isNotEmpty())
    }

    @Test
    fun recentsFilterShowsSeededCalls() {
        setDoorVaaniContent {
            RecentsScreen(
                recentCalls = FakeRecentsRepository.getRecentCalls(10),
                onCall = {},
                onOpenDialPad = {}
            )
        }
        composeRule.onNodeWithText("Guru Ji").assertIsDisplayed()
        composeRule.onNodeWithText("Missed").performClick()
        composeRule.onNodeWithText("Temple Trust").assertIsDisplayed()
    }

    @Test
    fun contactDetailShowsSelectedContact() {
        setDoorVaaniContent {
            ContactDetailScreen(contactId = "c3")
        }
        composeRule.onNodeWithText("Aravind Sharma").assertIsDisplayed()
        composeRule.onNodeWithText("Vedic Astrologer").assertIsDisplayed()
    }

    @Test
    fun vaultAndShieldRenderCoreActions() {
        setDoorVaaniContent {
            VaultScreen(premiumAiEnabled = true)
        }
        composeRule.onNodeWithText("Archive Vault").assertIsDisplayed()
    }

    @Test
    fun shieldRendersCoreActions() {
        setDoorVaaniContent {
            ShieldScreen()
        }
        composeRule.onNodeWithText("Shield of Sangam").assertIsDisplayed()
        composeRule.onNodeWithText("Report New Spam").performScrollTo().assertIsDisplayed()
    }
}
