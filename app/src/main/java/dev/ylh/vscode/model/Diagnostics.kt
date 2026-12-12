package dev.ylh.vscode.model

enum class DiagnosticSeverity {
    ERROR,
    WARNING
}

data class Diagnostic(val line: Int, val column: Int, val message: String, val severity: DiagnosticSeverity)

object Diagnostics {

    private data class OpenBracket(val char: Char, val line: Int, val column: Int)

    fun analyze(text: String): List<Diagnostic> {
        val result = ArrayList<Diagnostic>()
        val stack = ArrayList<OpenBracket>()
        var line = 1
        var column = 1
        var index = 0
        val length = text.length
        while (index < length && result.size < 100) {
            val c = text[index]
            if (c == '\n') {
                line++
                column = 1
                index++
                continue
            }
            if (c == '/' && index + 1 < length && text[index + 1] == '/') {
                while (index < length && text[index] != '\n') {
                    index++
                }
                continue
            }
            if (c == '/' && index + 1 < length && text[index + 1] == '*') {
                index += 2
                while (index + 1 < length && !(text[index] == '*' && text[index + 1] == '/')) {
                    if (text[index] == '\n') {
                        line++
                        column = 1
                    }
                    index++
                }
                index += 2
                continue
            }
            if (c == '"' || c == '\'') {
                val quote = c
                index++
                while (index < length) {
                    if (text[index] == '\\') {
                        index += 2
                        continue
                    }
                    if (text[index] == quote) {
                        index++
                        break
                    }
                    if (text[index] == '\n') {
                        break
                    }
                    index++
                }
                continue
            }
            when (c) {
                '(', '[', '{' -> stack.add(OpenBracket(c, line, column))
                ')', ']', '}' -> {
                    val expected = when (c) {
                        ')' -> '('
                        ']' -> '['
                        else -> '{'
                    }
                    if (stack.isEmpty() || stack[stack.size - 1].char != expected) {
                        result.add(Diagnostic(line, column, "Unmatched '" + c + "'", DiagnosticSeverity.ERROR))
                    } else {
                        stack.removeAt(stack.size - 1)
                    }
                }
            }
            index++
            column++
        }
        for (open in stack) {
            if (result.size >= 100) {
                break
            }
            result.add(Diagnostic(open.line, open.column, "Unclosed '" + open.char + "'", DiagnosticSeverity.ERROR))
        }
        return result.sortedBy { it.line * 10000 + it.column }
    }
}
