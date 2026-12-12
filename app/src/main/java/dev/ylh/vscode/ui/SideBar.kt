package dev.ylh.vscode.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ylh.vscode.model.ActivityView
import dev.ylh.vscode.model.AppState
import dev.ylh.vscode.model.GitChangeKind
import dev.ylh.vscode.model.GitChange
import dev.ylh.vscode.model.GitCommit
import dev.ylh.vscode.model.Language
import dev.ylh.vscode.model.MarketplaceExtension
import dev.ylh.vscode.model.Symbols
import dev.ylh.vscode.model.TreeRow
import dev.ylh.vscode.theme.VsColors
import dev.ylh.vscode.theme.VsDimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
        OutlineSection(state)
    }
}

@Composable
private fun OutlineSection(state: AppState) {
    val doc = state.activeDoc ?: return
    val symbols = remember(doc.text, doc.language) { Symbols.extract(doc.text, doc.language) }
    Text(
        text = "OUTLINE",
        color = VsColors.description,
        fontSize = 11.sp,
        letterSpacing = 1.sp,
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 6.dp, bottom = 2.dp)
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp)
            .verticalScroll(rememberScrollState())
    ) {
        if (symbols.isEmpty()) {
            Text(
                text = "No symbols found",
                color = VsColors.description,
                fontSize = 11.sp,
                modifier = Modifier.padding(start = 20.dp, top = 4.dp)
            )
        }
        symbols.forEach { symbol ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .clickable {
                        doc.update(doc.value.copy(selection = TextRange(symbol.offset.coerceIn(0, doc.text.length))))
                    }
                    .padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = symbol.name, color = VsColors.foreground, fontSize = 12.sp)
                Spacer(modifier = Modifier.weight(1f))
                Text(text = symbol.line.toString(), color = VsColors.description, fontSize = 10.sp)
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
    val revision = state.workspace.revision
    val repository = state.git
    val isRepository = repository.isRepository()
    val branch = repository.branch()
    var changes by remember { mutableStateOf<List<GitChange>>(emptyList()) }
    var commits by remember { mutableStateOf<List<GitCommit>>(emptyList()) }
    LaunchedEffect(revision, isRepository) {
        val loaded = withContext(Dispatchers.IO) {
            val loadedChanges = if (isRepository) repository.status() else emptyList()
            val loadedCommits = if (isRepository) repository.log(12) else emptyList()
            Pair(loadedChanges, loadedCommits)
        }
        changes = loaded.first
        commits = loaded.second
    }
    Column(modifier = Modifier.fillMaxSize()) {
        SectionHeader(
            title = "Source Control",
            onRefresh = {
                state.workspace.refresh()
                state.statusMessage = "Source control refreshed"
            }
        )
        if (!isRepository) {
            Text(
                text = "The workspace folder is not a git repository.",
                color = VsColors.description,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
            )
            TextButton(
                onClick = {
                    if (repository.init()) {
                        state.workspace.refresh()
                        state.statusMessage = "Initialized empty git repository"
                    } else {
                        state.statusMessage = "Could not initialize repository"
                    }
                },
                modifier = Modifier.padding(horizontal = 12.dp)
            ) {
                Text(text = "Initialize Repository", color = VsColors.focusBorder, fontSize = 12.sp)
            }
        } else {
            RepositoryContent(state, branch, changes, commits)
        }
    }
}

@Composable
private fun ColumnScope.RepositoryContent(
    state: AppState,
    branch: String,
    changes: List<GitChange>,
    commits: List<GitCommit>
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.AccountTree,
            contentDescription = null,
            tint = VsColors.foreground,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = branch, color = VsColors.foreground, fontSize = 12.sp)
        Spacer(modifier = Modifier.weight(1f))
        Text(text = changes.size.toString(), color = VsColors.description, fontSize = 11.sp)
    }
    Text(
        text = "CHANGES",
        color = VsColors.description,
        fontSize = 11.sp,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(start = 20.dp, top = 4.dp, bottom = 4.dp)
    )
    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
        items(changes.size) { index ->
            val change = changes[index]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(VsDimens.rowHeight)
                    .clickable { state.open(change.file) }
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = change.file.name,
                    color = VsColors.foreground,
                    fontSize = 12.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = change.kind.letter,
                    color = when (change.kind) {
                        GitChangeKind.MODIFIED -> Color(0xFFE2C08D)
                        GitChangeKind.UNTRACKED, GitChangeKind.ADDED -> Color(0xFF73C991)
                        GitChangeKind.DELETED -> Color(0xFFC74E39)
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
    Text(
        text = "COMMITS",
        color = VsColors.description,
        fontSize = 11.sp,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(start = 20.dp, top = 6.dp, bottom = 4.dp)
    )
    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
        items(commits.size) { index ->
            val commit = commits[index]
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
                Text(
                    text = commit.message.lineSequence().firstOrNull().orEmpty(),
                    color = VsColors.foreground,
                    fontSize = 12.sp,
                    maxLines = 1
                )
                Text(
                    text = commit.shortHash + "  " + commit.author,
                    color = VsColors.description,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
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
    val controller = state.extensions
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(0) }
    var text by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        if (controller.results.isEmpty() && !controller.loading) {
            controller.search("")
        }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        SectionHeader(title = "Extensions")
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
            ModeChip("Marketplace", mode == 0) { mode = 0 }
            Spacer(modifier = Modifier.width(6.dp))
            ModeChip("Installed", mode == 1) { mode = 1 }
        }
        if (mode == 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .background(VsColors.inputBackground)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                if (text.isEmpty()) {
                    Text(text = "Search Extensions in Marketplace", color = VsColors.inputPlaceholder, fontSize = 12.sp)
                }
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    textStyle = TextStyle(color = VsColors.inputForeground, fontSize = 12.sp),
                    cursorBrush = SolidColor(VsColors.cursor),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        scope.launch { controller.search(text) }
                    }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (controller.loading) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = VsColors.focusBorder)
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Loading extensions...", color = VsColors.description, fontSize = 11.sp)
            }
        }
        if (controller.error != null) {
            Text(
                text = controller.error.orEmpty(),
                color = VsColors.error,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }
        if (mode == 0) {
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                items(controller.results.size) { index ->
                    val extension = controller.results[index]
                    MarketplaceRow(
                        extension = extension,
                        installed = controller.isInstalled(extension.id),
                        busy = controller.installing == extension.id
                    ) {
                        scope.launch { controller.install(extension) }
                    }
                }
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                items(controller.installed.size) { index ->
                    val extension = controller.installed[index]
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExtensionBadge(extension.displayName)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = extension.displayName, color = VsColors.foreground, fontSize = 13.sp)
                            Text(text = extension.id + "  " + extension.version, color = VsColors.description, fontSize = 11.sp)
                        }
                        TextButton(onClick = { controller.uninstall(extension) }) {
                            Text(text = "Uninstall", color = VsColors.error, fontSize = 11.sp)
                        }
                    }
                }
            }
            if (controller.installed.isEmpty()) {
                Text(
                    text = "No extensions installed.",
                    color = VsColors.description,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun ModeChip(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(if (active) VsColors.focusBorder else VsColors.inputBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (active) Color.White else VsColors.foreground,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun ExtensionBadge(name: String) {
    Box(
        modifier = Modifier.size(38.dp).background(Color(0xFF1F3A52)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = name.take(1).uppercase(),
            color = Color(0xFF3794FF),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun MarketplaceRow(
    extension: MarketplaceExtension,
    installed: Boolean,
    busy: Boolean,
    onInstall: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top
    ) {
        ExtensionBadge(extension.displayName)
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = extension.displayName, color = VsColors.foreground, fontSize = 13.sp, maxLines = 1)
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = extension.version, color = VsColors.description, fontSize = 10.sp)
            }
            Text(text = extension.publisher, color = VsColors.description, fontSize = 11.sp)
            Text(
                text = extension.description,
                color = VsColors.description,
                fontSize = 11.sp,
                maxLines = 2
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatInstalls(extension.installs) + " installs",
                    color = VsColors.description,
                    fontSize = 10.sp
                )
                Spacer(modifier = Modifier.width(8.dp))
                if (busy) {
                    CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp, color = VsColors.focusBorder)
                } else if (installed) {
                    Text(text = "Installed", color = Color(0xFF73C991), fontSize = 11.sp)
                } else {
                    TextButton(onClick = onInstall) {
                        Text(text = "Install", color = VsColors.focusBorder, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

private fun formatInstalls(value: Long): String {
    return when {
        value >= 1_000_000 -> (value / 100_000).toString() + "." + ((value / 10_000) % 10).toString() + "M"
        value >= 1_000 -> (value / 1_000).toString() + "K"
        else -> value.toString()
    }
}
