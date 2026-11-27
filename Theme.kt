package com.jsjai.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * JSJ AI V121 — THEME V21 "SOVEREIGN BLUE" DESIGN SYSTEM
 * Deep navy background with electric blue primary glow, cyan secondary glow,
 * subtle purple highlights, glassmorphism cards, and thin luminous borders.
 */

// Core Canvas & Surfaces (Deep Navy / Near-Black)
val SovereignBackground = Color(0xFF030712)
val SovereignDeepNavy = Color(0xFF060D24)
val SovereignSurface = Color(0xFF0A1332)
val SovereignSurfaceGlass = Color(0xCC0A1538)
val SovereignSurfaceElevated = Color(0xFF0E1B48)

// Primary Electric Blue & Glows
val SovereignPrimaryBlue = Color(0xFF2563EB)
val SovereignElectricBlue = Color(0xFF3B82F6)
val SovereignElectricBlueBright = Color(0xFF60A5FA)

// Secondary Cyan & Holographic Highlights
val SovereignCyan = Color(0xFF00E5FF)
val SovereignCyanGlow = Color(0xFF06B6D4)
val SovereignCyanSoft = Color(0xFF22D3EE)

// Subtle Purple Highlights
val SovereignPurple = Color(0xFF8B5CF6)
val SovereignPurpleMuted = Color(0x338B5CF6)

// Functional Status Colors
val SovereignSuccess = Color(0xFF10B981)
val SovereignWarning = Color(0xFFF59E0B)
val SovereignEmergencyRed = Color(0xFFEF4444)
val SovereignEmergencyRedDark = Color(0xFFDC2626)

// Typography & Neutrals
val SovereignTextPrimary = Color(0xFFF8FAFC)
val SovereignTextSecondary = Color(0xFF94A3B8)
val SovereignTextMuted = Color(0xFF64748B)

// Thin Luminous Borders
val SovereignBorderSubtle = Color(0x383B82F6)
val SovereignBorderCyan = Color(0x5900E5FF)
val SovereignBorderEmergency = Color(0x66EF4444)

// Legacy Aliases to prevent any regression in existing screens
val JarvisBackground = SovereignBackground
val JarvisSurface = SovereignSurface
val JarvisSurfaceVariant = SovereignSurfaceElevated
val JarvisCyan = SovereignCyan
val JarvisGold = SovereignWarning
val JarvisGreen = SovereignSuccess
val JarvisRed = SovereignEmergencyRed
val JarvisPurple = SovereignPurple
val JarvisTextPrimary = SovereignTextPrimary
val JarvisTextSecondary = SovereignTextSecondary
val JarvisBorder = SovereignBorderSubtle

private val SovereignDarkColorScheme = darkColorScheme(
    primary = SovereignElectricBlue,
    onPrimary = Color.White,
    secondary = SovereignCyan,
    onSecondary = Color.Black,
    tertiary = SovereignPurple,
    background = SovereignBackground,
    onBackground = SovereignTextPrimary,
    surface = SovereignSurface,
    onSurface = SovereignTextPrimary,
    surfaceVariant = SovereignSurfaceElevated,
    onSurfaceVariant = SovereignTextSecondary,
    error = SovereignEmergencyRed,
    onError = Color.White
)

@Composable
fun JSJTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SovereignDarkColorScheme,
        content = content
    )
}
