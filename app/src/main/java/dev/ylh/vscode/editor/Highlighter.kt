package dev.ylh.vscode.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import dev.ylh.vscode.model.Language
import dev.ylh.vscode.theme.VsSyntax

class HighlightTransformation(
    private val language: Language,
    private val query: String = "",
    private val colorizeBrackets: Boolean = true
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val started = System.currentTimeMillis()
        val base = Highlighter.highlight(text.text, language, colorizeBrackets)
        val elapsed = System.currentTimeMillis() - started
        if (elapsed > 40) {
            android.util.Log.w("VSCodePerf", "highlight " + text.text.length + " chars in " + elapsed + "ms")
        }
        if (query.isEmpty()) {
            return TransformedText(base, OffsetMapping.Identity)
        }
        val builder = AnnotatedString.Builder(base)
        var index = text.text.indexOf(query, 0, ignoreCase = true)
        while (index >= 0) {
            builder.addStyle(
                SpanStyle(background = Color(0xFF515C6A)),
                index,
                (index + query.length).coerceAtMost(text.text.length)
            )
            index = text.text.indexOf(query, index + query.length, ignoreCase = true)
        }
        return TransformedText(builder.toAnnotatedString(), OffsetMapping.Identity)
    }
}

object Highlighter {

    private data class Mark(val start: Int, val end: Int, val style: SpanStyle)

    private val keywordStyle: SpanStyle
        get() = SpanStyle(color = VsSyntax.keyword)
    private val controlStyle: SpanStyle
        get() = SpanStyle(color = VsSyntax.control)
    private val typeStyle: SpanStyle
        get() = SpanStyle(color = VsSyntax.type)
    private val stringStyle: SpanStyle
        get() = SpanStyle(color = VsSyntax.string)
    private val numberStyle: SpanStyle
        get() = SpanStyle(color = VsSyntax.number)
    private val commentStyle: SpanStyle
        get() = SpanStyle(color = VsSyntax.comment)
    private val functionStyle: SpanStyle
        get() = SpanStyle(color = VsSyntax.function)
    private val constantStyle: SpanStyle
        get() = SpanStyle(color = VsSyntax.constant)
    private val variableStyle: SpanStyle
        get() = SpanStyle(color = VsSyntax.variable)
    private val propertyStyle: SpanStyle
        get() = SpanStyle(color = VsSyntax.variable)
    private val tagStyle: SpanStyle
        get() = SpanStyle(color = VsSyntax.tag)
    private val attributeStyle: SpanStyle
        get() = SpanStyle(color = VsSyntax.attribute)
    private val boldStyle: SpanStyle
        get() = SpanStyle(fontWeight = FontWeight.Bold)
    private val headingStyle: SpanStyle
        get() = SpanStyle(color = VsSyntax.heading, fontWeight = FontWeight.Bold)
    private val linkStyle: SpanStyle
        get() = SpanStyle(color = VsSyntax.link)
    private val markerStyle: SpanStyle
        get() = SpanStyle(color = VsSyntax.marker)

    private val bracketColors = listOf(
        Color(0xFFFFD700),
        Color(0xFFDA70D6),
        Color(0xFF179FFF)
    )

    private val controlWords = setOf(
        "if", "else", "when", "for", "while", "do", "try", "catch", "finally", "return",
        "break", "continue", "throw", "switch", "case", "default", "yield", "await", "elif",
        "except", "raise", "with", "assert", "match", "guard"
    )

    private val kotlinKeywords = setOf(
        "as", "break", "class", "continue", "do", "else", "false", "for", "fun", "if", "in",
        "interface", "is", "null", "object", "package", "return", "super", "this", "throw",
        "true", "try", "typealias", "val", "var", "when", "while", "by", "constructor",
        "delegate", "dynamic", "field", "file", "get", "import", "init", "param", "property",
        "receiver", "set", "setparam", "where", "actual", "abstract", "annotation", "companion",
        "const", "crossinline", "data", "enum", "expect", "external", "final", "infix", "inline",
        "inner", "internal", "lateinit", "noinline", "open", "operator", "out", "override",
        "private", "protected", "public", "reified", "sealed", "suspend", "tailrec", "vararg", "it"
    )

    private val kotlinTypes = setOf(
        "Int", "Long", "Short", "Byte", "Double", "Float", "Boolean", "Char", "String", "Unit",
        "Any", "Nothing", "List", "Map", "Set", "MutableList", "MutableMap", "MutableSet",
        "Array", "IntArray", "LongArray", "BooleanArray", "CharArray", "Pair", "Triple",
        "Sequence", "Throwable", "Exception", "Comparable", "Iterable", "Collection", "Regex"
    )

    private val javaKeywords = setOf(
        "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const",
        "continue", "default", "do", "double", "else", "enum", "extends", "final", "finally", "float",
        "for", "goto", "if", "implements", "import", "instanceof", "int", "interface", "long",
        "native", "new", "package", "private", "protected", "public", "return", "short", "static",
        "strictfp", "super", "switch", "synchronized", "this", "throw", "throws", "transient", "try",
        "void", "volatile", "while", "true", "false", "null", "var", "record", "sealed", "permits", "yield"
    )

    private val javaTypes = setOf(
        "String", "Integer", "Long", "Double", "Float", "Boolean", "Character", "Byte", "Short",
        "Object", "List", "ArrayList", "Map", "HashMap", "Set", "HashSet", "Optional", "Stream",
        "Collectors", "Thread", "Runnable", "Exception", "RuntimeException", "Override", "Deprecated"
    )

    private val scriptKeywords = setOf(
        "break", "case", "catch", "class", "const", "continue", "debugger", "default", "delete", "do",
        "else", "export", "extends", "finally", "for", "function", "if", "import", "in", "instanceof",
        "let", "new", "of", "return", "super", "switch", "this", "throw", "try", "typeof", "var",
        "void", "while", "with", "yield", "async", "await", "static", "get", "set", "from", "as",
        "true", "false", "null", "undefined"
    )

    private val scriptTypes = setOf(
        "Array", "Object", "String", "Number", "Boolean", "Promise", "Map", "Set", "Error", "Date",
        "JSON", "Math", "console", "require", "module", "exports", "process", "Symbol", "RegExp",
        "document", "window", "request", "response"
    )

    private val pythonKeywords = setOf(
        "and", "as", "assert", "async", "await", "break", "class", "continue", "def", "del", "elif",
        "else", "except", "finally", "for", "from", "global", "if", "import", "in", "is", "lambda",
        "nonlocal", "not", "or", "pass", "raise", "return", "try", "while", "with", "yield",
        "True", "False", "None", "self", "cls"
    )

    private val cKeywords = setOf(
        "auto", "break", "case", "char", "const", "continue", "default", "do", "double", "else",
        "enum", "extern", "float", "for", "goto", "if", "inline", "int", "long", "register",
        "restrict", "return", "short", "signed", "sizeof", "static", "struct", "switch", "typedef",
        "union", "unsigned", "void", "volatile", "while", "class", "public", "private", "protected",
        "virtual", "new", "delete", "namespace", "using", "template", "typename", "this", "nullptr",
        "true", "false", "try", "catch", "throw", "constexpr", "friend", "operator", "override",
        "include", "define", "ifdef", "ifndef", "endif", "pragma"
    )

    private val cTypes = setOf(
        "size_t", "int8_t", "int16_t", "int32_t", "int64_t", "uint8_t", "uint16_t", "uint32_t",
        "uint64_t", "string", "vector", "map", "set", "std", "cout", "cin", "endl", "NULL"
    )

    private val shellKeywords = setOf(
        "if", "then", "else", "elif", "fi", "for", "while", "do", "done", "case", "esac",
        "function", "in", "export", "local", "return", "echo", "cd", "exit", "source", "alias",
        "read", "printf", "test", "set", "unset", "eval", "exec"
    )

    fun highlight(code: String, language: Language, colorizeBrackets: Boolean = true): AnnotatedString {
        if (code.isEmpty()) {
            return AnnotatedString("")
        }
        val marks = when (language) {
            Language.MARKDOWN -> markdown(code)
            Language.HTML, Language.XML -> markup(code)
            Language.JSON -> json(code)
            Language.CSS -> css(code)
            else -> source(code, language)
        }
        val builder = AnnotatedString.Builder(code)
        for (mark in marks) {
            if (mark.end > mark.start) {
                builder.addStyle(mark.style, mark.start, mark.end.coerceAtMost(code.length))
            }
        }
        if (colorizeBrackets) {
            var level = 0
            for (index in code.indices) {
                val color = when (code[index]) {
                    '(', '[', '{' -> {
                        val picked = bracketColors[level % bracketColors.size]
                        level++
                        picked
                    }
                    ')', ']', '}' -> {
                        level = (level - 1).coerceAtLeast(0)
                        bracketColors[level % bracketColors.size]
                    }
                    else -> null
                }
                if (color != null) {
                    builder.addStyle(SpanStyle(color = color), index, index + 1)
                }
            }
        }
        return builder.toAnnotatedString()
    }

    private fun source(src: String, language: Language): List<Mark> {
        val out = ArrayList<Mark>()
        val keywords = when (language) {
            Language.KOTLIN -> kotlinKeywords
            Language.JAVA -> javaKeywords
            Language.JAVASCRIPT, Language.TYPESCRIPT -> scriptKeywords
            Language.PYTHON -> pythonKeywords
            Language.C, Language.CPP -> cKeywords
            Language.SHELL -> shellKeywords
            else -> emptySet()
        }
        val types = when (language) {
            Language.KOTLIN -> kotlinTypes
            Language.JAVA -> javaTypes
            Language.JAVASCRIPT, Language.TYPESCRIPT -> scriptTypes
            Language.C, Language.CPP -> cTypes
            else -> emptySet()
        }
        val hashComments = language == Language.PYTHON || language == Language.SHELL
        val blockComments = language != Language.PYTHON && language != Language.SHELL
        val backtickStrings = language == Language.JAVASCRIPT || language == Language.TYPESCRIPT
        val n = src.length
        var i = 0
        while (i < n) {
            val c = src[i]
            if (c == '\n' || c == ' ' || c == '\t' || c == '\r') {
                i++
                continue
            }
            if (c == '/' && i + 1 < n && src[i + 1] == '/') {
                var j = i
                while (j < n && src[j] != '\n') {
                    j++
                }
                out.add(Mark(i, j, commentStyle))
                i = j
                continue
            }
            if (hashComments && c == '#') {
                var j = i
                while (j < n && src[j] != '\n') {
                    j++
                }
                out.add(Mark(i, j, commentStyle))
                i = j
                continue
            }
            if (blockComments && c == '/' && i + 1 < n && src[i + 1] == '*') {
                var j = i + 2
                while (j + 1 < n && !(src[j] == '*' && src[j + 1] == '/')) {
                    j++
                }
                val end = (j + 2).coerceAtMost(n)
                out.add(Mark(i, end, commentStyle))
                i = end
                continue
            }
            if (c == '"' || c == '\'' || (backtickStrings && c == '`')) {
                val end = scanString(src, i)
                out.add(Mark(i, end, stringStyle))
                i = end
                continue
            }
            if (c.isDigit()) {
                var j = i
                while (j < n && (src[j].isLetterOrDigit() || src[j] == '.' || src[j] == '_')) {
                    j++
                }
                out.add(Mark(i, j, numberStyle))
                i = j
                continue
            }
            if (c == '@' && i + 1 < n && (src[i + 1].isLetter() || src[i + 1] == '_')) {
                var j = i + 1
                while (j < n && (src[j].isLetterOrDigit() || src[j] == '_')) {
                    j++
                }
                out.add(Mark(i, j, functionStyle))
                i = j
                continue
            }
            if (c.isLetter() || c == '_') {
                var j = i
                while (j < n && (src[j].isLetterOrDigit() || src[j] == '_')) {
                    j++
                }
                val word = src.substring(i, j)
                var k = j
                while (k < n && (src[k] == ' ' || src[k] == '\t')) {
                    k++
                }
                val isCall = k < n && src[k] == '('
                val style = when {
                    keywords.contains(word) -> if (controlWords.contains(word)) controlStyle else keywordStyle
                    types.contains(word) -> typeStyle
                    isCall -> functionStyle
                    word.first().isUpperCase() -> typeStyle
                    else -> null
                }
                if (style != null) {
                    out.add(Mark(i, j, style))
                }
                i = j
                continue
            }
            i++
        }
        return out
    }

    private fun json(src: String): List<Mark> {
        val out = ArrayList<Mark>()
        val n = src.length
        var i = 0
        while (i < n) {
            val c = src[i]
            if (c == '"') {
                val end = scanString(src, i)
                var k = end
                while (k < n && (src[k] == ' ' || src[k] == '\t' || src[k] == '\n' || src[k] == '\r')) {
                    k++
                }
                val isKey = k < n && src[k] == ':'
                out.add(Mark(i, end, if (isKey) propertyStyle else stringStyle))
                i = end
                continue
            }
            if (c == '-' || c.isDigit()) {
                var j = i + 1
                while (j < n && (src[j].isLetterOrDigit() || src[j] == '.' || src[j] == 'e' || src[j] == 'E' || src[j] == '+' || src[j] == '-')) {
                    j++
                }
                out.add(Mark(i, j, numberStyle))
                i = j
                continue
            }
            if (c == 't' || c == 'f' || c == 'n') {
                var j = i
                while (j < n && src[j].isLetter()) {
                    j++
                }
                val word = src.substring(i, j)
                if (word == "true" || word == "false" || word == "null") {
                    out.add(Mark(i, j, keywordStyle))
                }
                i = j
                continue
            }
            i++
        }
        return out
    }

    private fun markup(src: String): List<Mark> {
        val out = ArrayList<Mark>()
        val n = src.length
        var i = 0
        while (i < n) {
            if (src.startsWith("<!--", i)) {
                val close = src.indexOf("-->", i)
                val end = if (close < 0) n else close + 3
                out.add(Mark(i, end, commentStyle))
                i = end
                continue
            }
            if (src[i] == '<') {
                var j = i + 1
                while (j < n && (src[j].isLetterOrDigit() || src[j] == '/' || src[j] == '!' || src[j] == '?')) {
                    j++
                }
                out.add(Mark(i, j, tagStyle))
                i = j
                while (i < n && src[i] != '>') {
                    if (src[i] == '"' || src[i] == '\'') {
                        val end = scanString(src, i)
                        out.add(Mark(i, end, stringStyle))
                        i = end
                        continue
                    }
                    if (src[i].isLetter() || src[i] == '-') {
                        var k = i
                        while (k < n && (src[k].isLetterOrDigit() || src[k] == '-' || src[k] == ':' || src[k] == '_')) {
                            k++
                        }
                        out.add(Mark(i, k, attributeStyle))
                        i = k
                        continue
                    }
                    i++
                }
                if (i < n && src[i] == '>') {
                    out.add(Mark(i, i + 1, tagStyle))
                    i++
                }
                continue
            }
            i++
        }
        return out
    }

    private fun css(src: String): List<Mark> {
        val out = ArrayList<Mark>()
        val n = src.length
        var i = 0
        while (i < n) {
            val c = src[i]
            if (c == '/' && i + 1 < n && src[i + 1] == '*') {
                var j = i + 2
                while (j + 1 < n && !(src[j] == '*' && src[j + 1] == '/')) {
                    j++
                }
                val end = (j + 2).coerceAtMost(n)
                out.add(Mark(i, end, commentStyle))
                i = end
                continue
            }
            if (c == '"' || c == '\'') {
                val end = scanString(src, i)
                out.add(Mark(i, end, stringStyle))
                i = end
                continue
            }
            if (c == '#') {
                var j = i + 1
                while (j < n && src[j].isLetterOrDigit()) {
                    j++
                }
                out.add(Mark(i, j, numberStyle))
                i = j
                continue
            }
            if (c == '-' || c == '.' || c == ':' || c.isLetter()) {
                var j = i
                while (j < n && (src[j].isLetterOrDigit() || src[j] == '-' || src[j] == '_')) {
                    j++
                }
                if (j == i) {
                    i++
                    continue
                }
                var k = j
                while (k < n && src[k] == ' ') {
                    k++
                }
                val style = when {
                    k < n && src[k] == ':' && i > 0 && src[i - 1] != '.' && j > i -> propertyStyle
                    else -> tagStyle
                }
                out.add(Mark(i, j, style))
                i = j
                continue
            }
            i++
        }
        return out
    }

    private fun markdown(src: String): List<Mark> {
        val out = ArrayList<Mark>()
        val n = src.length
        var lineStart = 0
        while (lineStart < n) {
            val lineEnd = src.indexOf('\n', lineStart).let { if (it < 0) n else it }
            val line = src.substring(lineStart, lineEnd)
            val content = line.trimStart()
            val indent = line.length - content.length
            when {
                content.startsWith("#") -> out.add(Mark(lineStart, lineEnd, headingStyle))
                content.startsWith("```") -> out.add(Mark(lineStart, lineEnd, commentStyle))
                content.startsWith("- ") || content.startsWith("* ") || content.startsWith("> ") ->
                    out.add(Mark(lineStart + indent, lineStart + indent + 1, markerStyle))
            }
            lineStart = lineEnd + 1
        }
        var i = 0
        while (i < n) {
            if (src.startsWith("**", i)) {
                val close = src.indexOf("**", i + 2)
                if (close > i) {
                    out.add(Mark(i, close + 2, boldStyle))
                    i = close + 2
                    continue
                }
            }
            if (src[i] == '`') {
                val close = src.indexOf('`', i + 1)
                if (close > i) {
                    out.add(Mark(i, close + 1, stringStyle))
                    i = close + 1
                    continue
                }
            }
            if (src[i] == '[') {
                val close = src.indexOf(']', i + 1)
                if (close > i && close + 1 < n && src[close + 1] == '(') {
                    val paren = src.indexOf(')', close + 2)
                    if (paren > close) {
                        out.add(Mark(i, paren + 1, linkStyle))
                        i = paren + 1
                        continue
                    }
                }
            }
            i++
        }
        return out
    }

    private fun scanString(src: String, start: Int): Int {
        val quote = src[start]
        var i = start + 1
        while (i < src.length) {
            val c = src[i]
            if (c == '\\') {
                i += 2
                continue
            }
            if (c == quote) {
                return i + 1
            }
            if (c == '\n' && quote != '`') {
                return i
            }
            i++
        }
        return src.length
    }
}
