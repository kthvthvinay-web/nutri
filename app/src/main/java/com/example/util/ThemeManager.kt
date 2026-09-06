package com.example.util

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class ThemeManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("theme_prefs", Context.MODE_PRIVATE)

    var isDarkModeEnabled by mutableStateOf(prefs.getBoolean("dark_mode_enabled", false))
        private set

    private val _isDarkMode = MutableStateFlow(isDarkModeEnabled)
    val isDarkMode: StateFlow<Boolean> = _isDarkMode

    fun setDarkMode(enabled: Boolean) {
        prefs.edit().putBoolean("dark_mode_enabled", enabled).apply()
        isDarkModeEnabled = enabled
        _isDarkMode.value = enabled
        globalIsDark = enabled
    }

    fun toggleDarkMode() {
        setDarkMode(!isDarkModeEnabled)
    }

    companion object {
        var globalIsDark: Boolean = false
    }

    init {
        globalIsDark = isDarkModeEnabled
    }
}

val LocalThemeManager = compositionLocalOf<ThemeManager> {
    error("ThemeManager not provided")
}
