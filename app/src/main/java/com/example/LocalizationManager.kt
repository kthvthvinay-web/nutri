package com.example

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class LocalizationManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("localization_prefs", Context.MODE_PRIVATE)
    
    var currentLanguageCode by mutableStateOf(prefs.getString("selected_language", "en") ?: "en")
        private set

    private val _currentLanguage = MutableStateFlow(currentLanguageCode)
    val currentLanguage: StateFlow<String> = _currentLanguage

    private val _isLanguageSet = MutableStateFlow(prefs.getBoolean("is_language_set", false))
    val isLanguageSet: StateFlow<Boolean> = _isLanguageSet

    companion object {
        var globalLanguageCode: String = "en"
            private set
    }

    init {
        globalLanguageCode = currentLanguageCode
    }

    fun setLanguage(languageCode: String) {
        prefs.edit()
            .putString("selected_language", languageCode)
            .putBoolean("is_language_set", true)
            .apply()
        currentLanguageCode = languageCode
        globalLanguageCode = languageCode
        _currentLanguage.value = languageCode
        _isLanguageSet.value = true
    }

    fun translate(text: String): String {
        return AppTranslations.translate(text, currentLanguageCode)
    }

    fun resetLanguageSelection() {
        prefs.edit()
            .remove("is_language_set")
            .remove("selected_language")
            .apply()
        _isLanguageSet.value = false
    }
}
