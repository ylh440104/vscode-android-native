package dev.ylh.vscode.ui

import androidx.compose.foundation.background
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
import dev.ylh.vscode.model.AppState
import dev.ylh.vscode.model.OpenDocument
import dev.ylh.vscode.theme.VsColors
import dev.ylh.vscode.theme.VsDimens

@Composable
fun StatusBar(state: AppState) {
    val doc = state.activeDoc
    val position = cursorPosition(doc)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(VsDimens.statusBarHeight)
            .background(VsColors.statusBar)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.CallSplit,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = "main", color = Color.White, fontSize = 11.sp)
        Spacer(modifier = Modifier.width(12.dp))
        Icon(
            imageVector = Icons.Filled.Error,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(12.dp)
        )
        Text(text = " 0", color = Color.White, fontSize = 11.sp)
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(12.dp)
        )
        Text(text = " 0", color = Color.White, fontSize = 11.sp)
        Spacer(modifier = Modifier.weight(1f))
        Text(text = "Ln " + position.first + ", Col " + position.second, color = Color.White, fontSize = 11.sp)
        Spacer(modifier = Modifier.width(16.dp))
        Text(text = "Spaces: 4", color = Color.White, fontSize = 11.sp)
        Spacer(modifier = Modifier.width(16.dp))
        Text(text = "UTF-8", color = Color.White, fontSize = 11.sp)
        Spacer(modifier = Modifier.width(16.dp))
        Text(text = "LF", color = Color.White, fontSize = 11.sp)
        Spacer(modifier = Modifier.width(16.dp))
        Text(text = doc?.language?.displayName ?: "Plain Text", color = Color.White, fontSize = 11.sp)
        Spacer(modifier = Modifier.width(16.dp))
        Icon(
            imageVector = Icons.Filled.Notifications,
            contentDescription = "Notifications",
            tint = Color.White,
            modifier = Modifier.size(12.dp)
        )
    }
}

private fun cursorPosition(doc: OpenDocument?): Pair<Int, Int> {
    if (doc == null) {
        return 1 to 1
    }
    val offset = doc.value.selection.start.coerceIn(0, doc.text.length)
    val before = doc.text.substring(0, offset)
    val line = before.count { it == '\n' } + 1
    val column = offset - before.lastIndexOf('\n')
    return line to column
}
