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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ylh.vscode.model.AppState
import dev.ylh.vscode.model.PanelTab
import dev.ylh.vscode.model.TerminalLineKind
import dev.ylh.vscode.theme.VsColors
import kotlinx.coroutines.launch

@Composable
fun Panel(state: AppState, modifier: Modifier) {
    Column(modifier = modifier.fillMaxWidth().background(VsColors.editorBackground)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(35.dp).background(VsColors.sideBarBackground),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PanelTab.entries.forEach { tab ->
                PanelTabHeader(tab, state.panelTab == tab) { state.showPanel(tab) }
            }
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier.size(30.dp).clickable { state.togglePanel() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close Panel",
                    tint = VsColors.foreground,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (state.panelTab) {
                PanelTab.PROBLEMS -> ProblemsView(state)
                PanelTab.OUTPUT -> OutputView(state)
                PanelTab.DEBUG_CONSOLE -> DebugConsoleView(state)
                PanelTab.TERMINAL -> TerminalView(state)
            }
        }
    }
}

@Composable
private fun PanelTabHeader(tab: PanelTab, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(35.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column {
            Text(
                text = tab.title.uppercase(),
                color = if (active) VsColors.foreground else VsColors.description,
                fontSize = 11.sp,
                letterSpacing = 0.6.sp
            )
            if (active) {
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(VsColors.focusBorder))
            }
        }
    }
}

@Composable
private fun TerminalView(state: AppState) {
    val scope = rememberCoroutineScope()
    var command by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(state.terminal.lines.size) {
        if (state.terminal.lines.isNotEmpty()) {
            listState.scrollToItem(state.terminal.lines.lastIndex)
        }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            items(state.terminal.lines.size) { index ->
                val line = state.terminal.lines[index]
                val color = when (line.kind) {
                    TerminalLineKind.INPUT -> Color(0xFFDCDCAA)
                    TerminalLineKind.OUTPUT -> Color(0xFFCCCCCC)
                    TerminalLineKind.SYSTEM -> Color(0xFF6A9955)
                }
                Text(
                    text = line.text,
                    color = color,
                    fontSize = state.settings.terminalFontSize.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = (state.settings.terminalFontSize + 5).sp
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "\u0024",
                color = Color(0xFF89D185),
                fontSize = state.settings.terminalFontSize.sp,
                fontFamily = FontFamily.Monospace
            )
            BasicTextField(
                value = command,
                onValueChange = { command = it },
                singleLine = true,
                textStyle = TextStyle(color = Color(0xFFCCCCCC), fontSize = state.settings.terminalFontSize.sp, fontFamily = FontFamily.Monospace),
                cursorBrush = SolidColor(VsColors.cursor),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    val pending = command
                    command = ""
                    scope.launch {
                        state.terminal.run(pending, state.workspace.root)
                    }
                }),
                modifier = Modifier.weight(1f).padding(start = 8.dp)
            )
        }
    }
}

@Composable
private fun ProblemsView(state: AppState) {
    val doc = state.activeDoc
    val diagnostics = remember(doc?.text) { state.diagnostics() }
    if (diagnostics.isEmpty()) {
        Row(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = VsColors.success,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "No problems have been detected in the workspace.",
                color = VsColors.foreground,
                fontSize = 13.sp
            )
        }
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(diagnostics.size) { index ->
            val diagnostic = diagnostics[index]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .clickable {
                        doc?.let { document ->
                            val text = document.value.text
                            var offset = 0
                            var current = 1
                            while (current < diagnostic.line && offset < text.length) {
                                val next = text.indexOf('\n', offset)
                                if (next < 0) {
                                    break
                                }
                                offset = next + 1
                                current++
                            }
                            document.update(document.value.copy(selection = TextRange(offset.coerceIn(0, text.length))))
                        }
                    }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Error,
                    contentDescription = null,
                    tint = VsColors.error,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = diagnostic.message, color = VsColors.foreground, fontSize = 12.sp)
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = (doc?.file?.name ?: "") + "  " + diagnostic.line + ":" + diagnostic.column,
                    color = VsColors.description,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun OutputView(state: AppState) {
    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Text(text = "[workbench] Native Android workbench started", color = VsColors.foreground, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
        Text(text = "[workbench] Workspace: " + state.workspace.root.absolutePath, color = VsColors.foreground, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
        Text(text = "[workbench] Active editor: " + (state.activeDoc?.file?.name ?: "none"), color = VsColors.foreground, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun DebugConsoleView(state: AppState) {
    Row(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Filled.Delete,
            contentDescription = null,
            tint = VsColors.description,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Debug console is not attached to a session.",
            color = VsColors.description,
            fontSize = 13.sp
        )
    }
}
