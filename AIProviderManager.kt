package com.jsjai.app.domain

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

enum class AIProviderType(val displayName: String) {
    GEMINI("Google Gemini"),
    OPENAI("OpenAI GPT-4o"),
    ANTHROPIC("Anthropic Claude"),
    DEEPSEEK("DeepSeek V3"),
    OFFLINE_LOCAL("Offline Local Core");

    companion object {
        fun fromLabel(label: String): AIProviderType {
            return values().firstOrNull {
                it.name.equals(label, ignoreCase = true) ||
                    it.displayName.equals(label, ignoreCase = true)
            } ?: GEMINI
        }
    }
}

data class ConversationTurn(
    val role: String,
    val text: String
)

data class AIResponse(
    val text: String,
    val providerUsed: String,
    val isOfflineFallback: Boolean = false,
    val errorDetail: String? = null
)

data class AIProviderEndpoints(
    val geminiBaseUrl: String = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent",
    val openAiUrl: String = "https://api.openai.com/v1/chat/completions",
    val openAiImageUrl: String = "https://api.openai.com/v1/images/generations",
    val anthropicUrl: String = "https://api.anthropic.com/v1/messages",
    val deepSeekUrl: String = "https://api.deepseek.com/chat/completions"
)

/**
 * JSJ AI V121 Real Multi-Provider AI Engine
 * Integrates Gemini, OpenAI, Anthropic Claude, and DeepSeek over HTTPS via OkHttp,
 * with Emergency Stop enforcement and honest Offline Local Core fallback.
 */
class AIProviderManager(
    val keyStore: SecureKeyStore = SecureKeyStore(),
    private val httpClient: OkHttpClient = defaultClient(),
    private val endpoints: AIProviderEndpoints = AIProviderEndpoints(),
    private val selfRecoveryEngine: SelfRecoveryEngine = SelfRecoveryEngine()
) {

    var activeProvider: AIProviderType
        get() = keyStore.getActiveProvider()
        set(value) {
            keyStore.setActiveProvider(value)
        }

    var fallbackProvider: AIProviderType
        get() = keyStore.getFallbackProvider()
        set(value) {
            keyStore.setFallbackProvider(value)
        }

    suspend fun generateResponse(
        prompt: String,
        isOffline: Boolean,
        systemInstruction: String = DEFAULT_SYSTEM_INSTRUCTION,
        languageHint: SupportedLanguage = keyStore.getVoiceLanguage(),
        conversationHistory: List<ConversationTurn> = emptyList()
    ): AIResponse = withContext(Dispatchers.IO) {
        if (EmergencySwitchManager.isEmergencyActive) {
            return@withContext AIResponse(
                text = "EMERGENCY STOP ACTIVE: AI generation blocked until manually unlocked.",
                providerUsed = "EMERGENCY_SWITCH",
                isOfflineFallback = true,
                errorDetail = "EMERGENCY_ACTIVE"
            )
        }

        val recentHistory = normalizeConversationHistory(conversationHistory, prompt)

        if (isOffline || activeProvider == AIProviderType.OFFLINE_LOCAL) {
            selfRecoveryEngine.handleNetworkDrop()
            return@withContext AIResponse(
                text = generateLocalFallback(
                    prompt = prompt,
                    languageHint = languageHint,
                    reason = if (isOffline) "Network offline" else "Offline Local mode selected",
                    conversationHistory = recentHistory
                ),
                providerUsed = AIProviderType.OFFLINE_LOCAL.displayName,
                isOfflineFallback = true
            )
        }

        val fullSystem = buildSystemPrompt(systemInstruction, languageHint)
        val errors = mutableListOf<String>()

        val primaryResult = tryQueryProvider(activeProvider, prompt, fullSystem, recentHistory)
        if (primaryResult.isSuccess) {
            selfRecoveryEngine.recoverToHealthy()
            return@withContext AIResponse(
                text = primaryResult.getOrThrow(),
                providerUsed = activeProvider.displayName,
                isOfflineFallback = false
            )
        } else {
            errors += "${activeProvider.displayName}: ${primaryResult.exceptionOrNull()?.message ?: "failed"}"
        }

        if (fallbackProvider != activeProvider && fallbackProvider != AIProviderType.OFFLINE_LOCAL) {
            selfRecoveryEngine.handleProviderFailure(activeProvider.displayName)
            val fallbackResult = tryQueryProvider(fallbackProvider, prompt, fullSystem, recentHistory)
            if (fallbackResult.isSuccess) {
                return@withContext AIResponse(
                    text = fallbackResult.getOrThrow(),
                    providerUsed = "${fallbackProvider.displayName} (Fallback)",
                    isOfflineFallback = false
                )
            } else {
                errors += "${fallbackProvider.displayName}: ${fallbackResult.exceptionOrNull()?.message ?: "failed"}"
            }
        }

        val reason = errors.joinToString(" | ")
        return@withContext AIResponse(
            text = generateLocalFallback(prompt, languageHint, reason = reason, conversationHistory = recentHistory),
            providerUsed = "${AIProviderType.OFFLINE_LOCAL.displayName} (Fallback)",
            isOfflineFallback = true,
            errorDetail = reason
        )
    }

    fun generateResponseStream(prompt: String, isOffline: Boolean): Flow<String> = flow {
        val response = generateResponse(prompt = prompt, isOffline = isOffline)
        emit(response.text)
    }.flowOn(Dispatchers.IO)

    suspend fun analyzeImage(
        imageBase64: String,
        prompt: String,
        isOffline: Boolean,
        privacyMode: Boolean
    ): AIResponse = withContext(Dispatchers.IO) {
        if (EmergencySwitchManager.isEmergencyActive) {
            return@withContext AIResponse(
                text = "EMERGENCY STOP ACTIVE: Vision analysis halted.",
                providerUsed = "EMERGENCY_SWITCH",
                isOfflineFallback = true,
                errorDetail = "EMERGENCY_ACTIVE"
            )
        }
        if (isOffline) {
            return@withContext AIResponse(
                text = "Vision cloud analysis unavailable offline. Connect to Wi-Fi/LTE and configure a Gemini or OpenAI API key in Settings.",
                providerUsed = AIProviderType.OFFLINE_LOCAL.displayName,
                isOfflineFallback = true,
                errorDetail = "OFFLINE"
            )
        }

        val privacyDirective = if (privacyMode) {
            " Privacy mode is ON: never echo or extract raw passwords, API keys, or credit card numbers."
        } else ""
        val visionPrompt = prompt + privacyDirective

        val geminiKey = keyStore.getApiKey(AIProviderType.GEMINI)
        if (geminiKey.isNotBlank()) {
            val res = runCatching { queryGeminiVision(geminiKey, imageBase64, visionPrompt) }
            if (res.isSuccess) {
                return@withContext AIResponse(res.getOrThrow(), "Google Gemini Vision", false)
            }
        }

        val openAiKey = keyStore.getApiKey(AIProviderType.OPENAI)
        if (openAiKey.isNotBlank()) {
            val res = runCatching { queryOpenAiVision(openAiKey, imageBase64, visionPrompt) }
            if (res.isSuccess) {
                return@withContext AIResponse(res.getOrThrow(), "OpenAI GPT-4o Vision", false)
            }
        }

        return@withContext AIResponse(
            text = "Vision analysis requires a valid Gemini or OpenAI API key in Settings.",
            providerUsed = AIProviderType.OFFLINE_LOCAL.displayName,
            isOfflineFallback = true,
            errorDetail = "MISSING_VISION_API_KEY"
        )
    }

    suspend fun generateImageConcept(
        prompt: String,
        style: String,
        isOffline: Boolean
    ): AIResponse = withContext(Dispatchers.IO) {
        if (EmergencySwitchManager.isEmergencyActive) {
            return@withContext AIResponse(
                text = "EMERGENCY STOP ACTIVE: Image synthesis blocked.",
                providerUsed = "EMERGENCY_SWITCH",
                isOfflineFallback = true,
                errorDetail = "EMERGENCY_ACTIVE"
            )
        }
        if (isOffline) {
            return@withContext AIResponse(
                text = "Image synthesis requires network connectivity.",
                providerUsed = AIProviderType.OFFLINE_LOCAL.displayName,
                isOfflineFallback = true,
                errorDetail = "OFFLINE"
            )
        }

        val openAiKey = keyStore.getApiKey(AIProviderType.OPENAI)
        if (openAiKey.isNotBlank()) {
            val res = runCatching {
                val payload = JSONObject().apply {
                    put("model", "dall-e-3")
                    put("prompt", "$prompt. Style: $style")
                    put("n", 1)
                    put("size", "1024x1024")
                }
                val req = Request.Builder()
                    .url(endpoints.openAiImageUrl)
                    .addHeader("Authorization", "Bearer $openAiKey")
                    .post(payload.toString().toRequestBody(JSON_MEDIA))
                    .build()
                val body = executeRequest(req, "OpenAI Image")
                val json = JSONObject(body)
                json.getJSONArray("data").getJSONObject(0).getString("url")
            }
            if (res.isSuccess) {
                return@withContext AIResponse(res.getOrThrow(), "OpenAI DALL-E 3", false)
            }
        }

        return@withContext generateResponse(
            prompt = "Create a concise visual art specification (composition, lighting, palette) for: \"$prompt\" in \"$style\" style.",
            isOffline = false
        )
    }

    private fun tryQueryProvider(
        provider: AIProviderType,
        prompt: String,
        systemInstruction: String,
        conversationHistory: List<ConversationTurn> = emptyList()
    ): Result<String> {
        if (provider == AIProviderType.OFFLINE_LOCAL) {
            return Result.success(
                generateLocalFallback(
                    prompt = prompt,
                    languageHint = keyStore.getVoiceLanguage(),
                    reason = "Offline Local Core selected",
                    conversationHistory = conversationHistory
                )
            )
        }
        val apiKey = keyStore.getApiKey(provider)
        if (apiKey.isBlank()) {
            return Result.failure(IllegalStateException("API key not configured"))
        }
        return runCatching {
            when (provider) {
                AIProviderType.GEMINI -> queryGemini(apiKey, prompt, systemInstruction, conversationHistory)
                AIProviderType.OPENAI -> queryOpenAiCompatible(
                    url = endpoints.openAiUrl,
                    apiKey = apiKey,
                    model = "gpt-4o-mini",
                    prompt = prompt,
                    systemInstruction = systemInstruction,
                    label = "OpenAI",
                    conversationHistory = conversationHistory
                )
                AIProviderType.ANTHROPIC -> queryAnthropic(apiKey, prompt, systemInstruction, conversationHistory)
                AIProviderType.DEEPSEEK -> queryOpenAiCompatible(
                    url = endpoints.deepSeekUrl,
                    apiKey = apiKey,
                    model = "deepseek-chat",
                    prompt = prompt,
                    systemInstruction = systemInstruction,
                    label = "DeepSeek",
                    conversationHistory = conversationHistory
                )
                AIProviderType.OFFLINE_LOCAL -> generateLocalFallback(prompt, keyStore.getVoiceLanguage(), "Offline Local Core", conversationHistory)
            }
        }
    }

    private fun normalizeConversationHistory(
        history: List<ConversationTurn>,
        latestPrompt: String
    ): List<ConversationTurn> {
        val cleaned = mutableListOf<ConversationTurn>()
        for (raw in history) {
            val text = raw.text.trim()
            if (text.isEmpty()) continue
            val role = if (raw.role.equals("assistant", ignoreCase = true) || raw.role.equals("model", ignoreCase = true)) {
                "assistant"
            } else {
                "user"
            }
            val bounded = if (text.length > MAX_HISTORY_TURN_CHARS) text.take(MAX_HISTORY_TURN_CHARS) else text
            val prev = cleaned.lastOrNull()
            if (prev != null && prev.role == role && prev.text == bounded) {
                continue
            }
            cleaned.add(ConversationTurn(role, bounded))
        }
        val latestTrimmed = latestPrompt.trim()
        while (cleaned.lastOrNull()?.let { it.role == "user" && it.text == latestTrimmed } == true) {
            cleaned.removeAt(cleaned.lastIndex)
        }
        val sliced = cleaned.takeLast(MAX_HISTORY_TURNS).toMutableList()
        while (sliced.isNotEmpty() && sliced.first().role != "user") {
            sliced.removeAt(0)
        }
        var totalChars = sliced.sumOf { it.text.length }
        while (sliced.size > 2 && totalChars > MAX_TOTAL_HISTORY_CHARS) {
            totalChars -= sliced.removeAt(0).text.length
            while (sliced.isNotEmpty() && sliced.first().role != "user") {
                totalChars -= sliced.removeAt(0).text.length
            }
        }
        return sliced
    }

    private fun queryGemini(
        apiKey: String,
        prompt: String,
        systemInstruction: String,
        conversationHistory: List<ConversationTurn> = emptyList()
    ): String {
        val contentsArray = JSONArray().apply {
            val merged = mutableListOf<Pair<String, String>>()
            conversationHistory.forEach { turn ->
                val geminiRole = if (turn.role.equals("assistant", ignoreCase = true) || turn.role.equals("model", ignoreCase = true)) {
                    "model"
                } else {
                    "user"
                }
                if (merged.isNotEmpty() && merged.last().first == geminiRole) {
                    val prev = merged.removeAt(merged.lastIndex)
                    merged.add(geminiRole to "${prev.second}\n${turn.text}")
                } else {
                    merged.add(geminiRole to turn.text)
                }
            }
            if (merged.isNotEmpty() && merged.last().first == "user") {
                val prev = merged.removeAt(merged.lastIndex)
                merged.add("user" to "${prev.second}\n$prompt")
            } else {
                merged.add("user" to prompt)
            }
            merged.forEach { (role, text) ->
                put(
                    JSONObject().apply {
                        put("role", role)
                        put("parts", JSONArray().put(JSONObject().put("text", text)))
                    }
                )
            }
        }
        val payload = JSONObject().apply {
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
            })
            put("contents", contentsArray)
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.7)
                put("maxOutputTokens", 2048)
            })
        }

        val request = Request.Builder()
            .url(endpoints.geminiBaseUrl)
            .addHeader("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody(JSON_MEDIA))
            .build()

        val raw = executeRequest(request, "Gemini")
        return parseGeminiText(raw)
    }

    private fun queryGeminiVision(apiKey: String, base64Jpeg: String, prompt: String): String {
        val parts = JSONArray().apply {
            put(JSONObject().put("text", prompt))
            put(JSONObject().put("inlineData", JSONObject().apply {
                put("mimeType", "image/jpeg")
                put("data", base64Jpeg)
            }))
        }
        val payload = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
        }
        val request = Request.Builder()
            .url(endpoints.geminiBaseUrl)
            .addHeader("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody(JSON_MEDIA))
            .build()
        val raw = executeRequest(request, "Gemini Vision")
        return parseGeminiText(raw)
    }

    private fun parseGeminiText(rawJson: String): String {
        val json = JSONObject(rawJson)
        val candidates = json.optJSONArray("candidates")
            ?: throw IOException("Gemini returned empty candidates")
        if (candidates.length() == 0) {
            throw IOException("Gemini returned zero candidates")
        }
        val firstCandidate = candidates.getJSONObject(0)
        val content = firstCandidate.optJSONObject("content")
            ?: throw IOException("Gemini omitted content (finishReason=${firstCandidate.optString("finishReason", "UNKNOWN")})")
        val parts = content.optJSONArray("parts")
            ?: throw IOException("Gemini returned no content parts")
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val partText = parts.getJSONObject(i).optString("text", "")
            if (partText.isNotEmpty()) sb.append(partText)
        }
        val output = sb.toString().trim()
        if (output.isEmpty()) throw IOException("Gemini response text was empty")
        return output
    }

    private fun queryOpenAiCompatible(
        url: String,
        apiKey: String,
        model: String,
        prompt: String,
        systemInstruction: String,
        label: String,
        conversationHistory: List<ConversationTurn> = emptyList()
    ): String {
        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemInstruction))
            conversationHistory.forEach { turn ->
                val openAiRole = if (turn.role.equals("assistant", ignoreCase = true) || turn.role.equals("model", ignoreCase = true)) {
                    "assistant"
                } else {
                    "user"
                }
                put(JSONObject().put("role", openAiRole).put("content", turn.text))
            }
            put(JSONObject().put("role", "user").put("content", prompt))
        }
        val payload = JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("max_tokens", 2048)
        }
        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $apiKey")
            .post(payload.toString().toRequestBody(JSON_MEDIA))
            .build()

        val raw = executeRequest(request, label)
        val json = JSONObject(raw)
        val choices = json.optJSONArray("choices")
            ?: throw IOException("$label returned no choices")
        if (choices.length() == 0) throw IOException("$label returned empty choices")
        val content = choices.getJSONObject(0).optJSONObject("message")?.optString("content", "")?.trim().orEmpty()
        if (content.isEmpty()) throw IOException("$label response text was empty")
        return content
    }

    private fun queryOpenAiVision(apiKey: String, base64Jpeg: String, prompt: String): String {
        val contentArray = JSONArray().apply {
            put(JSONObject().put("type", "text").put("text", prompt))
            put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$base64Jpeg")))
        }
        val payload = JSONObject().apply {
            put("model", "gpt-4o-mini")
            put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", contentArray)))
            put("max_tokens", 1024)
        }
        val request = Request.Builder()
            .url(endpoints.openAiUrl)
            .addHeader("Authorization", "Bearer $apiKey")
            .post(payload.toString().toRequestBody(JSON_MEDIA))
            .build()
        val raw = executeRequest(request, "OpenAI Vision")
        val choices = JSONObject(raw).optJSONArray("choices")
            ?: throw IOException("OpenAI Vision returned no choices")
        if (choices.length() == 0) throw IOException("OpenAI Vision returned empty choices")
        val content = choices.getJSONObject(0).optJSONObject("message")?.optString("content", "")?.trim().orEmpty()
        if (content.isEmpty()) throw IOException("OpenAI Vision response text was empty")
        return content
    }

    private fun queryAnthropic(
        apiKey: String,
        prompt: String,
        systemInstruction: String,
        conversationHistory: List<ConversationTurn> = emptyList()
    ): String {
        val messages = JSONArray().apply {
            val normalized = mutableListOf<Pair<String, String>>()
            conversationHistory.forEach { turn ->
                val role = if (turn.role.equals("assistant", ignoreCase = true) || turn.role.equals("model", ignoreCase = true)) {
                    "assistant"
                } else {
                    "user"
                }
                if (normalized.isNotEmpty() && normalized.last().first == role) {
                    val prev = normalized.removeAt(normalized.lastIndex)
                    normalized.add(role to "${prev.second}\n${turn.text}")
                } else {
                    normalized.add(role to turn.text)
                }
            }
            if (normalized.isNotEmpty() && normalized.last().first == "user") {
                val prev = normalized.removeAt(normalized.lastIndex)
                normalized.add("user" to "${prev.second}\n$prompt")
            } else {
                normalized.add("user" to prompt)
            }
            normalized.forEach { (role, text) ->
                put(JSONObject().put("role", role).put("content", text))
            }
        }
        val payload = JSONObject().apply {
            put("model", "claude-3-5-sonnet-latest")
            put("max_tokens", 2048)
            put("system", systemInstruction)
            put("messages", messages)
        }
        val request = Request.Builder()
            .url(endpoints.anthropicUrl)
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", "2023-06-01")
            .post(payload.toString().toRequestBody(JSON_MEDIA))
            .build()

        val raw = executeRequest(request, "Anthropic")
        val json = JSONObject(raw)
        val blocks = json.optJSONArray("content")
            ?: throw IOException("Anthropic returned no content blocks")
        val sb = StringBuilder()
        for (i in 0 until blocks.length()) {
            val block = blocks.getJSONObject(i)
            if (block.optString("type") == "text") {
                sb.append(block.optString("text", ""))
            }
        }
        val text = sb.toString().trim()
        if (text.isEmpty()) throw IOException("Anthropic response text was empty")
        return text
    }

    private fun executeRequest(request: Request, providerLabel: String): String {
        httpClient.newCall(request).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val safeMsg = extractSafeErrorMessage(bodyStr)
                throw IOException("HTTP ${response.code} from $providerLabel${if (safeMsg.isNotBlank()) ": $safeMsg" else ""}")
            }
            return bodyStr
        }
    }

    private fun extractSafeErrorMessage(raw: String): String {
        return try {
            val json = JSONObject(raw)
            val errObj = json.optJSONObject("error")
            val msg = errObj?.optString("message") ?: json.optString("message", "")
            msg.replace(Regex("AIza[0-9A-Za-z_\\-]{10,}"), "[REDACTED]")
                .replace(Regex("sk-[a-zA-Z0-9_\\-]{10,}"), "[REDACTED]")
                .take(140)
        } catch (_: Exception) {
            ""
        }
    }

    private fun buildSystemPrompt(base: String, language: SupportedLanguage): String {
        val langInstruction = when (language) {
            SupportedLanguage.HINDI -> "Respond naturally in clear Hindi (Devanagari) unless technical terms require English."
            SupportedLanguage.HINGLISH -> "Respond in natural Hinglish or English as appropriate for the user."
            SupportedLanguage.ENGLISH -> "Respond in clear, concise English."
        }
        return "$base $langInstruction Never claim physical actions succeeded without confirmation."
    }

    private fun generateLocalFallback(
        prompt: String,
        language: SupportedLanguage,
        reason: String,
        conversationHistory: List<ConversationTurn> = emptyList()
    ): String {
        val lower = prompt.lowercase()
        val turnNote = if (conversationHistory.isNotEmpty()) {
            " (Context: ${conversationHistory.size} prior turns)"
        } else {
            ""
        }
        return when {
            lower.contains("kya haal") || lower.contains("how are you") || lower.contains("kaise ho") ->
                if (language == SupportedLanguage.HINDI) {
                    "मैं ठीक हूँ सोहिल सर! ऑफलाइन लोकल कोर सक्रिय है।"
                } else {
                    "Bilkul badhiya Sohil Sir! Offline Sovereign Local Core is active."
                }
            lower.contains("who are you") || lower.contains("kaun ho") ->
                "Main JSJ AI V121 hoon — aapka sovereign autonomous assistant."
            else ->
                "Offline Local Core active$turnNote ($reason). Configure a valid API key in Settings for live cloud reasoning."
        }
    }

    companion object {
        private const val MAX_HISTORY_TURNS = 10
        private const val MAX_HISTORY_TURN_CHARS = 2000
        private const val MAX_TOTAL_HISTORY_CHARS = 10000
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        private const val DEFAULT_SYSTEM_INSTRUCTION =
            "You are JSJ AI V121, a sovereign Android assistant. Be concise, truthful, and helpful."

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}
