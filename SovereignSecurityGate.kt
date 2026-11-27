package com.jsjai.app.domain

import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap

data class ApprovalToken(
    val tokenId: String,
    val action: String,
    val riskLevel: RiskLevel,
    val createdAtMs: Long,
    val expiresAtMs: Long,
    @Volatile var consumed: Boolean = false,
    @Volatile var revoked: Boolean = false
)

data class TokenValidationResult(
    val valid: Boolean,
    val reason: String
)

/**
 * JSJ AI V121 Kotlin SovereignSecurityGate
 * Enforces cryptographic approval tokens (SecureRandom), expiry boundaries,
 * single-use consumption, action/risk binding, context-aware risk triage,
 * and EmergencySwitchManager kill-switch lockouts.
 */
object SovereignSecurityGate {

    private val secureRandom = SecureRandom()
    private val tokens = ConcurrentHashMap<String, ApprovalToken>()

    fun generateSecureId(prefix: String): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        val hex = bytes.joinToString("") { "%02x".format(it) }
        return "${prefix}_$hex"
    }

    fun classifyRisk(action: String, target: String = ""): RiskLevel {
        val combined = "$action $target".lowercase().trim()

        // Harmless UI/text operations must remain LOW risk (do not false-positive on "format" or "delete draft")
        val hasFileOrSystemTarget = Regex("\\b(file|folder|directory|disk|database|db|server|logs|system|config|secret)\\b")
            .containsMatchIn(combined) || Regex("\\.[a-z0-9]{1,5}\\b").containsMatchIn(combined)

        if (combined.contains("factory reset") || combined.contains("wipe device") || combined.contains("format disk") || combined.contains("kill_switch")) {
            return RiskLevel.CRITICAL
        }
        if ((combined.contains("format date") || combined.contains("format text")) && !hasFileOrSystemTarget) {
            return RiskLevel.LOW
        }
        if ((combined.contains("delete draft") || combined.contains("delete temporary note") || combined.contains("remove temporary note")) && !hasFileOrSystemTarget) {
            return RiskLevel.LOW
        }
        if (combined.contains("delete") || combined.contains("remove") || combined.contains("phone_call") || combined.contains("outgoing_call") || combined.contains("sms")) {
            return RiskLevel.HIGH
        }
        if (combined.contains("torch") || combined.contains("camera") || combined.contains("draft")) {
            return RiskLevel.MEDIUM
        }
        return RiskLevel.LOW
    }

    fun issueApprovalToken(
        action: String,
        riskLevel: RiskLevel,
        ttlMs: Long = 60_000L,
        nowMs: Long = System.currentTimeMillis()
    ): ApprovalToken? {
        if (EmergencySwitchManager.isEmergencyActive) {
            return null
        }
        val cleanAction = action.trim()
        if (cleanAction.isEmpty() || ttlMs <= 0L) {
            return null
        }
        val token = ApprovalToken(
            tokenId = generateSecureId("tok"),
            action = cleanAction,
            riskLevel = riskLevel,
            createdAtMs = nowMs,
            expiresAtMs = nowMs + ttlMs
        )
        tokens[token.tokenId] = token
        return token
    }

    fun consumeApprovalToken(
        tokenId: String,
        requestedAction: String,
        requiredRisk: RiskLevel,
        nowMs: Long = System.currentTimeMillis()
    ): TokenValidationResult {
        if (EmergencySwitchManager.isEmergencyActive) {
            return TokenValidationResult(false, "BLOCKED_BY_EMERGENCY_STOP: Emergency stop is active")
        }
        val token = tokens[tokenId]
            ?: return TokenValidationResult(false, "INVALID_TOKEN: Token not found")

        synchronized(token) {
            if (token.revoked) {
                return TokenValidationResult(false, "REVOKED_TOKEN: Token has been revoked")
            }
            if (token.consumed) {
                return TokenValidationResult(false, "REUSED_TOKEN: Token has already been consumed")
            }
            if (nowMs >= token.expiresAtMs) {
                return TokenValidationResult(false, "EXPIRED_TOKEN: Approval token has expired")
            }
            if (!token.action.equals(requestedAction.trim(), ignoreCase = false)) {
                return TokenValidationResult(false, "ACTION_MISMATCH: Token is not bound to this action")
            }
            if (token.riskLevel.ordinal < requiredRisk.ordinal) {
                return TokenValidationResult(false, "RISK_LEVEL_MISMATCH: Token risk level insufficient for requested action")
            }
            token.consumed = true
            return TokenValidationResult(true, "AUTHORIZED")
        }
    }

    fun revokeToken(tokenId: String): Boolean {
        val token = tokens[tokenId] ?: return false
        token.revoked = true
        return true
    }

    fun revokeAllTokens() {
        tokens.values.forEach { it.revoked = true }
    }

    fun clearExpiredTokens(nowMs: Long = System.currentTimeMillis()): Int {
        var purged = 0
        val iter = tokens.entries.iterator()
        while (iter.hasNext()) {
            val entry = iter.next()
            if (nowMs >= entry.value.expiresAtMs || entry.value.revoked) {
                iter.remove()
                purged++
            }
        }
        return purged
    }
}
