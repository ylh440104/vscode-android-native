package dev.ylh.vscode.ui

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
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ylh.vscode.model.ActivityView
import dev.ylh.vscode.model.AppState
import dev.ylh.vscode.model.Language
import dev.ylh.vscode.model.PanelTab
import dev.ylh.vscode.theme.VsColors
import dev.ylh.vscode.theme.VsDimens

@Composable
fun StatusBar(state: AppState) {
    val doc = state.activeDoc
    val position = doc?.cursorPosition() ?: (1 to 1)
    var languageMenu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().height(VsDimens.statusBarHeight).background(VsColors.statusBar).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusSegment {
            Icon(
                imageVector = Icons.Filled.CallSplit,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = "main*", color = Color.White, fontSize = 11.sp)
        }
        Spacer(modifier = Modifier.width(10.dp))
        StatusSegment(onClick = { state.showPanel(PanelTab.PROBLEMS) }) {
            Icon(
                imageVector = Icons.Filled.Error,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(12.dp)
            )
            Text(text = " 0", color = Color.White, fontSize = 11.sp)
        }
        Spacer(modifier = Modifier.width(4.dp))
        StatusSegment(onClick = { state.showPanel(PanelTab.PROBLEMS) }) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(12.dp)
            )
            Text(text = " 0", color = Color.White, fontSize = 11.sp)
        }
        Spacer(modifier = Modifier.weight(1f))
        Text(text = "Ln " + position.first + ", Col " + position.second, color = Color.White, fontSize = 11.sp)
        Spacer(modifier = Modifier.width(16.dp))
        Text(text = "Spaces: " + state.settings.tabSize, color = Color.White, fontSize = 11.sp)
        Spacer(modifier = Modifier.width(16.dp))
        Text(text = "UTF-8", color = Color.White, fontSize = 11.sp)
        Spacer(modifier = Modifier.width(16.dp))
        Text(text = "LF", color = Color.White, fontSize = 11.sp)
        Spacer(modifier = Modifier.width(16.dp))
        Box {
            Text(
                text = doc?.language?.displayName ?: "Plain Text",
                color = Color.White,
                fontSize = 11.sp,
                modifier = Modifier.clickable { languageMenu = true }
            )
            DropdownMenu(expanded = languageMenu, onDismissRequest = { languageMenu = false }) {
                Language.entries.forEach { language ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = language.displayName,
                                color = if (doc?.language == language) VsColors.focusBorder else VsColors.foreground,
                                fontSize = 12.sp
                            )
                        },
                        onClick = {
                            languageMenu = false
                            state.setLanguage(language)
                        }
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Icon(
            imageVector = Icons.Filled.Notifications,
            contentDescription = "Notifications",
            tint = Color.White,
            modifier = Modifier.size(12.dp).clickable { state.statusMessage = "No new notifications" }
        )
    }
}

@Composable
private fun StatusSegment(onClick: () -> Unit = {}, content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
    }
}

@Composable
private fun StatusIcon(icon: ImageVector, description: String) {
    Icon(
        imageVector = icon,
        contentDescription = description,
        tint = Color.White,
        modifier = Modifier.size(12.dp)
    )
}
