package dev.ylh.vscode.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ylh.vscode.R
import dev.ylh.vscode.editor.HighlightTransformation
import dev.ylh.vscode.model.AppState
import dev.ylh.vscode.model.OpenDocument
import dev.ylh.vscode.theme.VsColors
import dev.ylh.vscode.theme.VsDimens

@Composable
fun EditorArea(state: AppState, modifier: Modifier) {
    val doc = state.activeDoc
    Column(modifier = modifier.background(VsColors.editorBackground)) {
        if (doc == null) {
            WelcomePane(state, Modifier.weight(1f))
        } else {
            TabBar(state)
            Breadcrumbs(doc)
            CodeEditor(doc, Modifier.weight(1f))
        }
    }
}

@Composable
private fun TabBar(state: AppState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(VsDimens.tabHeight)
            .background(VsColors.sideBarBackground)
    ) {
        Row(modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
            state.openDocs.forEachIndexed { index, doc ->
                TabItem(state, doc, index)
            }
        }
        Box(
            modifier = Modifier
                .width(36.dp)
                .fillMaxHeight()
                .clickable { state.statusMessage = "Editor actions" },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.MoreHoriz,
                contentDescription = "More Actions",
                tint = VsColors.foreground,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun TabItem(state: AppState, doc: OpenDocument, index: Int) {
    val active = state.activeIndex == index
    val width = (doc.file.name.length * 7 + 46).dp.coerceIn(110.dp, 240.dp)
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .background(if (active) VsColors.tabActiveBackground else VsColors.tabInactiveBackground)
            .clickable { state.select(index) }
    ) {
        if (active) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(VsColors.tabActiveBorderTop)
                    .align(Alignment.TopCenter)
            )
        }
        Row(
            modifier = Modifier.fillMaxSize().padding(start = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.InsertDriveFile,
                contentDescription = null,
                tint = fileIconColor(doc.file.name),
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = doc.file.name,
                color = if (active) VsColors.tabActiveForeground else VsColors.tabInactiveForeground,
                fontSize = 12.sp,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            if (doc.dirty) {
                Box(modifier = Modifier.size(8.dp).background(VsColors.foreground, CircleShape))
            } else {
                Box(
                    modifier = Modifier.size(16.dp).clickable { state.close(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = VsColors.tabInactiveForeground,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun Breadcrumbs(doc: OpenDocument) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(VsDimens.breadcrumbHeight)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.Folder,
            contentDescription = null,
            tint = Color(0xFFC09553),
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = doc.file.parentFile?.name ?: "", color = VsColors.description, fontSize = 12.sp)
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = VsColors.description,
            modifier = Modifier.size(14.dp)
        )
        Icon(
            imageVector = Icons.Filled.InsertDriveFile,
            contentDescription = null,
            tint = fileIconColor(doc.file.name),
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = doc.file.name, color = VsColors.description, fontSize = 12.sp)
    }
}

@Composable
private fun CodeEditor(doc: OpenDocument, modifier: Modifier) {
    val scrollState = rememberScrollState()
    val lines = doc.text.split('\n')
    val transformation = remember(doc.language) { HighlightTransformation(doc.language) }
    Row(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
    ) {
        Column(
            modifier = Modifier
                .width(62.dp)
                .padding(top = 8.dp, end = 14.dp),
            horizontalAlignment = Alignment.End
        ) {
            lines.indices.forEach { index ->
                Text(
                    text = (index + 1).toString(),
                    color = VsColors.lineNumber,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 20.sp
                )
            }
        }
        BasicTextField(
            value = doc.value,
            onValueChange = { doc.update(it) },
            modifier = Modifier.weight(1f).padding(top = 8.dp, end = 12.dp, bottom = 12.dp),
            textStyle = TextStyle(
                color = VsColors.editorForeground,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
                lineHeight = 20.sp
            ),
            cursorBrush = SolidColor(VsColors.cursor),
            visualTransformation = transformation
        )
    }
}

@Composable
private fun WelcomePane(state: AppState, modifier: Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher),
                contentDescription = null,
                modifier = Modifier.size(76.dp)
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "Visual Studio Code",
                color = VsColors.foreground,
                fontSize = 28.sp,
                fontWeight = FontWeight.Light
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = "Editing evolved", color = VsColors.description, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(30.dp))
            Row {
                WelcomeLink("New File", Icons.Filled.Add) { state.newFile() }
                Spacer(modifier = Modifier.width(26.dp))
                WelcomeLink("Command Palette", Icons.Filled.Search) { state.showPalette() }
            }
        }
    }
}

@Composable
private fun WelcomeLink(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFF3794FF),
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            color = Color(0xFF3794FF),
            fontSize = 13.sp,
            modifier = Modifier.clickable(onClick = onClick)
        )
    }
}
