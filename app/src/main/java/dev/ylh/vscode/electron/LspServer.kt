package dev.ylh.vscode.electron

import dev.ylh.vscode.model.Diagnostics
import dev.ylh.vscode.model.DiagnosticSeverity
import dev.ylh.vscode.model.Language
import dev.ylh.vscode.model.Symbols
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class LspServer(private val root: File) {

    companion object {
        private val SEMANTIC_TYPES = JSONArray()
            .put("keyword")
            .put("string")
            .put("number")
            .put("comment")
            .put("function")
            .put("variable")
            .put("type")
            .put("class")
            .put("operator")
    }


    private class Document(var text: String, var version: Int, val languageId: String)

    private val documents = ConcurrentHashMap<String, Document>()

    fun handle(message: String): String? {
        val request = runCatching { JSONObject(message) }.getOrNull() ?: return null
        val id = request.opt("id")
        val method = request.optString("method")
        if (method.isEmpty()) {
            return null
        }
        val params = request.optJSONObject("params") ?: JSONObject()
        return runCatching {
            when (method) {
                "initialize" -> reply(id, initialize())
                "textDocument/didOpen" -> {
                    openDocument(params)
                    null
                }
                "textDocument/didChange" -> {
                    changeDocument(params)
                    null
                }
                "textDocument/didClose" -> {
                    closeDocument(params)
                    null
                }
                "textDocument/didSave", "initialized", "exit", "shutdown", "$/cancelRequest" -> null
                "textDocument/completion" -> reply(id, completion(params))
                "textDocument/hover" -> reply(id, hover(params))
                "textDocument/documentSymbol" -> reply(id, documentSymbols(params))
                "textDocument/definition" -> reply(id, definition(params))
                "textDocument/references" -> reply(id, references(params))
                "textDocument/formatting" -> reply(id, JSONArray())
                "textDocument/rename" -> reply(id, rename(params))
                "textDocument/diagnostic" -> reply(id, pullDiagnostics(params))
                "workspace/symbol" -> reply(id, workspaceSymbols(params))
                "textDocument/documentHighlight" -> reply(id, highlights(params))
                "textDocument/foldingRange" -> reply(id, foldingRanges(params))
                "textDocument/signatureHelp" -> reply(id, signatureHelp(params))
                "textDocument/semanticTokens/full" -> reply(id, semanticTokens(params))
                "completionItem/resolve" -> reply(id, resolveCompletion(params))
                else -> null
            }
        }.getOrElse { failure(id, it.message ?: "lsp failure") }
    }

    private fun initialize(): JSONObject {
        val capabilities = JSONObject()
            .put("textDocumentSync", 2)
            .put(
                "completionProvider",
                JSONObject()
                    .put("triggerCharacters", JSONArray().put(".").put(":").put("("))
                    .put("resolveProvider", true)
            )
            .put("hoverProvider", true)
            .put("documentSymbolProvider", true)
            .put("definitionProvider", true)
            .put("referencesProvider", true)
            .put("documentFormattingProvider", true)
            .put("renameProvider", JSONObject().put("prepareProvider", true))
            .put("documentHighlightProvider", true)
            .put("foldingRangeProvider", true)
            .put("signatureHelpProvider", JSONObject().put("triggerCharacters", JSONArray().put("(").put(",")))
            .put(
                "semanticTokensProvider",
                JSONObject()
                    .put("legend", JSONObject().put("tokenTypes", SEMANTIC_TYPES).put("tokenModifiers", JSONArray()))
                    .put("full", true)
            )
            .put(
                "diagnosticProvider",
                JSONObject().put("interFileDependencies", false).put("workspaceDiagnostics", false)
            )
        return JSONObject()
            .put("capabilities", capabilities)
            .put("serverInfo", JSONObject().put("name", "android-lsp").put("version", "1.0.0"))
    }

    private fun openDocument(params: JSONObject) {
        val item = params.optJSONObject("textDocument") ?: return
        val uri = item.optString("uri")
        val text = item.optString("text")
        documents[uri] = Document(text, item.optInt("version", 0), item.optString("languageId"))
    }

    private fun changeDocument(params: JSONObject) {
        val item = params.optJSONObject("textDocument") ?: return
        val uri = item.optString("uri")
        val document = documents[uri] ?: return
        val changes = params.optJSONArray("contentChanges") ?: return
        for (index in 0 until changes.length()) {
            val change = changes.optJSONObject(index) ?: continue
            if (change.has("range")) {
                val range = change.optJSONObject("range") ?: continue
                val start = offsetOf(document.text, range.optJSONObject("start"))
                val end = offsetOf(document.text, range.optJSONObject("end"))
                document.text = document.text.substring(0, start) + change.optString("text") + document.text.substring(end)
            } else {
                document.text = change.optString("text")
            }
        }
        document.version = item.optInt("version", document.version)
    }

    private fun closeDocument(params: JSONObject) {
        val uri = params.optJSONObject("textDocument")?.optString("uri") ?: return
        documents.remove(uri)
    }

    private fun completion(params: JSONObject): JSONObject {
        val uri = params.optJSONObject("textDocument")?.optString("uri") ?: ""
        val text = textOf(uri)
        val language = languageOf(uri)
        val items = JSONArray()
        val seen = LinkedHashSet<String>()
        for (keyword in keywordsOf(language)) {
            if (seen.add(keyword)) {
                items.put(
                    JSONObject()
                        .put("label", keyword)
                        .put("kind", 14)
                        .put("detail", "keyword")
                        .put("insertText", keyword)
                )
            }
        }
        for (word in wordsOf(text)) {
            if (word.length > 2 && seen.add(word)) {
                items.put(JSONObject().put("label", word).put("kind", 6).put("detail", "word").put("insertText", word))
            }
            if (items.length() >= 250) {
                break
            }
        }
        return JSONObject().put("isIncomplete", false).put("items", items)
    }

    private fun hover(params: JSONObject): JSONObject? {
        val position = params.optJSONObject("position") ?: return null
        val uri = params.optJSONObject("textDocument")?.optString("uri") ?: return null
        val text = textOf(uri)
        val word = wordAt(text, position.optInt("line"), position.optInt("character")) ?: return null
        val language = languageOf(uri)
        val keyword = keywordsOf(language).firstOrNull { it == word }
        val value = if (keyword != null) {
            "**" + word + "**\n\n" + documentation(word)
        } else {
            "**" + word + "**\n\n" + occurrences(text, word) + " occurrence(s) in this document."
        }
        return JSONObject().put(
            "contents",
            JSONObject().put("kind", "markdown").put("value", value)
        )
    }

    private fun documentSymbols(params: JSONObject): JSONArray {
        val uri = params.optJSONObject("textDocument")?.optString("uri") ?: return JSONArray()
        val text = textOf(uri)
        val result = JSONArray()
        for (symbol in Symbols.extract(text, languageOf(uri))) {
            val line = symbol.line - 1
            val range = JSONObject()
                .put("start", JSONObject().put("line", line).put("character", 0))
                .put("end", JSONObject().put("line", line).put("character", symbol.name.length))
            result.put(
                JSONObject()
                    .put("name", symbol.name)
                    .put("kind", symbolKind(symbol.kind))
                    .put("range", range)
                    .put("selectionRange", range)
            )
        }
        return result
    }

    private fun definition(params: JSONObject): JSONArray {
        val position = params.optJSONObject("position") ?: return JSONArray()
        val uri = params.optJSONObject("textDocument")?.optString("uri") ?: return JSONArray()
        val text = textOf(uri)
        val word = wordAt(text, position.optInt("line"), position.optInt("character")) ?: return JSONArray()
        val lines = text.split('\n')
        for (index in lines.indices) {
            val line = lines[index]
            val column = line.indexOf(word)
            if (column >= 0 && isDeclaration(line, word)) {
                return JSONArray().put(
                    JSONObject()
                        .put("uri", uri)
                        .put(
                            "range",
                            JSONObject()
                                .put("start", JSONObject().put("line", index).put("character", column))
                                .put("end", JSONObject().put("line", index).put("character", column + word.length))
                        )
                )
            }
        }
        return JSONArray()
    }

    private fun references(params: JSONObject): JSONArray {
        val position = params.optJSONObject("position") ?: return JSONArray()
        val uri = params.optJSONObject("textDocument")?.optString("uri") ?: return JSONArray()
        val text = textOf(uri)
        val word = wordAt(text, position.optInt("line"), position.optInt("character")) ?: return JSONArray()
        val result = JSONArray()
        val lines = text.split('\n')
        for (index in lines.indices) {
            var column = lines[index].indexOf(word)
            while (column >= 0) {
                result.put(
                    JSONObject()
                        .put("uri", uri)
                        .put(
                            "range",
                            JSONObject()
                                .put("start", JSONObject().put("line", index).put("character", column))
                                .put("end", JSONObject().put("line", index).put("character", column + word.length))
                        )
                )
                column = lines[index].indexOf(word, column + word.length)
            }
        }
        return result
    }

    private fun rename(params: JSONObject): JSONObject? {
        val position = params.optJSONObject("position") ?: return null
        val uri = params.optJSONObject("textDocument")?.optString("uri") ?: return null
        val newName = params.optString("newName")
        val text = textOf(uri)
        val word = wordAt(text, position.optInt("line"), position.optInt("character")) ?: return null
        val edits = JSONArray()
        val lines = text.split('\n')
        for (index in lines.indices) {
            var column = lines[index].indexOf(word)
            while (column >= 0) {
                edits.put(
                    JSONObject()
                        .put(
                            "range",
                            JSONObject()
                                .put("start", JSONObject().put("line", index).put("character", column))
                                .put("end", JSONObject().put("line", index).put("character", column + word.length))
                        )
                        .put("newText", newName)
                )
                column = lines[index].indexOf(word, column + word.length)
            }
        }
        val changes = JSONObject().put(uri, edits)
        return JSONObject().put("changes", changes)
    }

    private fun pullDiagnostics(params: JSONObject): JSONObject {
        val uri = params.optJSONObject("textDocument")?.optString("uri") ?: return JSONObject().put("kind", "full").put("items", JSONArray())
        val text = textOf(uri)
        val items = JSONArray()
        for (diagnostic in Diagnostics.analyze(text)) {
            val line = (diagnostic.line - 1).coerceAtLeast(0)
            val column = (diagnostic.column - 1).coerceAtLeast(0)
            items.put(
                JSONObject()
                    .put(
                        "range",
                        JSONObject()
                            .put("start", JSONObject().put("line", line).put("character", column))
                            .put("end", JSONObject().put("line", line).put("character", column + 1))
                    )
                    .put("severity", if (diagnostic.severity == DiagnosticSeverity.ERROR) 1 else 2)
                    .put("source", "android-lsp")
                    .put("message", diagnostic.message)
            )
        }
        return JSONObject().put("kind", "full").put("items", items)
    }

    private fun workspaceSymbols(params: JSONObject): JSONArray {
        val query = params.optString("query")
        val result = JSONArray()
        val files = ArrayList<File>()
        collect(root, files)
        for (file in files) {
            if (file.length() > 256_000L) {
                continue
            }
            val text = runCatching { file.readText() }.getOrNull() ?: continue
            val language = Language.fromFileName(file.name)
            for (symbol in Symbols.extract(text, language)) {
                if (query.isNotEmpty() && !symbol.name.contains(query, ignoreCase = true)) {
                    continue
                }
                result.put(
                    JSONObject()
                        .put("name", symbol.name)
                        .put("kind", symbolKind(symbol.kind))
                        .put(
                            "location",
                            JSONObject()
                                .put("uri", "android:/" + relative(file))
                                .put(
                                    "range",
                                    JSONObject()
                                        .put("start", JSONObject().put("line", symbol.line - 1).put("character", 0))
                                        .put("end", JSONObject().put("line", symbol.line - 1).put("character", symbol.name.length))
                                )
                        )
                )
                if (result.length() >= 200) {
                    return result
                }
            }
        }
        return result
    }

    private fun highlights(params: JSONObject): JSONArray {
        val position = params.optJSONObject("position") ?: return JSONArray()
        val uri = params.optJSONObject("textDocument")?.optString("uri") ?: return JSONArray()
        val text = textOf(uri)
        val word = wordAt(text, position.optInt("line"), position.optInt("character")) ?: return JSONArray()
        val result = JSONArray()
        val lines = text.split('\n')
        for (index in lines.indices) {
            var column = lines[index].indexOf(word)
            while (column >= 0) {
                result.put(
                    JSONObject()
                        .put(
                            "range",
                            JSONObject()
                                .put("start", JSONObject().put("line", index).put("character", column))
                                .put("end", JSONObject().put("line", index).put("character", column + word.length))
                        )
                        .put("kind", 1)
                )
                column = lines[index].indexOf(word, column + word.length)
            }
        }
        return result
    }

    private fun foldingRanges(params: JSONObject): JSONArray {
        val uri = params.optJSONObject("textDocument")?.optString("uri") ?: return JSONArray()
        val text = textOf(uri)
        val result = JSONArray()
        val stack = ArrayDeque<Int>()
        var line = 0
        for (character in text) {
            when (character) {
                '{' -> stack.addLast(line)
                '\n' -> line++
                '}' -> if (stack.isNotEmpty()) {
                    val start = stack.removeLast()
                    if (line > start) {
                        result.put(JSONObject().put("startLine", start).put("endLine", line))
                    }
                }
            }
        }
        return result
    }

    private fun signatureHelp(params: JSONObject): JSONObject? {
        val position = params.optJSONObject("position") ?: return null
        val uri = params.optJSONObject("textDocument")?.optString("uri") ?: return null
        val text = textOf(uri)
        val offset = offsetOf(text, position)
        var depth = 0
        var index = offset - 1
        var open = -1
        while (index >= 0) {
            val character = text[index]
            if (character == ')') {
                depth++
            }
            if (character == '(') {
                if (depth == 0) {
                    open = index
                    break
                }
                depth--
            }
            index--
        }
        if (open < 0) {
            return null
        }
        var start = open
        while (start > 0 && (text[start - 1].isLetterOrDigit() || text[start - 1] == '_')) {
            start--
        }
        val name = text.substring(start, open)
        if (name.isEmpty()) {
            return null
        }
        for (lineText in text.split('\n')) {
            if (!lineText.contains(name + "(")) {
                continue
            }
            val signature = lineText.trim()
            val parametersText = signature.substringAfter('(', "").substringBeforeLast(')', "")
            val parameters = JSONArray()
            if (parametersText.isNotBlank()) {
                for (parameter in parametersText.split(',')) {
                    parameters.put(JSONObject().put("label", parameter.trim()))
                }
            }
            return JSONObject()
                .put("signatures", JSONArray().put(JSONObject().put("label", signature).put("parameters", parameters)))
                .put("activeSignature", 0)
                .put("activeParameter", activeParameter(text, open, offset).coerceAtMost((parameters.length() - 1).coerceAtLeast(0)))
        }
        return null
    }

    private fun activeParameter(text: String, open: Int, offset: Int): Int {
        var depth = 0
        var count = 0
        var index = open + 1
        while (index < offset && index < text.length) {
            when (text[index]) {
                '(' -> depth++
                ')' -> depth--
                ',' -> if (depth == 0) count++
            }
            index++
        }
        return count
    }

    private fun semanticTokens(params: JSONObject): JSONObject {
        val uri = params.optJSONObject("textDocument")?.optString("uri") ?: return JSONObject().put("data", JSONArray())
        val text = textOf(uri)
        val language = languageOf(uri)
        val keywords = keywordsOf(language)
        val data = JSONArray()
        var line = 0
        var column = 0
        var index = 0
        var lastLine = 0
        var lastColumn = 0
        while (index < text.length) {
            val character = text[index]
            if (character == '\n') {
                line++
                column = 0
                index++
                continue
            }
            if (character == '/' && index + 1 < text.length && text[index + 1] == '/') {
                var end = index
                while (end < text.length && text[end] != '\n') {
                    end++
                }
                emitToken(data, index, end, 3, line, column, lastLine, lastColumn)
                lastLine = line
                lastColumn = column
                column += end - index
                index = end
                continue
            }
            if (character == '"' || character == '\'') {
                var end = index + 1
                while (end < text.length) {
                    if (text[end] == '\\') {
                        end += 2
                        continue
                    }
                    if (text[end] == character) {
                        end++
                        break
                    }
                    if (text[end] == '\n') {
                        break
                    }
                    end++
                }
                emitToken(data, index, end, 1, line, column, lastLine, lastColumn)
                lastLine = line
                lastColumn = column
                column += end - index
                index = end
                continue
            }
            if (character.isDigit()) {
                var end = index
                while (end < text.length && (text[end].isLetterOrDigit() || text[end] == '.' || text[end] == '_')) {
                    end++
                }
                emitToken(data, index, end, 2, line, column, lastLine, lastColumn)
                lastLine = line
                lastColumn = column
                column += end - index
                index = end
                continue
            }
            if (character.isLetter() || character == '_') {
                var end = index
                while (end < text.length && (text[end].isLetterOrDigit() || text[end] == '_')) {
                    end++
                }
                val word = text.substring(index, end)
                val type = when {
                    keywords.contains(word) -> 0
                    word.first().isUpperCase() -> 7
                    end < text.length && text[end] == '(' -> 4
                    else -> 5
                }
                emitToken(data, index, end, type, line, column, lastLine, lastColumn)
                lastLine = line
                lastColumn = column
                column += end - index
                index = end
                continue
            }
            column++
            index++
        }
        return JSONObject().put("data", data)
    }

    private fun emitToken(
        data: JSONArray,
        start: Int,
        end: Int,
        type: Int,
        line: Int,
        column: Int,
        lastLine: Int,
        lastColumn: Int
    ) {
        val length = end - start
        if (length <= 0) {
            return
        }
        val deltaLine = line - lastLine
        val deltaColumn = if (deltaLine == 0) column - lastColumn else column
        data.put(deltaLine)
        data.put(deltaColumn)
        data.put(length)
        data.put(type)
        data.put(0)
    }

    private fun resolveCompletion(item: JSONObject): JSONObject {
        val label = item.optString("label")
        item.put("documentation", JSONObject().put("kind", "markdown").put("value", documentation(label)))
        return item
    }

    private fun textOf(uri: String): String {
        documents[uri]?.let { return it.text }
        val file = fileOf(uri) ?: return ""
        return runCatching { file.readText() }.getOrDefault("")
    }

    private fun languageOf(uri: String): Language {
        documents[uri]?.let { document ->
            val fromId = Language.entries.firstOrNull { it.displayName.equals(document.languageId, ignoreCase = true) }
            if (fromId != null) {
                return fromId
            }
        }
        val file = fileOf(uri)
        return Language.fromFileName(file?.name ?: uri)
    }

    private fun fileOf(uri: String): File? {
        val path = uri.substringAfter("android:", "").trimStart('/')
        val file = File(root, path).canonicalFile
        if (!file.absolutePath.startsWith(root.canonicalFile.absolutePath)) {
            return null
        }
        return file
    }

    private fun relative(file: File): String {
        return file.absolutePath.removePrefix(root.canonicalFile.absolutePath).trimStart('/')
    }

    private fun collect(directory: File, out: MutableList<File>) {
        val children = directory.listFiles() ?: return
        for (child in children) {
            if (child.name == ".git") {
                continue
            }
            if (child.isDirectory) {
                collect(child, out)
            } else if (out.size < 500) {
                out.add(child)
            }
        }
    }

    private fun offsetOf(text: String, position: JSONObject?): Int {
        if (position == null) {
            return text.length
        }
        val line = position.optInt("line")
        val character = position.optInt("character")
        var offset = 0
        var current = 0
        while (current < line && offset < text.length) {
            val next = text.indexOf('\n', offset)
            if (next < 0) {
                return text.length
            }
            offset = next + 1
            current++
        }
        return (offset + character).coerceIn(0, text.length)
    }

    private fun wordAt(text: String, line: Int, character: Int): String? {
        val lines = text.split('\n')
        if (line !in lines.indices) {
            return null
        }
        val content = lines[line]
        val index = character.coerceIn(0, content.length)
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

    private fun occurrences(text: String, word: String): Int {
        var count = 0
        var index = text.indexOf(word)
        while (index >= 0) {
            count++
            index = text.indexOf(word, index + word.length)
        }
        return count
    }

    private fun isDeclaration(line: String, word: String): Boolean {
        val marker = line.indexOf(word)
        if (marker < 0) {
            return false
        }
        val prefixes = listOf("fun ", "class ", "object ", "interface ", "def ", "function ", "val ", "var ", "const ", "let ")
        val before = line.substring(0, marker)
        return prefixes.any { before.trimEnd().endsWith(it.trimEnd()) }
    }

    private fun documentation(word: String): String {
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
            Language.MARKDOWN -> listOf("#", "##", "###", "**", "- ", "1. ")
            Language.HTML, Language.XML -> listOf("div", "span", "class", "id", "href", "src")
            Language.CSS -> listOf("color", "background", "margin", "padding", "display", "flex", "border")
            Language.SHELL -> listOf("if", "then", "else", "fi", "for", "do", "done", "while", "case", "echo", "export")
            else -> listOf("if", "else", "for", "while", "return")
        }
    }

    private fun symbolKind(kind: String): Int {
        return when (kind) {
            "Function" -> 12
            "Class" -> 5
            "Interface" -> 11
            "Object" -> 19
            "Struct" -> 23
            "Enum" -> 13
            "Variable" -> 14
            else -> 0
        }
    }

    private fun reply(id: Any?, result: Any?): String? {
        if (id == null || result == null) {
            return null
        }
        return JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", id)
            .put("result", result)
            .toString()
    }

    private fun failure(id: Any?, message: String): String? {
        if (id == null) {
            return null
        }
        return JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", id)
            .put("error", JSONObject().put("code", -32603).put("message", message))
            .toString()
    }
}
