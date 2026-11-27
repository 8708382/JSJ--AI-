package com.jsjai.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jsjai.app.domain.SupportedLanguage
import com.jsjai.app.ui.components.JarvisOrb
import com.jsjai.app.ui.components.OrbState
import com.jsjai.app.ui.theme.*

enum class VoiceState {
    STANDBY,
    LISTENING,
    UNDERSTANDING,
    SPEAKING
}

@Composable
fun VoiceScreen(
    voiceState: VoiceState,
    recognizedTranscript: String,
    aiSpokenResponse: String,
    selectedLanguage: SupportedLanguage = SupportedLanguage.HINGLISH,
    isEmergencyActive: Boolean = false,
    isConversationActive: Boolean = false,
    conversationTurnsCount: Int = 0,
    bargeInCount: Int = 0,
    voiceErrorMessage: String? = null,
    onSelectLanguage: (SupportedLanguage) -> Unit = {},
    onToggleListening: () -> Unit,
    onStopSpeaking: () -> Unit = {},
    onStopConversation: () -> Unit = {},
    onClearConversationHistory: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisBackground)
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                color = JarvisSurface,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    when {
                        isEmergencyActive -> JarvisRed.copy(alpha = 0.5f)
                        isConversationActive -> JarvisCyan.copy(alpha = 0.7f)
                        else -> JarvisCyan.copy(alpha = 0.3f)
                    }
                )
            ) {
                Text(
                    text = when {
                        isEmergencyActive -> "EMERGENCY LOCK • VOICE HALTED"
                        isConversationActive -> "FULL-DUPLEX VOICE ACTIVE • ${selectedLanguage.name}"
                        else -> "NATIVE SPEECH + TTS • ${selectedLanguage.name}"
                    },
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = if (isEmergencyActive) JarvisRed else JarvisCyan,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = when {
                    isEmergencyActive -> "VOICE LOCKED BY EMERGENCY STOP"
                    voiceState == VoiceState.STANDBY -> "TAP MIC TO START CONVERSATION (HINDI / ENGLISH)"
                    voiceState == VoiceState.LISTENING -> "LISTENING VIA SPEECH RECOGNIZER..."
                    voiceState == VoiceState.UNDERSTANDING -> "PROCESSING WITH AI ENGINE..."
                    voiceState == VoiceState.SPEAKING -> "JSJ IS SPEAKING (SPEAK OR TAP MIC TO INTERRUPT)..."
                    else -> "STANDBY"
                },
                color = if (isEmergencyActive) JarvisRed else JarvisTextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            if (!isEmergencyActive && (isConversationActive || conversationTurnsCount > 0 || bargeInCount > 0)) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Context: $conversationTurnsCount turns • Barge-In: ${if (isConversationActive) "Armed" else "Standby"}${if (bargeInCount > 0) " ($bargeInCount)" else ""}",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = JarvisTextSecondary
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val languages = listOf(
                SupportedLanguage.HINGLISH to "Hinglish (en-IN)",
                SupportedLanguage.HINDI to "हिन्दी (hi-IN)",
                SupportedLanguage.ENGLISH to "English (en-US)"
            )
            languages.forEach { (lang, label) ->
                FilterChip(
                    selected = selectedLanguage == lang,
                    onClick = { onSelectLanguage(lang) },
                    label = { Text(label, fontSize = 10.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = JarvisCyan.copy(alpha = 0.2f),
                        selectedLabelColor = JarvisCyan,
                        containerColor = JarvisSurface,
                        labelColor = JarvisTextSecondary
                    )
                )
            }
        }

        JarvisOrb(
            size = 200.dp,
            state = when {
                isEmergencyActive -> OrbState.OFFLINE
                voiceState == VoiceState.STANDBY -> OrbState.IDLE
                voiceState == VoiceState.LISTENING -> OrbState.LISTENING
                voiceState == VoiceState.UNDERSTANDING -> OrbState.THINKING
                voiceState == VoiceState.SPEAKING -> OrbState.SPEAKING
                else -> OrbState.IDLE
            }
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (recognizedTranscript.isNotEmpty()) {
                Surface(
                    color = JarvisSurface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("RECOGNIZED SPEECH:", fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = JarvisCyan)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(recognizedTranscript, fontSize = 13.sp, color = JarvisTextPrimary)
                    }
                }
            }

            if (aiSpokenResponse.isNotEmpty()) {
                Surface(
                    color = JarvisSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, JarvisGold.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("JSJ RESPONSE (TTS):", fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = JarvisGold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(aiSpokenResponse, fontSize = 13.sp, color = JarvisTextPrimary)
                    }
                }
            }

            if (!voiceErrorMessage.isNullOrBlank()) {
                Surface(
                    color = JarvisRed.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, JarvisRed.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                ) {
                    Text(
                        text = voiceErrorMessage,
                        fontSize = 11.sp,
                        color = JarvisRed,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleListening,
                    enabled = !isEmergencyActive,
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isEmergencyActive -> JarvisSurface
                                voiceState == VoiceState.LISTENING -> JarvisRed
                                voiceState == VoiceState.SPEAKING -> JarvisGold
                                else -> JarvisCyan
                            }
                        )
                ) {
                    Icon(
                        imageVector = when {
                            isEmergencyActive -> Icons.Default.Lock
                            voiceState == VoiceState.LISTENING -> Icons.Default.Stop
                            else -> Icons.Default.Mic
                        },
                        contentDescription = if (voiceState == VoiceState.SPEAKING) "Interrupt and speak" else "Microphone",
                        tint = if (isEmergencyActive) JarvisRed else Color.Black,
                        modifier = Modifier.size(32.dp)
                    )
                }

                if (voiceState == VoiceState.SPEAKING) {
                    OutlinedButton(
                        onClick = onStopSpeaking,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Icon(Icons.Default.VolumeOff, contentDescription = null, tint = JarvisRed, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Mute TTS", color = JarvisRed, fontSize = 11.sp)
                    }
                }

                if (isConversationActive || voiceState != VoiceState.STANDBY) {
                    Button(
                        onClick = onStopConversation,
                        colors = ButtonDefaults.buttonColors(containerColor = JarvisRed),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("End Voice", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (!isConversationActive && voiceState == VoiceState.STANDBY && conversationTurnsCount > 0) {
                    TextButton(onClick = onClearConversationHistory) {
                        Text("Clear Context", color = JarvisTextSecondary, fontSize = 11.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Full-duplex continuous voice stays active until you tap End Voice or trigger Emergency Stop.",
                fontSize = 9.sp,
                color = JarvisTextSecondary
            )
        }

        Spacer(modifier = Modifier.height(84.dp))
    }
}
