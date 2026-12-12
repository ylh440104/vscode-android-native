package dev.ylh.vscode.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ylh.vscode.model.ActivityView
import dev.ylh.vscode.model.AppState
import dev.ylh.vscode.model.Language
import dev.ylh.vscode.model.TreeRow
import dev.ylh.vscode.theme.VsColors
import dev.ylh.vscode.theme.VsDimens
import java.io.File

@Composable
fun SideBar(state: AppState, modifier: Modifier) {
    Column(modifier = modifier.background(VsColors.sideBarBackground)) {
        when (state.activeView) {
            ActivityView.EXPLORER -> ExplorerPane(state)
            ActivityView.SEARCH -> SearchPane(state)
            ActivityView.SOURCE_CONTROL -> SourceControlPane(state)
            ActivityView.RUN -> RunPane(state)
            ActivityView.EXTENSIONS -> ExtensionsPane(state)
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    onNewFile: (() -> Unit)? = null,
    onNewFolder: (() -> Unit)? = null,
    onRefresh: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(35.dp).padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title.uppercase(), color = VsColors.foreground, fontSize = 11.sp, letterSpacing = 1.sp)
        Spacer(modifier = Modifier.weight(1f))
        if (onNewFile != null) {
            HeaderButton(Icons.Filled.Add, "New File", onNewFile)
        }
        if (onNewFolder != null) {
            HeaderButton(Icons.Filled.CreateNewFolder, "New Folder", onNewFolder)
        }
        if (onRefresh != null) {
            HeaderButton(Icons.Filled.Refresh, "Refresh", onRefresh)
        }
    }
}

@Composable
private fun HeaderButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(24.dp).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = VsColors.foreground,
            modifier = Modifier.size(15.dp)
        )
    }
}

@Composable
private fun ExplorerPane(state: AppState) {
    Column(modifier = Modifier.fillMaxSize()) {
        SectionHeader(
            title = "Explorer",
            onNewFile = { state.newFileDialog(state.workspace.root) },
            onNewFolder = { state.newFolder(state.workspace.root) },
            onRefresh = {
                state.workspace.refresh()
                state.statusMessage = "Explorer refreshed"
            }
        )
        Text(
            text = state.workspace.root.name.uppercase(),
            color = VsColors.foreground,
            fontSize = 11.sp,
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 6.dp, bottom = 4.dp)
        )
        val rows = remember(state.expandedDirs, state.workspace.revision) { buildRows(state) }
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
            items(rows.size) { index ->
                FileRow(state, rows[index])
            }
        }
    }
}

private fun buildRows(state: AppState): List<TreeRow> {
    val rows = ArrayList<TreeRow>()
    fun collect(directory: File, depth: Int) {
        for (child in state.workspace.childrenOf(directory)) {
            rows.add(TreeRow(child, depth))
            if (child.isDirectory && state.expandedDirs.contains(child.absolutePath)) {
                collect(child, depth + 1)
            }
        }
    }
    collect(state.workspace.root, 0)
    return rows
}

@Composable
private fun FileRow(state: AppState, row: TreeRow) {
    val file = row.file
    val isDirectory = file.isDirectory
    val expanded = state.expandedDirs.contains(file.absolutePath)
    val active = state.activeDoc?.file?.absolutePath == file.absolutePath
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(VsDimens.rowHeight)
                .background(if (active) VsColors.listSelection else Color.Transparent)
                .pointerInput(file.absolutePath, expanded) {
                    detectTapGestures(
                        onTap = {
                            if (isDirectory) {
                                state.toggleExpanded(file)
                            } else {
                                state.open(file)
                            }
                        },
                        onLongPress = {
                            state.contextMenuFile = file
                        }
                    )
                }
                .padding(start = (8 + row.depth * 12).dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isDirectory) {
                Icon(
                    imageVector = if (expanded) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = VsColors.foreground,
                    modifier = Modifier.size(14.dp)
                )
            } else {
                Spacer(modifier = Modifier.size(14.dp))
            }
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = when {
                    !isDirectory -> Icons.Filled.InsertDriveFile
                    expanded -> Icons.Filled.FolderOpen
                    else -> Icons.Filled.Folder
                },
                contentDescription = null,
                tint = if (isDirectory) Color(0xFFC09553) else fileIconColor(file.name),
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = file.name, color = VsColors.foreground, fontSize = 13.sp, maxLines = 1)
        }
        FileContextMenu(state, file)
    }
}

@Composable
private fun FileContextMenu(state: AppState, file: File) {
    val expanded = state.contextMenuFile?.absolutePath == file.absolutePath
    DropdownMenu(expanded = expanded, onDismissRequest = { state.contextMenuFile = null }) {
        if (file.isDirectory) {
            ContextItem("New File...") {
                state.contextMenuFile = null
                state.newFileDialog(file)
            }
            ContextItem("New Folder...") {
                state.contextMenuFile = null
                state.newFolder(file)
            }
        } else {
            ContextItem("Open") {
                state.contextMenuFile = null
                state.open(file)
            }
        }
        ContextItem("Rename...") {
            state.contextMenuFile = null
            state.renameDialog(file)
        }
        ContextItem("Delete") {
            state.contextMenuFile = null
            state.deleteDialog(file)
        }
    }
}

@Composable
private fun ContextItem(label: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text = label, color = VsColors.foreground, fontSize = 12.sp) },
        onClick = onClick
    )
}

@Composable
private fun SearchPane(state: AppState) {
    Column(modifier = Modifier.fillMaxSize()) {
        SectionHeader(title = "Search")
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .background(VsColors.inputBackground)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            if (state.searchQuery.isEmpty()) {
                Text(text = "Search", color = VsColors.inputPlaceholder, fontSize = 12.sp)
            }
            BasicTextField(
                value = state.searchQuery,
                onValueChange = { state.searchQuery = it },
                singleLine = true,
                textStyle = TextStyle(color = VsColors.inputForeground, fontSize = 12.sp),
                cursorBrush = SolidColor(VsColors.cursor),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .background(VsColors.inputBackground)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            if (state.searchReplace.isEmpty()) {
                Text(text = "Replace", color = VsColors.inputPlaceholder, fontSize = 12.sp)
            }
            BasicTextField(
                value = state.searchReplace,
                onValueChange = { state.searchReplace = it },
                singleLine = true,
                textStyle = TextStyle(color = VsColors.inputForeground, fontSize = 12.sp),
                cursorBrush = SolidColor(VsColors.cursor),
                modifier = Modifier.fillMaxWidth()
            )
        }
        val hits = remember(state.searchQuery, state.workspace.revision) { state.workspace.search(state.searchQuery) }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = hits.size.toString() + " results", color = VsColors.description, fontSize = 11.sp)
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = { state.replaceAllInWorkspace() }) {
                Text(text = "Replace All", color = VsColors.focusBorder, fontSize = 11.sp)
            }
        }
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
            items(hits.size) { index ->
                val hit = hits[index]
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { state.open(hit.file) }
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = hit.file.name + ":" + hit.line,
                        color = VsColors.foreground,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                    Text(
                        text = hit.preview,
                        color = VsColors.description,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun SourceControlPane(state: AppState) {
    Column(modifier = Modifier.fillMaxSize()) {
        SectionHeader(title = "Source Control")
        Text(
            text = "No source control providers are registered in this build.",
            color = VsColors.description,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
        )
        TextButton(
            onClick = { state.statusMessage = "Git integration is not available in this build" },
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Text(text = "Initialize Repository", color = VsColors.focusBorder, fontSize = 12.sp)
        }
    }
}

@Composable
private fun RunPane(state: AppState) {
    Column(modifier = Modifier.fillMaxSize()) {
        SectionHeader(title = "Run and Debug")
        Text(
            text = "To customize Run and Debug create a launch.json file.",
            color = VsColors.description,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
        )
        TextButton(
            onClick = {
                val folder = File(state.workspace.root, ".vscode")
                folder.mkdirs()
                val file = File(folder, "launch.json")
                if (!file.exists()) {
                    file.writeText(
                        "{\n    \"version\": \"0.2.0\",\n    \"configurations\": []\n}\n"
                    )
                }
                state.workspace.refresh()
                state.open(file)
            },
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Text(text = "create a launch.json file", color = VsColors.focusBorder, fontSize = 12.sp)
        }
    }
}

@Composable
private fun ExtensionsPane(state: AppState) {
    Column(modifier = Modifier.fillMaxSize()) {
        SectionHeader(title = "Extensions")
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .background(VsColors.inputBackground)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            if (state.searchQuery.isEmpty()) {
                Text(text = "Search Extensions in Marketplace", color = VsColors.inputPlaceholder, fontSize = 12.sp)
            }
            BasicTextField(
                value = state.searchQuery,
                onValueChange = { state.searchQuery = it },
                singleLine = true,
                textStyle = TextStyle(color = VsColors.inputForeground, fontSize = 12.sp),
                cursorBrush = SolidColor(VsColors.cursor),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Text(
            text = "BUILT-IN",
            color = VsColors.description,
            fontSize = 11.sp,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 4.dp)
        )
        val languages = remember(state.searchQuery) {
            Language.entries.filter { it.displayName.contains(state.searchQuery, ignoreCase = true) }
        }
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
            items(languages.size) { index ->
                val language = languages[index]
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(VsColors.inputBackground),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Description,
                            contentDescription = null,
                            tint = Color(0xFF3794FF),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = language.displayName, color = VsColors.foreground, fontSize = 13.sp)
                        Text(text = "Language support", color = VsColors.description, fontSize = 11.sp)
                    }
                    Text(text = "Built-in", color = VsColors.description, fontSize = 11.sp)
                }
            }
        }
    }
}
