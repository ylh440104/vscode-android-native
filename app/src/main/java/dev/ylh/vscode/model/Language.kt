package dev.ylh.vscode.model

enum class Language(val displayName: String) {
    KOTLIN("Kotlin"),
    JAVA("Java"),
    JAVASCRIPT("JavaScript"),
    TYPESCRIPT("TypeScript"),
    PYTHON("Python"),
    JSON("JSON"),
    HTML("HTML"),
    XML("XML"),
    CSS("CSS"),
    MARKDOWN("Markdown"),
    C("C"),
    CPP("C++"),
    SHELL("Shell Script"),
    PLAIN("Plain Text");

    companion object {
        fun fromFileName(name: String): Language {
            val extension = name.substringAfterLast('.', "").lowercase()
            return when (extension) {
                "kt", "kts" -> KOTLIN
                "java" -> JAVA
                "js", "jsx", "mjs", "cjs" -> JAVASCRIPT
                "ts", "tsx" -> TYPESCRIPT
                "py", "pyw" -> PYTHON
                "json", "jsonc" -> JSON
                "html", "htm" -> HTML
                "xml", "svg", "xsd" -> XML
                "css", "scss", "less" -> CSS
                "md", "markdown" -> MARKDOWN
                "c", "h" -> C
                "cpp", "cc", "cxx", "hpp", "hxx" -> CPP
                "sh", "bash", "zsh" -> SHELL
                else -> PLAIN
            }
        }
    }
}
