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

class AppState(context: Context) {

    val workspace = Workspace(File(context.filesDir, "workspace"))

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

    var expandedDirs by mutableStateOf(setOf<String>())
        private set

    var searchQuery by mutableStateOf("")

    var statusMessage by mutableStateOf("")

    private var untitledCounter by mutableStateOf(1)

    val activeDoc: OpenDocument?
        get() = if (activeIndex in openDocs.indices) openDocs[activeIndex] else null

    val windowTitle: String
        get() {
            val doc = activeDoc ?: return "Visual Studio Code"
            val marker = if (doc.dirty) " (working tree)" else ""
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

    fun newFile() {
        val name = "Untitled-" + untitledCounter + ".txt"
        untitledCounter++
        val file = workspace.createFile(workspace.root, name) ?: return
        open(file)
    }

    fun newFolder() {
        workspace.createDirectory(workspace.root, "New Folder")
    }

    fun deleteActive() {
        val doc = activeDoc ?: return
        val index = openDocs.indexOf(doc)
        if (workspace.delete(doc.file)) {
            close(index)
            statusMessage = "Deleted " + doc.file.name
        }
    }

    fun setView(view: ActivityView) {
        activeView = view
        sidebarVisible = true
    }

    fun toggleView(view: ActivityView) {
        if (activeView == view && sidebarVisible) {
            sidebarVisible = false
        } else {
            activeView = view
            sidebarVisible = true
        }
    }

    fun toggleSidebar() {
        sidebarVisible = !sidebarVisible
    }

    fun togglePanel() {
        panelVisible = !panelVisible
    }

    fun showPalette() {
        paletteVisible = true
    }

    fun hidePalette() {
        paletteVisible = false
    }

    fun toggleExpanded(directory: File) {
        val path = directory.absolutePath
        expandedDirs = if (expandedDirs.contains(path)) expandedDirs - path else expandedDirs + path
    }
}
