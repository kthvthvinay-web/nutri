package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.util.LocalThemeManager

// Light theme is the default mode always. Dark theme is active ONLY when user enables dark mode manually.
val isDarkModeActive: Boolean
    @Composable
    get() = runCatching { LocalThemeManager.current.isDarkModeEnabled }.getOrDefault(false)

// Premium Health Theme Constants
val PrimaryBlue = Color(0xFF1E3A8A) // Deep Royal Blue
val PrimaryLight = Color(0xFFDBEAFE)
val AccentTeal = Color(0xFF0D9488) // Vibrant Teal Accent
val AccentTealLight = Color(0xFFCCFBF1)

// Dynamic Semantic Theme Palette based on User-Selected Theme
val Blue600 @Composable get() = if (isDarkModeActive) Color(0xFF60A5FA) else Color(0xFF1E3A8A)
val Blue500 @Composable get() = if (isDarkModeActive) Color(0xFF2DD4BF) else Color(0xFF0D9488)
val Blue100 @Composable get() = if (isDarkModeActive) Color(0xFF1E293B) else Color(0xFFDBEAFE)
val Blue50 @Composable get() = if (isDarkModeActive) Color(0xFF0F172A) else Color(0xFFEFF6FF)

val Slate900 @Composable get() = if (isDarkModeActive) Color(0xFFF8FAFC) else Color(0xFF0F172A)
val Slate800 @Composable get() = if (isDarkModeActive) Color(0xFFE2E8F0) else Color(0xFF1E293B)
val Slate700 @Composable get() = if (isDarkModeActive) Color(0xFFCBD5E1) else Color(0xFF334155)
val Slate600 @Composable get() = if (isDarkModeActive) Color(0xFF94A3B8) else Color(0xFF475569)
val Slate500 @Composable get() = if (isDarkModeActive) Color(0xFF64748B) else Color(0xFF64748B)
val Slate400 @Composable get() = if (isDarkModeActive) Color(0xFF475569) else Color(0xFF94A3B8)
val Slate300 @Composable get() = if (isDarkModeActive) Color(0xFF334155) else Color(0xFFCBD5E1)
val Slate200 @Composable get() = if (isDarkModeActive) Color(0xFF1E293B) else Color(0xFFE2E8F0)
val Slate100 @Composable get() = if (isDarkModeActive) Color(0xFF1E293B) else Color(0xFFF1F5F9)
val Slate50 @Composable get() = if (isDarkModeActive) Color(0xFF0F172A) else Color(0xFFF8FAFC)

val BackgroundSlate @Composable get() = if (isDarkModeActive) Color(0xFF0F172A) else Color.White

val GreenBorder @Composable get() = if (isDarkModeActive) Color(0xFF34D399) else Color(0xFF10B981)
val GreenText @Composable get() = if (isDarkModeActive) Color(0xFF6EE7B7) else Color(0xFF047857)
val GreenBg @Composable get() = if (isDarkModeActive) Color(0xFF064E3B).copy(alpha = 0.4f) else Color(0xFFECFDF5)

val YellowBorder @Composable get() = if (isDarkModeActive) Color(0xFFFBBF24) else Color(0xFFF59E0B)
val YellowText @Composable get() = if (isDarkModeActive) Color(0xFFFDE68A) else Color(0xFFB45309)
val YellowBg @Composable get() = if (isDarkModeActive) Color(0xFF78350F).copy(alpha = 0.35f) else Color(0xFFFEF3C7)

val RedBorder @Composable get() = if (isDarkModeActive) Color(0xFFF87171) else Color(0xFFEF4444)
val RedText @Composable get() = if (isDarkModeActive) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
val RedBg @Composable get() = if (isDarkModeActive) Color(0xFF7F1D1D).copy(alpha = 0.35f) else Color(0xFFFEF2F2)

val AppWhite @Composable get() = if (isDarkModeActive) Color(0xFF1E293B) else Color.White
val Blue800 @Composable get() = if (isDarkModeActive) Color(0xFF3B82F6) else Color(0xFF1E40AF)
val Blue700 @Composable get() = if (isDarkModeActive) Color(0xFF2563EB) else Color(0xFF1D4ED8)
val Blue300 @Composable get() = if (isDarkModeActive) Color(0xFF1E3A8A) else Color(0xFF93C5FD)
val Blue200 @Composable get() = if (isDarkModeActive) Color(0xFF172554) else Color(0xFFBFDBFE)

val Purple500 @Composable get() = if (isDarkModeActive) Color(0xFFA78BFA) else Color(0xFF8B5CF6)
val Purple600 @Composable get() = if (isDarkModeActive) Color(0xFF8B5CF6) else Color(0xFF7C3AED)
val Purple50 @Composable get() = if (isDarkModeActive) Color(0xFF3B0764).copy(alpha = 0.4f) else Color(0xFFF3E8FF)
