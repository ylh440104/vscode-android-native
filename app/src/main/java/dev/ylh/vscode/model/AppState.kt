package dev.ylh.vscode.model

import android.content.Context
import android.content.Intent
import dev.ylh.vscode.electron.ElectronActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import dev.ylh.vscode.theme.VsTheme
import dev.ylh.vscode.theme.applyTheme
import java.io.File

enum class ActivityView(val title: String) {
    EXPLORER("Explorer"),
    SEARCH("Search"),
    SOURCE_CONTROL("Source Control"),
    RUN("Run and Debug"),
    EXTENSIONS("Extensions")
}

enum class PanelTab(val title: String) {
    PROBLEMS("Problems"),
    OUTPUT("Output"),
    DEBUG_CONSOLE("Debug Console"),
    TERMINAL("Terminal")
}

data class InputRequest(
    val title: String,
    val message: String,
    val initial: String,
    val onConfirm: (String) -> Unit
)

data class ConfirmRequest(
    val title: String,
    val message: String,
    val onConfirm: () -> Unit
)

class AppState(context: Context) {

    private val preferences = context.getSharedPreferences("vscode-android", Context.MODE_PRIVATE)

    private val filesDir: File = context.filesDir

    val settings = AppSettings(preferences)

    val workspace = Workspace(File(filesDir, "workspace"))

    val terminal = TerminalSession()

    val git = GitRepo(File(filesDir, "workspace"))

    val extensions = ExtensionsController(File(filesDir, "extensions"))

    val openDocs = mutableStateListOf<OpenDocument>()

    var activeIndex by mutableStateOf(-1)
        private set

    var activeView by mutableStateOf(ActivityView.EXPLORER)
        private set

    var sidebarVisible by mutableStateOf(true)
        private set

    var paletteVisible by mutableStateOf(false)
        private set

    var panelVisible by mutableStateOf(false)
        private set

    var panelTab by mutableStateOf(PanelTab.TERMINAL)
        private set

    var expandedDirs by mutableStateOf(setOf<String>())
        private set

    var searchQuery by mutableStateOf("")

    var searchReplace by mutableStateOf("")

    var searchUseRegex by mutableStateOf(false)

    var findVisible by mutableStateOf(false)

    var findQuery by mutableStateOf("")

    var findReplaceQuery by mutableStateOf("")

    fun openFind() {
        findVisible = true
    }

    var statusMessage by mutableStateOf("")

    var settingsVisible by mutableStateOf(false)

    var aboutVisible by mutableStateOf(false)

    var inputDialog by mutableStateOf<InputRequest?>(null)

    var confirmDialog by mutableStateOf<ConfirmRequest?>(null)

    var contextMenuFile by mutableStateOf<File?>(null)

    var zenMode by mutableStateOf(false)
        private set

    var quickPick by mutableStateOf<QuickPickData?>(null)
        private set

    var theme by mutableStateOf(VsTheme.DARK_MODERN)
        private set

    private var untitledCounter by mutableStateOf(1)

    val activeDoc: OpenDocument?
        get() = if (activeIndex in openDocs.indices) openDocs[activeIndex] else null

    val windowTitle: String
        get() {
            val doc = activeDoc ?: return "Visual Studio Code"
            val marker = if (doc.dirty) " ●" else ""
            return doc.file.name + marker + " - " + workspace.root.name + " - Visual Studio Code"
        }

    init {
        val savedTheme = VsTheme.entries.firstOrNull { it.key == settings.themeKey } ?: VsTheme.DARK_MODERN
        theme = savedTheme
        applyTheme(savedTheme)
        workspace.ensureSeed()
        open(File(workspace.root, "README.md"))
    }

    fun open(file: File) {
        if (file.isDirectory) {
            toggleExpanded(file)
            return
        }
        val existing = openDocs.indexOfFirst { it.file.absolutePath == file.absolutePath }
        if (existing >= 0) {
            activeIndex = existing
            return
        }
        openDocs.add(OpenDocument(file))
        activeIndex = openDocs.lastIndex
        settingsVisible = false
    }

    fun select(index: Int) {
        if (index in openDocs.indices) {
            activeIndex = index
        }
    }

    fun close(index: Int) {
        if (index !in openDocs.indices) {
            return
        }
        openDocs.removeAt(index)
        activeIndex = when {
            openDocs.isEmpty() -> -1
            activeIndex > index -> activeIndex - 1
            activeIndex >= openDocs.size -> openDocs.lastIndex
            else -> activeIndex
        }
    }

    fun closeAll() {
        openDocs.clear()
        activeIndex = -1
    }

    fun closeOthers() {
        val current = activeDoc ?: return
        val index = openDocs.indexOf(current)
        if (index < 0) {
            return
        }
        openDocs.clear()
        openDocs.add(current)
        activeIndex = 0
    }

    fun saveActive(): String {
        val doc = activeDoc ?: return "No active editor"
        return if (doc.save()) "Saved " + doc.file.name else "Failed to save " + doc.file.name
    }

    fun saveAll(): String {
        var count = 0
        openDocs.forEach { doc ->
            if (doc.dirty && doc.save()) {
                count++
            }
        }
        return "Saved " + count + " file(s)"
    }

    fun newFile(parent: File) {
        val name = "Untitled-" + untitledCounter + ".txt"
        untitledCounter++
        val file = workspace.createFile(parent, name) ?: return
        open(file)
    }

    fun newFolder(parent: File) {
        inputDialog = InputRequest("New Folder", "Folder name", "New Folder") { name ->
            if (name.isNotBlank()) {
                workspace.createDirectory(parent, name.trim())
            }
        }
    }

    fun newFileDialog(parent: File) {
        inputDialog = InputRequest("New File", "File name", "untitled.txt") { name ->
            if (name.isNotBlank()) {
                val file = workspace.createFile(parent, name.trim())
                if (file != null) {
                    open(file)
                }
            }
        }
    }

    fun renameDialog(file: File) {
        inputDialog = InputRequest("Rename", "New name", file.name) { name ->
            val renamed = workspace.rename(file, name.trim())
            if (renamed != null) {
                val doc = openDocs.firstOrNull { it.file.absolutePath == file.absolutePath }
                if (doc != null) {
                    close(openDocs.indexOf(doc))
                    open(renamed)
                }
            }
        }
    }

    fun deleteDialog(file: File) {
        confirmDialog = ConfirmRequest("Delete", "Are you sure you want to delete " + file.name + "?") {
            val doc = openDocs.firstOrNull { it.file.absolutePath == file.absolutePath }
            if (doc != null) {
                close(openDocs.indexOf(doc))
            }
            workspace.delete(file)
        }
    }

    fun deleteActive() {
        val doc = activeDoc ?: return
        deleteDialog(doc.file)
    }

    fun toggleView(view: ActivityView) {
        if (activeView == view && sidebarVisible) {
            sidebarVisible = false
        } else {
            activeView = view
            sidebarVisible = true
        }
        settingsVisible = false
    }

    fun setView(view: ActivityView) {
        activeView = view
        sidebarVisible = true
        settingsVisible = false
    }

    fun toggleSidebar() {
        sidebarVisible = !sidebarVisible
    }

    fun togglePanel() {
        panelVisible = !panelVisible
    }

    fun showPanel(tab: PanelTab) {
        panelTab = tab
        panelVisible = true
    }

    fun showPalette() {
        paletteVisible = true
    }

    fun hidePalette() {
        paletteVisible = false
    }

    fun openSettings() {
        settingsVisible = true
        paletteVisible = false
    }

    fun toggleExpanded(directory: File) {
        val path = directory.absolutePath
        expandedDirs = if (expandedDirs.contains(path)) expandedDirs - path else expandedDirs + path
    }

    fun setLanguage(language: Language) {
        activeDoc?.languageOverride = language
        statusMessage = "Language mode: " + language.displayName
    }

    fun replaceAllInWorkspace() {
        val query = searchQuery
        if (query.isEmpty()) {
            return
        }
        var files = 0
        var total = 0
        searchHits().map { it.file }.distinct().forEach { file ->
            val text = runCatching { file.readText() }.getOrNull() ?: return@forEach
            val builder = StringBuilder()
            var index = 0
            var count = 0
            while (true) {
                val found = text.indexOf(query, index, ignoreCase = true)
                if (found < 0) {
                    break
                }
                builder.append(text, index, found)
                builder.append(searchReplace)
                index = found + query.length
                count++
            }
            builder.append(text, index, text.length)
            if (count > 0) {
                runCatching { file.writeText(builder.toString()) }
                files++
                total += count
                openDocs.firstOrNull { it.file.absolutePath == file.absolutePath }?.refreshFromDisk()
            }
        }
        workspace.refresh()
        statusMessage = "Replaced " + total + " occurrence(s) in " + files + " file(s)"
    }

    fun searchHits(): List<SearchHit> = workspace.search(searchQuery)


    fun toggleZen() {
        zenMode = !zenMode
    }

    fun showQuickPick(data: QuickPickData) {
        quickPick = data
        paletteVisible = false
    }

    fun hideQuickPick() {
        quickPick = null
    }

    fun pickTheme() {
        showQuickPick(
            QuickPickData(
                "Select Color Theme",
                VsTheme.entries.map { option ->
                    QuickPickItem(option.label, if (option == theme) "current" else "") {
                        theme = option
                        settings.updateTheme(option.key)
                        applyTheme(option)
                        statusMessage = "Color theme: " + option.label
                    }
                }
            )
        )
    }

    fun pickIndentation() {
        showQuickPick(
            QuickPickData(
                "Select Indentation",
                listOf(2, 4, 8).map { size ->
                    QuickPickItem(size.toString() + " spaces", if (settings.tabSize == size) "current" else "") {
                        settings.updateTabSize(size)
                        statusMessage = "Indentation: " + size + " spaces"
                    }
                }
            )
        )
    }

    fun pickEndOfLine() {
        val doc = activeDoc ?: return
        showQuickPick(
            QuickPickData(
                "Select End of Line Sequence",
                listOf("LF" to "\n", "CRLF" to "\r\n").map { pair ->
                    QuickPickItem(pair.first, if (doc.eol == pair.second) "current" else "") {
                        doc.eol = pair.second
                        statusMessage = "End of line sequence: " + pair.first
                    }
                }
            )
        )
    }

    fun pickEncoding() {
        showQuickPick(
            QuickPickData(
                "Select File Encoding",
                listOf(
                    QuickPickItem("UTF-8", "current") { statusMessage = "Encoding: UTF-8" },
                    QuickPickItem("UTF-16 LE", "") { statusMessage = "UTF-16 is not supported yet" },
                    QuickPickItem("UTF-16 BE", "") { statusMessage = "UTF-16 is not supported yet" },
                    QuickPickItem("GBK", "") { statusMessage = "GBK is not supported yet" }
                )
            )
        )
    }

    fun pickLanguage() {
        val doc = activeDoc ?: return
        showQuickPick(
            QuickPickData(
                "Select Language Mode",
                Language.entries.map { language ->
                    QuickPickItem(language.displayName, if (doc.language == language) "current" else "") {
                        doc.languageOverride = language
                        statusMessage = "Language mode: " + language.displayName
                    }
                }
            )
        )
    }

    fun goToLine() {
        val doc = activeDoc ?: return
        inputDialog = InputRequest("Go to Line/Column", "Type a line number between 1 and " + doc.lineCount, "1") { value ->
            val parts = value.split(":")
            val line = parts.getOrNull(0)?.trim()?.toIntOrNull()
            if (line != null) {
                val column = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 1
                val content = doc.value.text
                var offset = 0
                var current = 1
                while (current < line && offset < content.length) {
                    val next = content.indexOf('\n', offset)
                    if (next < 0) {
                        break
                    }
                    offset = next + 1
                    current++
                }
                val lineEnd = content.indexOf('\n', offset).let { if (it < 0) content.length else it }
                val target = (offset + column - 1).coerceIn(offset, lineEnd)
                doc.update(doc.value.copy(selection = TextRange(target)))
            }
        }
    }

    fun goToSymbol() {
        val doc = activeDoc ?: return
        val symbols = Symbols.extract(doc.text, doc.language)
        if (symbols.isEmpty()) {
            statusMessage = "No symbols found in this file"
            return
        }
        showQuickPick(
            QuickPickData(
                "Go to Symbol in Editor",
                symbols.map { symbol ->
                    QuickPickItem(symbol.name, symbol.kind + "  " + symbol.line) {
                        doc.update(doc.value.copy(selection = TextRange(symbol.offset.coerceIn(0, doc.text.length))))
                    }
                }
            )
        )
    }

    fun diagnostics(): List<Diagnostic> {
        val doc = activeDoc ?: return emptyList()
        return Diagnostics.analyze(doc.text)
    }

    fun openElectronShell(context: Context) {
        val intent = Intent(context, ElectronActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun persist() {
        settings.persistence()
    }
}

data class QuickPickItem(
    val label: String,
    val detail: String,
    val action: () -> Unit
)

data class QuickPickData(
    val title: String,
    val items: List<QuickPickItem>
)
