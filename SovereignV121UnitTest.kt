package com.jsjai.app

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.speech.SpeechRecognizer
import com.jsjai.app.domain.*
import kotlinx.coroutines.test.runTest
import java.security.GeneralSecurityException
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class SovereignV121UnitTest {

    @Before
    fun setup() {
        EmergencySwitchManager.unlockEmergencyStop()
    }

    @After
    fun teardown() {
        EmergencySwitchManager.unlockEmergencyStop()
    }

    private fun buildInterceptedClient(
        handler: (url: String, headers: Map<String, String>, body: String) -> Pair<Int, String>
    ): OkHttpClient {
        val interceptor = Interceptor { chain ->
            val req = chain.request()
            val buf = Buffer()
            req.body?.writeTo(buf)
            val bodyText = buf.readUtf8()
            val hdrs = req.headers.names().associateWith { req.header(it).orEmpty() }
            val (code, respJson) = handler(req.url.toString(), hdrs, bodyText)
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(if (code in 200..299) "OK" else "ERR")
                .body(respJson.toResponseBody("application/json; charset=utf-8".toMediaType()))
                .build()
        }
        return OkHttpClient.Builder().addInterceptor(interceptor).build()
    }

    @Test
    fun geminiProvider_sendsRealRequestHeadersAndParsesResponse() = runTest {
        var capturedUrl = ""
        var capturedKey = ""
        var capturedBody = ""

        val client = buildInterceptedClient { url, headers, body ->
            capturedUrl = url
            capturedKey = headers["x-goog-api-key"].orEmpty()
            capturedBody = body
            200 to """{"candidates":[{"content":{"parts":[{"text":"Namaste Sohil Sir from Gemini"}]}}]}"""
        }

        val store = SecureKeyStore().apply {
            setApiKey(AIProviderType.GEMINI, "AIzaTestGeminiKey12345678901234567")
            setActiveProvider(AIProviderType.GEMINI)
        }
        val mgr = AIProviderManager(keyStore = store, httpClient = client)

        val res = mgr.generateResponse("Hello", isOffline = false, languageHint = SupportedLanguage.HINGLISH)
        assertFalse(res.isOfflineFallback)
        assertEquals("Google Gemini", res.providerUsed)
        assertEquals("Namaste Sohil Sir from Gemini", res.text)
        assertTrue(capturedUrl.contains("generativelanguage.googleapis.com"))
        assertEquals("AIzaTestGeminiKey12345678901234567", capturedKey)
        assertTrue(capturedBody.contains("Hello"))
    }

    @Test
    fun openAiAnthropicDeepSeek_sendProviderSpecificAuthAndParse() = runTest {
        val seenUrls = mutableListOf<String>()
        val client = buildInterceptedClient { url, headers, _ ->
            seenUrls.add(url)
            when {
                url.contains("openai.com") -> {
                    assertEquals("Bearer sk-openai-test-12345", headers["Authorization"])
                    200 to """{"choices":[{"message":{"content":"OpenAI reply ok"}}]}"""
                }
                url.contains("anthropic.com") -> {
                    assertEquals("sk-ant-test-12345", headers["x-api-key"])
                    assertEquals("2023-06-01", headers["anthropic-version"])
                    200 to """{"content":[{"type":"text","text":"Claude reply ok"}]}"""
                }
                url.contains("deepseek.com") -> {
                    assertEquals("Bearer sk-ds-test-12345", headers["Authorization"])
                    200 to """{"choices":[{"message":{"content":"DeepSeek reply ok"}}]}"""
                }
                else -> 404 to "{}"
            }
        }

        val store = SecureKeyStore().apply {
            setApiKey(AIProviderType.OPENAI, "sk-openai-test-12345")
            setApiKey(AIProviderType.ANTHROPIC, "sk-ant-test-12345")
            setApiKey(AIProviderType.DEEPSEEK, "sk-ds-test-12345")
        }
        val mgr = AIProviderManager(keyStore = store, httpClient = client)

        mgr.activeProvider = AIProviderType.OPENAI
        assertEquals("OpenAI reply ok", mgr.generateResponse("test", isOffline = false).text)

        mgr.activeProvider = AIProviderType.ANTHROPIC
        assertEquals("Claude reply ok", mgr.generateResponse("test", isOffline = false).text)

        mgr.activeProvider = AIProviderType.DEEPSEEK
        assertEquals("DeepSeek reply ok", mgr.generateResponse("test", isOffline = false).text)

        assertEquals(3, seenUrls.size)
    }

    @Test
    fun primaryFailure_fallsBackToSecondaryAndHonestOfflineFallback() = runTest {
        val client = buildInterceptedClient { url, _, _ ->
            if (url.contains("generativelanguage.googleapis.com")) {
                503 to """{"error":{"message":"Service overloaded"}}"""
            } else {
                200 to """{"choices":[{"message":{"content":"DeepSeek fallback worked"}}]}"""
            }
        }
        val store = SecureKeyStore().apply {
            setApiKey(AIProviderType.GEMINI, "AIzaPrimaryKey12345678901234567890")
            setApiKey(AIProviderType.DEEPSEEK, "sk-deepseek-fallback-12345")
            setActiveProvider(AIProviderType.GEMINI)
            setFallbackProvider(AIProviderType.DEEPSEEK)
        }
        val mgr = AIProviderManager(keyStore = store, httpClient = client)

        val fallbackRes = mgr.generateResponse("Check fallback", isOffline = false)
        assertFalse(fallbackRes.isOfflineFallback)
        assertEquals("DeepSeek fallback worked", fallbackRes.text)
        assertTrue(fallbackRes.providerUsed.contains("Fallback"))

        store.clearAllApiKeys()
        val offlineRes = mgr.generateResponse("Hello", isOffline = false)
        assertTrue(offlineRes.isOfflineFallback)
        assertTrue(offlineRes.text.contains("Offline Local Core", ignoreCase = true))
    }

    @Test
    fun emergencyStop_blocksAIAndTruthVerification() = runTest {
        EmergencySwitchManager.triggerEmergencyStop("UnitTest")
        val mgr = AIProviderManager(keyStore = SecureKeyStore())
        val blocked = mgr.generateResponse("Run task", isOffline = false)
        assertTrue(blocked.text.contains("EMERGENCY STOP ACTIVE"))

        val verifier = TruthVerificationEngine()
        val check = verifier.verifyAction("Torch", "Verified")
        assertFalse(check.isVerified)
        assertTrue(check.details.contains("BLOCKED"))
    }

    @Test
    fun memoryV3_scrubsCredentialsAndDeduplicates() {
        val mem = MemoryV3Manager()
        val added = mem.addMemory(
            category = MemoryCategory.IMPORTANT_FACTS,
            content = "My Gemini key is AIzaSyDummySecretKey12345678901234567 and api_key=supersecretvalue12345",
            source = "TEST",
            importance = 5,
            confidence = 1.0f
        )
        assertTrue(added)
        val latest = mem.getMemories().first()
        assertFalse(latest.content.contains("AIzaSyDummySecretKey"))
        assertFalse(latest.content.contains("supersecretvalue12345"))
        assertTrue(latest.content.contains("SCRUBBED"))

        val duplicate = mem.addMemory(
            category = MemoryCategory.IMPORTANT_FACTS,
            content = latest.content,
            source = "TEST",
            importance = 5,
            confidence = 1.0f
        )
        assertFalse(duplicate)
    }

    @Test
    fun voiceEngine_detectsHindiDevanagariAndEmergencyCommands() {
        assertTrue(JSJVoiceEngine.containsDevanagari("नमस्ते सोहिल सर"))
        assertFalse(JSJVoiceEngine.containsDevanagari("Hello Sohil Sir"))
        assertTrue(JSJVoiceEngine.isEmergencyVoiceCommand("Hey JSJ emergency stop now"))
        assertTrue(JSJVoiceEngine.isEmergencyVoiceCommand("आपातकालीन रोक लगाओ"))
        assertFalse(JSJVoiceEngine.isEmergencyVoiceCommand("What is the weather today?"))
    }

    @Test
    fun sovereignSecurityGate_enforcesSingleUseExpiryActionRiskAndEmergencyLockout() {
        val t1 = SovereignSecurityGate.issueApprovalToken("DIAL_INTENT:9876543210", RiskLevel.HIGH, ttlMs = 10_000L, nowMs = 1_000L)
        val t2 = SovereignSecurityGate.issueApprovalToken("DIAL_INTENT:9876543210", RiskLevel.HIGH, ttlMs = 10_000L, nowMs = 1_000L)
        assertNotNull(t1)
        assertNotNull(t2)
        assertNotEquals(t1!!.tokenId, t2!!.tokenId)
        assertTrue(t1.tokenId.startsWith("tok_"))

        // Action mismatch rejected
        val mismatch = SovereignSecurityGate.consumeApprovalToken(t1.tokenId, "OTHER_ACTION", RiskLevel.HIGH, nowMs = 2_000L)
        assertFalse(mismatch.valid)
        assertTrue(mismatch.reason.contains("ACTION_MISMATCH"))

        // Risk escalation rejected
        val lowToken = SovereignSecurityGate.issueApprovalToken("READ_STATUS", RiskLevel.LOW, ttlMs = 10_000L, nowMs = 1_000L)!!
        val escalated = SovereignSecurityGate.consumeApprovalToken(lowToken.tokenId, "READ_STATUS", RiskLevel.HIGH, nowMs = 2_000L)
        assertFalse(escalated.valid)
        assertTrue(escalated.reason.contains("RISK_LEVEL_MISMATCH"))

        // Expiry boundary (now >= expiresAt) rejected
        val expired = SovereignSecurityGate.consumeApprovalToken(t2.tokenId, "DIAL_INTENT:9876543210", RiskLevel.HIGH, nowMs = 11_000L)
        assertFalse(expired.valid)
        assertTrue(expired.reason.contains("EXPIRED_TOKEN"))

        // Valid single-use consumption succeeds once and replay fails
        val firstConsume = SovereignSecurityGate.consumeApprovalToken(t1.tokenId, "DIAL_INTENT:9876543210", RiskLevel.HIGH, nowMs = 2_000L)
        assertTrue(firstConsume.valid)
        val replay = SovereignSecurityGate.consumeApprovalToken(t1.tokenId, "DIAL_INTENT:9876543210", RiskLevel.HIGH, nowMs = 2_500L)
        assertFalse(replay.valid)
        assertTrue(replay.reason.contains("REUSED_TOKEN"))

        // Emergency stop revokes active tokens and blocks issuance/consumption
        val activeToken = SovereignSecurityGate.issueApprovalToken("EXPORT_DATA", RiskLevel.HIGH, ttlMs = 10_000L, nowMs = 1_000L)!!
        EmergencySwitchManager.triggerEmergencyStop("SecurityGateTest")
        SovereignSecurityGate.revokeAllTokens()
        assertNull(SovereignSecurityGate.issueApprovalToken("NEW_ACTION", RiskLevel.HIGH))
        val blocked = SovereignSecurityGate.consumeApprovalToken(activeToken.tokenId, "EXPORT_DATA", RiskLevel.HIGH, nowMs = 2_000L)
        assertFalse(blocked.valid)
        assertTrue(blocked.reason.contains("EMERGENCY_STOP"))
    }

    @Test
    fun sovereignSecurityGate_classifiesContextAwareDeletionAndFormatting() {
        assertEquals(RiskLevel.LOW, SovereignSecurityGate.classifyRisk("delete draft"))
        assertEquals(RiskLevel.LOW, SovereignSecurityGate.classifyRisk("delete temporary note"))
        assertEquals(RiskLevel.LOW, SovereignSecurityGate.classifyRisk("format date", "today"))

        assertEquals(RiskLevel.HIGH, SovereignSecurityGate.classifyRisk("delete draft file", "notes.txt"))
        assertEquals(RiskLevel.HIGH, SovereignSecurityGate.classifyRisk("delete draft folder", "/tmp/drafts"))
        assertEquals(RiskLevel.HIGH, SovereignSecurityGate.classifyRisk("remove temporary note file", "note.md"))
        assertEquals(RiskLevel.HIGH, SovereignSecurityGate.classifyRisk("delete file server_logs.txt"))
        assertEquals(RiskLevel.CRITICAL, SovereignSecurityGate.classifyRisk("format disk", "/dev/sda"))
    }

    @Test
    fun geminiSafetyFinishReason_handlesBlockedOutputWithoutJsonCrash() = runTest {
        val client = buildInterceptedClient { _, _, _ ->
            200 to """{"candidates":[{"finishReason":"SAFETY"}]}"""
        }
        val store = SecureKeyStore().apply {
            setApiKey(AIProviderType.GEMINI, "AIzaTestGeminiKey12345678901234567")
            setActiveProvider(AIProviderType.GEMINI)
        }
        val mgr = AIProviderManager(keyStore = store, httpClient = client)
        val res = mgr.generateResponse("Unsafe test", isOffline = false)
        assertTrue(res.isOfflineFallback)
        assertTrue(res.text.contains("SAFETY") || res.text.contains("Offline Local Core"))
    }

    private class FakeVoicePlatformAdapter : VoicePlatformAdapter {
        var recognitionAvailable = true
        var micPermissionGranted = true
        var audioFocusGranted = true
        var audioFocusRequestCount = 0
        var audioFocusAbandonCount = 0
        var onFocusLostCallback: (() -> Unit)? = null
        var onTransientFocusLostCallback: (() -> Unit)? = null
        var onFocusRegainedCallback: (() -> Unit)? = null
        var startListeningCount = 0
        var stopListeningCount = 0
        var stopTtsCount = 0
        var bargeInMonitorStartCount = 0
        var bargeInMonitorStopCount = 0
        var destroyCount = 0
        var lastListeningLanguage: SupportedLanguage? = null
        var lastSpokenText: String? = null
        var lastUtteranceId: String? = null
        var lastListeningCallbacks: VoiceRecognitionCallbacks? = null
        var lastTtsStart: ((String?) -> Unit)? = null
        var lastTtsDone: ((String?) -> Unit)? = null
        var bargeInEnergySink: ((Float, Boolean) -> Unit)? = null
        var bargeInPermissionRevokedSink: (() -> Unit)? = null
        val scheduledRunnables = mutableListOf<Runnable>()

        override fun isRecognitionAvailable(): Boolean = recognitionAvailable
        override fun hasRecordAudioPermission(): Boolean = micPermissionGranted

        override fun requestAudioFocus(
            onFocusLost: () -> Unit,
            onTransientFocusLost: () -> Unit,
            onFocusRegained: () -> Unit
        ): Boolean {
            audioFocusRequestCount += 1
            onFocusLostCallback = onFocusLost
            onTransientFocusLostCallback = onTransientFocusLost
            onFocusRegainedCallback = onFocusRegained
            return audioFocusGranted
        }

        override fun abandonAudioFocus() {
            audioFocusAbandonCount += 1
            onFocusLostCallback = null
            onTransientFocusLostCallback = null
            onFocusRegainedCallback = null
        }

        override fun initTts(
            onReady: (Boolean) -> Unit,
            onStart: (String?) -> Unit,
            onDone: (String?) -> Unit,
            onError: (String?) -> Unit
        ) {
            lastTtsStart = onStart
            lastTtsDone = onDone
            onReady(true)
        }

        override fun applyTtsLocale(language: SupportedLanguage) {}

        override fun speak(text: String, language: SupportedLanguage, utteranceId: String) {
            lastSpokenText = text
            lastUtteranceId = utteranceId
        }

        override fun stopTts() {
            stopTtsCount += 1
        }

        override fun startListening(language: SupportedLanguage, callbacks: VoiceRecognitionCallbacks) {
            startListeningCount += 1
            lastListeningLanguage = language
            lastListeningCallbacks = callbacks
        }

        override fun stopListening() {
            stopListeningCount += 1
        }

        override fun startBargeInMonitor(
            onSpeechEnergyFrame: (rms: Float, hardwareAecActive: Boolean) -> Unit,
            onPermissionRevoked: () -> Unit
        ) {
            bargeInMonitorStartCount += 1
            bargeInEnergySink = onSpeechEnergyFrame
            bargeInPermissionRevokedSink = onPermissionRevoked
        }

        override fun stopBargeInMonitor() {
            bargeInMonitorStopCount += 1
            bargeInEnergySink = null
        }

        override fun postDelayed(delayMs: Long, runnable: Runnable): Any {
            scheduledRunnables.add(runnable)
            return runnable
        }

        override fun cancelDelayed(token: Any) {
            if (token is Runnable) {
                scheduledRunnables.remove(token)
            }
        }

        override fun postMain(block: () -> Unit) {
            block()
        }

        override fun destroy() {
            destroyCount += 1
        }

        fun flushScheduled() {
            val pending = scheduledRunnables.toList()
            scheduledRunnables.clear()
            pending.forEach { it.run() }
        }
    }

    @Test
    fun voiceEngine_continuousListeningAndAutoRestartAfterTtsAndTimeouts() {
        val fake = FakeVoicePlatformAdapter()
        var nowMs = 1_000L
        val finals = mutableListOf<String>()
        val errors = mutableListOf<String>()
        var activeFlag = false

        val engine = JSJVoiceEngine(
            context = null,
            onPartialTranscript = {},
            onFinalTranscript = { finals.add(it) },
            onSpeechError = { errors.add(it) },
            onSpeakingStarted = {},
            onSpeakingCompleted = {},
            onConversationActiveChanged = { activeFlag = it },
            platformAdapter = fake,
            clockMs = { nowMs }
        )

        assertTrue(engine.startConversation(SupportedLanguage.HINGLISH))
        assertTrue(activeFlag)
        assertTrue(engine.isConversationActive)
        assertEquals(1, fake.startListeningCount)
        assertEquals(1, fake.audioFocusRequestCount)

        // Recoverable timeout / NO_MATCH must auto-schedule restart without failing conversation
        fake.lastListeningCallbacks?.onError(SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
        assertTrue(engine.isConversationActive)
        assertTrue(errors.isEmpty())
        assertEquals(1, fake.scheduledRunnables.size)
        fake.flushScheduled()
        assertEquals(2, fake.startListeningCount)

        fake.lastListeningCallbacks?.onError(SpeechRecognizer.ERROR_NO_MATCH)
        assertTrue(engine.isConversationActive)
        fake.flushScheduled()
        assertEquals(3, fake.startListeningCount)

        // Final speech -> speak AI response -> TTS done -> automatically resumes listening
        fake.lastListeningCallbacks?.onFinalResult("Namaste JSJ")
        assertEquals(listOf("Namaste JSJ"), finals)
        engine.speak("Namaste Sohil Sir", SupportedLanguage.HINGLISH)
        assertTrue(engine.isSpeaking)
        fake.lastTtsDone?.invoke(fake.lastUtteranceId)
        assertFalse(engine.isSpeaking)
        assertEquals(1, fake.scheduledRunnables.size)
        fake.flushScheduled()
        assertEquals(4, fake.startListeningCount)

        // Manual stop exits continuous conversation and releases audio resources
        engine.stopConversation()
        assertFalse(engine.isConversationActive)
        assertFalse(activeFlag)
        assertEquals(0, fake.scheduledRunnables.size)
        assertTrue(fake.audioFocusAbandonCount >= 1)
        assertTrue(fake.bargeInMonitorStopCount >= 1)
    }

    @Test
    fun voiceEngine_bargeInAndAssistantAudioEchoRejection() {
        val fake = FakeVoicePlatformAdapter()
        var nowMs = 5_000L
        var bargeIns = 0
        val finals = mutableListOf<String>()

        val engine = JSJVoiceEngine(
            context = null,
            onPartialTranscript = {},
            onFinalTranscript = { finals.add(it) },
            onSpeechError = {},
            onSpeakingStarted = {},
            onSpeakingCompleted = {},
            onBargeInDetected = { bargeIns += 1 },
            platformAdapter = fake,
            clockMs = { nowMs }
        )

        engine.startConversation(SupportedLanguage.ENGLISH)
        fake.lastListeningCallbacks?.onFinalResult("Explain quantum computing")
        engine.speak("Quantum computing uses qubits in superposition and entanglement...", SupportedLanguage.ENGLISH)
        val firstUtteranceId = fake.lastUtteranceId
        assertTrue(engine.isSpeaking)
        assertEquals(1, fake.bargeInMonitorStartCount)

        // 1) Speaker startup grace period (< 400ms) teaches echo baseline & rejects initial spike
        nowMs = 5_200L
        repeat(4) { fake.bargeInEnergySink?.invoke(0.08f, false) }
        assertTrue(engine.isSpeaking)
        assertEquals(0, bargeIns)

        // 2) After grace period, stationary assistant speaker echo without hardware AEC must be rejected
        nowMs = 5_600L
        repeat(5) { fake.bargeInEnergySink?.invoke(0.09f, false) }
        assertTrue(engine.isSpeaking)
        assertEquals(0, bargeIns)

        // 3) Loud near-field human speech sustained over consecutive frames triggers instant barge-in
        nowMs = 5_800L
        repeat(4) { fake.bargeInEnergySink?.invoke(0.32f, false) }

        assertEquals(1, bargeIns)
        assertFalse(engine.isSpeaking)
        assertEquals(1, fake.stopTtsCount)
        assertTrue(fake.bargeInMonitorStopCount >= 1)

        // Stale onDone from cancelled utterance must be ignored; scheduled resume starts listening
        fake.lastTtsDone?.invoke(firstUtteranceId)
        fake.flushScheduled()
        assertEquals(2, fake.startListeningCount)

        // Capture new interrupted user speech & speak new response
        fake.lastListeningCallbacks?.onFinalResult("Stop that, tell me the weather instead")
        assertEquals(2, finals.size)
        engine.speak("Checking today's forecast.", SupportedLanguage.ENGLISH)
        assertEquals("Checking today's forecast.", fake.lastSpokenText)
    }

    @Test
    fun voiceEngine_processingInterruptionAndAbortKeepConversationAlive() {
        val fake = FakeVoicePlatformAdapter()
        var bargeIns = 0

        val engine = JSJVoiceEngine(
            context = null,
            onPartialTranscript = {},
            onFinalTranscript = {},
            onSpeechError = {},
            onSpeakingStarted = {},
            onSpeakingCompleted = {},
            onBargeInDetected = { bargeIns += 1 },
            platformAdapter = fake
        )

        engine.startConversation(SupportedLanguage.HINGLISH)
        fake.lastListeningCallbacks?.onFinalResult("Long reasoning question")
        assertTrue(engine.isProcessing)

        // Aborting failed processing auto-restarts listening in continuous mode
        engine.onProcessingAborted()
        assertFalse(engine.isProcessing)
        assertEquals(1, fake.scheduledRunnables.size)
        fake.flushScheduled()
        assertEquals(2, fake.startListeningCount)

        // Barge-in while processing immediately cancels processing & restarts listening
        fake.lastListeningCallbacks?.onFinalResult("Another heavy query")
        assertTrue(engine.isProcessing)
        engine.bargeIn()
        assertFalse(engine.isProcessing)
        assertEquals(1, bargeIns)
        fake.flushScheduled()
        assertEquals(3, fake.startListeningCount)
    }

    @Test
    fun voiceEngine_emergencyStopAndFocusLossCleanup() {
        val fake = FakeVoicePlatformAdapter()
        val errors = mutableListOf<String>()

        val engine = JSJVoiceEngine(
            context = null,
            onPartialTranscript = {},
            onFinalTranscript = {},
            onSpeechError = { errors.add(it) },
            onSpeakingStarted = {},
            onSpeakingCompleted = {},
            platformAdapter = fake
        )

        engine.startConversation(SupportedLanguage.HINDI)
        // Queue a pending timeout restart and verify Emergency Stop cancels it too
        fake.lastListeningCallbacks?.onError(SpeechRecognizer.ERROR_NO_MATCH)
        assertEquals(1, fake.scheduledRunnables.size)

        EmergencySwitchManager.triggerEmergencyStop("VoiceEmergencyTest")
        engine.haltForEmergency()

        assertFalse(engine.isConversationActive)
        assertFalse(engine.isSpeaking)
        assertFalse(engine.isListening)
        assertEquals(0, fake.scheduledRunnables.size)
        assertTrue(fake.audioFocusAbandonCount >= 1)

        // Attempting to start or complete TTS while Emergency Stop is active must never restart listening
        assertFalse(engine.startConversation(SupportedLanguage.HINDI))
        fake.lastTtsDone?.invoke(fake.lastUtteranceId)
        fake.flushScheduled()
        assertEquals(1, fake.startListeningCount)

        // Unlock, start again, then simulate external audio focus loss (e.g. incoming call)
        EmergencySwitchManager.unlockEmergencyStop()
        assertTrue(engine.startConversation(SupportedLanguage.ENGLISH))
        fake.onFocusLostCallback?.invoke()
        assertFalse(engine.isConversationActive)
        assertTrue(errors.any { it.contains("audio focus", ignoreCase = true) })
    }

    @Test
    fun voiceEngine_destroyCleansUpAudioAndRecognizerResources() {
        val fake = FakeVoicePlatformAdapter()
        var speakingStartedCount = 0

        val engine = JSJVoiceEngine(
            context = null,
            onPartialTranscript = {},
            onFinalTranscript = {},
            onSpeechError = {},
            onSpeakingStarted = { speakingStartedCount += 1 },
            onSpeakingCompleted = {},
            platformAdapter = fake
        )

        engine.startConversation(SupportedLanguage.ENGLISH)
        engine.destroy()

        assertTrue(engine.isDestroyed)
        assertFalse(engine.isConversationActive)
        assertEquals(1, fake.destroyCount)
        assertTrue(fake.audioFocusAbandonCount >= 1)
        assertTrue(fake.bargeInMonitorStopCount >= 1)
        assertEquals(0, fake.scheduledRunnables.size)

        // Post-destroy speak/start calls must be ignored
        assertFalse(engine.startConversation(SupportedLanguage.ENGLISH))
        engine.speak("Should not speak", SupportedLanguage.ENGLISH)
        assertEquals(0, speakingStartedCount)
    }

    @Test
    fun voiceEngine_missingMicPermissionFailsWithoutClaimingAudioFocus() {
        val fake = FakeVoicePlatformAdapter().apply {
            micPermissionGranted = false
        }
        val errors = mutableListOf<String>()
        val engine = JSJVoiceEngine(
            context = null,
            onPartialTranscript = {},
            onFinalTranscript = {},
            onSpeechError = { errors.add(it) },
            onSpeakingStarted = {},
            onSpeakingCompleted = {},
            platformAdapter = fake
        )

        assertFalse(engine.startConversation(SupportedLanguage.HINGLISH))
        assertFalse(engine.isConversationActive)
        assertEquals(0, fake.audioFocusRequestCount)
        assertEquals(0, fake.startListeningCount)
        assertTrue(errors.any { it.contains("Microphone permission", ignoreCase = true) })
    }

    @Test
    fun aiProviderManager_passesMultiTurnContextWithoutDuplicateOrDroppingLatest() = runTest {
        var capturedGeminiBody = ""
        val client = buildInterceptedClient { _, _, body ->
            capturedGeminiBody = body
            200 to """{"candidates":[{"content":{"parts":[{"text":"Context received"}]}}]}"""
        }
        val store = SecureKeyStore().apply {
            setApiKey(AIProviderType.GEMINI, "AIzaTestGeminiKey12345678901234567")
            setActiveProvider(AIProviderType.GEMINI)
        }
        val mgr = AIProviderManager(keyStore = store, httpClient = client)
        // Include an orphan leading assistant message, duplicate entry, and massive old turn to verify trimming preserves latest request
        val hugeOldTurn = "OLD_BULK_" + "x".repeat(9500)
        val history = listOf(
            ConversationTurn("assistant", "Orphan starter should be pruned"),
            ConversationTurn("user", hugeOldTurn),
            ConversationTurn("assistant", "Ack old"),
            ConversationTurn("user", "Mera naam Sohil hai"),
            ConversationTurn("user", "Mera naam Sohil hai"), // consecutive duplicate
            ConversationTurn("assistant", "Namaste Sohil Sir"),
            ConversationTurn("user", "Mera naam kya hai?") // trailing duplicate of latest prompt
        )
        val res = mgr.generateResponse(
            prompt = "Mera naam kya hai?",
            isOffline = false,
            conversationHistory = history
        )
        assertEquals("Context received", res.text)
        assertTrue(capturedGeminiBody.contains("Mera naam Sohil hai"))
        assertTrue(capturedGeminiBody.contains("Namaste Sohil Sir"))
        assertTrue(capturedGeminiBody.contains("Mera naam kya hai?"))
        assertFalse(capturedGeminiBody.contains("Orphan starter should be pruned"))
        assertFalse(capturedGeminiBody.contains("OLD_BULK_"))
        // Latest prompt appears once cleanly as final user content, not duplicated twice
        val occurrences = Regex("Mera naam kya hai\\?").findAll(capturedGeminiBody).count()
        assertEquals(1, occurrences)
    }

    @Test
    fun voiceEngine_transientAudioFocusLossAndRecoveryRespectsEmergencyStop() {
        val fake = FakeVoicePlatformAdapter()
        val errors = mutableListOf<String>()
        val engine = JSJVoiceEngine(
            context = null,
            onPartialTranscript = {},
            onFinalTranscript = {},
            onSpeechError = { errors.add(it) },
            onSpeakingStarted = {},
            onSpeakingCompleted = {},
            platformAdapter = fake
        )

        assertTrue(engine.startConversation(SupportedLanguage.HINGLISH))
        engine.speak("Main aapki madad kar sakti hoon.", SupportedLanguage.HINGLISH)
        assertTrue(engine.isSpeaking)

        // Transient audio focus loss pauses TTS/listening without terminating conversation
        fake.onTransientFocusLostCallback?.invoke()
        assertFalse(engine.isSpeaking)
        assertFalse(engine.isListening)
        assertTrue(engine.isConversationActive)
        assertTrue(engine.pausedByTransientAudioFocus)

        // Regaining focus schedules and resumes listening cleanly
        fake.onFocusRegainedCallback?.invoke()
        assertFalse(engine.pausedByTransientAudioFocus)
        fake.flushScheduled()
        assertEquals(2, fake.startListeningCount)
        assertTrue(errors.isEmpty())

        // If Emergency Stop engages while paused on transient focus loss, focus gain must NOT resume
        fake.onTransientFocusLostCallback?.invoke()
        EmergencySwitchManager.triggerEmergencyStop("FocusRecoveryBlockTest")
        fake.onFocusRegainedCallback?.invoke()
        fake.flushScheduled()
        assertFalse(engine.isConversationActive)
        assertEquals(2, fake.startListeningCount)
    }

    @Test
    fun voiceEngine_midSessionPermissionRevocationStopsAllAudioAndResources() {
        val fake = FakeVoicePlatformAdapter()
        val errors = mutableListOf<String>()
        val engine = JSJVoiceEngine(
            context = null,
            onPartialTranscript = {},
            onFinalTranscript = {},
            onSpeechError = { errors.add(it) },
            onSpeakingStarted = {},
            onSpeakingCompleted = {},
            platformAdapter = fake
        )

        assertTrue(engine.startConversation(SupportedLanguage.HINDI))
        engine.speak("Namaste", SupportedLanguage.HINDI)
        assertTrue(engine.isSpeaking)

        // Simulate Android revoking RECORD_AUDIO while AudioRecord barge-in monitor is active
        fake.micPermissionGranted = false
        fake.bargeInPermissionRevokedSink?.invoke()

        assertFalse(engine.isConversationActive)
        assertFalse(engine.isSpeaking)
        assertFalse(engine.isListening)
        assertTrue(fake.bargeInMonitorStopCount >= 1)
        assertTrue(fake.audioFocusAbandonCount >= 1)
        assertTrue(errors.any { it.contains("revoked", ignoreCase = true) })

        // Re-grant -> start -> revoke while scheduled restart is pending -> recheckMicPermission blocks restart
        fake.micPermissionGranted = true
        assertTrue(engine.startConversation(SupportedLanguage.ENGLISH))
        fake.micPermissionGranted = false
        assertFalse(engine.recheckMicPermission())
        assertFalse(engine.isConversationActive)
        assertEquals(0, fake.scheduledRunnables.size)
    }

    @Test
    fun voiceEngine_hindiHinglishEnglishLocalesAndLiveLanguageSwitch() {
        assertEquals("hi-IN", JSJVoiceEngine.localeForLanguage(SupportedLanguage.HINDI).toLanguageTag())
        assertEquals("en-IN", JSJVoiceEngine.localeForLanguage(SupportedLanguage.HINGLISH).toLanguageTag())
        assertEquals("en-US", JSJVoiceEngine.localeForLanguage(SupportedLanguage.ENGLISH).toLanguageTag())

        val fake = FakeVoicePlatformAdapter()
        val engine = JSJVoiceEngine(
            context = null,
            onPartialTranscript = {},
            onFinalTranscript = {},
            onSpeechError = {},
            onSpeakingStarted = {},
            onSpeakingCompleted = {},
            platformAdapter = fake
        )

        assertTrue(engine.startConversation(SupportedLanguage.HINGLISH))
        assertEquals(SupportedLanguage.HINGLISH, fake.lastListeningLanguage)

        // Switching language while actively listening restarts recognizer cleanly with new locale
        engine.setLanguage(SupportedLanguage.HINDI)
        fake.flushScheduled()
        assertEquals(SupportedLanguage.HINDI, fake.lastListeningLanguage)

        engine.setLanguage(SupportedLanguage.ENGLISH)
        fake.flushScheduled()
        assertEquals(SupportedLanguage.ENGLISH, fake.lastListeningLanguage)
    }

    @Test
    fun memoryV3_voiceHistoryRolling12ScrubsSecretsAndRespectsEmergencyStop() {
        val mem = MemoryV3Manager()
        var history = emptyList<ConversationTurn>()

        for (i in 1..8) {
            history = mem.recordVoiceTurn(
                existingHistory = history,
                userText = "Turn $i prompt with key AIzaSyDummySecretKey12345678901234567 and otp is 482910",
                assistantText = "Reply $i acknowledged"
            )
        }

        // Rolling 12 messages (last 6 exchanges) preserved
        assertEquals(MemoryV3Manager.MAX_VOICE_HISTORY_MESSAGES, history.size)
        assertTrue(history.all { !it.text.contains("AIzaSyDummySecretKey") && !it.text.contains("482910") })
        assertTrue(mem.loadVoiceHistory().size == 12)
        // Sensitive turns containing scrubbed credentials are NOT copied into CONVERSATION_CONTEXT summaries
        assertFalse(mem.getMemories().any { it.category == MemoryCategory.CONVERSATION_CONTEXT })

        // Non-sensitive turn safely updates CONVERSATION_CONTEXT summary
        history = mem.recordVoiceTurn(history, "Check my morning workout schedule", "Your 8:00 AM workout is active.")
        assertEquals(12, history.size)
        assertTrue(mem.getMemories().any { it.category == MemoryCategory.CONVERSATION_CONTEXT && it.content.contains("morning workout") })

        // Emergency Stop must prevent recording new turns
        EmergencySwitchManager.triggerEmergencyStop("HistoryLockTest")
        val frozen = mem.recordVoiceTurn(history, "Should not be stored", "Blocked")
        assertEquals(history, frozen)

        // Explicit clear wipes persisted voice history and CONVERSATION_CONTEXT
        mem.clearVoiceHistory()
        assertTrue(mem.loadVoiceHistory().isEmpty())
        assertFalse(mem.getMemories().any { it.category == MemoryCategory.CONVERSATION_CONTEXT })
    }

    @Test
    fun secureKeyStore_neverFallsBackToPlaintextPrefsOnEncryptionFailure() {
        val plainBacking = mutableMapOf<String, Any?>("api_key_GEMINI" to "legacy_plain_secret_to_scrub")
        val fakePlainPrefs = object : SharedPreferences {
            override fun getAll(): MutableMap<String, *> = plainBacking
            override fun getString(key: String?, defValue: String?): String? = plainBacking[key] as? String ?: defValue
            override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
            override fun getInt(key: String?, defValue: Int): Int = plainBacking[key] as? Int ?: defValue
            override fun getLong(key: String?, defValue: Long): Long = plainBacking[key] as? Long ?: defValue
            override fun getFloat(key: String?, defValue: Float): Float = plainBacking[key] as? Float ?: defValue
            override fun getBoolean(key: String?, defValue: Boolean): Boolean = plainBacking[key] as? Boolean ?: defValue
            override fun contains(key: String?): Boolean = plainBacking.containsKey(key)
            override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
                override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply { if (key != null) plainBacking[key] = value }
                override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = this
                override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply { if (key != null) plainBacking[key] = value }
                override fun putLong(key: String?, value: Long): SharedPreferences.Editor = this
                override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = this
                override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = this
                override fun remove(key: String?): SharedPreferences.Editor = apply { plainBacking.remove(key) }
                override fun clear(): SharedPreferences.Editor = apply { plainBacking.clear() }
                override fun commit(): Boolean = true
                override fun apply() {}
            }
            override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
            override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        }

        val fakeContext = object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this
        }

        val store = SecureKeyStore(
            context = fakeContext,
            encryptedPrefsProvider = { throw GeneralSecurityException("Keystore unavailable") },
            configPrefsProvider = { fakePlainPrefs }
        )

        // Legacy plaintext key scrubbed immediately on attachContext
        assertFalse(plainBacking.containsKey("api_key_GEMINI"))
        assertFalse(store.isEncryptedStorageAvailable)
        assertTrue(store.storageErrorMessage.orEmpty().contains("Encrypted key storage failed"))

        // Refuses to save API keys into plaintext SharedPreferences
        val saved = store.setApiKey(AIProviderType.OPENAI, "sk-should-not-persist-plaintext")
        assertFalse(saved)
        assertFalse(store.hasApiKey(AIProviderType.OPENAI))
        assertEquals("", store.getApiKey(AIProviderType.OPENAI))
        assertFalse(plainBacking.containsKey("api_key_OPENAI"))

        // Non-secret config prefs continue working safely
        store.setVoiceLanguage(SupportedLanguage.HINDI)
        assertEquals(SupportedLanguage.HINDI, store.getVoiceLanguage())
    }
}
