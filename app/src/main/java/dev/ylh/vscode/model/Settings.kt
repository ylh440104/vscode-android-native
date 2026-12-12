package dev.ylh.vscode.model

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject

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

    var terminalFontSize by mutableStateOf(preferences.getInt("terminalFontSize", 12))
        private set

    var themeKey by mutableStateOf(preferences.getString("theme", "dark-modern") ?: "dark-modern")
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

    fun updateTheme(key: String) {
        themeKey = key
        persistence()
    }

    fun updateTerminalFontSize(value: Int) {
        terminalFontSize = value.coerceIn(9, 22)
        persistence()
    }

    fun reset() {
        fontSize = 13
        tabSize = 4
        wordWrap = false
        minimap = true
        lineNumbers = true
        autoSave = false
        bracketPairColorization = true
        breadcrumbs = true
        terminalFontSize = 12
        themeKey = "dark-modern"
        persistence()
    }

    fun toJson(): String {
        return JSONObject()
            .put("editor.fontSize", fontSize)
            .put("editor.tabSize", tabSize)
            .put("editor.wordWrap", if (wordWrap) "on" else "off")
            .put("editor.lineNumbers", if (lineNumbers) "on" else "off")
            .put("editor.minimap.enabled", minimap)
            .put("editor.bracketPairColorization.enabled", bracketPairColorization)
            .put("files.autoSave", if (autoSave) "afterDelay" else "off")
            .put("breadcrumbs.enabled", breadcrumbs)
            .put("terminal.fontSize", terminalFontSize)
            .put("workbench.colorTheme", themeKey)
            .toString(2)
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
            .putInt("terminalFontSize", terminalFontSize)
            .putString("theme", themeKey)
            .apply()
    }
}
