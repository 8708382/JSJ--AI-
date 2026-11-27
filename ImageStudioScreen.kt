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
import com.jsjai.app.ui.theme.*

@Composable
fun ImageStudioScreen(
    onGenerate: (prompt: String, style: String) -> Unit,
    isGenerating: Boolean,
    generatedImageUrl: String?,
    isEmergencyActive: Boolean = false
) {
    var prompt by remember { mutableStateOf("") }
    var selectedStyle by remember { mutableStateOf("JARVIS Holographic") }
    val styles = listOf("JARVIS Holographic", "Iron-Man HUD", "Photorealistic", "Cyberpunk Neon", "3D Arc Reactor")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisBackground)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("JSJ IMAGE STUDIO", color = JarvisGold, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        Text("Generative Multimodal Imagery & Art Direction", color = JarvisTextSecondary, fontSize = 10.sp)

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
                    Text("IMAGE STUDIO BLOCKED BY EMERGENCY STOP", color = JarvisRed, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Surface(
            color = JarvisSurface,
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, JarvisGold.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 200.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isGenerating) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = JarvisGold, strokeWidth = 3.dp)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Generating via Image Studio...", color = JarvisGold, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                } else if (!generatedImageUrl.isNullOrBlank()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Image, contentDescription = null, tint = JarvisGold, modifier = Modifier.size(40.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("STUDIO OUTPUT ($selectedStyle)", color = JarvisGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(generatedImageUrl, color = JarvisTextPrimary, fontSize = 11.sp, lineHeight = 16.sp)
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = JarvisGold.copy(alpha = 0.6f), modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("ENTER PROMPT TO GENERATE", color = JarvisTextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        Text("Uses OpenAI DALL-E 3 key or active LLM art spec", color = JarvisTextSecondary, fontSize = 9.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text("CHOOSE AESTHETIC STYLE", color = JarvisTextSecondary, fontSize = 9.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.align(Alignment.Start))
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            styles.take(3).forEach { st ->
                FilterChip(
                    selected = selectedStyle == st,
                    onClick = { selectedStyle = st },
                    label = { Text(st, fontSize = 9.5.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = JarvisGold.copy(alpha = 0.2f),
                        selectedLabelColor = JarvisGold,
                        containerColor = JarvisSurface,
                        labelColor = JarvisTextSecondary
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Surface(color = JarvisSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    enabled = !isEmergencyActive && !isGenerating,
                    placeholder = { Text("Describe image or concept...", fontSize = 12.sp, color = JarvisTextSecondary) },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = JarvisTextPrimary,
                        unfocusedTextColor = JarvisTextPrimary
                    ),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (prompt.isNotBlank()) {
                            onGenerate(prompt, selectedStyle)
                        }
                    },
                    enabled = !isEmergencyActive && !isGenerating && prompt.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisGold, contentColor = Color.Black),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(38.dp)
                ) {
                    Text("Generate", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(84.dp))
    }
}
