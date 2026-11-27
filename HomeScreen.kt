package com.jsjai.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jsjai.app.ui.components.JarvisOrb
import com.jsjai.app.ui.components.OrbState
import com.jsjai.app.ui.components.Screen
import com.jsjai.app.ui.theme.*
import java.util.Calendar

/**
 * JSJ AI Theme V21 "Sovereign Blue" Home Dashboard
 * Dark futuristic UI, deep navy canvas, electric blue and cyan glows,
 * central holographic orb, 6 quick actions, prominent emergency killswitch,
 * 6-subsystem status grid, and recent chat card.
 */
@Composable
fun HomeScreen(
    isOffline: Boolean,
    providerName: String,
    batteryLevel: Int,
    isEmergencyActive: Boolean = false,
    activeAgent: String = "Chat Agent",
    systemHealth: String = "HEALTHY",
    onNavigate: (Screen) -> Unit,
    onRetryConnection: () -> Unit,
    onToggleEmergencyStop: () -> Unit = {}
) {
    val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when (currentHour) {
        in 4..11 -> "Good Morning, Sohil ☀️"
        in 12..16 -> "Good Afternoon, Sohil ☀️"
        in 17..22 -> "Good Evening, Sohil ☀️"
        else -> "Good Night, Sohil 🌙"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SovereignBackground)
            .padding(horizontal = 18.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // 1. TOP HEADER
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Mini Orb Logo
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(SovereignCyan, SovereignPrimaryBlue, SovereignSurfaceElevated)
                            )
                        )
                        .border(1.dp, SovereignBorderCyan, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "JSJ AI",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = SovereignPrimaryBlue.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(6.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, SovereignPrimaryBlue.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "V121",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = SovereignCyan,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "SOVEREIGN INTELLIGENCE",
                        fontSize = 8.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = SovereignCyan,
                        letterSpacing = 1.sp
                    )
                }
            }

            // Top Actions: Battery, Diagnostics & Settings Button
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    color = SovereignSurface,
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SovereignBorderSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.BatteryChargingFull, contentDescription = null, tint = SovereignCyan, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("$batteryLevel%", fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = SovereignTextPrimary)
                    }
                }

                IconButton(
                    onClick = { onNavigate(Screen.SETTINGS) },
                    modifier = Modifier
                        .size(34.dp)
                        .background(SovereignSurface, RoundedCornerShape(8.dp))
                        .border(1.dp, SovereignBorderSubtle, RoundedCornerShape(8.dp))
                ) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = SovereignCyan,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 2. GREETING & SUBTITLE
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = greeting,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Your AI Sovereign is ready. What would you like to do today?",
                fontSize = 11.5.sp,
                color = SovereignTextSecondary,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 3. CENTER: ANIMATED JSJ AI ORB
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            JarvisOrb(
                size = 180.dp,
                state = when {
                    isEmergencyActive -> OrbState.OFFLINE
                    isOffline -> OrbState.OFFLINE
                    else -> OrbState.IDLE
                }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = if (isEmergencyActive) "🔴 EMERGENCY STOP ACTIVE" else if (isOffline) "LOCAL SOVEREIGN CORE READY" else "SYSTEMS PRIMED • READY",
            fontSize = 9.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = if (isEmergencyActive) SovereignEmergencyRed else SovereignCyan,
            letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(20.dp))

        // 4. QUICK ACTIONS (6 NODES)
        Text(
            text = "QUICK ACTIONS",
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = SovereignTextMuted,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                QuickActionCard(
                    title = "Chat",
                    subtitle = "Neural Conversational",
                    icon = Icons.Default.ChatBubble,
                    glowColor = SovereignElectricBlue,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Screen.CHAT) }
                )
                QuickActionCard(
                    title = "Voice",
                    subtitle = "Hey JSJ Assistant",
                    icon = Icons.Default.Mic,
                    glowColor = SovereignCyan,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Screen.VOICE) }
                )
                QuickActionCard(
                    title = "Vision",
                    subtitle = "V121.1 Scene & OCR",
                    icon = Icons.Default.Visibility,
                    glowColor = SovereignCyanSoft,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Screen.VISION) }
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                QuickActionCard(
                    title = "Image Studio",
                    subtitle = "Neural Synthesis",
                    icon = Icons.Default.Palette,
                    glowColor = SovereignPurple,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Screen.STUDIO) }
                )
                QuickActionCard(
                    title = "Task",
                    subtitle = "Autonomous DAG",
                    icon = Icons.Default.Checklist,
                    glowColor = SovereignElectricBlue,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Screen.TASK) }
                )
                QuickActionCard(
                    title = "Device",
                    subtitle = "Hardware Bridge",
                    icon = Icons.Default.Devices,
                    glowColor = SovereignCyan,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Screen.DEVICE) }
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 5. PROMINENT EMERGENCY STOP / KILL SWITCH CARD
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (isEmergencyActive) SovereignEmergencyRed.copy(alpha = 0.25f) else Color(0xFF1E0C12)
            ),
            border = androidx.compose.foundation.BorderStroke(
                1.5.dp,
                if (isEmergencyActive) SovereignEmergencyRed else SovereignEmergencyRed.copy(alpha = 0.5f)
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = null,
                            tint = SovereignEmergencyRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "EMERGENCY STOP / KILL SWITCH",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = SovereignEmergencyRed,
                            letterSpacing = 0.5.sp
                        )
                    }
                    Surface(
                        color = if (isEmergencyActive) SovereignEmergencyRed else Color(0x33EF4444),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (isEmergencyActive) "ENGAGED" else "ARMED & STANDBY",
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = if (isEmergencyActive)
                        "All autonomous tasks, model routing, and device automations are FROZEN. Tap below to safely disengage."
                    else
                        "Instantly halts all active AI processes, background automations, and hardware gates.",
                    fontSize = 10.5.sp,
                    color = SovereignTextSecondary
                )

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = onToggleEmergencyStop,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isEmergencyActive) SovereignEmergencyRedDark else SovereignEmergencyRed
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isEmergencyActive) "DISENGAGE EMERGENCY STOP" else "TRIGGER EMERGENCY STOP",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 6. SYSTEM STATUS (6 NODES)
        Text(
            text = "SYSTEM STATUS",
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = SovereignTextMuted,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SovereignSurface, RoundedCornerShape(16.dp))
                .border(1.dp, SovereignBorderSubtle, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatusNodeItem("System", if (isOffline) "Offline Local" else "Online Sovereign", SovereignCyan)
                StatusNodeItem("Agents", "14 Specialist Active", SovereignElectricBlue)
            }
            Divider(color = SovereignBorderSubtle, thickness = 0.5.dp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatusNodeItem("Memory", "V3 Indexed & Scrubbed", SovereignPurple)
                StatusNodeItem("Model Router", providerName, SovereignCyanSoft)
            }
            Divider(color = SovereignBorderSubtle, thickness = 0.5.dp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatusNodeItem("Security", "Human-in-the-Loop", SovereignSuccess)
                StatusNodeItem("Task Graph", "DAG Scheduler Active", SovereignWarning)
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 7. RECENT CHAT SECTION
        Text(
            text = "RECENT CONVERSATION",
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = SovereignTextMuted,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = SovereignSurfaceGlass),
            border = androidx.compose.foundation.BorderStroke(1.dp, SovereignBorderSubtle),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onNavigate(Screen.CHAT) }
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ChatBubble, contentDescription = null, tint = SovereignCyan, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("JSJ AI", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Text("Just now", fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = SovereignTextMuted)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Good Morning, Sohil Sir. JSJ AI V121 Sovereign Architecture is operational. 14 Specialist Agents active, Memory V3 indexed with credential scrubbing, and Emergency Switch armed.",
                    fontSize = 11.sp,
                    color = SovereignTextSecondary,
                    maxLines = 2
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Resume Chat →",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = SovereignCyan
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(84.dp))
    }
}

@Composable
private fun QuickActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    glowColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = SovereignSurfaceGlass,
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, glowColor.copy(alpha = 0.35f)),
        modifier = modifier.height(84.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = glowColor,
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    text = title,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = subtitle,
                    fontSize = 8.sp,
                    color = SovereignTextMuted,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun StatusNodeItem(label: String, value: String, accentColor: Color) {
    Column {
        Text(text = label, fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = SovereignTextMuted)
        Spacer(modifier = Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(text = value, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = SovereignTextPrimary)
        }
    }
}
