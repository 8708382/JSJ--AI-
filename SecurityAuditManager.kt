package com.jsjai.app.domain

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

data class SecurityLogEntry(
    val timestamp: String,
    val action: String,
    val riskLevel: String, // "LOW" | "HIGH"
    val status: String     // "AUTHORIZED" | "BLOCKED" | "PENDING_CONFIRMATION"
)

class SecurityAuditManager(context: Context? = null) {
    private val logs = mutableListOf<SecurityLogEntry>()
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
    private var prefs: SharedPreferences? = null

    init {
        if (context != null) {
            attachContext(context)
        }
    }

    fun attachContext(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        loadFromPrefs()
    }

    fun logAction(action: String, isHighRisk: Boolean, status: String) {
        val scrubbedAction = action
            .replace(Regex("AIza[0-9A-Za-z_\\-]{20,}"), "[GEMINI_KEY_SCRUBBED]")
            .replace(Regex("sk-[a-zA-Z0-9]{20,}"), "[KEY_SCRUBBED]")
        val entry = SecurityLogEntry(
            timestamp = dateFormat.format(Date()),
            action = scrubbedAction,
            riskLevel = if (isHighRisk) "HIGH" else "LOW",
            status = status
        )
        logs.add(0, entry)
        if (logs.size > MAX_LOGS) {
            logs.subList(MAX_LOGS, logs.size).clear()
        }
        saveToPrefs()
    }

    fun getAuditLogs(): List<SecurityLogEntry> = logs.toList()

    fun executeKillSwitch() {
        logs.clear()
        logAction("KILL_SWITCH_ENGAGED", true, "AUTHORIZED")
    }

    private fun saveToPrefs() {
        val p = prefs ?: return
        val arr = JSONArray()
        for (entry in logs) {
            arr.put(
                JSONObject().apply {
                    put("timestamp", entry.timestamp)
                    put("action", entry.action)
                    put("riskLevel", entry.riskLevel)
                    put("status", entry.status)
                }
            )
        }
        p.edit().putString(KEY_LOGS, arr.toString()).apply()
    }

    private fun loadFromPrefs() {
        val raw = prefs?.getString(KEY_LOGS, null) ?: return
        try {
            val arr = JSONArray(raw)
            logs.clear()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                logs.add(
                    SecurityLogEntry(
                        timestamp = obj.optString("timestamp", ""),
                        action = obj.optString("action", ""),
                        riskLevel = obj.optString("riskLevel", "LOW"),
                        status = obj.optString("status", "AUTHORIZED")
                    )
                )
            }
        } catch (_: Exception) {}
    }

    companion object {
        private const val PREFS_NAME = "jsj_v121_security_audit"
        private const val KEY_LOGS = "audit_logs"
        private const val MAX_LOGS = 100
    }
}
