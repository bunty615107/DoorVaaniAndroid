package com.doorvaani

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DoorVaaniUiInstrumentedTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun splashAdvancesToHomeAndKeypadOpens() {
        composeRule.waitUntil(timeoutMillis = 6_000) {
            composeRule.onAllNodesWithTextSafe("Open Keypad")
        }
        composeRule.onNodeWithText("Open Keypad").assertIsDisplayed()
        composeRule.onNodeWithText("Open Keypad").performClick()
        composeRule.onNodeWithText("CALL").assertIsDisplayed()
    }

    @Test
    fun bottomNavOpensContactsAndSettings() {
        composeRule.waitUntil(timeoutMillis = 6_000) {
            composeRule.onAllNodesWithTextSafe("Contacts")
        }
        composeRule.onNodeWithText("Contacts").performClick()
        composeRule.onNodeWithText("Guru Ji").assertIsDisplayed()
        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Knowledge Vault").performScrollTo().assertIsDisplayed()
    }
}

private fun androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, *>.onAllNodesWithTextSafe(text: String): Boolean {
    return try {
        onAllNodes(androidx.compose.ui.test.hasText(text)).fetchSemanticsNodes().isNotEmpty()
    } catch (_: Throwable) {
        false
    }
}
