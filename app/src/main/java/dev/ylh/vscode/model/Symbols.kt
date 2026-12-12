package dev.ylh.vscode.model

data class CodeSymbol(val name: String, val kind: String, val line: Int, val offset: Int)

object Symbols {

    fun extract(text: String, language: Language): List<CodeSymbol> {
        val keywords = when (language) {
            Language.KOTLIN -> listOf("fun", "class", "object", "interface", "val", "var")
            Language.JAVA -> listOf("class", "interface", "enum")
            Language.JAVASCRIPT, Language.TYPESCRIPT -> listOf("function", "class", "const", "let", "interface")
            Language.PYTHON -> listOf("def", "class")
            Language.C, Language.CPP -> listOf("struct", "class", "enum")
            Language.SHELL -> listOf("function")
            else -> listOf("fun", "function", "def", "class", "interface", "object")
        }
        val lineStarts = ArrayList<Int>()
        lineStarts.add(0)
        for (index in text.indices) {
            if (text[index] == '\n') {
                lineStarts.add(index + 1)
            }
        }
        val results = ArrayList<CodeSymbol>()
        for (keyword in keywords) {
            val regex = Regex(keyword + " +([A-Za-z_][A-Za-z0-9_]*)")
            for (match in regex.findAll(text)) {
                if (results.size >= 200) {
                    break
                }
                val name = match.groupValues.getOrNull(1) ?: continue
                val offset = match.range.first
                results.add(CodeSymbol(name, kindOf(keyword), lineOf(lineStarts, offset), offset))
            }
        }
        return results.distinctBy { it.offset }.sortedBy { it.offset }
    }

    private fun kindOf(keyword: String): String {
        return when (keyword) {
            "fun", "function", "def" -> "Function"
            "class" -> "Class"
            "interface" -> "Interface"
            "object" -> "Object"
            "struct" -> "Struct"
            "enum" -> "Enum"
            "const", "val", "let", "var" -> "Variable"
            else -> "Symbol"
        }
    }

    private fun lineOf(starts: List<Int>, offset: Int): Int {
        var low = 0
        var high = starts.size - 1
        while (low <= high) {
            val middle = (low + high) / 2
            if (starts[middle] <= offset) {
                low = middle + 1
            } else {
                high = middle - 1
            }
        }
        return high + 1
    }
}
