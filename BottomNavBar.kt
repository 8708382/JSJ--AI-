package com.jsjai.app.ui.components

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jsjai.app.ui.theme.*

enum class Screen(val title: String, val icon: ImageVector) {
    HOME("Home", Icons.Default.Home),
    CHAT("Chat", Icons.Default.ChatBubble),
    VOICE("Voice", Icons.Default.Mic),
    VISION("Vision", Icons.Default.Visibility),
    DEVICE("Device", Icons.Default.Devices),
    TASK("Task", Icons.Default.Checklist),
    STUDIO("Studio", Icons.Default.Palette),
    MEMORY("Memory", Icons.Default.Psychology),
    SETTINGS("Settings", Icons.Default.Settings),
    DIAGNOSTICS("Diag", Icons.Default.Terminal)
}

/**
 * JSJ AI Theme V21 "Sovereign Blue" Bottom Navigation Bar
 * 5 primary tabs (Home, Chat, Voice, Vision, Device) with glowing blue active indicators.
 */
@Composable
fun JSJBottomNavBar(
    currentScreen: Screen,
    onScreenSelected: (Screen) -> Unit
) {
    val primaryScreens = listOf(
        Screen.HOME,
        Screen.CHAT,
        Screen.VOICE,
        Screen.VISION,
        Screen.DEVICE
    )

    NavigationBar(
        containerColor = SovereignSurface,
        modifier = Modifier.height(64.dp)
    ) {
        primaryScreens.forEach { screen ->
            val isSelected = currentScreen == screen
            NavigationBarItem(
                selected = isSelected,
                onClick = { onScreenSelected(screen) },
                icon = {
                    Icon(
                        imageVector = screen.icon,
                        contentDescription = screen.title,
                        tint = if (isSelected) SovereignCyan else SovereignTextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                },
                label = {
                    Text(
                        text = screen.title,
                        fontSize = 9.sp,
                        color = if (isSelected) SovereignCyan else SovereignTextMuted
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = SovereignPrimaryBlue.copy(alpha = 0.35f),
                    selectedIconColor = SovereignCyan,
                    selectedTextColor = SovereignCyan,
                    unselectedIconColor = SovereignTextMuted,
                    unselectedTextColor = SovereignTextMuted
                )
            )
        }
    }
}
