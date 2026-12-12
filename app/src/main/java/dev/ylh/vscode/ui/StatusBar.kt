package dev.ylh.vscode.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ylh.vscode.model.ActivityView
import dev.ylh.vscode.model.AppState
import dev.ylh.vscode.model.PanelTab
import dev.ylh.vscode.theme.VsColors
import dev.ylh.vscode.theme.VsDimens

@Composable
fun StatusBar(state: AppState) {
    val doc = state.activeDoc
    val position = doc?.cursorPosition() ?: (1 to 1)
    val diagnostics = androidx.compose.runtime.remember(doc?.text) { state.diagnostics() }
    val errorCount = diagnostics.count { it.severity == dev.ylh.vscode.model.DiagnosticSeverity.ERROR }
    Row(
        modifier = Modifier.fillMaxWidth().height(VsDimens.statusBarHeight).background(VsColors.statusBar).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.clickable { state.setView(ActivityView.SOURCE_CONTROL) }.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.CallSplit,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = if (state.git.isRepository()) state.git.branch() else "main*", color = Color.White, fontSize = 11.sp)
        }
        Spacer(modifier = Modifier.width(10.dp))
        Row(
            modifier = Modifier.clickable { state.showPanel(PanelTab.PROBLEMS) }.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Error,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(12.dp)
            )
            Text(text = " " + errorCount, color = Color.White, fontSize = 11.sp)
        }
        Spacer(modifier = Modifier.width(4.dp))
        Row(
            modifier = Modifier.clickable { state.showPanel(PanelTab.PROBLEMS) }.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
        Text(
            text = "Spaces: " + state.settings.tabSize,
            color = Color.White,
            fontSize = 11.sp,
            modifier = Modifier.clickable { state.pickIndentation() }
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = "UTF-8",
            color = Color.White,
            fontSize = 11.sp,
            modifier = Modifier.clickable { state.pickEncoding() }
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = if (doc?.eol == "\r\n") "CRLF" else "LF",
            color = Color.White,
            fontSize = 11.sp,
            modifier = Modifier.clickable { state.pickEndOfLine() }
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = doc?.language?.displayName ?: "Plain Text",
            color = Color.White,
            fontSize = 11.sp,
            modifier = Modifier.clickable { state.pickLanguage() }
        )
        Spacer(modifier = Modifier.width(16.dp))
        Icon(
            imageVector = Icons.Filled.Notifications,
            contentDescription = "Notifications",
            tint = Color.White,
            modifier = Modifier.size(12.dp).clickable { state.statusMessage = "No new notifications" }
        )
    }
}
