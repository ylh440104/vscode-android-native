package dev.ylh.vscode.model

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import java.io.File

class OpenDocument(val file: File) {

    private val detectedLanguage: Language = Language.fromFileName(file.name)

    var languageOverride by mutableStateOf<Language?>(null)

    val language: Language
        get() = languageOverride ?: detectedLanguage

    var eol by mutableStateOf(if (rawText().contains("\r\n")) "\r\n" else "\n")

    var value by mutableStateOf(TextFieldValue(readText()))
        private set

    private var savedText by mutableStateOf(readText())

    val text: String
        get() = value.text

    val dirty: Boolean
        get() = value.text != savedText

    val lineCount: Int
        get() = if (text.isEmpty()) 1 else text.count { it == '\n' } + 1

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
            val content = if (eol == "\r\n") value.text.replace("\n", "\r\n") else value.text
            file.writeText(content)
            savedText = value.text
            true
        }.getOrDefault(false)
    }

    fun cursorPosition(): Pair<Int, Int> {
        val offset = value.selection.start.coerceIn(0, text.length)
        val before = text.substring(0, offset)
        val line = before.count { it == '\n' } + 1
        val column = offset - before.lastIndexOf('\n')
        return line to column
    }

    fun matchCount(query: String): Int {
        if (query.isEmpty()) {
            return 0
        }
        var count = 0
        var index = 0
        while (true) {
            val found = text.indexOf(query, index, ignoreCase = true)
            if (found < 0) {
                break
            }
            count++
            index = found + query.length
        }
        return count
    }

    fun replaceAll(query: String, replacement: String): Int {
        if (query.isEmpty()) {
            return 0
        }
        val source = value.text
        val builder = StringBuilder()
        var index = 0
        var count = 0
        while (true) {
            val found = source.indexOf(query, index, ignoreCase = true)
            if (found < 0) {
                break
            }
            builder.append(source, index, found)
            builder.append(replacement)
            index = found + query.length
            count++
        }
        builder.append(source, index, source.length)
        if (count > 0) {
            val caret = TextRange(builder.length.coerceAtMost(source.length))
            value = TextFieldValue(builder.toString(), caret)
        }
        return count
    }

    fun replaceNext(query: String, replacement: String): Boolean {
        if (query.isEmpty()) {
            return false
        }
        val source = value.text
        val start = value.selection.end.coerceIn(0, source.length)
        var found = source.indexOf(query, start, ignoreCase = true)
        if (found < 0) {
            found = source.indexOf(query, 0, ignoreCase = true)
        }
        if (found < 0) {
            return false
        }
        val updated = source.substring(0, found) + replacement + source.substring(found + query.length)
        value = TextFieldValue(updated, TextRange(found + replacement.length))
        return true
    }

    private fun rawText(): String = runCatching { file.readText() }.getOrDefault("")

    private fun readText(): String = rawText().replace("\r\n", "\n")
}
