package com.jsjai.app.domain

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.util.concurrent.ConcurrentHashMap

/**
 * JSJ AI V121 — Secure API Key & Sovereign Preference Store
 * Stores API keys strictly inside EncryptedSharedPreferences (AES256-GCM) when Android Context is attached.
 * Never falls back to plaintext SharedPreferences for secrets if Keystore encryption fails.
 * Keeps pure in-memory backing only when constructed without Context for deterministic unit tests.
 */
class SecureKeyStore(
    context: Context? = null,
    private val encryptedPrefsProvider: ((Context) -> SharedPreferences)? = null,
    private val configPrefsProvider: ((Context) -> SharedPreferences)? = null
) {

    private var isContextAttached: Boolean = false
    private var encryptedKeyPrefs: SharedPreferences? = null
    private var configPrefs: SharedPreferences? = null

    private val memoryKeys = ConcurrentHashMap<AIProviderType, String>()
    private var memoryActiveProvider: AIProviderType = AIProviderType.GEMINI
    private var memoryFallbackProvider: AIProviderType = AIProviderType.DEEPSEEK
    private var memoryVoiceLanguage: SupportedLanguage = SupportedLanguage.HINGLISH

    var isEncryptedStorageAvailable: Boolean = true
        private set

    var storageErrorMessage: String? = null
        private set

    init {
        if (context != null) {
            attachContext(context)
        }
    }

    fun attachContext(context: Context) {
        val appContext = context.applicationContext ?: context
        isContextAttached = true

        configPrefs = runCatching {
            configPrefsProvider?.invoke(appContext)
                ?: appContext.getSharedPreferences(CONFIG_PREFS_NAME, Context.MODE_PRIVATE)
        }.getOrNull()

        // Purge any legacy plaintext API keys if an older unencrypted preference file exists
        scrubPlaintextApiKeys(configPrefs)
        if (configPrefsProvider == null) {
            runCatching {
                val legacyPlain = appContext.getSharedPreferences(LEGACY_PLAIN_PREFS_NAME, Context.MODE_PRIVATE)
                scrubPlaintextApiKeys(legacyPlain)
            }
        }

        try {
            encryptedKeyPrefs = encryptedPrefsProvider?.invoke(appContext) ?: createEncryptedPrefs(appContext)
            isEncryptedStorageAvailable = true
            storageErrorMessage = null
        } catch (e: Exception) {
            encryptedKeyPrefs = null
            memoryKeys.clear()
            isEncryptedStorageAvailable = false
            storageErrorMessage =
                "Encrypted key storage failed to initialize (${e.message ?: e::class.java.simpleName}). " +
                    "API keys will NOT be saved in plaintext SharedPreferences."
        }
    }

    private fun createEncryptedPrefs(appContext: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            appContext,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private fun scrubPlaintextApiKeys(plainPrefs: SharedPreferences?) {
        plainPrefs ?: return
        runCatching {
            val allKeys = plainPrefs.all?.keys.orEmpty().filter { it.startsWith(API_KEY_PREFIX) }
            if (allKeys.isNotEmpty()) {
                val editor = plainPrefs.edit()
                allKeys.forEach { editor.remove(it) }
                editor.apply()
            }
        }
    }

    fun setApiKey(provider: AIProviderType, rawKey: String): Boolean {
        val cleaned = rawKey.trim()
        if (cleaned.isEmpty()) {
            return clearApiKey(provider)
        }
        if (isContextAttached) {
            val securePrefs = encryptedKeyPrefs
            if (securePrefs == null) {
                memoryKeys.remove(provider)
                isEncryptedStorageAvailable = false
                if (storageErrorMessage.isNullOrBlank()) {
                    storageErrorMessage =
                        "Encrypted Android Keystore storage is unavailable. API key was NOT saved."
                }
                return false
            }
            return try {
                val committed = securePrefs.edit().putString(keyPref(provider), cleaned).commit()
                if (!committed) {
                    storageErrorMessage =
                        "Failed to write API key to EncryptedSharedPreferences. Key was NOT saved."
                    false
                } else {
                    memoryKeys[provider] = cleaned
                    storageErrorMessage = null
                    true
                }
            } catch (e: Exception) {
                memoryKeys.remove(provider)
                isEncryptedStorageAvailable = false
                storageErrorMessage =
                    "Encrypted key write failed (${e.message ?: "unknown error"}). API key was NOT saved."
                false
            }
        }

        memoryKeys[provider] = cleaned
        return true
    }

    fun getApiKey(provider: AIProviderType): String {
        if (isContextAttached) {
            val securePrefs = encryptedKeyPrefs ?: return ""
            return runCatching { securePrefs.getString(keyPref(provider), null)?.trim().orEmpty() }
                .getOrDefault("")
        }
        return memoryKeys[provider].orEmpty()
    }

    fun hasApiKey(provider: AIProviderType): Boolean =
        provider == AIProviderType.OFFLINE_LOCAL || getApiKey(provider).isNotBlank()

    fun clearApiKey(provider: AIProviderType): Boolean {
        memoryKeys.remove(provider)
        if (isContextAttached) {
            val securePrefs = encryptedKeyPrefs ?: return false
            return runCatching { securePrefs.edit().remove(keyPref(provider)).commit() }.getOrDefault(false)
        }
        return true
    }

    fun clearAllApiKeys() {
        memoryKeys.clear()
        encryptedKeyPrefs?.let { prefs ->
            runCatching { prefs.edit().clear().apply() }
        }
        scrubPlaintextApiKeys(configPrefs)
    }

    fun setActiveProvider(provider: AIProviderType) {
        memoryActiveProvider = provider
        configPrefs?.edit()?.putString(KEY_ACTIVE_PROVIDER, provider.name)?.apply()
    }

    fun getActiveProvider(): AIProviderType {
        val saved = configPrefs?.getString(KEY_ACTIVE_PROVIDER, null)
        if (saved != null) {
            runCatching { return AIProviderType.valueOf(saved) }
        }
        return memoryActiveProvider
    }

    fun setFallbackProvider(provider: AIProviderType) {
        memoryFallbackProvider = provider
        configPrefs?.edit()?.putString(KEY_FALLBACK_PROVIDER, provider.name)?.apply()
    }

    fun getFallbackProvider(): AIProviderType {
        val saved = configPrefs?.getString(KEY_FALLBACK_PROVIDER, null)
        if (saved != null) {
            runCatching { return AIProviderType.valueOf(saved) }
        }
        return memoryFallbackProvider
    }

    fun setVoiceLanguage(language: SupportedLanguage) {
        memoryVoiceLanguage = language
        configPrefs?.edit()?.putString(KEY_VOICE_LANGUAGE, language.name)?.apply()
    }

    fun getVoiceLanguage(): SupportedLanguage {
        val saved = configPrefs?.getString(KEY_VOICE_LANGUAGE, null)
        if (saved != null) {
            runCatching { return SupportedLanguage.valueOf(saved) }
        }
        return memoryVoiceLanguage
    }

    private fun keyPref(provider: AIProviderType): String = "$API_KEY_PREFIX${provider.name}"

    companion object {
        private const val PREFS_NAME = "jsj_v121_secure_keys"
        private const val CONFIG_PREFS_NAME = "jsj_v121_config_prefs"
        private const val LEGACY_PLAIN_PREFS_NAME = "jsj_v121_private_prefs"
        private const val API_KEY_PREFIX = "api_key_"
        private const val KEY_ACTIVE_PROVIDER = "active_provider"
        private const val KEY_FALLBACK_PROVIDER = "fallback_provider"
        private const val KEY_VOICE_LANGUAGE = "voice_language"
    }
}
