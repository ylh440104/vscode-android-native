package dev.ylh.vscode.model

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class AppSettings(private val preferences: SharedPreferences) {

    var fontSize by mutableStateOf(preferences.getInt("fontSize", 13))
        private set

    var tabSize by mutableStateOf(preferences.getInt("tabSize", 4))
        private set

    var wordWrap by mutableStateOf(preferences.getBoolean("wordWrap", false))
        private set

    var minimap by mutableStateOf(preferences.getBoolean("minimap", true))
        private set

    var lineNumbers by mutableStateOf(preferences.getBoolean("lineNumbers", true))
        private set

    var autoSave by mutableStateOf(preferences.getBoolean("autoSave", false))
        private set

    var bracketPairColorization by mutableStateOf(preferences.getBoolean("bracketPairColorization", true))
        private set

    var breadcrumbs by mutableStateOf(preferences.getBoolean("breadcrumbs", true))
        private set

    fun updateFontSize(value: Int) {
        fontSize = value.coerceIn(9, 24)
        persistence()
    }

    fun updateTabSize(value: Int) {
        tabSize = value
        persistence()
    }

    fun updateWordWrap(value: Boolean) {
        wordWrap = value
        persistence()
    }

    fun updateMinimap(value: Boolean) {
        minimap = value
        persistence()
    }

    fun updateLineNumbers(value: Boolean) {
        lineNumbers = value
        persistence()
    }

    fun updateAutoSave(value: Boolean) {
        autoSave = value
        persistence()
    }

    fun updateBracketPairColorization(value: Boolean) {
        bracketPairColorization = value
        persistence()
    }

    fun updateBreadcrumbs(value: Boolean) {
        breadcrumbs = value
        persistence()
    }

    fun persistence() {
        preferences.edit()
            .putInt("fontSize", fontSize)
            .putInt("tabSize", tabSize)
            .putBoolean("wordWrap", wordWrap)
            .putBoolean("minimap", minimap)
            .putBoolean("lineNumbers", lineNumbers)
            .putBoolean("autoSave", autoSave)
            .putBoolean("bracketPairColorization", bracketPairColorization)
            .putBoolean("breadcrumbs", breadcrumbs)
            .apply()
    }
}
