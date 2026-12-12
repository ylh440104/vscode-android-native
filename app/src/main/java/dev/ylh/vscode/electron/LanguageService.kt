package dev.ylh.vscode.electron

import dev.ylh.vscode.model.Diagnostics
import dev.ylh.vscode.model.DiagnosticSeverity
import dev.ylh.vscode.model.Language
import dev.ylh.vscode.model.Symbols
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class LanguageService(private val root: File) {

    fun complete(path: String, line: Int, column: Int): String {
        val file = resolve(path)
        val text = read(file)
        val language = Language.fromFileName(file.name)
        val keywords = keywordsOf(language)
        val words = wordsOf(text)
        val result = JSONArray()
        val seen = LinkedHashSet<String>()
        for (word in keywords) {
            if (seen.add(word)) {
                result.put(JSONObject().put("label", word).put("kind", 13).put("detail", "keyword"))
            }
        }
        for (word in words) {
            if (seen.add(word) && word.length > 2) {
                result.put(JSONObject().put("label", word).put("kind", 5).put("detail", "word"))
            }
            if (result.length() >= 250) {
                break
            }
        }
        return result.toString()
    }

    fun hover(path: String, line: Int, column: Int): String {
        val file = resolve(path)
        val text = read(file)
        val word = wordAt(text, line, column) ?: return "null"
        val language = Language.fromFileName(file.name)
        val keyword = keywordsOf(language).firstOrNull { it == word }
        val contents = when {
            keyword != null -> "**" + word + "**\n\n" + keywordDoc(word)
            else -> "**" + word + "**\n\nNo documentation available."
        }
        return JSONObject().put("contents", JSONArray().put(contents)).toString()
    }

    fun symbols(path: String): String {
        val file = resolve(path)
        val text = read(file)
        val language = Language.fromFileName(file.name)
        val result = JSONArray()
        Symbols.extract(text, language).forEach { symbol ->
            result.put(
                JSONObject()
                    .put("name", symbol.name)
                    .put("kind", symbolKind(symbol.kind))
                    .put("line", symbol.line)
                    .put("offset", symbol.offset)
            )
        }
        return result.toString()
    }

    fun diagnostics(path: String): String {
        val file = resolve(path)
        val text = read(file)
        val result = JSONArray()
        Diagnostics.analyze(text).forEach { diagnostic ->
            result.put(
                JSONObject()
                    .put("line", diagnostic.line - 1)
                    .put("column", diagnostic.column - 1)
                    .put("message", diagnostic.message)
                    .put("severity", if (diagnostic.severity == DiagnosticSeverity.ERROR) 0 else 1)
            )
        }
        return result.toString()
    }

    private fun symbolKind(kind: String): Int {
        return when (kind) {
            "Function" -> 11
            "Class" -> 4
            "Interface" -> 10
            "Object" -> 19
            "Struct" -> 22
            "Enum" -> 12
            "Variable" -> 13
            else -> 0
        }
    }

    private fun keywordDoc(word: String): String {
        return when (word) {
            "fun", "function", "def" -> "Declares a function."
            "class" -> "Declares a class."
            "interface" -> "Declares an interface."
            "val", "const" -> "Declares an immutable value."
            "var", "let" -> "Declares a mutable binding."
            "if" -> "Executes a block when the condition holds."
            "else" -> "Runs when the previous condition does not hold."
            "for" -> "Iterates over a range or collection."
            "while" -> "Repeats while the condition is true."
            "return" -> "Returns a value from the current function."
            "import" -> "Imports declarations from another module."
            else -> "Language keyword."
        }
    }

    private fun wordAt(text: String, line: Int, column: Int): String? {
        val lines = text.split('\n')
        if (line !in lines.indices) {
            return null
        }
        val content = lines[line]
        val index = column.coerceIn(0, content.length)
        var start = index
        while (start > 0 && (content[start - 1].isLetterOrDigit() || content[start - 1] == '_')) {
            start--
        }
        var end = index
        while (end < content.length && (content[end].isLetterOrDigit() || content[end] == '_')) {
            end++
        }
        return if (end > start) content.substring(start, end) else null
    }

    private fun wordsOf(text: String): List<String> {
        val result = ArrayList<String>()
        val builder = StringBuilder()
        for (character in text) {
            if (character.isLetterOrDigit() || character == '_') {
                builder.append(character)
            } else if (builder.isNotEmpty()) {
                result.add(builder.toString())
                builder.setLength(0)
            }
        }
        if (builder.isNotEmpty()) {
            result.add(builder.toString())
        }
        return result
    }

    private fun keywordsOf(language: Language): List<String> {
        return when (language) {
            Language.KOTLIN -> listOf(
                "fun", "val", "var", "class", "object", "interface", "data", "sealed", "enum",
                "import", "package", "return", "if", "else", "when", "for", "while", "do", "try",
                "catch", "finally", "throw", "is", "as", "in", "null", "true", "false", "override",
                "private", "public", "internal", "protected", "suspend", "inline", "companion"
            )
            Language.JAVA -> listOf(
                "class", "interface", "enum", "public", "private", "protected", "static", "final",
                "void", "int", "long", "double", "float", "boolean", "char", "String", "new",
                "return", "if", "else", "for", "while", "try", "catch", "finally", "throw",
                "import", "package", "extends", "implements", "this", "super", "null", "true", "false"
            )
            Language.JAVASCRIPT, Language.TYPESCRIPT -> listOf(
                "const", "let", "var", "function", "class", "interface", "export", "import", "from",
                "return", "if", "else", "for", "while", "do", "try", "catch", "finally", "throw",
                "new", "this", "async", "await", "typeof", "instanceof", "null", "undefined", "true", "false"
            )
            Language.PYTHON -> listOf(
                "def", "class", "import", "from", "as", "return", "if", "elif", "else", "for",
                "while", "try", "except", "finally", "raise", "with", "lambda", "pass", "None",
                "True", "False", "and", "or", "not", "in", "is", "global", "nonlocal", "yield"
            )
            Language.JSON -> listOf("true", "false", "null")
            Language.MARKDOWN -> listOf("#", "##", "###", "**", "- ", "1. ", "```")
            Language.HTML, Language.XML -> listOf("div", "span", "class", "id", "href", "src")
            Language.CSS -> listOf("color", "background", "margin", "padding", "display", "flex", "border")
            Language.SHELL -> listOf("if", "then", "else", "fi", "for", "do", "done", "while", "case", "echo", "export")
            else -> listOf("if", "else", "for", "while", "return")
        }
    }

    private fun resolve(path: String): File {
        val relative = path.trimStart('/')
        val candidate = File(root, relative).canonicalFile
        if (!candidate.absolutePath.startsWith(root.canonicalFile.absolutePath)) {
            throw IllegalArgumentException("path outside workspace")
        }
        return candidate
    }

    private fun read(file: File): String {
        if (file.length() > 512_000L) {
            return ""
        }
        return runCatching { file.readText() }.getOrDefault("")
    }
}
