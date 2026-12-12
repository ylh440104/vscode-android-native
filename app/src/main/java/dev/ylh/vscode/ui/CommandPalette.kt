package dev.ylh.vscode.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ylh.vscode.model.ActivityView
import dev.ylh.vscode.model.AppState
import dev.ylh.vscode.model.PanelTab
import dev.ylh.vscode.theme.VsColors

private data class PaletteCommand(
    val label: String,
    val detail: String,
    val icon: ImageVector,
    val action: () -> Unit
)

private fun paletteCommands(state: AppState): List<PaletteCommand> {
    return listOf(
        PaletteCommand("New File", "File", Icons.Filled.Add) { state.newFile(state.workspace.root) },
        PaletteCommand("New File...", "File", Icons.Filled.Add) { state.newFileDialog(state.workspace.root) },
        PaletteCommand("New Folder...", "File", Icons.Filled.Add) { state.newFolder(state.workspace.root) },
        PaletteCommand("Save", "Ctrl+S", Icons.Filled.Save) { state.statusMessage = state.saveActive() },
        PaletteCommand("Save All", "Ctrl+K S", Icons.Filled.Save) { state.statusMessage = state.saveAll() },
        PaletteCommand("Close Editor", "Ctrl+W", Icons.Filled.Close) { state.close(state.activeIndex) },
        PaletteCommand("Close All Editors", "", Icons.Filled.Close) { state.closeAll() },
        PaletteCommand("Delete Active File", "", Icons.Filled.Delete) { state.deleteActive() },
        PaletteCommand("Find", "Ctrl+F", Icons.Filled.Search) { state.openFind() },
        PaletteCommand("Replace", "Ctrl+H", Icons.Filled.Search) { state.findVisible = true },
        PaletteCommand("Show Explorer", "Ctrl+Shift+E", Icons.Filled.Description) {
            state.setView(ActivityView.EXPLORER)
        },
        PaletteCommand("Show Search", "Ctrl+Shift+F", Icons.Filled.Search) {
            state.setView(ActivityView.SEARCH)
        },
        PaletteCommand("Show Source Control", "Ctrl+Shift+G", Icons.Filled.AccountTree) {
            state.setView(ActivityView.SOURCE_CONTROL)
        },
        PaletteCommand("Show Run and Debug", "Ctrl+Shift+D", Icons.Filled.PlayArrow) {
            state.setView(ActivityView.RUN)
        },
        PaletteCommand("Show Extensions", "Ctrl+Shift+X", Icons.Filled.Extension) {
            state.setView(ActivityView.EXTENSIONS)
        },
        PaletteCommand("View: Toggle Side Bar", "Ctrl+B", Icons.Filled.Description) { state.toggleSidebar() },
        PaletteCommand("View: Toggle Panel", "Ctrl+J", Icons.Filled.Description) { state.togglePanel() },
        PaletteCommand("Show Problems", "Ctrl+Shift+M", Icons.Filled.Error) { state.showPanel(PanelTab.PROBLEMS) },
        PaletteCommand("Show Output", "Ctrl+Shift+U", Icons.Filled.Warning) { state.showPanel(PanelTab.OUTPUT) },
        PaletteCommand("Show Terminal", "Ctrl+`", Icons.Filled.Description) { state.showPanel(PanelTab.TERMINAL) },
        PaletteCommand("Toggle Word Wrap", "Alt+Z", Icons.Filled.Description) {
            state.settings.updateWordWrap(!state.settings.wordWrap)
        },
        PaletteCommand("Preferences: Open Settings", "Ctrl+,", Icons.Filled.Settings) { state.openSettings() },
        PaletteCommand("Go to Line/Column...", "Ctrl+G", Icons.Filled.Description) { state.goToLine() },
        PaletteCommand("Go to Symbol in Editor...", "Ctrl+Shift+O", Icons.Filled.Description) { state.goToSymbol() },
        PaletteCommand("Preferences: Color Theme", "Ctrl+K Ctrl+T", Icons.Filled.Settings) { state.pickTheme() },
        PaletteCommand("View: Toggle Zen Mode", "Ctrl+K Z", Icons.Filled.Description) { state.toggleZen() },
        PaletteCommand("Change Indentation", "", Icons.Filled.Description) { state.pickIndentation() },
        PaletteCommand("Change End of Line Sequence", "", Icons.Filled.Description) { state.pickEndOfLine() },
        PaletteCommand("Change File Encoding", "", Icons.Filled.Description) { state.pickEncoding() },
        PaletteCommand("Change Language Mode", "", Icons.Filled.Description) { state.pickLanguage() },
        PaletteCommand("Developer: Reload Window", "", Icons.Filled.Refresh) {
            state.statusMessage = "Window reloaded"
        },
        PaletteCommand("Help: About", "", Icons.Filled.Settings) { state.aboutVisible = true }
    )
}

@Composable
fun BoxScope.CommandPalette(state: AppState) {
    var query by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val filtered = paletteCommands(state).filter { it.label.contains(query, ignoreCase = true) }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x66000000))
            .clickable { state.hidePalette() }
    )
    Column(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = 24.dp)
            .fillMaxWidth(0.92f)
            .widthIn(max = 620.dp)
            .background(VsColors.widgetBackground)
            .padding(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(VsColors.inputBackground)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = ">", color = VsColors.description, fontSize = 13.sp)
            Spacer(modifier = Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(text = "Type the name of a command to run", color = VsColors.inputPlaceholder, fontSize = 13.sp)
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = VsColors.inputForeground, fontSize = 13.sp),
                    cursorBrush = SolidColor(VsColors.cursor),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        filtered.firstOrNull()?.let { command ->
                            command.action()
                            state.hidePalette()
                        }
                    }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState())
        ) {
            filtered.forEach { command ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clickable {
                            command.action()
                            state.hidePalette()
                        }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = command.icon,
                        contentDescription = null,
                        tint = VsColors.description,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(text = command.label, color = VsColors.foreground, fontSize = 13.sp)
                    Spacer(modifier = Modifier.weight(1f))
                    Text(text = command.detail, color = VsColors.description, fontSize = 11.sp)
                }
            }
        }
    }
}
