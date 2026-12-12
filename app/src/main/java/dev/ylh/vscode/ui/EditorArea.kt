package dev.ylh.vscode.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.MoreHoriz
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ylh.vscode.R
import dev.ylh.vscode.editor.HighlightTransformation
import dev.ylh.vscode.model.AppState
import dev.ylh.vscode.model.OpenDocument
import dev.ylh.vscode.theme.VsColors
import dev.ylh.vscode.theme.VsDimens

@Composable
fun EditorArea(state: AppState, modifier: Modifier) {
    val doc = state.activeDoc
    Column(modifier = modifier.background(VsColors.editorBackground)) {
        when {
            state.settingsVisible -> SettingsPane(state, Modifier.weight(1f))
            doc == null -> WelcomePane(state, Modifier.weight(1f))
            else -> {
                TabBar(state)
                if (state.settings.breadcrumbs) {
                    Breadcrumbs(doc)
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    CodeEditor(state, doc, Modifier.fillMaxSize())
                    if (state.findVisible) {
                        FindWidget(state, doc, Modifier.align(Alignment.TopEnd).padding(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TabBar(state: AppState) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().height(VsDimens.tabHeight).background(VsColors.sideBarBackground)
    ) {
        Row(modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
            state.openDocs.forEachIndexed { index, doc ->
                TabItem(state, doc, index)
            }
        }
        Box {
            Box(
                modifier = Modifier.width(36.dp).fillMaxHeight().clickable { menuOpen = true },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreHoriz,
                    contentDescription = "More Actions",
                    tint = VsColors.foreground,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(text = "Save All", color = VsColors.foreground, fontSize = 12.sp) },
                    onClick = {
                        menuOpen = false
                        state.statusMessage = state.saveAll()
                    }
                )
                DropdownMenuItem(
                    text = { Text(text = "Close All", color = VsColors.foreground, fontSize = 12.sp) },
                    onClick = {
                        menuOpen = false
                        state.closeAll()
                    }
                )
                DropdownMenuItem(
                    text = { Text(text = "Close Others", color = VsColors.foreground, fontSize = 12.sp) },
                    onClick = {
                        menuOpen = false
                        state.closeOthers()
                    }
                )
            }
        }
    }
}

@Composable
private fun TabItem(state: AppState, doc: OpenDocument, index: Int) {
    val active = state.activeIndex == index
    val width = (doc.file.name.length * 7 + 46).dp.coerceIn(110.dp, 240.dp)
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .background(if (active) VsColors.tabActiveBackground else VsColors.tabInactiveBackground)
            .clickable { state.select(index) }
    ) {
        if (active) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(VsColors.tabActiveBorderTop)
                    .align(Alignment.TopCenter)
            )
        }
        Row(
            modifier = Modifier.fillMaxSize().padding(start = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.InsertDriveFile,
                contentDescription = null,
                tint = fileIconColor(doc.file.name),
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = doc.file.name,
                color = if (active) VsColors.tabActiveForeground else VsColors.tabInactiveForeground,
                fontSize = 12.sp,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            if (doc.dirty) {
                Box(modifier = Modifier.size(8.dp).background(VsColors.foreground, CircleShape))
            } else {
                Box(
                    modifier = Modifier.size(16.dp).clickable { state.close(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = VsColors.tabInactiveForeground,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Breadcrumbs(doc: OpenDocument) {
    Row(
        modifier = Modifier.fillMaxWidth().height(VsDimens.breadcrumbHeight).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.Folder,
            contentDescription = null,
            tint = Color(0xFFC09553),
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = doc.file.parentFile?.name ?: "", color = VsColors.description, fontSize = 12.sp)
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = VsColors.description,
            modifier = Modifier.size(14.dp)
        )
        Icon(
            imageVector = Icons.Filled.InsertDriveFile,
            contentDescription = null,
            tint = fileIconColor(doc.file.name),
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = doc.file.name, color = VsColors.description, fontSize = 12.sp)
    }
}

@Composable
private fun CodeEditor(state: AppState, doc: OpenDocument, modifier: Modifier) {
    val settings = state.settings
    val vertical = rememberScrollState()
    val horizontal = rememberScrollState()
    val lines = doc.text.split('\n')
    val lineHeight = (settings.fontSize + 7).sp
    val transformation = remember(doc.language, state.findQuery, settings.bracketPairColorization) {
        HighlightTransformation(doc.language, state.findQuery, settings.bracketPairColorization)
    }
    Row(modifier = modifier) {
        Row(modifier = Modifier.weight(1f).verticalScroll(vertical)) {
            if (settings.lineNumbers) {
                Column(
                    modifier = Modifier.width(62.dp).padding(top = 8.dp, end = 14.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    for (index in lines.indices) {
                        Text(
                            text = (index + 1).toString(),
                            color = VsColors.lineNumber,
                            fontSize = (settings.fontSize - 1).sp,
                            fontFamily = FontFamily.Monospace,
                            lineHeight = lineHeight
                        )
                    }
                }
            }
            BoxWithConstraints(modifier = Modifier.weight(1f)) {
                val longest = lines.maxOfOrNull { it.length } ?: 0
                val contentWidth = if (settings.wordWrap) {
                    maxWidth
                } else {
                    val needed = (longest * 8 + 32).dp
                    if (needed > maxWidth) needed else maxWidth
                }
                Box(modifier = Modifier.horizontalScroll(horizontal)) {
                    BasicTextField(
                        value = doc.value,
                        onValueChange = {
                            doc.update(it)
                            if (settings.autoSave) {
                                doc.save()
                            }
                        },
                        modifier = Modifier
                            .width(contentWidth)
                            .padding(top = 8.dp, end = 12.dp, bottom = 12.dp),
                        textStyle = TextStyle(
                            color = VsColors.editorForeground,
                            fontSize = settings.fontSize.sp,
                            fontFamily = FontFamily.Monospace,
                            lineHeight = lineHeight
                        ),
                        cursorBrush = SolidColor(VsColors.cursor),
                        visualTransformation = transformation,
                        decorationBox = { innerTextField ->
                            Box(modifier = Modifier.padding(start = 4.dp)) {
                                innerTextField()
                            }
                        }
                    )
                }
            }
        }
        if (settings.minimap) {
            Minimap(lines, Modifier.fillMaxHeight().width(64.dp))
        }
    }
}

@Composable
private fun Minimap(lines: List<String>, modifier: Modifier) {
    Canvas(modifier = modifier.background(Color(0xFF1E1E1E))) {
        val total = lines.size.coerceAtLeast(1)
        val lineHeight = size.height / total
        val step = if (total > 600) 3 else if (total > 300) 2 else 1
        var index = 0
        while (index < total) {
            val length = lines[index].length.coerceAtMost(120)
            if (length > 0) {
                drawRect(
                    color = Color(0x66555555),
                    topLeft = Offset(6f, index * lineHeight),
                    size = Size(length * 0.55f, (lineHeight * 0.6f).coerceAtLeast(1f))
                )
            }
            index += step
        }
        drawRect(
            color = Color(0x1AFFFFFF),
            topLeft = Offset.Zero,
            size = Size(size.width, size.height * 0.35f)
        )
    }
}

@Composable
private fun FindWidget(state: AppState, doc: OpenDocument, modifier: Modifier) {
    val count = doc.matchCount(state.findQuery)
    Column(
        modifier = modifier
            .width(320.dp)
            .background(VsColors.widgetBackground)
            .padding(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(VsColors.inputBackground)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                if (state.findQuery.isEmpty()) {
                    Text(text = "Find", color = VsColors.inputPlaceholder, fontSize = 12.sp)
                }
                BasicTextField(
                    value = state.findQuery,
                    onValueChange = { state.findQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(color = VsColors.inputForeground, fontSize = 12.sp),
                    cursorBrush = SolidColor(VsColors.cursor),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = count.toString(), color = VsColors.description, fontSize = 11.sp)
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier.size(20.dp).clickable {
                    state.findVisible = false
                    state.findQuery = ""
                },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close Find",
                    tint = VsColors.foreground,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(VsColors.inputBackground)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                if (state.findReplaceQuery.isEmpty()) {
                    Text(text = "Replace", color = VsColors.inputPlaceholder, fontSize = 12.sp)
                }
                BasicTextField(
                    value = state.findReplaceQuery,
                    onValueChange = { state.findReplaceQuery = it },
                    singleLine = true,
                    textStyle = TextStyle(color = VsColors.inputForeground, fontSize = 12.sp),
                    cursorBrush = SolidColor(VsColors.cursor),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            TextButton(onClick = {
                doc.replaceNext(state.findQuery, state.findReplaceQuery)
            }) {
                Text(text = "Replace", color = VsColors.focusBorder, fontSize = 11.sp)
            }
            TextButton(onClick = {
                val replaced = doc.replaceAll(state.findQuery, state.findReplaceQuery)
                state.statusMessage = "Replaced " + replaced + " occurrence(s)"
            }) {
                Text(text = "All", color = VsColors.focusBorder, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun WelcomePane(state: AppState, modifier: Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher),
                contentDescription = null,
                modifier = Modifier.size(76.dp)
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "Visual Studio Code",
                color = VsColors.foreground,
                fontSize = 28.sp,
                fontWeight = FontWeight.Light
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = "Editing evolved", color = VsColors.description, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(30.dp))
            Row {
                WelcomeLink("New File", Icons.Filled.Add) { state.newFile(state.workspace.root) }
                Spacer(modifier = Modifier.width(26.dp))
                WelcomeLink("Command Palette", Icons.Filled.Search) { state.showPalette() }
            }
            Spacer(modifier = Modifier.height(28.dp))
            Text(text = "RECENT", color = VsColors.description, fontSize = 11.sp, letterSpacing = 1.sp)
            Spacer(modifier = Modifier.height(8.dp))
            state.openDocs.take(5).forEach { doc ->
                Row(
                    modifier = Modifier
                        .clickable { state.open(doc.file) }
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.InsertDriveFile,
                        contentDescription = null,
                        tint = fileIconColor(doc.file.name),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = doc.file.name, color = Color(0xFF3794FF), fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun WelcomeLink(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFF3794FF),
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = Color(0xFF3794FF),
            fontSize = 13.sp,
            modifier = Modifier.clickable(onClick = onClick)
        )
    }
}
