package com.example.smartdoorsystem

import com.example.smartdoorsystem.data.models.Heartbeat
import com.example.smartdoorsystem.data.models.User
import com.example.smartdoorsystem.data.repository.FakeDoorRepository
import com.example.smartdoorsystem.ui.viewmodel.MainViewModel
import com.example.smartdoorsystem.ui.viewmodel.Screen
import com.example.smartdoorsystem.ui.viewmodel.WizardStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: FakeDoorRepository
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = FakeDoorRepository()
        viewModel = MainViewModel(repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testGateShowsWhenUsersEmptyAndDisappearsAfterFingerSlotIsSet() = runTest {
        val job = backgroundScope.launch {
            viewModel.isAppUnlocked.collect {}
        }

        runCurrent()
        assertFalse("Gate should show (isAppUnlocked=false) when users is empty", viewModel.isAppUnlocked.value)

        // User without fingerSlot
        val userId = repository.createUser("Alice", "Administrator")
        runCurrent()
        assertFalse("Gate should show (isAppUnlocked=false) when fingerSlot is null", viewModel.isAppUnlocked.value)

        // Set fingerSlot on enrollment complete
        repository.completeEnrollment(userId, 1)
        runCurrent()
        assertTrue("Gate should disappear (isAppUnlocked=true) after fingerSlot is set", viewModel.isAppUnlocked.value)

        // Simulate sensor reset (zero fingerprints)
        repository.setUsers(listOf(User(id = userId, name = "Alice", fingerSlot = null)))
        runCurrent()
        assertFalse("Gate should show again when sensor has zero fingerprints", viewModel.isAppUnlocked.value)

        job.cancel()
    }

    @Test
    fun testNavigationBlockedWhileUnregistered() = runTest {
        val job = backgroundScope.launch {
            viewModel.isAppUnlocked.collect {}
        }

        runCurrent()
        assertFalse(viewModel.isAppUnlocked.value)

        // Try selecting Dashboard while locked
        viewModel.selectScreen(Screen.DASHBOARD)
        assertEquals(Screen.DASHBOARD, viewModel.currentScreen.value)

        // Register user
        val userId = repository.createUser("Bob", "User")
        repository.completeEnrollment(userId, 2)
        runCurrent()
        assertTrue(viewModel.isAppUnlocked.value)

        // Now navigation between screens is allowed
        viewModel.selectScreen(Screen.SETTINGS)
        assertEquals(Screen.SETTINGS, viewModel.currentScreen.value)

        viewModel.selectScreen(Screen.ACCESS_LOG)
        assertEquals(Screen.ACCESS_LOG, viewModel.currentScreen.value)

        job.cancel()
    }

    @Test
    fun testWizardHandlesEnrollmentStateSuccessAndFailed() = runTest {
        val job = backgroundScope.launch {
            viewModel.wizardStep.collect {}
        }

        runCurrent()
        viewModel.setUserNameInput("Charlie")
        viewModel.setUserRoleInput("Administrator")

        viewModel.startEnrollmentWizard(customTimeoutMs = 180_000L)
        runCurrent()

        assertEquals(WizardStep.INSTRUCTIONS_AND_STEPPER, viewModel.wizardStep.value)

        val currentUserId = viewModel.currentUserId.value ?: error("UserId should not be null")

        // Simulate door emitting success
        repository.completeEnrollment(currentUserId, 3)
        runCurrent()

        assertEquals(WizardStep.SUCCESS, viewModel.wizardStep.value)

        // Reset and test failure state
        viewModel.resetWizard()
        runCurrent()
        assertEquals(WizardStep.USER_INPUT, viewModel.wizardStep.value)

        viewModel.setUserNameInput("Charlie")
        viewModel.startEnrollmentWizard(customTimeoutMs = 180_000L)
        runCurrent()

        val userId2 = viewModel.currentUserId.value ?: error("UserId should not be null")
        repository.setEnrollmentFailed(userId2, "fingers did not match")
        runCurrent()

        assertEquals(WizardStep.FAILED, viewModel.wizardStep.value)
        assertEquals("fingers did not match", viewModel.enrollmentState.value.message)

        job.cancel()
    }

    @Test
    fun testWizardTimeoutWithHeartbeatOfflineAndOnline() = runTest {
        val job = backgroundScope.launch {
            viewModel.wizardStep.collect {}
        }

        runCurrent()

        // Test 1: Timeout when heartbeat is offline
        repository.setHeartbeat(Heartbeat(timestamp = 0L, status = "offline"))
        viewModel.setUserNameInput("Dave")
        viewModel.startEnrollmentWizard(customTimeoutMs = 1_000L)
        runCurrent()

        advanceTimeBy(1_001L)
        runCurrent()

        assertEquals(WizardStep.TIMEOUT, viewModel.wizardStep.value)
        assertEquals("Door offline", viewModel.timeoutMessage.value)

        // Test 2: Timeout when heartbeat is online
        viewModel.resetWizard()
        runCurrent()

        repository.setHeartbeat(Heartbeat(timestamp = System.currentTimeMillis(), status = "online"))
        viewModel.setUserNameInput("Eve")
        viewModel.startEnrollmentWizard(customTimeoutMs = 1_000L)
        runCurrent()

        advanceTimeBy(1_001L)
        runCurrent()

        assertEquals(WizardStep.TIMEOUT, viewModel.wizardStep.value)
        assertEquals("Enrollment not started", viewModel.timeoutMessage.value)

        job.cancel()
    }

    @Test
    fun testAiAssistantBehaviorWhileUnregistered() = runTest {
        val job = backgroundScope.launch {
            viewModel.isAppUnlocked.collect {}
        }

        runCurrent()
        assertFalse(viewModel.isAppUnlocked.value)

        // Select AI Assistant screen while unregistered
        viewModel.selectScreen(Screen.AI_ASSISTANT)
        assertEquals(Screen.AI_ASSISTANT, viewModel.currentScreen.value)
        assertFalse("App should remain locked", viewModel.isAppUnlocked.value)

        job.cancel()
    }

    @Test
    fun testWrongPinAlertTriggerAndDismiss() = runTest {
        val job = backgroundScope.launch {
            viewModel.securityAlert.collect {}
        }

        runCurrent()
        assertFalse(viewModel.securityAlert.value.active)

        // Trigger wrong PIN alert
        viewModel.triggerWrongPinAlert(attempts = 3, message = "3 consecutive wrong PIN entries")
        runCurrent()

        assertTrue(viewModel.securityAlert.value.active)
        assertEquals(3, viewModel.securityAlert.value.attempts)
        assertEquals("3 consecutive wrong PIN entries", viewModel.securityAlert.value.message)

        // Dismiss alert
        viewModel.dismissSecurityAlert()
        runCurrent()

        assertFalse(viewModel.securityAlert.value.active)

        job.cancel()
    }

    @Test
    fun testRegisteredUsersListPopulatedInViewModel() = runTest {
        val job = backgroundScope.launch {
            viewModel.registeredUsers.collect {}
        }

        runCurrent()
        assertEquals(0, viewModel.registeredUsers.value.size)

        val id1 = repository.createUser("Alice", "Administrator")
        val id2 = repository.createUser("Bob", "User")
        repository.completeEnrollment(id1, 1)
        repository.completeEnrollment(id2, 2)
        runCurrent()

        assertEquals(2, viewModel.registeredUsers.value.size)
        assertEquals("Alice", viewModel.registeredUsers.value[0].name)
        assertEquals(1, viewModel.registeredUsers.value[0].fingerSlot)
        assertEquals("Bob", viewModel.registeredUsers.value[1].name)
        assertEquals(2, viewModel.registeredUsers.value[1].fingerSlot)

        job.cancel()
    }
}
