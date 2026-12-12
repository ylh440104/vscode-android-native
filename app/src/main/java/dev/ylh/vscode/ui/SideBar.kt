package dev.ylh.vscode.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import dev.ylh.vscode.model.ActivityView
import dev.ylh.vscode.model.AppState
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
            ActivityView.SOURCE_CONTROL -> EmptyPane("Source Control", "No source control providers are registered in this build.")
            ActivityView.RUN -> EmptyPane("Run and Debug", "No launch configurations are available.")
            ActivityView.EXTENSIONS -> EmptyPane("Extensions", "The extension marketplace is not available in this build.")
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
        modifier = Modifier
            .fillMaxWidth()
            .height(35.dp)
            .padding(start = 20.dp, end = 8.dp),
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
            onNewFile = { state.newFile() },
            onNewFolder = { state.newFolder() },
            onRefresh = { state.statusMessage = "Explorer refreshed" }
        )
        Text(
            text = state.workspace.root.name.uppercase(),
            color = VsColors.foreground,
            fontSize = 11.sp,
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 6.dp, bottom = 4.dp)
        )
        val rows = remember(state.expandedDirs, state.workspace.revision) { buildRows(state) }
        LazyColumn(modifier = Modifier.fillMaxSize()) {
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(VsDimens.rowHeight)
            .background(if (active) VsColors.listSelection else Color.Transparent)
            .clickable { if (isDirectory) state.toggleExpanded(file) else state.open(file) }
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
}

@Composable
private fun SearchPane(state: AppState) {
    Column(modifier = Modifier.fillMaxSize()) {
        SectionHeader(title = "Search")
        var query by remember { mutableStateOf("") }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .background(VsColors.inputBackground)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            if (query.isEmpty()) {
                Text(text = "Search", color = VsColors.inputPlaceholder, fontSize = 12.sp)
            }
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(color = VsColors.inputForeground, fontSize = 12.sp),
                cursorBrush = SolidColor(VsColors.cursor),
                modifier = Modifier.fillMaxWidth()
            )
        }
        val hits = remember(query, state.workspace.revision) { state.workspace.search(query) }
        Text(
            text = hits.size.toString() + " results",
            color = VsColors.description,
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )
        LazyColumn(modifier = Modifier.fillMaxSize()) {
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
private fun EmptyPane(title: String, message: String) {
    Column(modifier = Modifier.fillMaxSize()) {
        SectionHeader(title = title)
        Text(
            text = message,
            color = VsColors.description,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
        )
    }
}
