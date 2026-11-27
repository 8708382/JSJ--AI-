package com.jsjai.app.domain

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.content.ContextCompat
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Callbacks emitted by the underlying speech recognition service.
 */
interface VoiceRecognitionCallbacks {
    fun onReady()
    fun onBeginningOfSpeech()
    fun onPartialResult(partial: String)
    fun onFinalResult(text: String)
    fun onError(errorCode: Int)
}

/**
 * Platform abstraction for native Android SpeechRecognizer, TextToSpeech,
 * AudioManager audio focus, sequential hardware-AEC AudioRecord barge-in monitor,
 * and main-thread scheduling. Enables deterministic JVM unit testing without external mocks.
 */
interface VoicePlatformAdapter {
    fun isRecognitionAvailable(): Boolean
    fun hasRecordAudioPermission(): Boolean
    fun requestAudioFocus(
        onFocusLost: () -> Unit,
        onTransientFocusLost: () -> Unit = {},
        onFocusRegained: () -> Unit = {}
    ): Boolean
    fun abandonAudioFocus()
    fun initTts(
        onReady: (Boolean) -> Unit,
        onStart: (String?) -> Unit,
        onDone: (String?) -> Unit,
        onError: (String?) -> Unit
    )
    fun applyTtsLocale(language: SupportedLanguage)
    fun speak(text: String, language: SupportedLanguage, utteranceId: String)
    fun stopTts()
    fun startListening(language: SupportedLanguage, callbacks: VoiceRecognitionCallbacks)
    fun stopListening()
    fun startBargeInMonitor(
        onSpeechEnergyFrame: (rms: Float, hardwareAecActive: Boolean) -> Unit,
        onPermissionRevoked: () -> Unit = {}
    )
    fun stopBargeInMonitor()
    fun postDelayed(delayMs: Long, runnable: Runnable): Any
    fun cancelDelayed(token: Any)
    fun postMain(block: () -> Unit)
    fun destroy()
}

/**
 * Real Android implementation backed by SpeechRecognizer, TextToSpeech, AudioManager AudioFocus,
 * and sequential AudioRecord barge-in monitoring (MediaRecorder.AudioSource.VOICE_COMMUNICATION
 * with hardware AcousticEchoCanceler and NoiseSuppressor when supported by device hardware).
 *
 * NOTE: Android SpeechRecognizer and AudioRecord use sequential microphone handoff:
 * AudioRecord monitors barge-in RMS only during TTS playback and is stopped & released before
 * SpeechRecognizer opens the microphone for STT capture.
 */
class AndroidVoicePlatformAdapter(
    private val appContext: Context
) : VoicePlatformAdapter {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var speechRecognizer: SpeechRecognizer? = null
    private val recognizerSessionSeq = AtomicLong(0L)

    private var tts: TextToSpeech? = null
    @Volatile private var isTtsReady: Boolean = false
    @Volatile private var activeTtsLanguage: SupportedLanguage = SupportedLanguage.HINGLISH

    private var activeFocusRequest: AudioFocusRequest? = null
    @Volatile private var activeFocusLostCallback: (() -> Unit)? = null
    @Volatile private var activeTransientFocusLostCallback: (() -> Unit)? = null
    @Volatile private var activeFocusRegainedCallback: (() -> Unit)? = null

    private val monitorLock = Any()
    private val monitorRunning = AtomicBoolean(false)
    @Volatile private var monitorThread: Thread? = null
    @Volatile private var activeAudioRecord: AudioRecord? = null

    private val voiceAudioAttributes: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    }

    override fun isRecognitionAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(appContext)

    override fun hasRecordAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    override fun requestAudioFocus(
        onFocusLost: () -> Unit,
        onTransientFocusLost: () -> Unit,
        onFocusRegained: () -> Unit
    ): Boolean {
        val manager = audioManager ?: return true
        activeFocusLostCallback = onFocusLost
        activeTransientFocusLostCallback = onTransientFocusLost
        activeFocusRegainedCallback = onFocusRegained
        if (activeFocusRequest != null) return true

        val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(voiceAudioAttributes)
            .setAcceptsDelayedFocusGain(false)
            .setOnAudioFocusChangeListener({ focusChange ->
                when (focusChange) {
                    AudioManager.AUDIOFOCUS_LOSS -> {
                        mainHandler.post { activeFocusLostCallback?.invoke() }
                    }
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                        mainHandler.post { activeTransientFocusLostCallback?.invoke() }
                    }
                    AudioManager.AUDIOFOCUS_GAIN -> {
                        mainHandler.post { activeFocusRegainedCallback?.invoke() }
                    }
                }
            }, mainHandler)
            .build()

        val result = runCatching { manager.requestAudioFocus(focusRequest) }.getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        return if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            activeFocusRequest = focusRequest
            true
        } else {
            false
        }
    }

    override fun abandonAudioFocus() {
        val manager = audioManager
        val req = activeFocusRequest
        activeFocusRequest = null
        activeFocusLostCallback = null
        activeTransientFocusLostCallback = null
        activeFocusRegainedCallback = null
        if (manager != null && req != null) {
            runCatching { manager.abandonAudioFocusRequest(req) }
        }
    }

    override fun initTts(
        onReady: (Boolean) -> Unit,
        onStart: (String?) -> Unit,
        onDone: (String?) -> Unit,
        onError: (String?) -> Unit
    ) {
        try {
            tts = TextToSpeech(appContext) { status ->
                isTtsReady = (status == TextToSpeech.SUCCESS)
                if (isTtsReady) {
                    tts?.setAudioAttributes(voiceAudioAttributes)
                    applyTtsLocale(activeTtsLanguage)
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            mainHandler.post { onStart(utteranceId) }
                        }

                        override fun onDone(utteranceId: String?) {
                            mainHandler.post { onDone(utteranceId) }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            mainHandler.post { onError(utteranceId) }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            mainHandler.post { onError(utteranceId) }
                        }
                    })
                }
                mainHandler.post { onReady(isTtsReady) }
            }
        } catch (_: Exception) {
            isTtsReady = false
            mainHandler.post { onReady(false) }
        }
    }

    override fun applyTtsLocale(language: SupportedLanguage) {
        activeTtsLanguage = language
        val engine = tts ?: return
        if (!isTtsReady) return
        val target = JSJVoiceEngine.localeForLanguage(language)
        val availability = engine.isLanguageAvailable(target)
        if (availability >= TextToSpeech.LANG_AVAILABLE) {
            engine.language = target
        } else {
            val fallbackLocale = if (language == SupportedLanguage.HINDI) Locale("hi") else Locale.US
            if (engine.isLanguageAvailable(fallbackLocale) >= TextToSpeech.LANG_AVAILABLE) {
                engine.language = fallbackLocale
            } else {
                engine.language = Locale.US
            }
        }
    }

    override fun speak(text: String, language: SupportedLanguage, utteranceId: String) {
        applyTtsLocale(language)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    override fun stopTts() {
        try {
            tts?.stop()
        } catch (_: Exception) {}
    }

    override fun startListening(language: SupportedLanguage, callbacks: VoiceRecognitionCallbacks) {
        // Guarantee barge-in AudioRecord is fully released before SpeechRecognizer opens the mic
        stopBargeInMonitor()
        val sessionId = recognizerSessionSeq.incrementAndGet()

        mainHandler.post {
            if (sessionId != recognizerSessionSeq.get()) return@post
            try {
                speechRecognizer?.destroy()
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            if (sessionId != recognizerSessionSeq.get()) return
                            callbacks.onReady()
                        }

                        override fun onBeginningOfSpeech() {
                            if (sessionId != recognizerSessionSeq.get()) return
                            callbacks.onBeginningOfSpeech()
                        }

                        override fun onRmsChanged(rmsdB: Float) {}
                        override fun onBufferReceived(buffer: ByteArray?) {}
                        override fun onEndOfSpeech() {}

                        override fun onError(error: Int) {
                            if (sessionId != recognizerSessionSeq.get()) return
                            callbacks.onError(error)
                        }

                        override fun onResults(results: Bundle?) {
                            if (sessionId != recognizerSessionSeq.get()) return
                            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val text = matches?.firstOrNull().orEmpty().trim()
                            callbacks.onFinalResult(text)
                        }

                        override fun onPartialResults(partialResults: Bundle?) {
                            if (sessionId != recognizerSessionSeq.get()) return
                            val partial = partialResults
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.firstOrNull()
                                .orEmpty()
                            if (partial.isNotBlank()) {
                                callbacks.onPartialResult(partial)
                            }
                        }

                        override fun onEvent(eventType: Int, params: Bundle?) {}
                    })
                }

                val localeTag = JSJVoiceEngine.localeForLanguage(language).toLanguageTag()
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
                }
                speechRecognizer?.startListening(intent)
            } catch (_: Exception) {
                if (sessionId == recognizerSessionSeq.get()) {
                    callbacks.onError(SpeechRecognizer.ERROR_CLIENT)
                }
            }
        }
    }

    override fun stopListening() {
        recognizerSessionSeq.incrementAndGet()
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
            } catch (_: Exception) {}
        }
    }

    override fun startBargeInMonitor(
        onSpeechEnergyFrame: (rms: Float, hardwareAecActive: Boolean) -> Unit,
        onPermissionRevoked: () -> Unit
    ) {
        if (!hasRecordAudioPermission()) {
            mainHandler.post { onPermissionRevoked() }
            return
        }
        synchronized(monitorLock) {
            if (monitorRunning.get()) return
            monitorRunning.set(true)

            val thread = Thread({
                val sampleRate = 16_000
                val minBuf = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(1024)
                val frameSamples = 320 // 20ms at 16kHz
                var record: AudioRecord? = null
                var aec: AcousticEchoCanceler? = null
                var ns: NoiseSuppressor? = null

                try {
                    if (!monitorRunning.get()) return@Thread
                    record = AudioRecord(
                        MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        minBuf * 2
                    )
                    if (record.state != AudioRecord.STATE_INITIALIZED || !monitorRunning.get()) {
                        return@Thread
                    }
                    activeAudioRecord = record
                    var hwAecEnabled = false
                    if (AcousticEchoCanceler.isAvailable()) {
                        aec = runCatching {
                            AcousticEchoCanceler.create(record.audioSessionId)?.apply {
                                enabled = true
                                hwAecEnabled = this.enabled
                            }
                        }.getOrNull()
                    }
                    if (NoiseSuppressor.isAvailable()) {
                        ns = runCatching {
                            NoiseSuppressor.create(record.audioSessionId)?.apply { enabled = true }
                        }.getOrNull()
                    }

                    val buffer = ShortArray(frameSamples)
                    if (!monitorRunning.get()) return@Thread
                    record.startRecording()
                    while (monitorRunning.get()) {
                        if (!hasRecordAudioPermission()) {
                            mainHandler.post { onPermissionRevoked() }
                            break
                        }
                        val read = record.read(buffer, 0, buffer.size)
                        if (read > 0 && monitorRunning.get()) {
                            var sumSq = 0.0
                            for (i in 0 until read) {
                                val norm = buffer[i] / 32768.0
                                sumSq += norm * norm
                            }
                            val rms = sqrt(sumSq / read).toFloat()
                            onSpeechEnergyFrame(rms, hwAecEnabled)
                        } else if (read < 0) {
                            break
                        }
                    }
                } catch (_: SecurityException) {
                    mainHandler.post { onPermissionRevoked() }
                } catch (_: Exception) {
                    // Gracefully degrade if OEM/emulator audio HAL rejects VOICE_COMMUNICATION during playback
                } finally {
                    monitorRunning.set(false)
                    activeAudioRecord = null
                    runCatching { aec?.release() }
                    runCatching { ns?.release() }
                    runCatching {
                        if (record?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                            record.stop()
                        }
                    }
                    runCatching { record?.release() }
                }
            }, "JSJ-BargeInMonitor")
            thread.isDaemon = true
            monitorThread = thread
            thread.start()
        }
    }

    override fun stopBargeInMonitor() {
        val threadToJoin: Thread?
        synchronized(monitorLock) {
            monitorRunning.set(false)
            val rec = activeAudioRecord
            if (rec != null) {
                runCatching {
                    if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        rec.stop()
                    }
                }
            }
            threadToJoin = monitorThread
            monitorThread = null
        }
        if (threadToJoin != null && threadToJoin !== Thread.currentThread()) {
            runCatching { threadToJoin.join(250) }
        }
    }

    override fun postDelayed(delayMs: Long, runnable: Runnable): Any {
        mainHandler.postDelayed(runnable, delayMs)
        return runnable
    }

    override fun cancelDelayed(token: Any) {
        if (token is Runnable) {
            mainHandler.removeCallbacks(token)
        }
    }

    override fun postMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    override fun destroy() {
        recognizerSessionSeq.incrementAndGet()
        stopBargeInMonitor()
        abandonAudioFocus()
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.post {
            try {
                speechRecognizer?.destroy()
                speechRecognizer = null
            } catch (_: Exception) {}
        }
        try {
            tts?.stop()
            tts?.shutdown()
            tts = null
            isTtsReady = false
        } catch (_: Exception) {}
    }
}

/**
 * Pure voice-activity energy detector for barge-in during TTS playback.
 * Applies:
 * 1) Speaker-startup grace period (rejects initial TTS transient/echo clicks)
 * 2) Adaptive speaker-echo floor EMA (rejects steady assistant speaker bleed when AEC is absent/partial)
 * 3) Consecutive-frame debounce before declaring valid human barge-in.
 */
class VoiceBargeInDetector(
    private val thresholdRms: Float = DEFAULT_BARGE_IN_RMS_THRESHOLD,
    private val requiredConsecutiveFrames: Int = DEFAULT_CONSECUTIVE_FRAMES,
    private val gracePeriodMs: Long = DEFAULT_GRACE_PERIOD_MS
) {
    @Volatile private var playbackStartedAtMs: Long = 0L
    @Volatile private var consecutiveHits: Int = 0
    @Volatile private var echoFloorEma: Float = 0f

    fun onTtsStarted(nowMs: Long) {
        playbackStartedAtMs = nowMs
        consecutiveHits = 0
        echoFloorEma = 0f
    }

    fun reset() {
        consecutiveHits = 0
        echoFloorEma = 0f
    }

    fun evaluateFrame(
        rmsLevel: Float,
        nowMs: Long,
        hardwareAecActive: Boolean = true
    ): Boolean {
        val baseThreshold = if (hardwareAecActive) thresholdRms else max(thresholdRms, NO_AEC_MIN_THRESHOLD)
        val echoMultiplier = if (hardwareAecActive) 1.9f else 2.5f
        val effectiveThreshold = max(baseThreshold, echoFloorEma * echoMultiplier)
        val neededFrames = if (hardwareAecActive) requiredConsecutiveFrames else requiredConsecutiveFrames + 1

        if (nowMs - playbackStartedAtMs < gracePeriodMs) {
            // Learn initial speaker bleed baseline during startup grace period
            echoFloorEma = if (echoFloorEma == 0f) rmsLevel else (echoFloorEma * 0.7f + rmsLevel * 0.3f)
            consecutiveHits = 0
            return false
        }

        return if (rmsLevel >= effectiveThreshold) {
            consecutiveHits += 1
            if (consecutiveHits >= neededFrames) {
                consecutiveHits = 0
                true
            } else {
                false
            }
        } else {
            // Update stationary speaker echo floor conservatively on non-trigger frames
            echoFloorEma = if (echoFloorEma == 0f) rmsLevel else (echoFloorEma * 0.85f + rmsLevel * 0.15f)
            consecutiveHits = 0
            false
        }
    }

    companion object {
        const val DEFAULT_BARGE_IN_RMS_THRESHOLD = 0.065f
        const val NO_AEC_MIN_THRESHOLD = 0.095f
        const val DEFAULT_CONSECUTIVE_FRAMES = 3
        const val DEFAULT_GRACE_PERIOD_MS = 400L
    }
}

/**
 * JSJ AI V121 Native Full-Duplex Voice Engine
 * - Continuous hands-free conversational loop (automatically resumes SpeechRecognizer after TTS)
 * - Real-time Barge-In detection during TTS playback (stops TTS immediately & captures interruption)
 * - Adaptive speaker-echo rejection + Android AudioFocus management + sequential AudioRecord/STT handoff
 * - Automatic recovery from recognition timeouts & recoverable recognizer errors
 * - Hindi (hi-IN), Hinglish (en-IN), and English (en-US)
 * - Mandatory EmergencySwitchManager lockout & deterministic lifecycle cleanup
 */
class JSJVoiceEngine(
    context: Context? = null,
    private val onPartialTranscript: (String) -> Unit,
    private val onFinalTranscript: (String) -> Unit,
    private val onSpeechError: (String) -> Unit,
    private val onSpeakingStarted: () -> Unit,
    private val onSpeakingCompleted: () -> Unit,
    private val onListeningStarted: () -> Unit = {},
    private val onBargeInDetected: () -> Unit = {},
    private val onConversationActiveChanged: (Boolean) -> Unit = {},
    platformAdapter: VoicePlatformAdapter? = null,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {

    private val platform: VoicePlatformAdapter = platformAdapter
        ?: AndroidVoicePlatformAdapter(
            requireNotNull(context) { "Android Context required when platformAdapter is omitted" }.applicationContext
        )

    private val bargeInDetector = VoiceBargeInDetector()

    @Volatile private var isTtsReady: Boolean = false
    @Volatile private var activeLanguage: SupportedLanguage = SupportedLanguage.HINGLISH

    @Volatile var isConversationActive: Boolean = false
        private set
    @Volatile var isListening: Boolean = false
        private set
    @Volatile var isSpeaking: Boolean = false
        private set
    @Volatile var isProcessing: Boolean = false
        private set
    @Volatile var isDestroyed: Boolean = false
        private set

    @Volatile var pausedByTransientAudioFocus: Boolean = false
        private set

    @Volatile private var currentUtteranceId: String? = null
    @Volatile private var pendingRestartToken: Any? = null
    @Volatile private var consecutiveHardErrors: Int = 0

    init {
        platform.initTts(
            onReady = { ready ->
                if (!isDestroyed) {
                    isTtsReady = ready
                    if (ready) {
                        platform.applyTtsLocale(activeLanguage)
                    }
                }
            },
            onStart = { utteranceId ->
                if (isDestroyed || utteranceId != currentUtteranceId) return@initTts
                if (EmergencySwitchManager.isEmergencyActive) {
                    haltForEmergency()
                    return@initTts
                }
                isSpeaking = true
                bargeInDetector.onTtsStarted(clockMs())
                onSpeakingStarted()
                if (isConversationActive) {
                    startEngineBargeInMonitor()
                }
            },
            onDone = { utteranceId ->
                handleTtsFinished(utteranceId)
            },
            onError = { utteranceId ->
                handleTtsFinished(utteranceId)
            }
        )
    }

    fun setLanguage(language: SupportedLanguage) {
        val changed = activeLanguage != language
        activeLanguage = language
        platform.applyTtsLocale(language)
        if (changed && !isDestroyed && isConversationActive && isListening && !isSpeaking && !isProcessing && !EmergencySwitchManager.isEmergencyActive) {
            isListening = false
            platform.stopListening()
            scheduleListeningRestart(BARGE_IN_RESUME_DELAY_MS)
        }
    }

    fun isRecognitionAvailable(): Boolean = platform.isRecognitionAvailable()

    fun isTtsInitialized(): Boolean = isTtsReady

    /**
     * Verifies RECORD_AUDIO permission is still granted during an active session (e.g. Activity resume).
     * If revoked mid-session, cleanly stops mic, TTS, barge-in monitor, and abandons audio focus.
     */
    fun recheckMicPermission(): Boolean {
        if (isDestroyed) return false
        if (platform.hasRecordAudioPermission()) return true
        if (isConversationActive || isListening || isSpeaking || isProcessing || pausedByTransientAudioFocus) {
            handlePermissionRevokedDuringSession()
        }
        return false
    }

    /**
     * Starts a continuous full-duplex voice conversation session.
     * Requests audio focus, resumes listening after AI TTS replies, and recovers from speech timeouts.
     */
    fun startConversation(language: SupportedLanguage = activeLanguage): Boolean {
        if (isDestroyed) return false
        if (EmergencySwitchManager.isEmergencyActive) {
            haltForEmergency()
            onSpeechError("Voice listening blocked while Emergency Stop is active.")
            return false
        }
        if (!platform.hasRecordAudioPermission()) {
            isConversationActive = false
            pausedByTransientAudioFocus = false
            onSpeechError("Microphone permission required. Grant RECORD_AUDIO permission to use Live Voice.")
            return false
        }
        if (!platform.isRecognitionAvailable()) {
            onSpeechError("Speech recognition service unavailable on this device.")
            return false
        }
        if (!requestEngineAudioFocus()) {
            onSpeechError("Audio focus unavailable; close competing calls or media and try again.")
            return false
        }

        pausedByTransientAudioFocus = false
        activeLanguage = language
        platform.applyTtsLocale(language)
        consecutiveHardErrors = 0
        cancelScheduledRestart()

        if (!isConversationActive) {
            isConversationActive = true
            onConversationActiveChanged(true)
        }

        if (isSpeaking) {
            bargeIn()
            return true
        }

        return startRecognizerNow()
    }

    /**
     * Backwards-compatible entry point that activates full-duplex listening.
     */
    fun startListening(language: SupportedLanguage = activeLanguage): Boolean =
        startConversation(language)

    /**
     * Manually ends the active continuous voice conversation and releases mic + TTS + audio focus.
     */
    fun stopConversation() {
        isConversationActive = false
        isProcessing = false
        isListening = false
        isSpeaking = false
        currentUtteranceId = null
        consecutiveHardErrors = 0
        bargeInDetector.reset()
        cancelScheduledRestart()
        platform.stopBargeInMonitor()
        platform.stopListening()
        platform.stopTts()
        platform.abandonAudioFocus()
        if (!isDestroyed) {
            onConversationActiveChanged(false)
        }
    }

    /**
     * Stops only the active SpeechRecognizer session without destroying TTS.
     */
    fun stopListening() {
        cancelScheduledRestart()
        isListening = false
        platform.stopListening()
        if (!isSpeaking && !isConversationActive) {
            platform.abandonAudioFocus()
        }
    }

    /**
     * Speaks the AI response via native TextToSpeech, enabling sequential Barge-In monitoring
     * and automatic listening resumption once playback finishes.
     */
    fun speak(text: String, language: SupportedLanguage = activeLanguage) {
        if (isDestroyed || EmergencySwitchManager.isEmergencyActive) {
            haltForEmergency()
            return
        }
        isProcessing = false
        val spokenText = sanitizeForSpeech(text)
        if (spokenText.isBlank() || !isTtsReady) {
            onSpeakingCompleted()
            if (isConversationActive && !EmergencySwitchManager.isEmergencyActive) {
                scheduleListeningRestart(POST_TTS_RESUME_DELAY_MS)
            } else {
                platform.abandonAudioFocus()
            }
            return
        }

        cancelScheduledRestart()
        if (isListening) {
            isListening = false
            platform.stopListening()
        }
        if (!requestEngineAudioFocus()) {
            onSpeakingCompleted()
            if (isConversationActive) {
                scheduleListeningRestart(RECOVERABLE_ERROR_DELAY_MS)
            }
            return
        }

        val resolvedLang = if (containsDevanagari(spokenText)) SupportedLanguage.HINDI else language
        val utteranceId = "jsj_tts_${UUID.randomUUID()}"
        currentUtteranceId = utteranceId
        isSpeaking = true
        bargeInDetector.onTtsStarted(clockMs())
        onSpeakingStarted()
        platform.speak(spokenText, resolvedLang, utteranceId)

        if (isConversationActive && !EmergencySwitchManager.isEmergencyActive) {
            startEngineBargeInMonitor()
        }
    }

    /**
     * Interrupts JSJ TTS playback or active AI processing immediately when user speaks (Barge-In)
     * or taps to interrupt, releases AudioRecord, and switches straight back into active listening.
     */
    fun bargeIn() {
        if (isDestroyed) return
        if (EmergencySwitchManager.isEmergencyActive) {
            haltForEmergency()
            return
        }
        if (!isSpeaking && !isProcessing) return

        currentUtteranceId = null
        isSpeaking = false
        isProcessing = false
        bargeInDetector.reset()
        cancelScheduledRestart()
        platform.stopBargeInMonitor()
        platform.stopTts()
        onBargeInDetected()

        if (isConversationActive && !EmergencySwitchManager.isEmergencyActive) {
            scheduleListeningRestart(BARGE_IN_RESUME_DELAY_MS)
        }
    }

    /**
     * Signals that AI processing failed or was cancelled before TTS could start,
     * keeping continuous conversation alive cleanly if still active.
     */
    fun onProcessingAborted() {
        isProcessing = false
        if (!isDestroyed && isConversationActive && !EmergencySwitchManager.isEmergencyActive && !isSpeaking && !isListening) {
            scheduleListeningRestart(RECOVERABLE_ERROR_DELAY_MS)
        }
    }

    /**
     * Mutes TTS playback; if continuous voice mode is still active, resumes listening cleanly.
     */
    fun stopSpeaking() {
        currentUtteranceId = null
        isSpeaking = false
        bargeInDetector.reset()
        platform.stopBargeInMonitor()
        platform.stopTts()
        if (!isDestroyed) {
            onSpeakingCompleted()
            if (isConversationActive && !EmergencySwitchManager.isEmergencyActive && !isProcessing) {
                scheduleListeningRestart(POST_TTS_RESUME_DELAY_MS)
            } else if (!isConversationActive) {
                platform.abandonAudioFocus()
            }
        }
    }

    /**
     * Emergency Stop enforcement: halts TTS, mic, barge-in monitor, abandons audio focus,
     * and clears any scheduled listening restarts. Never automatically resumes after Emergency Stop.
     */
    fun haltForEmergency() {
        isConversationActive = false
        pausedByTransientAudioFocus = false
        isProcessing = false
        isSpeaking = false
        isListening = false
        currentUtteranceId = null
        consecutiveHardErrors = 0
        bargeInDetector.reset()
        cancelScheduledRestart()
        platform.stopBargeInMonitor()
        platform.stopListening()
        platform.stopTts()
        platform.abandonAudioFocus()
        if (!isDestroyed) {
            onConversationActiveChanged(false)
        }
    }

    fun stopAll() {
        haltForEmergency()
    }

    fun destroy() {
        isDestroyed = true
        haltForEmergency()
        platform.destroy()
    }

    private fun requestEngineAudioFocus(): Boolean = platform.requestAudioFocus(
        onFocusLost = { handleAudioFocusLost() },
        onTransientFocusLost = { handleTransientAudioFocusLost() },
        onFocusRegained = { handleAudioFocusRegained() }
    )

    private fun startEngineBargeInMonitor() {
        platform.startBargeInMonitor(
            onSpeechEnergyFrame = { rms, hardwareAec ->
                if (isSpeaking && isConversationActive && !isDestroyed && !EmergencySwitchManager.isEmergencyActive) {
                    if (bargeInDetector.evaluateFrame(rms, clockMs(), hardwareAec)) {
                        platform.postMain { bargeIn() }
                    }
                }
            },
            onPermissionRevoked = {
                handlePermissionRevokedDuringSession()
            }
        )
    }

    private fun handleAudioFocusLost() {
        if (isDestroyed) return
        pausedByTransientAudioFocus = false
        if (isConversationActive || isSpeaking || isListening || isProcessing) {
            stopConversation()
            onSpeechError("Voice paused: audio focus claimed by another app or call.")
        }
    }

    private fun handleTransientAudioFocusLost() {
        if (isDestroyed || EmergencySwitchManager.isEmergencyActive) return
        if (!isConversationActive && !isSpeaking && !isListening) return
        pausedByTransientAudioFocus = true
        currentUtteranceId = null
        isListening = false
        val wasSpeaking = isSpeaking
        isSpeaking = false
        bargeInDetector.reset()
        cancelScheduledRestart()
        platform.stopBargeInMonitor()
        platform.stopListening()
        platform.stopTts()
        if (wasSpeaking) {
            onSpeakingCompleted()
        }
    }

    private fun handleAudioFocusRegained() {
        if (isDestroyed || !pausedByTransientAudioFocus) return
        pausedByTransientAudioFocus = false
        if (EmergencySwitchManager.isEmergencyActive) {
            haltForEmergency()
            return
        }
        if (!platform.hasRecordAudioPermission()) {
            handlePermissionRevokedDuringSession()
            return
        }
        if (isConversationActive && !isSpeaking && !isListening && !isProcessing) {
            scheduleListeningRestart(POST_TTS_RESUME_DELAY_MS)
        }
    }

    private fun handlePermissionRevokedDuringSession() {
        if (isDestroyed) return
        pausedByTransientAudioFocus = false
        isConversationActive = false
        isProcessing = false
        isSpeaking = false
        isListening = false
        currentUtteranceId = null
        bargeInDetector.reset()
        cancelScheduledRestart()
        platform.stopBargeInMonitor()
        platform.stopListening()
        platform.stopTts()
        platform.abandonAudioFocus()
        onConversationActiveChanged(false)
        onSpeechError("Microphone permission was revoked during active session. Grant RECORD_AUDIO permission to resume.")
    }

    private fun startRecognizerNow(): Boolean {
        if (isDestroyed || EmergencySwitchManager.isEmergencyActive) {
            haltForEmergency()
            return false
        }
        if (!platform.hasRecordAudioPermission()) {
            handlePermissionRevokedDuringSession()
            return false
        }
        cancelScheduledRestart()
        // Ensure barge-in AudioRecord is released before opening SpeechRecognizer
        platform.stopBargeInMonitor()
        isListening = true
        onListeningStarted()

        platform.startListening(
            language = activeLanguage,
            callbacks = object : VoiceRecognitionCallbacks {
                override fun onReady() {
                    consecutiveHardErrors = 0
                }

                override fun onBeginningOfSpeech() {
                    consecutiveHardErrors = 0
                }

                override fun onPartialResult(partial: String) {
                    if (isDestroyed || EmergencySwitchManager.isEmergencyActive) return
                    onPartialTranscript(partial)
                }

                override fun onFinalResult(text: String) {
                    isListening = false
                    if (isDestroyed) return
                    if (EmergencySwitchManager.isEmergencyActive) {
                        haltForEmergency()
                        return
                    }
                    val trimmed = text.trim()
                    if (trimmed.isEmpty()) {
                        if (isConversationActive) {
                            scheduleListeningRestart(RECOVERABLE_ERROR_DELAY_MS)
                        } else {
                            platform.abandonAudioFocus()
                            onSpeechError("No speech recognized. Please speak clearly and try again.")
                        }
                        return
                    }
                    consecutiveHardErrors = 0
                    if (isEmergencyVoiceCommand(trimmed)) {
                        haltForEmergency()
                        onFinalTranscript(trimmed)
                        return
                    }
                    isProcessing = true
                    onFinalTranscript(trimmed)
                }

                override fun onError(errorCode: Int) {
                    handleRecognizerError(errorCode)
                }
            }
        )
        return true
    }

    private fun handleTtsFinished(utteranceId: String?) {
        if (isDestroyed) return
        // Ignore stale callbacks from utterances cancelled by barge-in or Emergency Stop
        if (utteranceId != null && currentUtteranceId != null && utteranceId != currentUtteranceId) {
            return
        }
        if (currentUtteranceId == null) {
            return
        }

        currentUtteranceId = null
        isSpeaking = false
        bargeInDetector.reset()
        platform.stopBargeInMonitor()
        onSpeakingCompleted()

        if (EmergencySwitchManager.isEmergencyActive) {
            haltForEmergency()
            return
        }
        if (isConversationActive && !isProcessing && !isListening) {
            scheduleListeningRestart(POST_TTS_RESUME_DELAY_MS)
        } else if (!isConversationActive) {
            platform.abandonAudioFocus()
        }
    }

    private fun handleRecognizerError(errorCode: Int) {
        isListening = false
        if (isDestroyed) return
        if (EmergencySwitchManager.isEmergencyActive) {
            haltForEmergency()
            return
        }

        if (!isConversationActive) {
            platform.abandonAudioFocus()
            onSpeechError(mapRecognizerError(errorCode))
            return
        }

        // In continuous mode, silence/timeout/busy/client events recover seamlessly without stopping conversation
        when (errorCode) {
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                handlePermissionRevokedDuringSession()
            }
            SpeechRecognizer.ERROR_NO_MATCH,
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
            SpeechRecognizer.ERROR_CLIENT -> {
                consecutiveHardErrors = 0
                if (!isSpeaking && !isProcessing) {
                    scheduleListeningRestart(RECOVERABLE_ERROR_DELAY_MS)
                }
            }
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                if (!isSpeaking && !isProcessing) {
                    scheduleListeningRestart(BUSY_RETRY_DELAY_MS)
                }
            }
            else -> {
                consecutiveHardErrors += 1
                if (consecutiveHardErrors >= MAX_CONSECUTIVE_HARD_ERRORS) {
                    isConversationActive = false
                    platform.abandonAudioFocus()
                    onConversationActiveChanged(false)
                    onSpeechError(mapRecognizerError(errorCode))
                } else if (!isSpeaking && !isProcessing) {
                    scheduleListeningRestart(HARD_ERROR_RETRY_DELAY_MS)
                }
            }
        }
    }

    private fun scheduleListeningRestart(delayMs: Long) {
        if (isDestroyed || !isConversationActive || EmergencySwitchManager.isEmergencyActive) {
            return
        }
        cancelScheduledRestart()
        val task = Runnable {
            pendingRestartToken = null
            if (!isDestroyed && isConversationActive && !EmergencySwitchManager.isEmergencyActive && !isSpeaking && !isProcessing) {
                startRecognizerNow()
            }
        }
        pendingRestartToken = platform.postDelayed(delayMs, task)
    }

    private fun cancelScheduledRestart() {
        val token = pendingRestartToken
        pendingRestartToken = null
        if (token != null) {
            platform.cancelDelayed(token)
        }
    }

    companion object {
        const val POST_TTS_RESUME_DELAY_MS = 220L
        const val BARGE_IN_RESUME_DELAY_MS = 90L
        const val RECOVERABLE_ERROR_DELAY_MS = 350L
        const val BUSY_RETRY_DELAY_MS = 500L
        const val HARD_ERROR_RETRY_DELAY_MS = 850L
        const val MAX_CONSECUTIVE_HARD_ERRORS = 4

        fun localeForLanguage(language: SupportedLanguage): Locale = when (language) {
            SupportedLanguage.HINDI -> Locale("hi", "IN")
            SupportedLanguage.HINGLISH -> Locale("en", "IN")
            SupportedLanguage.ENGLISH -> Locale.US
        }

        fun containsDevanagari(text: String): Boolean =
            text.any { it in '\u0900'..'\u097F' }

        fun sanitizeForSpeech(text: String): String = text
            .replace(Regex("```[\\s\\S]*?```"), " code snippet ")
            .replace(Regex("[*_`#>]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        fun isEmergencyVoiceCommand(transcript: String): Boolean {
            val lower = transcript.lowercase().trim()
            return lower.contains("emergency stop") ||
                lower.contains("stop all") ||
                lower.contains("halt everything") ||
                lower.contains("आपातकालीन") ||
                lower.contains("इमरजेंसी स्टॉप")
        }

        fun mapRecognizerError(errorCode: Int): String = when (errorCode) {
            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
            SpeechRecognizer.ERROR_CLIENT -> "Speech client stopped"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
            SpeechRecognizer.ERROR_NETWORK -> "Speech network error"
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech network timeout"
            SpeechRecognizer.ERROR_NO_MATCH -> "No speech match recognized"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer busy"
            SpeechRecognizer.ERROR_SERVER -> "Speech server unavailable"
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out with no speech"
            else -> "Speech recognition error ($errorCode)"
        }
    }
}
