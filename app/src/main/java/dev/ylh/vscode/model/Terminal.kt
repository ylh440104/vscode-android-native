package dev.ylh.vscode.model

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class TerminalLineKind {
    INPUT,
    OUTPUT,
    SYSTEM
}

data class TerminalLine(val text: String, val kind: TerminalLineKind)

class TerminalSession {

    val lines = mutableStateListOf(
        TerminalLine("Welcome to the integrated terminal", TerminalLineKind.SYSTEM),
        TerminalLine("Shell: /system/bin/sh   User: app   Home: app private storage", TerminalLineKind.SYSTEM)
    )

    var running by mutableStateOf(false)
        private set

    var history = mutableStateListOf<String>()

    fun clear() {
        lines.clear()
    }

    suspend fun run(command: String, cwd: File) {
        val trimmed = command.trim()
        if (trimmed.isEmpty() || running) {
            return
        }
        lines.add(TerminalLine("\$ " + trimmed, TerminalLineKind.INPUT))
        history.add(trimmed)
        running = true
        val output = withContext(Dispatchers.IO) {
            runCatching {
                val process = ProcessBuilder("/system/bin/sh", "-c", trimmed)
                    .directory(cwd)
                    .redirectErrorStream(true)
                    .start()
                val text = process.inputStream.bufferedReader().use { it.readText() }
                process.waitFor()
                text
            }.getOrElse { "sh: " + (it.message ?: "command failed") }
        }
        if (output.isNotEmpty()) {
            output.trimEnd('\n').split('\n').forEach { line ->
                lines.add(TerminalLine(line, TerminalLineKind.OUTPUT))
            }
        }
        running = false
        while (lines.size > 600) {
            lines.removeAt(0)
        }
    }
}
