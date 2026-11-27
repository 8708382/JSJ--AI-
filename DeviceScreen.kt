package com.jsjai.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jsjai.app.ui.components.ConfirmationDialog
import com.jsjai.app.ui.theme.*

@Composable
fun DeviceScreen(
    batteryLevel: Int,
    isWifiConnected: Boolean,
    isFlashlightOn: Boolean,
    isEmergencyActive: Boolean = false,
    onToggleFlashlight: () -> Unit,
    onInitiateCall: (String) -> Unit
) {
    var showCallConfirmation by remember { mutableStateOf(false) }
    var dialTarget by remember { mutableStateOf("") }

    if (showCallConfirmation) {
        ConfirmationDialog(
            title = "Confirm Phone Call",
            message = "JSJ AI is asking to open the system dialer for \"$dialTarget\". Allow this action?",
            isDestructive = false,
            onConfirm = {
                showCallConfirmation = false
                if (dialTarget.isNotBlank()) {
                    onInitiateCall(dialTarget.trim())
                }
            },
            onDismiss = {
                showCallConfirmation = false
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisBackground)
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("DEVICE TELEMETRY & CONTROLS", color = JarvisCyan, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        Text("Hardware Sensors & Permission Confirmation Gates", color = JarvisTextSecondary, fontSize = 10.sp)

        if (isEmergencyActive) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = JarvisRed.copy(alpha = 0.2f),
                shape = RoundedCornerShape(8.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, JarvisRed),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = JarvisRed, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("DEVICE CONTROLS LOCKED BY EMERGENCY STOP", color = JarvisRed, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Surface(
            color = JarvisSurface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("SYSTEM SENSORS", fontSize = 10.sp, color = JarvisCyan, fontFamily = FontFamily.Monospace)
                Spacer(modifier = Modifier.height(12.dp))

                DeviceMetricRow(name = "Battery Capacity", value = "$batteryLevel%", statusColor = if (batteryLevel > 20) JarvisGreen else JarvisRed)
                Divider(color = Color(0xFF1E293B), modifier = Modifier.padding(vertical = 8.dp))
                DeviceMetricRow(name = "Network Connectivity", value = if (isWifiConnected) "CONNECTED" else "OFFLINE", statusColor = if (isWifiConnected) JarvisGreen else JarvisGold)
                Divider(color = Color(0xFF1E293B), modifier = Modifier.padding(vertical = 8.dp))
                DeviceMetricRow(name = "Flashlight Torch", value = if (isFlashlightOn) "ACTIVE" else "STANDBY", statusColor = if (isFlashlightOn) JarvisGold else JarvisTextSecondary)
                Divider(color = Color(0xFF1E293B), modifier = Modifier.padding(vertical = 8.dp))
                DeviceMetricRow(name = "Emergency Lock", value = if (isEmergencyActive) "LOCKED" else "ARMED", statusColor = if (isEmergencyActive) JarvisRed else JarvisGreen)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = dialTarget,
            onValueChange = { dialTarget = it },
            placeholder = { Text("Enter number for gated dialer...", fontSize = 12.sp, color = JarvisTextSecondary) },
            singleLine = true,
            enabled = !isEmergencyActive,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text("DIRECT HARDWARE TRIGGERS", color = JarvisTextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        Spacer(modifier = Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onToggleFlashlight,
                enabled = !isEmergencyActive,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isFlashlightOn) JarvisGold else JarvisSurface,
                    contentColor = if (isFlashlightOn) Color.Black else JarvisGold
                ),
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, JarvisGold.copy(alpha = 0.4f)),
                modifier = Modifier.weight(1f).height(40.dp)
            ) {
                Icon(Icons.Default.FlashlightOn, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isFlashlightOn) "Torch ON" else "Toggle Torch", fontSize = 11.sp)
            }

            Button(
                onClick = { showCallConfirmation = true },
                enabled = !isEmergencyActive && dialTarget.any { it.isDigit() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = JarvisSurface,
                    contentColor = JarvisCyan
                ),
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, JarvisCyan.copy(alpha = 0.4f)),
                modifier = Modifier.weight(1f).height(40.dp)
            ) {
                Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open Dialer (Gate)", fontSize = 11.sp)
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Surface(
            color = JarvisSurface,
            shape = RoundedCornerShape(12.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, JarvisCyan.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = JarvisCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Ironclad Safety Architecture", color = JarvisCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "High-risk Android operations (Phone Calls, SMS, File removal) are never run silently. Calling opens the system dialer only after explicit authorization.",
                    color = JarvisTextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(84.dp))
    }
}

@Composable
fun DeviceMetricRow(name: String, value: String, statusColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(name, color = JarvisTextPrimary, fontSize = 12.sp)
        Text(value, color = statusColor, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
    }
}
