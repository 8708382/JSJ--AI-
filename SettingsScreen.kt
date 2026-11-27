package com.jsjai.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jsjai.app.domain.AIProviderType
import com.jsjai.app.domain.SupportedLanguage
import com.jsjai.app.ui.components.ConfirmationDialog
import com.jsjai.app.ui.theme.*

@Composable
fun SettingsScreen(
    currentProvider: String,
    isEmergencyActive: Boolean = false,
    auditLogs: List<String> = emptyList(),
    configuredProviders: Set<AIProviderType> = emptySet(),
    selectedLanguage: SupportedLanguage = SupportedLanguage.HINGLISH,
    keyStorageError: String? = null,
    onSelectProvider: (String) -> Unit,
    onSaveApiKey: (AIProviderType, String) -> Unit = { _, _ -> },
    onClearApiKey: (AIProviderType) -> Unit = {},
    onSelectLanguage: (SupportedLanguage) -> Unit = {},
    onToggleEmergencyStop: () -> Unit = {},
    onKillSwitchActivated: () -> Unit
) {
    val providers = AIProviderType.values().toList()
    var keyEditorProvider by remember { mutableStateOf(AIProviderType.GEMINI) }
    var apiKeyDraft by remember { mutableStateOf("") }
    var showKillSwitchConfirm by remember { mutableStateOf(false) }

    if (showKillSwitchConfirm) {
        ConfirmationDialog(
            title = "Confirm Volatile Kill Switch",
            message = "This will immediately engage Emergency Stop, cancel active requests, and wipe active chat session logs. Continue?",
            isDestructive = true,
            onConfirm = {
                showKillSwitchConfirm = false
                onKillSwitchActivated()
            },
            onDismiss = { showKillSwitchConfirm = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisBackground)
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("V121 SYSTEM PROTOCOLS & SECURITY", color = JarvisCyan, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        Text("Emergency Switch, Real Provider Keys, & Sovereign Security Policy", color = JarvisTextSecondary, fontSize = 10.sp)

        Spacer(modifier = Modifier.height(18.dp))

        Surface(
            color = JarvisSurface,
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.5.dp, if (isEmergencyActive) JarvisRed else JarvisGold),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = if (isEmergencyActive) JarvisRed else JarvisGold, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isEmergencyActive) "EMERGENCY STOP ACTIVE" else "EMERGENCY SWITCH ARMED",
                            color = if (isEmergencyActive) JarvisRed else JarvisGold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }

                    Surface(
                        color = if (isEmergencyActive) JarvisRed.copy(alpha = 0.2f) else JarvisGreen.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (isEmergencyActive) "LOCKED" else "READY",
                            color = if (isEmergencyActive) JarvisRed else JarvisGreen,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (isEmergencyActive)
                        "All background tasks, automations, voice capture, and device actions are FROZEN. Tap below to unlock."
                    else
                        "Instantly halts all running tasks, cancels AI requests, and blocks high-risk device actions.",
                    color = JarvisTextSecondary,
                    fontSize = 11.sp
                )

                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onToggleEmergencyStop,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isEmergencyActive) JarvisGreen else JarvisRed,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth().height(42.dp)
                ) {
                    Text(
                        text = if (isEmergencyActive) "DEACTIVATE & UNLOCK EMERGENCY STOP" else "ENGAGE EMERGENCY STOP NOW",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showKillSwitchConfirm = true },
                    modifier = Modifier.fillMaxWidth().height(38.dp)
                ) {
                    Text("EXECUTE VOLATILE KILL SWITCH", color = JarvisRed, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }

                if (auditLogs.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("SAFE AUDIT TRAIL:", fontSize = 9.sp, color = JarvisTextSecondary, fontFamily = FontFamily.Monospace)
                    Spacer(modifier = Modifier.height(4.dp))
                    auditLogs.take(3).forEach { log ->
                        Text(log, fontSize = 8.sp, color = JarvisTextSecondary, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Surface(
            color = JarvisSurface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Key, contentDescription = null, tint = JarvisCyan, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ENCRYPTED API KEY VAULT", fontSize = 10.sp, color = JarvisCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                }
                Text("Keys stay strictly on device (EncryptedSharedPreferences) and are never saved in plaintext.", fontSize = 9.sp, color = JarvisTextSecondary)
                if (!keyStorageError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = JarvisRed.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, JarvisRed.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = keyStorageError,
                            fontSize = 10.sp,
                            color = JarvisRed,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(AIProviderType.GEMINI, AIProviderType.OPENAI, AIProviderType.ANTHROPIC, AIProviderType.DEEPSEEK).forEach { prov ->
                        val configured = configuredProviders.contains(prov)
                        FilterChip(
                            selected = keyEditorProvider == prov,
                            onClick = { keyEditorProvider = prov },
                            label = {
                                Text(
                                    text = "${prov.name.take(6)}${if (configured) " ✓" else ""}",
                                    fontSize = 8.5.sp
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = JarvisCyan.copy(alpha = 0.2f),
                                selectedLabelColor = JarvisCyan,
                                containerColor = JarvisBackground,
                                labelColor = if (configured) JarvisGreen else JarvisTextSecondary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Status for ${keyEditorProvider.displayName}: ${if (configuredProviders.contains(keyEditorProvider)) "CONFIGURED" else "NOT SET"}",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = if (configuredProviders.contains(keyEditorProvider)) JarvisGreen else JarvisGold
                )

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = apiKeyDraft,
                    onValueChange = { apiKeyDraft = it },
                    placeholder = { Text("Paste ${keyEditorProvider.displayName} API key...", fontSize = 11.sp, color = JarvisTextSecondary) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (apiKeyDraft.isNotBlank()) {
                                onSaveApiKey(keyEditorProvider, apiKeyDraft)
                                apiKeyDraft = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan, contentColor = Color.Black),
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) {
                        Text("Save Key", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            onClearApiKey(keyEditorProvider)
                            apiKeyDraft = ""
                        },
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) {
                        Text("Remove Key", fontSize = 11.sp, color = JarvisRed)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Surface(
            color = JarvisSurface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("VOICE & RESPONSE LANGUAGE", fontSize = 10.sp, color = JarvisCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SupportedLanguage.values().forEach { lang ->
                        FilterChip(
                            selected = selectedLanguage == lang,
                            onClick = { onSelectLanguage(lang) },
                            label = { Text(lang.name, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = JarvisCyan.copy(alpha = 0.2f),
                                selectedLabelColor = JarvisCyan,
                                containerColor = JarvisBackground,
                                labelColor = JarvisTextSecondary
                            )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Surface(
            color = JarvisSurface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("PRIMARY AI PROVIDER", fontSize = 10.sp, color = JarvisCyan, fontFamily = FontFamily.Monospace)
                Spacer(modifier = Modifier.height(12.dp))

                providers.forEach { provider ->
                    val isSelected = currentProvider.equals(provider.name, ignoreCase = true) ||
                        currentProvider.equals(provider.displayName, ignoreCase = true)
                    val isConfigured = configuredProviders.contains(provider) || provider == AIProviderType.OFFLINE_LOCAL
                    Surface(
                        onClick = { onSelectProvider(provider.name) },
                        color = if (isSelected) JarvisCyan.copy(alpha = 0.15f) else Color.Transparent,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    provider.displayName,
                                    color = if (isSelected) JarvisCyan else JarvisTextPrimary,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 13.sp
                                )
                                Text(
                                    if (isConfigured) "Ready" else "API key required",
                                    color = if (isConfigured) JarvisGreen else JarvisTextSecondary,
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            RadioButton(
                                selected = isSelected,
                                onClick = { onSelectProvider(provider.name) },
                                colors = RadioButtonDefaults.colors(selectedColor = JarvisCyan)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Surface(
            color = JarvisSurface,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = JarvisGreen, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text("Sovereign Security Guarantee", color = JarvisGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("CRITICAL operations never execute automatically. HIGH risk actions always require explicit user confirmation. Zero secret side-effects.", color = JarvisTextSecondary, fontSize = 10.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(84.dp))
    }
}
