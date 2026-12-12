package dev.ylh.vscode.model

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.TextFieldValue
import java.io.File

class OpenDocument(val file: File) {

    val language: Language = Language.fromFileName(file.name)

    var value by mutableStateOf(TextFieldValue(readText()))
        private set

    private var savedText by mutableStateOf(readText())

    val text: String
        get() = value.text

    val dirty: Boolean
        get() = value.text != savedText

    fun update(newValue: TextFieldValue) {
        value = newValue
    }

    fun refreshFromDisk() {
        val content = readText()
        value = TextFieldValue(content)
        savedText = content
    }

    fun save(): Boolean {
        return runCatching {
            file.parentFile?.mkdirs()
            file.writeText(value.text)
            savedText = value.text
            true
        }.getOrDefault(false)
    }

    private fun readText(): String = runCatching { file.readText() }.getOrDefault("")
}
