package dev.ylh.vscode.ui

import android.app.Activity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ylh.vscode.R
import dev.ylh.vscode.model.ActivityView
import dev.ylh.vscode.model.AppState
import dev.ylh.vscode.model.PanelTab
import dev.ylh.vscode.theme.VsColors
import dev.ylh.vscode.theme.VsDimens

private val menuTitles = listOf("File", "Edit", "Selection", "View", "Go", "Run", "Terminal", "Help")

@Composable
fun TitleBar(state: AppState) {
    Row(
        modifier = Modifier.fillMaxWidth().height(VsDimens.titleBarHeight).background(VsColors.titleBarActive),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher),
                contentDescription = null,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            MenuBar(state)
        }
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Text(
                text = state.windowTitle,
                color = VsColors.foreground,
                fontSize = 12.sp,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 10.dp)
            )
        }
        TitleBarButtons()
    }
}

@Composable
private fun MenuBar(state: AppState) {
    var openIndex by remember { mutableStateOf(-1) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        menuTitles.forEachIndexed { index, title ->
            Box {
                Text(
                    text = title,
                    color = VsColors.foreground,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clickable { openIndex = if (openIndex == index) -1 else index }
                        .padding(horizontal = 6.dp, vertical = 5.dp)
                )
                DropdownMenu(expanded = openIndex == index, onDismissRequest = { openIndex = -1 }) {
                    MenuContent(state, index) { openIndex = -1 }
                }
            }
        }
    }
}

@Composable
private fun MenuContent(state: AppState, index: Int, close: () -> Unit) {
    val context = LocalContext.current
    when (index) {
        0 -> {
            MenuItem("New Text File", "Ctrl+N") {
                state.newFile(state.workspace.root)
                close()
            }
            MenuItem("New File...", "") {
                state.newFileDialog(state.workspace.root)
                close()
            }
            MenuItem("New Folder...", "") {
                state.newFolder(state.workspace.root)
                close()
            }
            MenuDivider()
            MenuItem("Save", "Ctrl+S") {
                state.statusMessage = state.saveActive()
                close()
            }
            MenuItem("Save All", "") {
                state.statusMessage = state.saveAll()
                close()
            }
            MenuItem("Auto Save", if (state.settings.autoSave) "On" else "Off") {
                state.settings.updateAutoSave(!state.settings.autoSave)
                close()
            }
            MenuDivider()
            MenuItem("Close Editor", "Ctrl+W") {
                state.close(state.activeIndex)
                close()
            }
            MenuItem("Close All Editors", "") {
                state.closeAll()
                close()
            }
            MenuItem("Delete File", "") {
                state.deleteActive()
                close()
            }
            MenuDivider()
            MenuItem("Exit", "") {
                close()
            }
        }
        1 -> {
            MenuItem("Undo", "Ctrl+Z") {
                state.statusMessage = "Undo is handled by the system text field"
                close()
            }
            MenuItem("Redo", "Ctrl+Y") {
                state.statusMessage = "Redo is handled by the system text field"
                close()
            }
            MenuDivider()
            MenuItem("Find", "Ctrl+F") {
                state.openFind()
                close()
            }
            MenuItem("Replace", "Ctrl+H") {
                state.findVisible = true
                close()
            }
            MenuItem("Find in Files", "Ctrl+Shift+F") {
                state.setView(ActivityView.SEARCH)
                close()
            }
        }
        2 -> {
            MenuItem("Select All", "Ctrl+A") {
                state.statusMessage = "Selection is handled by the editor"
                close()
            }
            MenuItem("Copy Line Down", "Shift+Alt+Down") {
                state.statusMessage = "Multi cursor editing is not available yet"
                close()
            }
            MenuItem("Move Line Down", "Alt+Down") {
                state.statusMessage = "Line moves are not available yet"
                close()
            }
        }
        3 -> {
            MenuItem("Command Palette", "Ctrl+Shift+P") {
                state.showPalette()
                close()
            }
            MenuDivider()
            MenuItem("Explorer", "Ctrl+Shift+E") {
                state.setView(ActivityView.EXPLORER)
                close()
            }
            MenuItem("Search", "Ctrl+Shift+F") {
                state.setView(ActivityView.SEARCH)
                close()
            }
            MenuItem("Source Control", "Ctrl+Shift+G") {
                state.setView(ActivityView.SOURCE_CONTROL)
                close()
            }
            MenuItem("Run", "Ctrl+Shift+D") {
                state.setView(ActivityView.RUN)
                close()
            }
            MenuItem("Extensions", "Ctrl+Shift+X") {
                state.setView(ActivityView.EXTENSIONS)
                close()
            }
            MenuDivider()
            MenuItem("Toggle Side Bar", "Ctrl+B") {
                state.toggleSidebar()
                close()
            }
            MenuItem("Toggle Panel", "Ctrl+J") {
                state.togglePanel()
                close()
            }
            MenuItem("Toggle Word Wrap", "Alt+Z") {
                state.settings.updateWordWrap(!state.settings.wordWrap)
                close()
            }
            MenuItem("Toggle Minimap", "") {
                state.settings.updateMinimap(!state.settings.minimap)
                close()
            }
            MenuItem("Appearance: Color Theme", "Ctrl+K Ctrl+T") {
                state.pickTheme()
                close()
            }
            MenuItem("Zen Mode", "Ctrl+K Z") {
                state.toggleZen()
                close()
            }
            MenuDivider()
            MenuItem("Settings", "Ctrl+,") {
                state.openSettings()
                close()
            }
        }
        4 -> {
            MenuItem("Go to File...", "Ctrl+P") {
                state.showPalette()
                close()
            }
            MenuItem("Go to Symbol...", "Ctrl+Shift+O") {
                state.goToSymbol()
                close()
            }
            MenuItem("Go to Line/Column...", "Ctrl+G") {
                state.goToLine()
                close()
            }
        }
        5 -> {
            MenuItem("Start Debugging", "F5") {
                state.setView(ActivityView.RUN)
                close()
            }
            MenuItem("Run Without Debugging", "Ctrl+F5") {
                state.setView(ActivityView.RUN)
                close()
            }
            MenuItem("Toggle Breakpoint", "F9") {
                state.statusMessage = "Breakpoints are not available yet"
                close()
            }
        }
        6 -> {
            MenuItem("New Terminal", "Ctrl+Shift+`") {
                state.showPanel(PanelTab.TERMINAL)
                close()
            }
            MenuItem("Toggle Terminal", "Ctrl+`") {
                state.togglePanel()
                close()
            }
            MenuItem("Clear Terminal", "") {
                state.terminal.clear()
                close()
            }
            MenuItem("Kill Terminal", "") {
                state.terminal.clear()
                state.togglePanel()
                close()
            }
        }
        else -> {
            MenuItem("Welcome", "") {
                state.closeAll()
                close()
            }
            MenuItem("Documentation", "") {
                state.statusMessage = "Documentation is available at code.visualstudio.com"
                close()
            }
            MenuItem("Keyboard Shortcuts", "Ctrl+K Ctrl+S") {
                state.statusMessage = "Shortcut editor is not available yet"
                close()
            }
            MenuDivider()
            MenuItem("Open Electron Shell", "") {
                state.openElectronShell(context)
                close()
            }
            MenuDivider()
            MenuItem("About", "") {
                state.aboutVisible = true
                close()
            }
        }
    }
}

@Composable
private fun MenuItem(label: String, shortcut: String, action: () -> Unit) {
    DropdownMenuItem(
        text = {
            Row(modifier = Modifier.width(250.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(text = label, color = VsColors.foreground, fontSize = 12.sp)
                Spacer(modifier = Modifier.weight(1f))
                if (shortcut.isNotEmpty()) {
                    Text(text = shortcut, color = VsColors.description, fontSize = 11.sp)
                }
            }
        },
        onClick = action
    )
}

@Composable
private fun MenuDivider() {
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(VsColors.separator))
}

@Composable
private fun TitleBarButtons() {
    val context = LocalContext.current
    Row {
        WindowButton(Icons.Filled.Remove) { }
        WindowButton(Icons.Filled.CropSquare) { }
        WindowButton(Icons.Filled.Close) {
            (context as? Activity)?.finish()
        }
    }
}

@Composable
private fun WindowButton(icon: ImageVector, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(width = 46.dp, height = VsDimens.titleBarHeight)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = VsColors.foreground,
            modifier = Modifier.size(13.dp)
        )
    }
}
