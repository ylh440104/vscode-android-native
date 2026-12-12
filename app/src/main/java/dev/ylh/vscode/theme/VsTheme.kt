package dev.ylh.vscode.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object VsColors {
    val titleBarActive = Color(0xFF3C3C3C)
    val titleBarInactive = Color(0xFF2D2D2D)
    val activityBarBackground = Color(0xFF333333)
    val activityBarInactive = Color(0xFF858585)
    val activityBarActive = Color(0xFFFFFFFF)
    val sideBarBackground = Color(0xFF252526)
    val sideBarSectionHeader = Color(0xFF252526)
    val editorBackground = Color(0xFF1E1E1E)
    val editorForeground = Color(0xFFD4D4D4)
    val foreground = Color(0xFFCCCCCC)
    val description = Color(0xFF9D9D9D)
    val statusBar = Color(0xFF007ACC)
    val statusBarNoFolder = Color(0xFF68217A)
    val tabActiveBackground = Color(0xFF1E1E1E)
    val tabInactiveBackground = Color(0xFF2D2D2D)
    val tabActiveForeground = Color(0xFFFFFFFF)
    val tabInactiveForeground = Color(0xFF9D9D9D)
    val tabActiveBorderTop = Color(0xFF007ACC)
    val tabBorder = Color(0xFF252526)
    val listHover = Color(0xFF2A2D2E)
    val listSelection = Color(0xFF37373D)
    val listSelectionInactive = Color(0xFF37373D)
    val inputBackground = Color(0xFF3C3C3C)
    val inputForeground = Color(0xFFCCCCCC)
    val inputPlaceholder = Color(0xFF989898)
    val widgetBackground = Color(0xFF252526)
    val widgetBorder = Color(0xFF454545)
    val shadow = Color(0x59000000)
    val lineNumber = Color(0xFF858585)
    val cursor = Color(0xFFAEAFAD)
    val badge = Color(0xFF4D4D4D)
    val badgeForeground = Color(0xFFFFFFFF)
    val error = Color(0xFFF48771)
    val warning = Color(0xFFCCA700)
    val success = Color(0xFF89D185)
    val focusBorder = Color(0xFF007FD4)
    val separator = Color(0xFF3C3C3C)
    val notificationBadge = Color(0xFF007ACC)
}

object VsSyntax {
    val keyword = Color(0xFF569CD6)
    val control = Color(0xFFC586C0)
    val type = Color(0xFF4EC9B0)
    val string = Color(0xFFCE9178)
    val number = Color(0xFFB5CEA8)
    val comment = Color(0xFF6A9955)
    val function = Color(0xFFDCDCAA)
    val variable = Color(0xFF9CDCFE)
    val constant = Color(0xFF4FC1FF)
    val tag = Color(0xFF569CD6)
    val attribute = Color(0xFF9CDCFE)
    val plain = Color(0xFFD4D4D4)
    val heading = Color(0xFF569CD6)
    val marker = Color(0xFF569CD6)
    val link = Color(0xFF4FC1FF)
}

object VsDimens {
    val titleBarHeight = 35.dp
    val activityBarWidth = 48.dp
    val sideBarWidth = 300.dp
    val tabHeight = 35.dp
    val breadcrumbHeight = 22.dp
    val statusBarHeight = 22.dp
    val rowHeight = 22.dp
}

val VsColorScheme = darkColorScheme(
    primary = Color(0xFF007ACC),
    onPrimary = Color(0xFFFFFFFF),
    background = Color(0xFF1E1E1E),
    onBackground = Color(0xFFCCCCCC),
    surface = Color(0xFF252526),
    onSurface = Color(0xFFCCCCCC),
    secondary = Color(0xFF007ACC),
    onSecondary = Color(0xFFFFFFFF)
)
