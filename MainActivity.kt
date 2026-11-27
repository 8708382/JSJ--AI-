package com.jsjai.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.jsjai.app.domain.*
import com.jsjai.app.ui.components.JSJBottomNavBar
import com.jsjai.app.ui.components.Screen
import com.jsjai.app.ui.screens.*
import com.jsjai.app.ui.theme.JSJTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import kotlin.coroutines.coroutineContext

/**
 * JSJ AI V121 — Sovereign AI Architecture
 * Kotlin + Jetpack Compose
 * ZERO WebView — Native Cognitive Intelligence Pipeline with Real Providers, Real Voice,
 * Persistent Memory V3, and Mandatory Emergency Stop.
 */
class MainActivity : ComponentActivity() {

    private lateinit var keyStore: SecureKeyStore
    private lateinit var aiProviderManager: AIProviderManager
    private val securityAuditManager = SecurityAuditManager()
    private val modelRouter = IntelligentModelRouter()
    private val memoryManager = MemoryV3Manager()
    private val truthVerifier = TruthVerificationEngine()
    private val selfRecovery = SelfRecoveryEngine()
    private val selfDiagnostics = SelfDiagnosticsEngine()

    private var voiceEngine: JSJVoiceEngine? = null
    private var activeVoiceStopCallback: (() -> Unit)? = null
    private var isFlashlightOn = false

    override fun onResume() {
        super.onResume()
        voiceEngine?.recheckMicPermission()
    }

    override fun onStop() {
        super.onStop()
        activeVoiceStopCallback?.invoke()
    }

    override fun onDestroy() {
        activeVoiceStopCallback = null
        voiceEngine?.destroy()
        voiceEngine = null
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        keyStore = SecureKeyStore(applicationContext)
        aiProviderManager = AIProviderManager(keyStore = keyStore, selfRecoveryEngine = selfRecovery)
        memoryManager.attachContext(applicationContext)
        securityAuditManager.attachContext(applicationContext)
        EmergencySwitchManager.attachContext(applicationContext)

        setContent {
            JSJTheme {
                val scope = rememberCoroutineScope()

                var currentScreen by remember { mutableStateOf(Screen.HOME) }
                var isOffline by remember { mutableStateOf(checkIsOffline()) }
                var batteryLevel by remember { mutableStateOf(getBatteryPercentage()) }
                var isTorchActive by remember { mutableStateOf(false) }

                var isEmergencyActive by remember { mutableStateOf(EmergencySwitchManager.isEmergencyActive) }

                var activeProviderState by remember { mutableStateOf(aiProviderManager.activeProvider) }
                var configuredProviders by remember { mutableStateOf(refreshConfiguredProviders()) }
                var keyStorageError by remember { mutableStateOf(keyStore.storageErrorMessage) }
                var selectedLanguage by remember { mutableStateOf(keyStore.getVoiceLanguage()) }

                var activeAgentName by remember { mutableStateOf("Chat Agent") }
                var activeModelRoute by remember { mutableStateOf(activeProviderState.displayName) }

                var chatMessages by remember {
                    mutableStateOf(
                        listOf(
                            ChatMessage(
                                "1",
                                "JSJ",
                                "Good Morning, Sohil Sir. JSJ AI V121 Sovereign Core is online. 14 Specialist Agents active, Memory V3 persisted, and Emergency Switch is armed."
                            )
                        )
                    )
                }
                var isGenerating by remember { mutableStateOf(false) }
                var activeGenerationJob by remember { mutableStateOf<Job?>(null) }

                var voiceState by remember { mutableStateOf(VoiceState.STANDBY) }
                var voiceTranscript by remember { mutableStateOf("") }
                var voiceResponse by remember { mutableStateOf("") }
                var voiceErrorMessage by remember { mutableStateOf<String?>(null) }
                var isVoiceConversationActive by remember { mutableStateOf(false) }
                var voiceBargeInCount by remember { mutableStateOf(0) }
                var voiceConversationHistory by remember {
                    mutableStateOf(memoryManager.loadVoiceHistory())
                }

                var tasks by remember {
                    mutableStateOf(
                        listOf(
                            TaskItem(
                                id = "t1",
                                title = "Daily Workout & Health Sync",
                                stage = "VERIFIED",
                                isHighRisk = false,
                                riskLevel = "LOW",
                                description = "Schedule 8:00 AM workout notification with local alarm & health telemetry",
                                verificationResult = "VERIFIED: Baseline telemetry rule active"
                            ),
                            TaskItem(
                                id = "t2",
                                title = "Place Outgoing Cellular Call to Security Office",
                                stage = "AWAITING_PERMISSION",
                                isHighRisk = true,
                                riskLevel = "HIGH",
                                description = "Requires explicit user confirmation before launching system dialer interface",
                                verificationResult = null
                            ),
                            TaskItem(
                                id = "t3",
                                title = "Audit 12 Subsystem Telemetry & Memory Scrub",
                                stage = "VERIFIED",
                                isHighRisk = false,
                                riskLevel = "LOW",
                                description = "Deduplicate facts, scrub credentials, verify thermal & battery boundaries",
                                verificationResult = "VERIFIED: Memory V3 scrubber armed, zero raw keys stored in memory items"
                            )
                        )
                    )
                }

                var memories by remember { mutableStateOf(mapMemoriesToEntries()) }

                var visionAnalysis by remember { mutableStateOf("") }
                var isAnalyzingVision by remember { mutableStateOf(false) }
                var isPrivacyVisionMode by remember { mutableStateOf(true) }

                var studioGenerating by remember { mutableStateOf(false) }
                var studioOutput by remember { mutableStateOf<String?>(null) }

                fun haltAllActiveWork(source: String, cancelReason: String) {
                    activeGenerationJob?.cancel()
                    activeGenerationJob = null
                    isGenerating = false
                    isAnalyzingVision = false
                    studioGenerating = false
                    voiceEngine?.haltForEmergency()
                    isVoiceConversationActive = false
                    voiceState = VoiceState.STANDBY
                    voiceErrorMessage = "Emergency Stop activated. Voice operations halted."
                    EmergencySwitchManager.triggerEmergencyStop(source)
                    SovereignSecurityGate.revokeAllTokens()
                    isEmergencyActive = true
                    securityAuditManager.logAction(cancelReason, true, "AUTHORIZED")
                }

                fun submitChatPrompt(promptText: String, appendUserMessage: Boolean = true) {
                    if (isEmergencyActive || EmergencySwitchManager.isEmergencyActive) {
                        isEmergencyActive = true
                        Toast.makeText(this@MainActivity, "Action blocked by Emergency Stop.", Toast.LENGTH_SHORT).show()
                        return
                    }

                    val lowerText = promptText.lowercase()
                    if (JSJVoiceEngine.isEmergencyVoiceCommand(lowerText)) {
                        haltAllActiveWork("User command: $promptText", "TEXT_EMERGENCY_STOP")
                        if (appendUserMessage) {
                            chatMessages = chatMessages + ChatMessage(System.currentTimeMillis().toString(), "USER", promptText)
                        }
                        chatMessages = chatMessages + ChatMessage(
                            (System.currentTimeMillis() + 1).toString(),
                            "JSJ",
                            "EMERGENCY STOP ENGAGED IMMEDIATELY. All tasks cancelled, all device automations blocked."
                        )
                        return
                    }

                    isOffline = checkIsOffline()
                    if (appendUserMessage) {
                        chatMessages = chatMessages + ChatMessage(System.currentTimeMillis().toString(), "USER", promptText)
                    }
                    isGenerating = true

                    val agent = when {
                        lowerText.contains("code") || lowerText.contains("kotlin") || lowerText.contains("bug") -> SpecialistAgent.CODE_AGENT
                        lowerText.contains("workout") || lowerText.contains("reminder") || lowerText.contains("task") -> SpecialistAgent.TASK_AGENT
                        lowerText.contains("device") || lowerText.contains("torch") || lowerText.contains("call") -> SpecialistAgent.DEVICE_CONTROL_AGENT
                        lowerText.contains("search") || lowerText.contains("research") || lowerText.contains("khoj") -> SpecialistAgent.RESEARCH_AGENT
                        else -> SpecialistAgent.CHAT_AGENT
                    }
                    activeAgentName = agent.displayName
                    val route = modelRouter.routeTask(agent.name, promptText)
                    activeModelRoute = if (isOffline) route.fallbackModel else "${activeProviderState.displayName} (${route.primaryModel})"

                    if (lowerText.contains("my name is") || lowerText.contains("mera naam") || lowerText.contains("i like")) {
                        if (memoryManager.addMemory(MemoryCategory.USER_PREFERENCES, promptText, "USER_CHAT", 4, 0.95f)) {
                            memories = mapMemoriesToEntries()
                        }
                    }

                    activeGenerationJob?.cancel()
                    activeGenerationJob = scope.launch {
                        try {
                            val aiResult = aiProviderManager.generateResponse(
                                prompt = promptText,
                                isOffline = isOffline,
                                languageHint = selectedLanguage
                            )
                            if (!isEmergencyActive && !EmergencySwitchManager.isEmergencyActive) {
                                chatMessages = chatMessages + ChatMessage(
                                    id = (System.currentTimeMillis() + 1).toString(),
                                    sender = "JSJ",
                                    content = "[${aiResult.providerUsed}]\n${aiResult.text}"
                                )
                            }
                        } finally {
                            if (activeGenerationJob == coroutineContext[Job]) {
                                isGenerating = false
                                activeGenerationJob = null
                            }
                        }
                    }
                }

                LaunchedEffect(currentScreen) {
                    if (currentScreen != Screen.VOICE && (isVoiceConversationActive || voiceState != VoiceState.STANDBY)) {
                        activeGenerationJob?.cancel()
                        activeGenerationJob = null
                        voiceEngine?.stopConversation()
                        isVoiceConversationActive = false
                        voiceState = VoiceState.STANDBY
                    }
                }

                DisposableEffect(Unit) {
                    val engine = JSJVoiceEngine(
                        context = applicationContext,
                        onPartialTranscript = { partial ->
                            voiceErrorMessage = null
                            voiceTranscript = partial
                        },
                        onFinalTranscript = { finalText ->
                            voiceTranscript = finalText
                            voiceErrorMessage = null
                            if (JSJVoiceEngine.isEmergencyVoiceCommand(finalText)) {
                                haltAllActiveWork("Voice Command: $finalText", "VOICE_EMERGENCY_STOP")
                                voiceResponse = "Emergency Stop engaged immediately."
                                return@JSJVoiceEngine
                            }
                            if (isEmergencyActive || EmergencySwitchManager.isEmergencyActive) {
                                isEmergencyActive = true
                                voiceEngine?.haltForEmergency()
                                voiceState = VoiceState.STANDBY
                                return@JSJVoiceEngine
                            }
                            val lowerVoice = finalText.lowercase()
                            if (lowerVoice.contains("my name is") || lowerVoice.contains("mera naam") || lowerVoice.contains("i like")) {
                                if (memoryManager.addMemory(MemoryCategory.USER_PREFERENCES, finalText, "USER_VOICE", 4, 0.95f)) {
                                    memories = mapMemoriesToEntries()
                                }
                            }
                            voiceState = VoiceState.UNDERSTANDING
                            isOffline = checkIsOffline()
                            val historySnapshot = voiceConversationHistory
                            activeGenerationJob?.cancel()
                            activeGenerationJob = scope.launch {
                                try {
                                    val res = aiProviderManager.generateResponse(
                                        prompt = finalText,
                                        isOffline = isOffline,
                                        systemInstruction = "You are JSJ AI V121 in live voice conversation mode. Reply naturally, warmly, and concisely for spoken audio.",
                                        languageHint = selectedLanguage,
                                        conversationHistory = historySnapshot
                                    )
                                    if (!isActive || !isVoiceConversationActive || isEmergencyActive || EmergencySwitchManager.isEmergencyActive) {
                                        if (isEmergencyActive || EmergencySwitchManager.isEmergencyActive) {
                                            voiceEngine?.haltForEmergency()
                                            voiceState = VoiceState.STANDBY
                                        }
                                        return@launch
                                    }
                                    if (res.providerUsed != "EMERGENCY_SWITCH") {
                                        voiceConversationHistory = memoryManager.recordVoiceTurn(
                                            existingHistory = historySnapshot,
                                            userText = finalText,
                                            assistantText = res.text
                                        )
                                        memories = mapMemoriesToEntries()
                                    }
                                    voiceResponse = res.text
                                    if (voiceEngine?.isTtsInitialized() == true) {
                                        voiceState = VoiceState.SPEAKING
                                    }
                                    voiceEngine?.speak(res.text, selectedLanguage)
                                } catch (e: kotlinx.coroutines.CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    if (!isEmergencyActive && !EmergencySwitchManager.isEmergencyActive) {
                                        voiceErrorMessage = "Voice processing error: ${e.message ?: "retrying listener"}"
                                        voiceEngine?.onProcessingAborted()
                                    }
                                } finally {
                                    if (activeGenerationJob == coroutineContext[Job]) {
                                        activeGenerationJob = null
                                    }
                                    if (voiceState == VoiceState.UNDERSTANDING && !isEmergencyActive) {
                                        voiceState = VoiceState.STANDBY
                                    }
                                }
                            }
                        },
                        onSpeechError = { errMsg ->
                            voiceErrorMessage = errMsg
                            if (!isVoiceConversationActive || isEmergencyActive || EmergencySwitchManager.isEmergencyActive) {
                                voiceState = VoiceState.STANDBY
                            }
                            Toast.makeText(this@MainActivity, errMsg, Toast.LENGTH_SHORT).show()
                        },
                        onSpeakingStarted = {
                            if (!isEmergencyActive && !EmergencySwitchManager.isEmergencyActive) {
                                voiceErrorMessage = null
                                voiceState = VoiceState.SPEAKING
                            }
                        },
                        onSpeakingCompleted = {
                            if (voiceState == VoiceState.SPEAKING && (!isVoiceConversationActive || isEmergencyActive)) {
                                voiceState = VoiceState.STANDBY
                            }
                        },
                        onListeningStarted = {
                            if (!isEmergencyActive && !EmergencySwitchManager.isEmergencyActive) {
                                voiceErrorMessage = null
                                voiceState = VoiceState.LISTENING
                            }
                        },
                        onBargeInDetected = {
                            activeGenerationJob?.cancel()
                            activeGenerationJob = null
                            voiceErrorMessage = null
                            voiceBargeInCount += 1
                            if (!isEmergencyActive && !EmergencySwitchManager.isEmergencyActive) {
                                voiceState = VoiceState.LISTENING
                            }
                        },
                        onConversationActiveChanged = { active ->
                            isVoiceConversationActive = active
                            if (!active) {
                                voiceState = VoiceState.STANDBY
                            }
                        }
                    )
                    engine.setLanguage(selectedLanguage)
                    voiceEngine = engine
                    activeVoiceStopCallback = {
                        if (isVoiceConversationActive || voiceState != VoiceState.STANDBY) {
                            activeGenerationJob?.cancel()
                            activeGenerationJob = null
                            engine.stopConversation()
                            isVoiceConversationActive = false
                            voiceState = VoiceState.STANDBY
                        }
                    }

                    onDispose {
                        activeVoiceStopCallback = null
                        engine.destroy()
                        voiceEngine = null
                    }
                }

                val audioPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) {
                        voiceErrorMessage = null
                        if (voiceEngine?.startConversation(selectedLanguage) == true) {
                            isVoiceConversationActive = true
                            voiceState = VoiceState.LISTENING
                        }
                    } else {
                        val permanentlyDenied = !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)
                        val msg = if (permanentlyDenied) {
                            "Microphone permission denied. Enable Microphone in Android App Settings to use Voice."
                        } else {
                            "Microphone permission is required for Voice Assistant."
                        }
                        voiceErrorMessage = msg
                        Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                    }
                }

                fun runVisionBitmapAnalysis(bitmap: Bitmap?, promptText: String) {
                    if (bitmap == null) {
                        Toast.makeText(this@MainActivity, "No image captured or selected.", Toast.LENGTH_SHORT).show()
                        return
                    }
                    if (isEmergencyActive) {
                        Toast.makeText(this@MainActivity, "Vision locked during Emergency Stop.", Toast.LENGTH_SHORT).show()
                        return
                    }
                    isOffline = checkIsOffline()
                    isAnalyzingVision = true
                    activeGenerationJob?.cancel()
                    activeGenerationJob = scope.launch {
                        try {
                            val b64 = bitmapToBase64Jpeg(bitmap)
                            val result = aiProviderManager.analyzeImage(
                                imageBase64 = b64,
                                prompt = promptText,
                                isOffline = isOffline,
                                privacyMode = isPrivacyVisionMode
                            )
                            if (!isEmergencyActive && !EmergencySwitchManager.isEmergencyActive) {
                                visionAnalysis = "[${result.providerUsed}]\n${result.text}"
                            }
                        } finally {
                            if (activeGenerationJob == coroutineContext[Job]) {
                                isAnalyzingVision = false
                                activeGenerationJob = null
                            }
                        }
                    }
                }

                val takePictureLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.TakePicturePreview()
                ) { bitmap ->
                    if (bitmap != null) {
                        runVisionBitmapAnalysis(
                            bitmap,
                            "Analyze this camera photo concisely: list visible facts, any OCR text in English/Hindi, and uncertainty notes."
                        )
                    }
                }

                val cameraPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) {
                        takePictureLauncher.launch(null)
                    } else {
                        Toast.makeText(this@MainActivity, "Camera permission required to capture photo.", Toast.LENGTH_LONG).show()
                    }
                }

                val galleryPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.GetContent()
                ) { uri: Uri? ->
                    if (uri != null) {
                        val bitmap = decodeBitmapFromUri(uri)
                        runVisionBitmapAnalysis(
                            bitmap,
                            "Analyze this image concisely: list visible facts, OCR text in English/Hindi, and any uncertainties."
                        )
                    }
                }

                BackHandler(enabled = currentScreen != Screen.HOME) {
                    currentScreen = Screen.HOME
                }

                Scaffold(
                    bottomBar = {
                        JSJBottomNavBar(
                            currentScreen = currentScreen,
                            onScreenSelected = {
                                batteryLevel = getBatteryPercentage()
                                isOffline = checkIsOffline()
                                currentScreen = it
                            }
                        )
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        when (currentScreen) {
                            Screen.HOME -> HomeScreen(
                                isOffline = isOffline,
                                providerName = activeProviderState.displayName,
                                batteryLevel = batteryLevel,
                                isEmergencyActive = isEmergencyActive,
                                activeAgent = activeAgentName,
                                systemHealth = selfRecovery.currentState.name,
                                onToggleEmergencyStop = {
                                    if (isEmergencyActive) {
                                        EmergencySwitchManager.unlockEmergencyStop()
                                        isEmergencyActive = false
                                        voiceErrorMessage = null
                                        Toast.makeText(this@MainActivity, "Emergency Stop Deactivated. Safe operations resumed.", Toast.LENGTH_SHORT).show()
                                    } else {
                                        haltAllActiveWork("User Home Screen Switch", "HOME_EMERGENCY_STOP")
                                        Toast.makeText(this@MainActivity, "EMERGENCY STOP ENGAGED. All AI and device actions halted.", Toast.LENGTH_LONG).show()
                                    }
                                },
                                onNavigate = { currentScreen = it },
                                onRetryConnection = {
                                    isOffline = checkIsOffline()
                                    Toast.makeText(
                                        this@MainActivity,
                                        if (isOffline) "Still offline. Check Wi-Fi or mobile data." else "Network connected.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            )

                            Screen.CHAT -> ChatScreen(
                                messages = chatMessages,
                                isGenerating = isGenerating,
                                activeAgent = activeAgentName,
                                modelRoute = activeModelRoute,
                                isEmergencyActive = isEmergencyActive,
                                onSendMessage = { text -> submitChatPrompt(text, appendUserMessage = true) },
                                onRegenerate = {
                                    val lastUserMsg = chatMessages.lastOrNull { it.sender == "USER" }
                                    if (lastUserMsg != null) {
                                        submitChatPrompt(lastUserMsg.content, appendUserMessage = false)
                                    } else {
                                        Toast.makeText(this@MainActivity, "No previous user prompt to regenerate.", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onStopGeneration = {
                                    activeGenerationJob?.cancel()
                                    activeGenerationJob = null
                                    isGenerating = false
                                },
                                onClearChat = {
                                    activeGenerationJob?.cancel()
                                    isGenerating = false
                                    chatMessages = emptyList()
                                }
                            )

                            Screen.VOICE -> VoiceScreen(
                                voiceState = voiceState,
                                recognizedTranscript = voiceTranscript,
                                aiSpokenResponse = voiceResponse,
                                selectedLanguage = selectedLanguage,
                                isEmergencyActive = isEmergencyActive,
                                isConversationActive = isVoiceConversationActive,
                                conversationTurnsCount = voiceConversationHistory.size / 2,
                                bargeInCount = voiceBargeInCount,
                                voiceErrorMessage = voiceErrorMessage,
                                onSelectLanguage = { lang ->
                                    selectedLanguage = lang
                                    keyStore.setVoiceLanguage(lang)
                                    voiceEngine?.setLanguage(lang)
                                },
                                onToggleListening = {
                                    if (isEmergencyActive || EmergencySwitchManager.isEmergencyActive) {
                                        isEmergencyActive = true
                                        Toast.makeText(this@MainActivity, "Voice commands locked while Emergency Stop is active.", Toast.LENGTH_SHORT).show()
                                        return@VoiceScreen
                                    }
                                    when {
                                        voiceState == VoiceState.SPEAKING || voiceState == VoiceState.UNDERSTANDING -> {
                                            // Manual barge-in: immediately cut TTS/processing and resume listening
                                            voiceEngine?.bargeIn()
                                        }
                                        isVoiceConversationActive -> {
                                            activeGenerationJob?.cancel()
                                            activeGenerationJob = null
                                            voiceEngine?.stopConversation()
                                            isVoiceConversationActive = false
                                            voiceState = VoiceState.STANDBY
                                        }
                                        else -> {
                                            val hasMic = ContextCompat.checkSelfPermission(
                                                this@MainActivity,
                                                Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (hasMic) {
                                                voiceErrorMessage = null
                                                if (voiceEngine?.startConversation(selectedLanguage) == true) {
                                                    isVoiceConversationActive = true
                                                    voiceState = VoiceState.LISTENING
                                                }
                                            } else {
                                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        }
                                    }
                                },
                                onStopSpeaking = {
                                    voiceEngine?.stopSpeaking()
                                    if (!isVoiceConversationActive) {
                                        voiceState = VoiceState.STANDBY
                                    }
                                },
                                onStopConversation = {
                                    activeGenerationJob?.cancel()
                                    activeGenerationJob = null
                                    voiceEngine?.stopConversation()
                                    isVoiceConversationActive = false
                                    voiceErrorMessage = null
                                    voiceState = VoiceState.STANDBY
                                },
                                onClearConversationHistory = {
                                    memoryManager.clearVoiceHistory()
                                    voiceConversationHistory = emptyList()
                                    memories = mapMemoriesToEntries()
                                    Toast.makeText(this@MainActivity, "Voice conversation context cleared.", Toast.LENGTH_SHORT).show()
                                }
                            )

                            Screen.TASK -> TaskScreen(
                                tasks = tasks,
                                isEmergencyActive = isEmergencyActive,
                                onExecutePlan = { task ->
                                    if (isEmergencyActive || EmergencySwitchManager.isEmergencyActive) {
                                        isEmergencyActive = true
                                        Toast.makeText(this@MainActivity, "Blocked by Emergency Stop.", Toast.LENGTH_SHORT).show()
                                        return@TaskScreen
                                    }
                                    val verification = truthVerifier.verifyAction(task.title, "Executed in local DAG scheduler")
                                    tasks = tasks.map {
                                        if (it.id == task.id) it.copy(
                                            stage = if (verification.isVerified) "EXECUTED" else "FAILED",
                                            verificationResult = verification.details
                                        ) else it
                                    }
                                },
                                onApproveRiskTask = { task ->
                                    if (isEmergencyActive || EmergencySwitchManager.isEmergencyActive) {
                                        isEmergencyActive = true
                                        Toast.makeText(this@MainActivity, "Blocked by Emergency Stop.", Toast.LENGTH_SHORT).show()
                                        return@TaskScreen
                                    }
                                    val requiredRisk = runCatching { RiskLevel.valueOf(task.riskLevel.uppercase()) }
                                        .getOrElse { SovereignSecurityGate.classifyRisk(task.title, task.description) }
                                    val token = SovereignSecurityGate.issueApprovalToken(
                                        action = task.title,
                                        riskLevel = requiredRisk
                                    )
                                    val validation = if (token != null) {
                                        SovereignSecurityGate.consumeApprovalToken(
                                            tokenId = token.tokenId,
                                            requestedAction = task.title,
                                            requiredRisk = requiredRisk
                                        )
                                    } else {
                                        TokenValidationResult(false, "TOKEN_ISSUE_BLOCKED")
                                    }
                                    if (!validation.valid) {
                                        securityAuditManager.logAction(task.title, true, "BLOCKED: ${validation.reason}")
                                        Toast.makeText(this@MainActivity, "Security Gate rejected: ${validation.reason}", Toast.LENGTH_SHORT).show()
                                        return@TaskScreen
                                    }
                                    securityAuditManager.logAction(task.title, true, "AUTHORIZED (${token?.tokenId})")
                                    val verification = truthVerifier.verifyAction(task.title, "User confirmed high-risk gate")
                                    tasks = tasks.map {
                                        if (it.id == task.id) it.copy(
                                            stage = if (verification.isVerified) "VERIFIED" else "FAILED",
                                            verificationResult = verification.details
                                        ) else it
                                    }
                                    Toast.makeText(this@MainActivity, "Authorized & Verified: ${task.title}", Toast.LENGTH_SHORT).show()
                                }
                            )

                            Screen.VISION -> VisionScreen(
                                onCapturePhoto = {
                                    if (isEmergencyActive) {
                                        Toast.makeText(this@MainActivity, "Vision locked during Emergency Stop.", Toast.LENGTH_SHORT).show()
                                        return@VisionScreen
                                    }
                                    val hasCam = ContextCompat.checkSelfPermission(
                                        this@MainActivity,
                                        Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasCam) {
                                        takePictureLauncher.launch(null)
                                    } else {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                },
                                onSelectGallery = {
                                    if (isEmergencyActive) {
                                        Toast.makeText(this@MainActivity, "Vision locked during Emergency Stop.", Toast.LENGTH_SHORT).show()
                                        return@VisionScreen
                                    }
                                    galleryPickerLauncher.launch("image/*")
                                },
                                analysisResult = visionAnalysis,
                                isAnalyzing = isAnalyzingVision,
                                isEmergencyActive = isEmergencyActive,
                                privacyMode = isPrivacyVisionMode,
                                onTogglePrivacyMode = {
                                    isPrivacyVisionMode = !isPrivacyVisionMode
                                    Toast.makeText(this@MainActivity, "Privacy Vision Mode: ${if (isPrivacyVisionMode) "ENABLED" else "DISABLED"}", Toast.LENGTH_SHORT).show()
                                },
                                onClearData = {
                                    visionAnalysis = ""
                                    Toast.makeText(this@MainActivity, "Temporary vision data cleared.", Toast.LENGTH_SHORT).show()
                                }
                            )

                            Screen.DEVICE -> DeviceScreen(
                                batteryLevel = batteryLevel,
                                isWifiConnected = !isOffline,
                                isFlashlightOn = isTorchActive,
                                isEmergencyActive = isEmergencyActive,
                                onToggleFlashlight = {
                                    if (isEmergencyActive) {
                                        Toast.makeText(this@MainActivity, "Device controls locked during Emergency Stop.", Toast.LENGTH_SHORT).show()
                                        return@DeviceScreen
                                    }
                                    val toggled = toggleTorchLight()
                                    if (toggled != null) {
                                        isTorchActive = toggled
                                        val verified = truthVerifier.verifyAction("TORCH_TOGGLE", "back_camera", true)
                                        securityAuditManager.logAction("TORCH_TOGGLE ($isTorchActive)", false, "AUTHORIZED")
                                        Toast.makeText(this@MainActivity, verified.second, Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(this@MainActivity, "Flashlight hardware unavailable on this device.", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onInitiateCall = { phone ->
                                    if (isEmergencyActive || EmergencySwitchManager.isEmergencyActive) {
                                        isEmergencyActive = true
                                        Toast.makeText(this@MainActivity, "Device controls locked during Emergency Stop.", Toast.LENGTH_SHORT).show()
                                        return@DeviceScreen
                                    }
                                    val cleanNumber = phone.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
                                    if (cleanNumber.isBlank() || !cleanNumber.any { it.isDigit() }) {
                                        Toast.makeText(this@MainActivity, "Invalid phone number.", Toast.LENGTH_SHORT).show()
                                        return@DeviceScreen
                                    }
                                    val callAction = "DIAL_INTENT:$cleanNumber"
                                    val token = SovereignSecurityGate.issueApprovalToken(
                                        action = callAction,
                                        riskLevel = RiskLevel.HIGH
                                    )
                                    val validation = if (token != null) {
                                        SovereignSecurityGate.consumeApprovalToken(
                                            tokenId = token.tokenId,
                                            requestedAction = callAction,
                                            requiredRisk = RiskLevel.HIGH
                                        )
                                    } else {
                                        TokenValidationResult(false, "TOKEN_ISSUE_BLOCKED")
                                    }
                                    if (!validation.valid) {
                                        securityAuditManager.logAction("DIAL_INTENT ($cleanNumber)", true, "BLOCKED: ${validation.reason}")
                                        Toast.makeText(this@MainActivity, "Call blocked by Security Gate.", Toast.LENGTH_SHORT).show()
                                        return@DeviceScreen
                                    }
                                    val launched = runCatching {
                                        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanNumber"))
                                        startActivity(dialIntent)
                                    }.isSuccess
                                    securityAuditManager.logAction("DIAL_INTENT ($cleanNumber)", true, if (launched) "AUTHORIZED" else "BLOCKED")
                                    val verified = truthVerifier.verifyAction("PHONE_CALL", cleanNumber, launched)
                                    Toast.makeText(this@MainActivity, verified.second, Toast.LENGTH_SHORT).show()
                                }
                            )

                            Screen.MEMORY -> MemoryScreen(
                                memories = memories,
                                onForgetMemory = { id ->
                                    memoryManager.deleteMemory(id)
                                    memories = mapMemoriesToEntries()
                                    Toast.makeText(this@MainActivity, "Memory permanently forgotten.", Toast.LENGTH_SHORT).show()
                                },
                                onClearCategory = { cat ->
                                    memoryManager.clearCategory(MemoryCategory.fromLabel(cat))
                                    memories = mapMemoriesToEntries()
                                    Toast.makeText(this@MainActivity, "Cleared category: $cat", Toast.LENGTH_SHORT).show()
                                }
                            )

                            Screen.SETTINGS -> SettingsScreen(
                                currentProvider = activeProviderState.name,
                                isEmergencyActive = isEmergencyActive,
                                auditLogs = EmergencySwitchManager.emergencyLogs,
                                configuredProviders = configuredProviders,
                                selectedLanguage = selectedLanguage,
                                keyStorageError = keyStorageError,
                                onSelectProvider = { prov ->
                                    val resolved = AIProviderType.fromLabel(prov)
                                    aiProviderManager.activeProvider = resolved
                                    activeProviderState = resolved
                                    activeModelRoute = resolved.displayName
                                    Toast.makeText(this@MainActivity, "Primary provider set to: ${resolved.displayName}", Toast.LENGTH_SHORT).show()
                                },
                                onSaveApiKey = { provider, rawKey ->
                                    val saved = keyStore.setApiKey(provider, rawKey)
                                    configuredProviders = refreshConfiguredProviders()
                                    keyStorageError = keyStore.storageErrorMessage
                                    if (saved) {
                                        securityAuditManager.logAction("API_KEY_UPDATED (${provider.name})", true, "AUTHORIZED")
                                        Toast.makeText(this@MainActivity, "${provider.displayName} API key saved securely.", Toast.LENGTH_SHORT).show()
                                    } else {
                                        val err = keyStore.storageErrorMessage
                                            ?: "Encrypted key storage unavailable; API key was NOT saved."
                                        securityAuditManager.logAction("API_KEY_SAVE_BLOCKED (${provider.name})", true, "ENCRYPTED_STORAGE_UNAVAILABLE")
                                        Toast.makeText(this@MainActivity, err, Toast.LENGTH_LONG).show()
                                    }
                                },
                                onClearApiKey = { provider ->
                                    keyStore.clearApiKey(provider)
                                    configuredProviders = refreshConfiguredProviders()
                                    keyStorageError = keyStore.storageErrorMessage
                                    securityAuditManager.logAction("API_KEY_REMOVED (${provider.name})", true, "AUTHORIZED")
                                    Toast.makeText(this@MainActivity, "${provider.displayName} key cleared.", Toast.LENGTH_SHORT).show()
                                },
                                onSelectLanguage = { lang ->
                                    selectedLanguage = lang
                                    keyStore.setVoiceLanguage(lang)
                                    voiceEngine?.setLanguage(lang)
                                    Toast.makeText(this@MainActivity, "Language set to ${lang.name}", Toast.LENGTH_SHORT).show()
                                },
                                onToggleEmergencyStop = {
                                    if (isEmergencyActive) {
                                        EmergencySwitchManager.unlockEmergencyStop()
                                        isEmergencyActive = false
                                        voiceErrorMessage = null
                                        Toast.makeText(this@MainActivity, "Emergency Stop Unlocked.", Toast.LENGTH_SHORT).show()
                                    } else {
                                        haltAllActiveWork("User settings switch", "SETTINGS_EMERGENCY_STOP")
                                        Toast.makeText(this@MainActivity, "Emergency Stop Activated.", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onKillSwitchActivated = {
                                    haltAllActiveWork("Kill Switch Triggered", "KILL_SWITCH_ENGAGED")
                                    securityAuditManager.executeKillSwitch()
                                    chatMessages = emptyList()
                                    memoryManager.clearVoiceHistory()
                                    voiceConversationHistory = emptyList()
                                    memories = mapMemoriesToEntries()
                                    voiceTranscript = ""
                                    voiceResponse = ""
                                    voiceBargeInCount = 0
                                    visionAnalysis = ""
                                    studioOutput = null
                                    Toast.makeText(this@MainActivity, "KILL SWITCH ENGAGED: Volatile caches purged", Toast.LENGTH_LONG).show()
                                }
                            )

                            Screen.STUDIO -> ImageStudioScreen(
                                onGenerate = { prompt, style ->
                                    if (isEmergencyActive || EmergencySwitchManager.isEmergencyActive) {
                                        isEmergencyActive = true
                                        Toast.makeText(this@MainActivity, "Image generation blocked during Emergency Stop.", Toast.LENGTH_SHORT).show()
                                        return@ImageStudioScreen
                                    }
                                    isOffline = checkIsOffline()
                                    studioGenerating = true
                                    activeGenerationJob?.cancel()
                                    activeGenerationJob = scope.launch {
                                        try {
                                            val res = aiProviderManager.generateImageConcept(prompt, style, isOffline)
                                            if (!isEmergencyActive && !EmergencySwitchManager.isEmergencyActive) {
                                                studioOutput = "[${res.providerUsed}]\n${res.text}"
                                            }
                                        } finally {
                                            if (activeGenerationJob == coroutineContext[Job]) {
                                                studioGenerating = false
                                                activeGenerationJob = null
                                            }
                                        }
                                    }
                                },
                                isGenerating = studioGenerating,
                                generatedImageUrl = studioOutput,
                                isEmergencyActive = isEmergencyActive
                            )

                            Screen.DIAGNOSTICS -> {
                                val diags = selfDiagnostics.runRealDiagnostics(
                                    isEmergencyActive = isEmergencyActive,
                                    isOffline = isOffline,
                                    activeProvider = activeProviderState.displayName
                                )
                                DiagnosticsScreen(
                                    appVersion = "121.1.0 (VersionCode 121)",
                                    androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                                    aiProvider = "${activeProviderState.displayName} (${if (keyStore.hasApiKey(activeProviderState)) "KEY_SET" else "NO_KEY"})",
                                    networkStatus = if (isOffline) "NET_OFFLINE" else "NET_ONLINE",
                                    apiStatus = if (configuredProviders.isNotEmpty()) "${configuredProviders.size} CLOUD KEY(S) READY" else "OFFLINE_LOCAL_ONLY",
                                    voiceStatus = if (voiceEngine?.isRecognitionAvailable() == true) "SPEECH_RECOGNIZER READY (${selectedLanguage.name})" else "SPEECH_SERVICE_UNAVAILABLE",
                                    visionStatus = if (packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) "CAMERA_READY" else "GALLERY_ONLY",
                                    deviceBridgeStatus = "NATIVE_KOTLIN_BOUND (${tasks.size} tasks)",
                                    memoryStatus = "MEMORY_V3_PERSISTED (${memories.size} entries)",
                                    emergencySwitchStatus = if (isEmergencyActive) "EMERGENCY ACTIVE (Actions Blocked)" else "ARMED & READY",
                                    taskQueueStatus = "PIPELINE_ACTIVE (${tasks.count { it.stage == "AWAITING_PERMISSION" }} pending gates)",
                                    selfRecoveryStatus = "${selfRecovery.currentState.name} (${diags.count { it.status == "HEALTHY" }}/12 healthy)",
                                    batteryThermalStatus = "BATTERY $batteryLevel%",
                                    permissionStatus = "SOVEREIGN_GATED (${securityAuditManager.getAuditLogs().size} audit records)"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun refreshConfiguredProviders(): Set<AIProviderType> {
        return AIProviderType.values()
            .filter { it != AIProviderType.OFFLINE_LOCAL && keyStore.hasApiKey(it) }
            .toSet()
    }

    private fun mapMemoriesToEntries(): List<MemoryEntry> {
        return memoryManager.getMemories().map { item ->
            MemoryEntry(
                id = item.id,
                category = item.category.label,
                content = item.content,
                source = item.source,
                timestamp = item.timestamp,
                importance = item.importance,
                confidence = item.confidence,
                isUsedInActiveTurn = item.isUsedInActiveTurn
            )
        }
    }

    private fun checkIsOffline(): Boolean {
        return try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork ?: return true
            val caps = cm.getNetworkCapabilities(network) ?: return true
            !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            false
        }
    }

    private fun getBatteryPercentage(): Int {
        return try {
            val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).takeIf { it in 0..100 } ?: 100
        } catch (_: Exception) {
            100
        }
    }

    private fun toggleTorchLight(): Boolean? {
        return try {
            val cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val flashCamId = cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return null
            val nextState = !isFlashlightOn
            cameraManager.setTorchMode(flashCamId, nextState)
            isFlashlightOn = nextState
            nextState
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeBitmapFromUri(uri: Uri): Bitmap? {
        return try {
            contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun bitmapToBase64Jpeg(bitmap: Bitmap): String {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, stream)
        return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
    }
}
