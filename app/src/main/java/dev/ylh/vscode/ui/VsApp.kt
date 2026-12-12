package dev.ylh.vscode.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ylh.vscode.model.AppState
import dev.ylh.vscode.theme.VsColors
import dev.ylh.vscode.theme.VsDimens
import dev.ylh.vscode.theme.vsColorScheme
import kotlinx.coroutines.delay

@Composable
fun VsApp(state: AppState) {
    MaterialTheme(colorScheme = vsColorScheme()) {
        LaunchedEffect(state.statusMessage) {
            if (state.statusMessage.isNotEmpty()) {
                delay(2600)
                state.statusMessage = ""
            }
        }
        Box(modifier = Modifier.fillMaxSize().background(VsColors.editorBackground)) {
            if (state.zenMode) {
                Column(modifier = Modifier.fillMaxSize()) {
                    EditorArea(state, Modifier.fillMaxSize())
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .background(VsColors.widgetBackground)
                        .clickable { state.toggleZen() }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(text = "Exit Zen Mode", color = VsColors.foreground, fontSize = 11.sp)
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    TitleBar(state)
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        ActivityBar(state)
                        if (state.sidebarVisible) {
                            SideBar(state, Modifier.width(VsDimens.sideBarWidth).fillMaxHeight())
                        }
                        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            EditorArea(state, Modifier.weight(1f).fillMaxWidth())
                            if (state.panelVisible) {
                                Panel(state, Modifier.height(240.dp))
                            }
                        }
                    }
                    StatusBar(state)
                }
            }
            if (state.statusMessage.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 40.dp)
                        .background(VsColors.widgetBackground)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(text = state.statusMessage, color = VsColors.foreground, fontSize = 12.sp)
                }
            }
            if (state.paletteVisible) {
                CommandPalette(state)
            }
            if (state.quickPick != null) {
                QuickPickOverlay(state)
            }
            AppDialogs(state)
        }
    }
}
