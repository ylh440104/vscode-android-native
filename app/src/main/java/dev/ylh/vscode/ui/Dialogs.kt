package dev.ylh.vscode.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ylh.vscode.model.AppState
import dev.ylh.vscode.theme.VsColors

@Composable
fun AppDialogs(state: AppState) {
    val input = state.inputDialog
    if (input != null) {
        var value by remember(input) { mutableStateOf(input.initial) }
        AlertDialog(
            onDismissRequest = { state.inputDialog = null },
            containerColor = VsColors.widgetBackground,
            title = { Text(text = input.title, fontSize = 15.sp, color = VsColors.foreground) },
            text = {
                Column {
                    Text(text = input.message, fontSize = 12.sp, color = VsColors.description)
                    Box(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(VsColors.inputBackground)
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        BasicTextField(
                            value = value,
                            onValueChange = { value = it },
                            singleLine = true,
                            textStyle = TextStyle(color = VsColors.inputForeground, fontSize = 13.sp),
                            cursorBrush = SolidColor(VsColors.cursor),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    state.inputDialog = null
                    input.onConfirm(value)
                }) {
                    Text(text = "OK", color = VsColors.focusBorder)
                }
            },
            dismissButton = {
                TextButton(onClick = { state.inputDialog = null }) {
                    Text(text = "Cancel", color = VsColors.description)
                }
            }
        )
    }

    val confirm = state.confirmDialog
    if (confirm != null) {
        AlertDialog(
            onDismissRequest = { state.confirmDialog = null },
            containerColor = VsColors.widgetBackground,
            title = { Text(text = confirm.title, fontSize = 15.sp, color = VsColors.foreground) },
            text = { Text(text = confirm.message, fontSize = 12.sp, color = VsColors.description) },
            confirmButton = {
                TextButton(onClick = {
                    state.confirmDialog = null
                    confirm.onConfirm()
                }) {
                    Text(text = "Delete", color = VsColors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { state.confirmDialog = null }) {
                    Text(text = "Cancel", color = VsColors.description)
                }
            }
        )
    }

    if (state.aboutVisible) {
        AlertDialog(
            onDismissRequest = { state.aboutVisible = false },
            containerColor = VsColors.widgetBackground,
            title = { Text(text = "Visual Studio Code", fontSize = 16.sp, color = VsColors.foreground) },
            text = {
                Column {
                    Text(text = "Version 1.150.0", fontSize = 12.sp, color = VsColors.description)
                    Text(text = "Commit 6a44c35", fontSize = 12.sp, color = VsColors.description)
                    Text(text = "Date 2026-12-06", fontSize = 12.sp, color = VsColors.description)
                    Text(text = "Electron 34.2.0", fontSize = 12.sp, color = VsColors.description)
                    Text(text = "Chromium 132.0.6834.210", fontSize = 12.sp, color = VsColors.description)
                    Text(text = "Android native build", fontSize = 12.sp, color = VsColors.description)
                    Box(modifier = Modifier.height(8.dp))
                    Text(text = "Native Android port of the Visual Studio Code workbench.", fontSize = 12.sp, color = VsColors.foreground)
                }
            },
            confirmButton = {
                TextButton(onClick = { state.aboutVisible = false }) {
                    Text(text = "Close", color = VsColors.focusBorder)
                }
            }
        )
    }
}
