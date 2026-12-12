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
import dev.ylh.vscode.model.AppState
import dev.ylh.vscode.theme.VsColors
import dev.ylh.vscode.theme.VsDimens

private val menuTitles = listOf("File", "Edit", "Selection", "View", "Go", "Run", "Terminal", "Help")

@Composable
fun TitleBar(state: AppState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(VsDimens.titleBarHeight)
            .background(VsColors.titleBarActive),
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
                DropdownMenu(
                    expanded = openIndex == index,
                    onDismissRequest = { openIndex = -1 }
                ) {
                    MenuContent(state, index) { openIndex = -1 }
                }
            }
        }
    }
}

@Composable
private fun MenuContent(state: AppState, index: Int, close: () -> Unit) {
    when (index) {
        0 -> {
            MenuItem("New Text File", "Ctrl+N") {
                state.newFile()
                close()
            }
            MenuItem("New Folder", "") {
                state.newFolder()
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
            MenuDivider()
            MenuItem("Close Editor", "Ctrl+W") {
                state.close(state.activeIndex)
                close()
            }
            MenuItem("Close All Editors", "") {
                state.closeAll()
                close()
            }
            MenuDivider()
            MenuItem("Delete File", "") {
                state.deleteActive()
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
                state.toggleView(dev.ylh.vscode.model.ActivityView.SEARCH)
                close()
            }
            MenuItem("Replace", "Ctrl+H") {
                state.toggleView(dev.ylh.vscode.model.ActivityView.SEARCH)
                close()
            }
        }
        2 -> {
            MenuItem("Select All", "Ctrl+A") {
                state.statusMessage = "Selection is handled by the editor"
                close()
            }
            MenuItem("Expand Line Selection", "") {
                state.statusMessage = "Selection is handled by the editor"
                close()
            }
        }
        3 -> {
            MenuItem("Command Palette", "Ctrl+Shift+P") {
                state.showPalette()
                close()
            }
            MenuItem("Open View", "") {
                state.toggleView(dev.ylh.vscode.model.ActivityView.EXPLORER)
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
            MenuItem("Toggle Activity Bar", "") {
                state.statusMessage = "Activity bar visibility is fixed in this build"
                close()
            }
        }
        4 -> {
            MenuItem("Go to File", "Ctrl+P") {
                state.showPalette()
                close()
            }
            MenuItem("Go to Symbol", "Ctrl+Shift+O") {
                state.statusMessage = "Symbol navigation is not available yet"
                close()
            }
        }
        5 -> {
            MenuItem("Start Debugging", "F5") {
                state.toggleView(dev.ylh.vscode.model.ActivityView.RUN)
                close()
            }
            MenuItem("Run Without Debugging", "Ctrl+F5") {
                state.toggleView(dev.ylh.vscode.model.ActivityView.RUN)
                close()
            }
        }
        6 -> {
            MenuItem("New Terminal", "Ctrl+Shift+`") {
                state.statusMessage = "Integrated terminal is not available yet"
                close()
            }
            MenuItem("Split Terminal", "") {
                state.statusMessage = "Integrated terminal is not available yet"
                close()
            }
        }
        else -> {
            MenuItem("Welcome", "") {
                state.closeAll()
                close()
            }
            MenuItem("Documentation", "") {
                state.statusMessage = "VS Code documentation is online"
                close()
            }
            MenuItem("Keyboard Shortcuts", "Ctrl+K Ctrl+S") {
                state.statusMessage = "Shortcut editor is not available yet"
                close()
            }
            MenuDivider()
            MenuItem("About", "") {
                state.statusMessage = "VS Code for Android 1.150.0"
                close()
            }
        }
    }
}

@Composable
private fun MenuItem(label: String, shortcut: String, action: () -> Unit) {
    DropdownMenuItem(
        text = {
            Row(modifier = Modifier.width(238.dp), verticalAlignment = Alignment.CenterVertically) {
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
