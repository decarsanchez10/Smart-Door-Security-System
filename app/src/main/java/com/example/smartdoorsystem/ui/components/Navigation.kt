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
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.smartdoorsystem.ui.viewmodel.Screen

@Composable
fun BottomNavBar(
    currentScreen: Screen,
    isAppUnlocked: Boolean,
    onScreenSelected: (Screen) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBar(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp,
    ) {
        val navItemColors = NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedTextColor = MaterialTheme.colorScheme.primary,
            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Register / Enroll tab
        NavigationBarItem(
            selected = currentScreen == Screen.ONBOARDING_WIZARD || (!isAppUnlocked && currentScreen != Screen.AI_ASSISTANT),
            onClick = { onScreenSelected(Screen.ONBOARDING_WIZARD) },
            colors = navItemColors,
            icon = {
                Icon(
                    imageVector = if (!isAppUnlocked) Icons.Default.Lock else Icons.Default.Fingerprint,
                    contentDescription = "Enroll",
                )
            },
            label = {
                Text(
                    text = if (!isAppUnlocked) "Register" else "Enroll",
                    fontWeight = if (currentScreen == Screen.ONBOARDING_WIZARD) FontWeight.Bold else FontWeight.Medium,
                )
            },
        )

        // Dashboard Tab
        NavigationBarItem(
            selected = currentScreen == Screen.DASHBOARD && isAppUnlocked,
            enabled = isAppUnlocked,
            onClick = { onScreenSelected(Screen.DASHBOARD) },
            colors = navItemColors,
            icon = { Icon(imageVector = Icons.Default.Dashboard, contentDescription = "Dashboard") },
            label = {
                Text(
                    text = "Dashboard",
                    fontWeight = if (currentScreen == Screen.DASHBOARD) FontWeight.Bold else FontWeight.Medium,
                )
            },
        )

        // Access Log Tab
        NavigationBarItem(
            selected = currentScreen == Screen.ACCESS_LOG && isAppUnlocked,
            enabled = isAppUnlocked,
            onClick = { onScreenSelected(Screen.ACCESS_LOG) },
            colors = navItemColors,
            icon = { Icon(imageVector = Icons.Default.History, contentDescription = "Log") },
            label = {
                Text(
                    text = "Access Log",
                    fontWeight = if (currentScreen == Screen.ACCESS_LOG) FontWeight.Bold else FontWeight.Medium,
                )
            },
        )

        // AI Assistant Tab
        NavigationBarItem(
            selected = currentScreen == Screen.AI_ASSISTANT,
            enabled = true,
            onClick = { onScreenSelected(Screen.AI_ASSISTANT) },
            colors = navItemColors,
            icon = { Icon(imageVector = Icons.Default.AutoAwesome, contentDescription = "AI") },
            label = {
                Text(
                    text = "AI Assistant",
                    fontWeight = if (currentScreen == Screen.AI_ASSISTANT) FontWeight.Bold else FontWeight.Medium,
                )
            },
        )

        // Settings Tab
        NavigationBarItem(
            selected = currentScreen == Screen.SETTINGS && isAppUnlocked,
            enabled = isAppUnlocked,
            onClick = { onScreenSelected(Screen.SETTINGS) },
            colors = navItemColors,
            icon = { Icon(imageVector = Icons.Default.Settings, contentDescription = "Settings") },
            label = {
                Text(
                    text = "Settings",
                    fontWeight = if (currentScreen == Screen.SETTINGS) FontWeight.Bold else FontWeight.Medium,
                )
            },
        )
    }
}
