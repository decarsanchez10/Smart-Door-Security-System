package com.example.smartdoorsystem

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.smartdoorsystem.data.repository.FakeDoorRepository
import com.example.smartdoorsystem.ui.theme.SmartDoorSystemTheme
import com.example.smartdoorsystem.ui.viewmodel.MainViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class SmartDoorUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun testOnboardingGateDisplaysWhenUnregisteredAndUnlocksOnSuccess() {
        val fakeRepo = FakeDoorRepository()
        val viewModel = MainViewModel(fakeRepo)

        composeTestRule.setContent {
            SmartDoorSystemTheme {
                SmartDoorApp(viewModel = viewModel)
            }
        }

        // Verify Onboarding Gate is active
        composeTestRule.onNodeWithText("Register a fingerprint to unlock the app").assertIsDisplayed()
        composeTestRule.onNodeWithText("Register Fingerprint").assertIsDisplayed()
        composeTestRule.onNodeWithText("Step 1: Enter User Information").assertIsDisplayed()

        // Enter user name and start enrollment
        composeTestRule.onNodeWithText("User Name").performTextInput("Alice")
        composeTestRule.onNodeWithText("Start Enrollment Process").performClick()

        // Verify Step 2 instructions and live stepper appear
        composeTestRule.onNodeWithText("Step 2: Follow Instructions at the Door").assertIsDisplayed()
        composeTestRule.onNodeWithText("At the door: press the Admin button, enter the admin PIN, choose Enroll, then follow the LCD.").assertIsDisplayed()

        // Simulate door completing enrollment
        runBlocking {
            val userId = viewModel.currentUserId.value ?: error("No user id")
            fakeRepo.completeEnrollment(userId, 1)
        }

        // Verify Success Screen and Tip (Step 6)
        composeTestRule.onNodeWithText("Fingerprint Registered Successfully!").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tip: We recommend enrolling at least two fingers per person (e.g., a backup finger).").assertIsDisplayed()

        // Click unlock and verify dashboard unlocks
        composeTestRule.onNodeWithText("Unlock App & Continue").performClick()
        composeTestRule.onNodeWithText("Smart Door Dashboard").assertIsDisplayed()
    }

    @Test
    fun testSettingsNoticeAndAiAssistantLockMessage() {
        val fakeRepo = FakeDoorRepository()
        val viewModel = MainViewModel(fakeRepo)

        composeTestRule.setContent {
            SmartDoorSystemTheme {
                SmartDoorApp(viewModel = viewModel)
            }
        }

        // Click AI Assistant while locked
        composeTestRule.onNodeWithText("AI Assistant").performClick()

        // Verify AI message when unregistered
        composeTestRule.onNodeWithText("Register a fingerprint first.").assertIsDisplayed()
    }

    @Test
    fun testDashboardDisplaysRegisteredFingerprintsAndWrongPinAlert() {
        val fakeRepo = FakeDoorRepository()
        val viewModel = MainViewModel(fakeRepo)

        runBlocking {
            val userId = fakeRepo.createUser("Charlie", "Administrator")
            fakeRepo.completeEnrollment(userId, 5)
        }

        composeTestRule.setContent {
            SmartDoorSystemTheme {
                SmartDoorApp(viewModel = viewModel)
            }
        }

        // Verify Dashboard title and Registered Fingerprints list
        composeTestRule.onNodeWithText("Smart Door Dashboard").assertIsDisplayed()
        composeTestRule.onNodeWithText("Registered Fingerprints (1)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Charlie").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sensor Slot: #5").assertIsDisplayed()

        // Simulate wrong PIN alert from door
        runBlocking {
            fakeRepo.triggerWrongPinAlert(attempts = 3, message = "3 consecutive wrong PIN entries")
        }

        // Verify Wrong PIN Alert Card displays
        composeTestRule.onNodeWithText("🚨 WRONG PIN ALERT").assertIsDisplayed()
        composeTestRule.onNodeWithText("Repeated wrong PIN attempts detected at door!").assertIsDisplayed()

        // Dismiss alert
        composeTestRule.onNodeWithText("Acknowledge & Dismiss Alert").performClick()
    }
}
