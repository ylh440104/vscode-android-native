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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ylh.vscode.model.AppState
import dev.ylh.vscode.theme.VsColors

@Composable
fun BoxScope.QuickPickOverlay(state: AppState) {
    val data = state.quickPick ?: return
    var query by remember(data) { mutableStateOf("") }
    val focusRequester = remember(data) { FocusRequester() }
    LaunchedEffect(data) {
        runCatching { focusRequester.requestFocus() }
    }
    val filtered = data.items.filter {
        it.label.contains(query, ignoreCase = true) || it.detail.contains(query, ignoreCase = true)
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x66000000))
            .clickable { state.hideQuickPick() }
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
        Text(
            text = data.title,
            color = VsColors.description,
            fontSize = 11.sp,
            modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 6.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(VsColors.inputBackground)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            if (query.isEmpty()) {
                Text(text = "Type to filter", color = VsColors.inputPlaceholder, fontSize = 13.sp)
            }
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(color = VsColors.inputForeground, fontSize = 13.sp),
                cursorBrush = SolidColor(VsColors.cursor),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState())
        ) {
            filtered.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clickable {
                            item.action()
                            state.hideQuickPick()
                        }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = item.label, color = VsColors.foreground, fontSize = 13.sp)
                    Spacer(modifier = Modifier.weight(1f))
                    Text(text = item.detail, color = VsColors.description, fontSize = 11.sp)
                }
            }
        }
    }
}
