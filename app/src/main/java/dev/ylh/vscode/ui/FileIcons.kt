package dev.ylh.vscode.ui

import androidx.compose.ui.graphics.Color

fun fileIconColor(name: String): Color {
    val extension = name.substringAfterLast('.', "").lowercase()
    return when (extension) {
        "kt", "kts" -> Color(0xFFB58CD9)
        "java" -> Color(0xFFE76F00)
        "js", "mjs", "cjs" -> Color(0xFFE9D44D)
        "ts", "tsx" -> Color(0xFF519ABA)
        "json" -> Color(0xFFE9D44D)
        "md", "markdown" -> Color(0xFF519ABA)
        "html", "htm" -> Color(0xFFE34C26)
        "css", "scss", "less" -> Color(0xFF519ABA)
        "xml", "svg" -> Color(0xFF8DC149)
        "py" -> Color(0xFF519ABA)
        "sh", "bash", "zsh" -> Color(0xFF8DC149)
        "c", "h", "cpp", "hpp", "cc" -> Color(0xFF6E9BD8)
        "png", "jpg", "jpeg", "webp", "gif" -> Color(0xFFA074C4)
        "yml", "yaml", "toml" -> Color(0xFF8DC149)
        else -> Color(0xFFC5C5C5)
    }
}
