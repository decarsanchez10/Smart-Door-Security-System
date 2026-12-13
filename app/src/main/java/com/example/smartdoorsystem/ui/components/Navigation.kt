package com.example.smartdoorsystem.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.smartdoorsystem.ui.viewmodel.Screen

@Composable
fun BottomNavBar(
    currentScreen: Screen,
    isAppUnlocked: Boolean,
    onScreenSelected: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationBar(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceVariant
    ) {
        // Register Fingerprint / Wizard tab (always accessible)
        NavigationBarItem(
            selected = currentScreen == Screen.ONBOARDING_WIZARD || (!isAppUnlocked && currentScreen != Screen.AI_ASSISTANT),
            onClick = { onScreenSelected(Screen.ONBOARDING_WIZARD) },
            icon = {
                Icon(
                    imageVector = if (!isAppUnlocked) Icons.Default.Lock else Icons.Default.Fingerprint,
                    contentDescription = "Enroll"
                )
            },
            label = { Text(if (!isAppUnlocked) "Register Required" else "Enroll") }
        )

        // Dashboard Tab (locked when unregistered)
        NavigationBarItem(
            selected = currentScreen == Screen.DASHBOARD && isAppUnlocked,
            enabled = isAppUnlocked,
            onClick = { onScreenSelected(Screen.DASHBOARD) },
            icon = { Icon(imageVector = Icons.Default.Dashboard, contentDescription = "Dashboard") },
            label = { Text("Dashboard") }
        )

        // Access Log Tab (locked when unregistered)
        NavigationBarItem(
            selected = currentScreen == Screen.ACCESS_LOG && isAppUnlocked,
            enabled = isAppUnlocked,
            onClick = { onScreenSelected(Screen.ACCESS_LOG) },
            icon = { Icon(imageVector = Icons.Default.History, contentDescription = "Log") },
            label = { Text("Access Log") }
        )

        // AI Assistant Tab (selectable when unregistered to show lock message "Register a fingerprint first.")
        NavigationBarItem(
            selected = currentScreen == Screen.AI_ASSISTANT,
            enabled = true,
            onClick = { onScreenSelected(Screen.AI_ASSISTANT) },
            icon = { Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = "AI") },
            label = { Text("AI Assistant") }
        )

        // Settings Tab (locked when unregistered)
        NavigationBarItem(
            selected = currentScreen == Screen.SETTINGS && isAppUnlocked,
            enabled = isAppUnlocked,
            onClick = { onScreenSelected(Screen.SETTINGS) },
            icon = { Icon(imageVector = Icons.Default.Settings, contentDescription = "Settings") },
            label = { Text("Settings") }
        )
    }
}
