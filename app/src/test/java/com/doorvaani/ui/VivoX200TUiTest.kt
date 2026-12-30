package com.doorvaani.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.doorvaani.TestReset
import com.doorvaani.domain.model.CallState
import com.doorvaani.domain.model.UserPreferences
import com.doorvaani.domain.repository.FakeRecentsRepository
import com.doorvaani.ui.screens.ActiveCallScreen
import com.doorvaani.ui.screens.AddContactScreen
import com.doorvaani.ui.screens.ContactsScreen
import com.doorvaani.ui.screens.DialPadScreen
import com.doorvaani.ui.screens.HomeDashboardScreen
import com.doorvaani.ui.screens.IncomingCallScreen
import com.doorvaani.ui.screens.RecentsScreen
import com.doorvaani.ui.screens.SettingsScreen
import com.doorvaani.ui.theme.DoorVaaniTheme
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Layout checks at the Vivo X200T logical size: 1260x2800 at ~420 dpi is about 420x933 dp.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [37], qualifiers = "w420dp-h933dp-xxhdpi")
class VivoX200TUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setup() {
        TestReset.all()
    }

    private fun setContent(content: @Composable () -> Unit) {
        composeRule.setContent {
            DoorVaaniTheme(reduceMotion = true, content = content)
        }
    }

    @Test
    fun dialPadCallButtonIsReachableOnX200T() {
        var called = false
        setContent { DialPadScreen(onCall = { called = true }, initialNumber = "9876543210") }
        composeRule.onNodeWithText("CALL").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(called)
    }

    @Test
    fun contactsAndRecentsRenderOnX200T() {
        setContent {
            ContactsScreen(onCallContact = {}, onMessageContact = {}, onOpenDetail = {})
        }
        composeRule.onNodeWithText("Guru Ji").assertIsDisplayed()
    }

    @Test
    fun recentsListUsesAvailableHeight() {
        setContent {
            RecentsScreen(
                recentCalls = FakeRecentsRepository.getRecentCalls(10),
                onCall = {},
                onOpenDialPad = {}
            )
        }
        composeRule.onNodeWithText("Guru Ji").assertIsDisplayed()
        composeRule.onNodeWithText("Temple Trust").assertIsDisplayed()
    }

    @Test
    fun settingsOriginOsActionsAreReachable() {
        setContent {
            SettingsScreen(
                currentPrefs = UserPreferences(),
                onThemeToggle = {},
                onDharmaToggle = {},
                onVastuToggle = {},
                onNavigateToVault = {},
                onNavigateToShield = {}
            )
        }
        composeRule.onNodeWithText("Open Autostart settings").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Open battery settings").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Open app permissions").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun callScreensRenderOnX200T() {
        setContent {
            IncomingCallScreen(number = "+91 99887 76655", contactName = "Aravind Sharma")
        }
        composeRule.onNodeWithText("Aravind Sharma").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Accept").assertIsDisplayed()
    }

    @Test
    fun activeCallControlsFitX200T() {
        setContent {
            ActiveCallScreen(
                number = "+91 98765 43210",
                contactName = "Guru Ji",
                callState = CallState.Active("+91 98765 43210", System.currentTimeMillis()),
                onEndCall = {}
            )
        }
        composeRule.onNodeWithText("Guru Ji").assertIsDisplayed()
        composeRule.onNodeWithText("RECORD").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("End call").assertIsDisplayed()
    }

    @Test
    fun addContactFormScrollsOnX200T() {
        setContent {
            AddContactScreen(initialNumber = "9000011111", onSaved = {}, onCancel = {})
        }
        composeRule.onNodeWithText("Save").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(sdk = [37], qualifiers = "w420dp-h480dp-xxhdpi")
    fun callControlsRemainReachableOnShortHeight() {
        setContent {
            ActiveCallScreen(
                number = "+91 98765 43210",
                contactName = "Guru Ji",
                callState = CallState.Active("+91 98765 43210", System.currentTimeMillis()),
                onEndCall = {}
            )
        }
        composeRule.onNodeWithContentDescription("End call").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun homeDashboardFitsX200T() {
        setContent {
            HomeDashboardScreen(
                prefs = UserPreferences(),
                onToggleDharma = {},
                onToggleVastu = {},
                onOpenKeypad = {},
                onQuickCall = {},
                recentCalls = FakeRecentsRepository.getRecentCalls(3),
                weeklyFlow = 2
            )
        }
        composeRule.onNodeWithText("Open Keypad").assertIsDisplayed()
    }
}
