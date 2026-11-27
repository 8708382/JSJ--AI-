package com.jsjai.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jsjai.app.ui.theme.*

@Composable
fun VisionScreen(
    onCapturePhoto: () -> Unit,
    onSelectGallery: () -> Unit,
    analysisResult: String,
    isAnalyzing: Boolean,
    isEmergencyActive: Boolean = false,
    privacyMode: Boolean = true,
    onTogglePrivacyMode: () -> Unit = {},
    onClearData: () -> Unit = {}
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisBackground)
            .padding(16.dp)
            .verticalScroll(scrollState),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "V121.1 ADVANCED VISION",
                    color = JarvisGreen,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Multimodal Visual Reasoning & OCR",
                    color = JarvisTextSecondary,
                    fontSize = 10.sp
                )
            }

            // Privacy Vision Mode Pill
            Surface(
                color = if (privacyMode) JarvisGreen.copy(alpha = 0.15f) else JarvisSurface,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (privacyMode) JarvisGreen.copy(alpha = 0.5f) else JarvisBorder
                ),
                onClick = onTogglePrivacyMode
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Security,
                        contentDescription = null,
                        tint = if (privacyMode) JarvisGreen else JarvisTextSecondary,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        if (privacyMode) "PRIVACY ON" else "PRIVACY OFF",
                        color = if (privacyMode) JarvisGreen else JarvisTextSecondary,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Emergency Stop Warning if armed
        if (isEmergencyActive) {
            Surface(
                color = Color(0x33EF4444),
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x88EF4444)),
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFFF87171), modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "EMERGENCY STOP ACTIVE: Vision & camera capture locked.",
                        color = Color(0xFFFCA5A5),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Image Viewport Box
        Surface(
            color = JarvisSurface,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, JarvisGreen.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = if (isEmergencyActive) JarvisTextSecondary else JarvisGreen,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        if (isEmergencyActive) "CAMERA AUTOMATION HALTED" else "CAMERA VIEWPORT READY",
                        color = if (isEmergencyActive) JarvisTextSecondary else JarvisGreen,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Snap photo or load document / screenshot",
                        color = JarvisTextSecondary,
                        fontSize = 9.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onCapturePhoto,
                enabled = !isEmergencyActive,
                colors = ButtonDefaults.buttonColors(
                    containerColor = JarvisGreen,
                    contentColor = Color.Black,
                    disabledContainerColor = JarvisSurface,
                    disabledContentColor = JarvisTextSecondary
                ),
                modifier = Modifier.weight(1f).height(40.dp)
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Camera Photo", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onSelectGallery,
                enabled = !isEmergencyActive,
                modifier = Modifier.weight(1f).height(40.dp)
            ) {
                Icon(Icons.Default.Image, contentDescription = null, tint = JarvisCyan, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Select Image", fontSize = 11.sp, color = JarvisCyan)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Analysis Card
        Surface(
            color = JarvisSurface,
            shape = RoundedCornerShape(12.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, JarvisBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "AI VISUAL REASONING:",
                        fontSize = 10.sp,
                        color = JarvisGreen,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )

                    if (analysisResult.isNotEmpty()) {
                        IconButton(
                            onClick = onClearData,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Clear Ephemeral Data",
                                tint = JarvisTextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (isAnalyzing) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), color = JarvisGreen, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Extracting visual features & OCR...", color = JarvisTextSecondary, fontSize = 11.sp)
                    }
                } else {
                    Text(
                        text = if (analysisResult.isNotEmpty()) {
                            analysisResult
                        } else {
                            "Select or snap an image to view structured facts, OCR readings, and spatial reasoning.\n\nNote: All visual frames are temporary by default under V121.1 privacy standards."
                        },
                        color = JarvisTextPrimary,
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(84.dp))
    }
}
