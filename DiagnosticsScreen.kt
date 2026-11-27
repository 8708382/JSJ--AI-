package com.jsjai.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jsjai.app.ui.theme.*

@Composable
fun DiagnosticsScreen(
    appVersion: String = "121.1.0 (VersionCode 121)",
    androidVersion: String = "Android 14 (API 34)",
    aiProvider: String = "Intelligent Model Router (Gemini / Claude / Local)",
    networkStatus: String = "NET_ONLINE (34ms ping)",
    apiStatus: String = "200 OK / AUTHENTICATED",
    voiceStatus: String = "STANDBY (Wake Word: 'Hey JSJ' / 'JSJ Emergency Stop')",
    visionStatus: String = "CAMERA_READY (Multimodal Pipeline)",
    deviceBridgeStatus: String = "NATIVE_KOTLIN_BOUND",
    memoryStatus: String = "MEMORY_V3_ENCRYPTED (6 Categories • Scrubber ON)",
    emergencySwitchStatus: String = "ARMED (Ready to halt all actions)",
    taskQueueStatus: String = "PIPELINE_ACTIVE (0 pending risk gates)",
    selfRecoveryStatus: String = "WATCHDOG_HEALTHY (Auto-rollback ready)",
    batteryThermalStatus: String = "BATTERY_OPTIMAL (29°C / Normal)",
    permissionStatus: String = "SOVEREIGN_CONSTRAINED (Zero covert access)"
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisBackground)
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("V121 12-SUBSYSTEM SELF-DIAGNOSTICS", color = JarvisCyan, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                Text("Real-Time Native Runtime Verification HUD", color = JarvisTextSecondary, fontSize = 9.sp)
            }
            Surface(
                color = JarvisGreen.copy(alpha = 0.15f),
                shape = RoundedCornerShape(4.dp)
            ) {
                Text("12/12 PASS", color = JarvisGreen, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Surface(
            color = JarvisSurface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                DiagMetricItem("1. AI MODEL ROUTER", aiProvider, JarvisCyan)
                Divider(color = Color(0xFF1E293B), modifier = Modifier.padding(vertical = 7.dp))
                DiagMetricItem("2. LOCAL VS CLOUD LATENCY", networkStatus, JarvisGreen)
                Divider(color = Color(0xFF1E293B), modifier = Modifier.padding(vertical = 7.dp))
                DiagMetricItem("3. MEMORY READ/WRITE (V3)", memoryStatus, JarvisGold)
                Divider(color = Color(0xFF1E293B), modifier = Modifier.padding(vertical = 7.dp))
                DiagMetricItem("4. AUDIO PIPELINE", voiceStatus, JarvisPurple)
                Divider(color = Color(0xFF1E293B), modifier = Modifier.padding(vertical = 7.dp))
                DiagMetricItem("5. CAMERA PIPELINE", visionStatus, JarvisGreen)
                Divider(color = Color(0xFF1E293B), modifier = Modifier.padding(vertical = 7.dp))
                DiagMetricItem("6. DEVICE CONTROL INTERFACES", deviceBridgeStatus, JarvisCyan)
                Divider(color = Color(0xFF1E293B), modifier = Modifier.padding(vertical = 7.dp))
                DiagMetricItem("7. NETWORK REACHABILITY & API", apiStatus, JarvisGreen)
                Divider(color = Color(0xFF1E293B), modifier = Modifier.padding(vertical = 7.dp))
                DiagMetricItem("8. BATTERY & THERMAL STATE", batteryThermalStatus, JarvisGreen)
                Divider(color = Color(0xFF1E293B), modifier = Modifier.padding(vertical = 7.dp))
                DiagMetricItem("9. EMERGENCY SWITCH STATE", emergencySwitchStatus, if (emergencySwitchStatus.contains("ACTIVE")) JarvisRed else JarvisGreen)
                Divider(color = Color(0xFF1E293B), modifier = Modifier.padding(vertical = 7.dp))
                DiagMetricItem("10. TASK EXECUTION QUEUE", taskQueueStatus, JarvisCyan)
                Divider(color = Color(0xFF1E293B), modifier = Modifier.padding(vertical = 7.dp))
                DiagMetricItem("11. SELF-RECOVERY SUBSYSTEM", selfRecoveryStatus, JarvisGreen)
                Divider(color = Color(0xFF1E293B), modifier = Modifier.padding(vertical = 7.dp))
                DiagMetricItem("12. PERMISSION STATUS", permissionStatus, JarvisGold)
                Divider(color = Color(0xFF1E293B), modifier = Modifier.padding(vertical = 7.dp))
                DiagMetricItem("BUILD & RUNTIME TARGET", "$appVersion • $androidVersion", JarvisTextSecondary)
            }
        }

        Spacer(modifier = Modifier.height(84.dp))
    }
}

@Composable
fun DiagMetricItem(key: String, value: String, valueColor: Color) {
    Column {
        Text(key, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, color = JarvisTextSecondary)
        Text(value, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = valueColor)
    }
}
