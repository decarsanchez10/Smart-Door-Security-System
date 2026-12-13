package com.example.smartdoorsystem.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.smartdoorsystem.data.models.AccessLog
import com.example.smartdoorsystem.data.models.ChatMessage
import com.example.smartdoorsystem.data.models.EnrollmentState
import com.example.smartdoorsystem.data.models.Heartbeat
import com.example.smartdoorsystem.data.models.SecurityAlert
import com.example.smartdoorsystem.data.models.User
import com.example.smartdoorsystem.data.repository.DoorRepository
import com.example.smartdoorsystem.data.repository.FirebaseDoorRepository
import com.example.smartdoorsystem.data.service.GroqAiService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class Screen {
    DASHBOARD, ACCESS_LOG, AI_ASSISTANT, SETTINGS, ONBOARDING_WIZARD
}

enum class WizardStep {
    USER_INPUT, INSTRUCTIONS_AND_STEPPER, SUCCESS, FAILED, TIMEOUT
}

class MainViewModel(
    val repository: DoorRepository = FirebaseDoorRepository(),
    private val groqAiService: GroqAiService = GroqAiService()
) : ViewModel() {

    private val _aiMessages = MutableStateFlow(
        listOf(
            ChatMessage("ai", "Hello! I am your Smart Door System AI Assistant."),
            ChatMessage("ai", "How can I help you today? You can ask about door security status, access guidelines, or system troubleshooting.")
        )
    )
    val aiMessages: StateFlow<List<ChatMessage>> = _aiMessages.asStateFlow()

    private val _isAiLoading = MutableStateFlow(false)
    val isAiLoading: StateFlow<Boolean> = _isAiLoading.asStateFlow()

    // Current selected screen tab
    private val _currentScreen = MutableStateFlow(Screen.DASHBOARD)
    val currentScreen: StateFlow<Screen> = _currentScreen.asStateFlow()

    // Users list from repository
    val users: StateFlow<List<User>> = repository.getUsersFlow().stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    // Unlocked gate state: true if ANY user in the list has a non-null fingerSlot
    val isAppUnlocked: StateFlow<Boolean> = users.map { userList ->
        userList.any { it.fingerSlot != null }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = false
    )

    // Registered users list (only those with non-null fingerSlot)
    val registeredUsers: StateFlow<List<User>> = users.map { userList ->
        userList.filter { it.fingerSlot != null }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    // Enrollment state from repository
    val enrollmentState: StateFlow<EnrollmentState> = repository.getEnrollmentFlow().stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = EnrollmentState()
    )

    // Heartbeat state from repository
    val heartbeat: StateFlow<Heartbeat> = repository.getHeartbeatFlow().stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = Heartbeat()
    )

    // Raw access logs from repository
    private val rawAccessLogs: StateFlow<List<AccessLog>> = repository.getAccessLogsFlow().stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    // Resolved access logs matching user names from registered users list
    val accessLogs: StateFlow<List<AccessLog>> = combine(rawAccessLogs, users) { logs, userList ->
        logs.map { log ->
            if (log.userName.isNotBlank() && !log.userName.equals("Unknown User", ignoreCase = true)) {
                log
            } else {
                // Try matching by userId or slot
                val matchedUser = userList.find { u ->
                    (log.userId.isNotBlank() && u.id == log.userId) ||
                    (log.slot != null && u.fingerSlot == log.slot) ||
                    (log.userId.isNotBlank() && u.fingerSlot?.toString() == log.userId)
                }

                val resolvedName = when {
                    matchedUser != null -> matchedUser.name
                    log.slot != null -> "Fingerprint Slot #${log.slot}"
                    log.userId.isNotBlank() && log.userId.toIntOrNull() != null -> "Fingerprint Slot #${log.userId}"
                    log.method.contains("PIN", ignoreCase = true) || log.method.contains("Keypad", ignoreCase = true) -> "Keypad PIN Entry"
                    log.userId.isNotBlank() -> "Registered User (${log.userId})"
                    else -> "Door Access"
                }

                log.copy(userName = resolvedName)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    // Security alert flow from repository
    val securityAlert: StateFlow<SecurityAlert> = repository.getSecurityAlertFlow().stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = SecurityAlert()
    )

    // Door status flow from repository ("door/status")
    val doorStatus: StateFlow<String> = repository.getDoorStatusFlow().stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = "locked"
    )

    // Wizard input fields and flow control
    private val _wizardStep = MutableStateFlow(WizardStep.USER_INPUT)
    val wizardStep: StateFlow<WizardStep> = _wizardStep.asStateFlow()

    private val _userNameInput = MutableStateFlow("")
    val userNameInput: StateFlow<String> = _userNameInput.asStateFlow()

    private val _userRoleInput = MutableStateFlow("Administrator")
    val userRoleInput: StateFlow<String> = _userRoleInput.asStateFlow()

    private val _currentUserId = MutableStateFlow<String?>(null)
    val currentUserId: StateFlow<String?> = _currentUserId.asStateFlow()

    private val _timeoutMessage = MutableStateFlow("")
    val timeoutMessage: StateFlow<String> = _timeoutMessage.asStateFlow()

    private var timeoutJob: Job? = null

    init {
        // Collect live enrollment changes to update wizard steps
        viewModelScope.launch {
            combine(enrollmentState, wizardStep) { enrollment, step ->
                Pair(enrollment, step)
            }.collect { (enrollment, step) ->
                if (step == WizardStep.INSTRUCTIONS_AND_STEPPER) {
                    when (enrollment.state) {
                        "success" -> {
                            timeoutJob?.cancel()
                            _wizardStep.value = WizardStep.SUCCESS
                        }
                        "failed" -> {
                            timeoutJob?.cancel()
                            _wizardStep.value = WizardStep.FAILED
                        }
                    }
                }
            }
        }
    }

    fun selectScreen(screen: Screen) {
        if (isAppUnlocked.value || (screen == Screen.ONBOARDING_WIZARD || screen == Screen.AI_ASSISTANT)) {
            _currentScreen.value = screen
        }
    }

    fun setUserNameInput(name: String) {
        _userNameInput.value = name
    }

    fun setUserRoleInput(role: String) {
        _userRoleInput.value = role
    }

    fun startEnrollmentWizard(customTimeoutMs: Long = 180_000L) {
        val name = _userNameInput.value.trim()
        val role = _userRoleInput.value
        if (name.isEmpty()) return

        // Switch wizard step immediately so button press instantly updates the UI
        _wizardStep.value = WizardStep.INSTRUCTIONS_AND_STEPPER

        viewModelScope.launch {
            val userId = repository.createUser(name, role)
            _currentUserId.value = userId
            repository.startEnrollment(userId)

            // Start 3-minute timeout timer
            startTimeoutTimer(customTimeoutMs)
        }
    }

    private fun startTimeoutTimer(timeoutMs: Long) {
        timeoutJob?.cancel()
        timeoutJob = viewModelScope.launch {
            delay(timeoutMs)
            // If timer completes without success or failed
            val currentEnrollment = enrollmentState.value.state
            if (currentEnrollment != "success" && currentEnrollment != "failed") {
                val currentHeartbeat = heartbeat.value
                val isHeartbeatActive = isHeartbeatRecentAndOnline(currentHeartbeat)

                _timeoutMessage.value = if (!isHeartbeatActive) {
                    "Door offline"
                } else {
                    "Enrollment not started"
                }
                _wizardStep.value = WizardStep.TIMEOUT
            }
        }
    }

    private fun isHeartbeatRecentAndOnline(heartbeat: Heartbeat): Boolean {
        if (heartbeat.status.equals("offline", ignoreCase = true)) return false
        if (heartbeat.timestamp == 0L) return false
        val now = System.currentTimeMillis()
        // Consider offline if no heartbeat within last 30 seconds
        return (now - heartbeat.timestamp) < 30_000
    }

    fun resetWizard() {
        timeoutJob?.cancel()
        _userNameInput.value = ""
        _userRoleInput.value = "Administrator"
        _currentUserId.value = null
        _wizardStep.value = WizardStep.USER_INPUT
        _timeoutMessage.value = ""
        viewModelScope.launch {
            repository.resetEnrollment()
        }
    }

    fun sendAiQuery(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty() || _isAiLoading.value) return

        val userMessage = ChatMessage("user", trimmed)
        _aiMessages.value += userMessage
        _isAiLoading.value = true

        viewModelScope.launch {
            val responseText = groqAiService.queryAiAssistant(trimmed)
            val aiResponse = ChatMessage("ai", responseText)
            _aiMessages.value += aiResponse
            _isAiLoading.value = false
        }
    }

    fun startNewRegistrationFromSettings() {
        resetWizard()
        _currentScreen.value = Screen.ONBOARDING_WIZARD
    }

    fun dismissSecurityAlert() {
        viewModelScope.launch {
            repository.dismissSecurityAlert()
        }
    }

    fun triggerWrongPinAlert(attempts: Int = 3, message: String = "Repeated wrong PIN attempts detected at door!") {
        viewModelScope.launch {
            repository.triggerWrongPinAlert(attempts, message)
        }
    }

    class Factory(
        private val repository: DoorRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(
                repository = repository
            ) as T
        }
    }
}
