package dev.ylh.vscode.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import dev.ylh.vscode.model.ActivityView
import dev.ylh.vscode.model.AppState
import dev.ylh.vscode.theme.VsColors
import dev.ylh.vscode.theme.VsDimens

@Composable
fun ActivityBar(state: AppState) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(VsDimens.activityBarWidth)
            .background(VsColors.activityBarBackground),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ActivityButton(
            icon = Icons.Filled.Description,
            label = "Explorer",
            active = state.activeView == ActivityView.EXPLORER && state.sidebarVisible,
            onClick = { state.toggleView(ActivityView.EXPLORER) }
        )
        ActivityButton(
            icon = Icons.Filled.Search,
            label = "Search",
            active = state.activeView == ActivityView.SEARCH && state.sidebarVisible,
            onClick = { state.toggleView(ActivityView.SEARCH) }
        )
        ActivityButton(
            icon = Icons.Filled.AccountTree,
            label = "Source Control",
            active = state.activeView == ActivityView.SOURCE_CONTROL && state.sidebarVisible,
            onClick = { state.toggleView(ActivityView.SOURCE_CONTROL) }
        )
        ActivityButton(
            icon = Icons.Filled.PlayArrow,
            label = "Run and Debug",
            active = state.activeView == ActivityView.RUN && state.sidebarVisible,
            onClick = { state.toggleView(ActivityView.RUN) }
        )
        ActivityButton(
            icon = Icons.Filled.Extension,
            label = "Extensions",
            active = state.activeView == ActivityView.EXTENSIONS && state.sidebarVisible,
            onClick = { state.toggleView(ActivityView.EXTENSIONS) }
        )
        Spacer(modifier = Modifier.weight(1f))
        ActivityButton(
            icon = Icons.Filled.Settings,
            label = "Settings",
            active = state.settingsVisible,
            onClick = {
                if (state.settingsVisible) {
                    state.settingsVisible = false
                } else {
                    state.openSettings()
                }
            }
        )
    }
}

@Composable
private fun ActivityButton(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().height(48.dp).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (active) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(2.dp)
                    .background(VsColors.activityBarActive)
                    .align(Alignment.CenterStart)
            )
        }
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) VsColors.activityBarActive else VsColors.activityBarInactive,
            modifier = Modifier.size(24.dp)
        )
    }
}
