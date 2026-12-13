package com.example.smartdoorsystem

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.smartdoorsystem.data.repository.DoorRepository
import com.example.smartdoorsystem.data.repository.FirebaseDoorRepository
import com.example.smartdoorsystem.ui.components.BottomNavBar
import com.example.smartdoorsystem.ui.components.LockBanner
import com.example.smartdoorsystem.ui.screens.AccessLogScreen
import com.example.smartdoorsystem.ui.screens.AiAssistantScreen
import com.example.smartdoorsystem.ui.screens.DashboardScreen
import com.example.smartdoorsystem.ui.screens.OnboardingScreen
import com.example.smartdoorsystem.ui.screens.SettingsScreen
import com.example.smartdoorsystem.ui.theme.SmartDoorSystemTheme
import com.example.smartdoorsystem.ui.viewmodel.MainViewModel
import com.example.smartdoorsystem.ui.viewmodel.Screen

class MainActivity : ComponentActivity() {

    private val doorRepository: DoorRepository by lazy { FirebaseDoorRepository() }
    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory(
            repository = doorRepository
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SmartDoorSystemTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SmartDoorApp(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
fun SmartDoorApp(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val isAppUnlocked by viewModel.isAppUnlocked.collectAsStateWithLifecycle()
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val registeredUsers by viewModel.registeredUsers.collectAsStateWithLifecycle()
    val wizardStep by viewModel.wizardStep.collectAsStateWithLifecycle()
    val userNameInput by viewModel.userNameInput.collectAsStateWithLifecycle()
    val userRoleInput by viewModel.userRoleInput.collectAsStateWithLifecycle()
    val enrollmentState by viewModel.enrollmentState.collectAsStateWithLifecycle()
    val timeoutMessage by viewModel.timeoutMessage.collectAsStateWithLifecycle()
    val accessLogs by viewModel.accessLogs.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val isAiLoading by viewModel.isAiLoading.collectAsStateWithLifecycle()
    val securityAlert by viewModel.securityAlert.collectAsStateWithLifecycle()
    val doorStatus by viewModel.doorStatus.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        bottomBar = {
            BottomNavBar(
                currentScreen = currentScreen,
                isAppUnlocked = isAppUnlocked,
                onScreenSelected = { viewModel.selectScreen(it) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!isAppUnlocked) {
                LockBanner(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (!isAppUnlocked) {
                    if (currentScreen == Screen.AI_ASSISTANT) {
                        AiAssistantScreen(isAppUnlocked = false)
                    } else {
                        OnboardingScreen(
                            viewModel = viewModel,
                            wizardStep = wizardStep,
                            userNameInput = userNameInput,
                            userRoleInput = userRoleInput,
                            enrollmentState = enrollmentState,
                            timeoutMessage = timeoutMessage,
                            isAppUnlocked = false,
                            onFinishOnboarding = {
                                viewModel.selectScreen(Screen.DASHBOARD)
                            }
                        )
                    }
                } else {
                    when (currentScreen) {
                        Screen.DASHBOARD -> {
                            DashboardScreen(
                                registeredUsers = registeredUsers,
                                securityAlert = securityAlert,
                                onDismissSecurityAlert = { viewModel.dismissSecurityAlert() },
                                isDoorLocked = !doorStatus.equals("unlocked", ignoreCase = true)
                            )
                        }

                        Screen.ACCESS_LOG -> {
                            AccessLogScreen(logs = accessLogs)
                        }

                        Screen.AI_ASSISTANT -> {
                            AiAssistantScreen(
                                isAppUnlocked = true,
                                aiMessages = aiMessages,
                                isAiLoading = isAiLoading,
                                onSendQuery = viewModel::sendAiQuery
                            )
                        }

                        Screen.SETTINGS -> {
                            SettingsScreen(
                                users = registeredUsers,
                                onAddFingerprintClick = {
                                    viewModel.startNewRegistrationFromSettings()
                                }
                            )
                        }

                        Screen.ONBOARDING_WIZARD -> {
                            OnboardingScreen(
                                viewModel = viewModel,
                                wizardStep = wizardStep,
                                userNameInput = userNameInput,
                                userRoleInput = userRoleInput,
                                enrollmentState = enrollmentState,
                                timeoutMessage = timeoutMessage,
                                isAppUnlocked = true,
                                onFinishOnboarding = {
                                    viewModel.selectScreen(Screen.SETTINGS)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
