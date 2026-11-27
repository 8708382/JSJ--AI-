package com.jsjai.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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

data class TaskItem(
    val id: String,
    val title: String,
    val stage: String, // "UNDERSTAND" | "PLAN" | "AWAITING_PERMISSION" | "EXECUTED" | "VERIFIED" | "FAILED"
    val isHighRisk: Boolean = false,
    val riskLevel: String = "LOW", // "LOW" | "MEDIUM" | "HIGH" | "CRITICAL"
    val description: String,
    val verificationResult: String? = null
)

@Composable
fun TaskScreen(
    tasks: List<TaskItem>,
    isEmergencyActive: Boolean = false,
    onExecutePlan: (TaskItem) -> Unit,
    onApproveRiskTask: (TaskItem) -> Unit
) {
    var pendingRiskTask by remember { mutableStateOf<TaskItem?>(null) }

    if (pendingRiskTask != null) {
        ConfirmationDialog(
            title = "High-Risk Action Authorization",
            message = "JSJ AI Sovereign Security Gate: \"${pendingRiskTask?.title}\" requires explicit user confirmation. (Risk: ${pendingRiskTask?.riskLevel}). Allow execution?",
            isDestructive = pendingRiskTask?.riskLevel in listOf("HIGH", "CRITICAL"),
            onConfirm = {
                pendingRiskTask?.let { onApproveRiskTask(it) }
                pendingRiskTask = null
            },
            onDismiss = {
                pendingRiskTask = null
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisBackground)
            .padding(16.dp)
    ) {
        Text("V121 ADVANCED TASK ENGINE", color = JarvisCyan, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        Text("Pipeline: Understand → Decompose → Plan → Permission → Execute → Verify → Complete", color = JarvisTextSecondary, fontSize = 9.sp)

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
                    Text("ALL TASK AUTOMATIONS HALTED BY EMERGENCY SWITCH", color = JarvisRed, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 84.dp)
        ) {
            items(tasks, key = { it.id }) { task ->
                val riskColor = when (task.riskLevel) {
                    "CRITICAL" -> Color(0xFFE11D48)
                    "HIGH" -> JarvisRed
                    "MEDIUM" -> JarvisGold
                    else -> JarvisGreen
                }

                Surface(
                    color = JarvisSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (task.riskLevel in listOf("HIGH", "CRITICAL")) JarvisRed.copy(alpha = 0.5f) else Color(0xFF1E293B)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(task.title, color = JarvisTextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                // Risk Badge
                                Surface(
                                    color = riskColor.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = task.riskLevel,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        color = riskColor,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }

                                // Stage Badge
                                Surface(
                                    color = when (task.stage) {
                                        "AWAITING_PERMISSION" -> JarvisRed.copy(alpha = 0.2f)
                                        "VERIFIED" -> JarvisGreen.copy(alpha = 0.2f)
                                        else -> JarvisCyan.copy(alpha = 0.2f)
                                    },
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(
                                        text = task.stage,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        color = when (task.stage) {
                                            "AWAITING_PERMISSION" -> JarvisRed
                                            "VERIFIED" -> JarvisGreen
                                            else -> JarvisCyan
                                        },
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(task.description, color = JarvisTextSecondary, fontSize = 11.sp)

                        // Verification Output
                        if (task.verificationResult != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                color = Color(0xFF0F172A),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = JarvisGreen, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(task.verificationResult, color = JarvisGreen, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }

                        if (task.stage == "AWAITING_PERMISSION") {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { if (!isEmergencyActive) pendingRiskTask = task },
                                enabled = !isEmergencyActive,
                                colors = ButtonDefaults.buttonColors(containerColor = JarvisRed, contentColor = Color.White),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text(if (isEmergencyActive) "Blocked by Emergency Stop" else "Review & Authorize", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
