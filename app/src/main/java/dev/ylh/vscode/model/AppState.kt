package dev.ylh.vscode.model

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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

    fun persist() {
        settings.persistence()
    }
}
