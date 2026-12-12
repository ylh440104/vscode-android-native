package dev.ylh.vscode.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class VsTheme(val key: String, val label: String) {
    DARK_MODERN("dark-modern", "Dark Modern"),
    LIGHT_MODERN("light-modern", "Light Modern"),
    HIGH_CONTRAST("high-contrast", "High Contrast")
}

object VsColors {
    var titleBarActive by mutableStateOf(Color(0xFF3C3C3C))
    var titleBarInactive by mutableStateOf(Color(0xFF2D2D2D))
    var activityBarBackground by mutableStateOf(Color(0xFF333333))
    var activityBarInactive by mutableStateOf(Color(0xFF858585))
    var activityBarActive by mutableStateOf(Color(0xFFFFFFFF))
    var sideBarBackground by mutableStateOf(Color(0xFF252526))
    var sideBarSectionHeader by mutableStateOf(Color(0xFF252526))
    var editorBackground by mutableStateOf(Color(0xFF1E1E1E))
    var editorForeground by mutableStateOf(Color(0xFFD4D4D4))
    var foreground by mutableStateOf(Color(0xFFCCCCCC))
    var description by mutableStateOf(Color(0xFF9D9D9D))
    var statusBar by mutableStateOf(Color(0xFF007ACC))
    var statusBarNoFolder by mutableStateOf(Color(0xFF68217A))
    var tabActiveBackground by mutableStateOf(Color(0xFF1E1E1E))
    var tabInactiveBackground by mutableStateOf(Color(0xFF2D2D2D))
    var tabActiveForeground by mutableStateOf(Color(0xFFFFFFFF))
    var tabInactiveForeground by mutableStateOf(Color(0xFF9D9D9D))
    var tabActiveBorderTop by mutableStateOf(Color(0xFF007ACC))
    var tabBorder by mutableStateOf(Color(0xFF252526))
    var listHover by mutableStateOf(Color(0xFF2A2D2E))
    var listSelection by mutableStateOf(Color(0xFF37373D))
    var listSelectionInactive by mutableStateOf(Color(0xFF37373D))
    var inputBackground by mutableStateOf(Color(0xFF3C3C3C))
    var inputForeground by mutableStateOf(Color(0xFFCCCCCC))
    var inputPlaceholder by mutableStateOf(Color(0xFF989898))
    var widgetBackground by mutableStateOf(Color(0xFF252526))
    var widgetBorder by mutableStateOf(Color(0xFF454545))
    var shadow by mutableStateOf(Color(0x59000000))
    var lineNumber by mutableStateOf(Color(0xFF858585))
    var cursor by mutableStateOf(Color(0xFFAEAFAD))
    var badge by mutableStateOf(Color(0xFF4D4D4D))
    var badgeForeground by mutableStateOf(Color(0xFFFFFFFF))
    var error by mutableStateOf(Color(0xFFF48771))
    var warning by mutableStateOf(Color(0xFFCCA700))
    var success by mutableStateOf(Color(0xFF89D185))
    var focusBorder by mutableStateOf(Color(0xFF007FD4))
    var separator by mutableStateOf(Color(0xFF3C3C3C))
    var notificationBadge by mutableStateOf(Color(0xFF007ACC))
}

object VsSyntax {
    var keyword by mutableStateOf(Color(0xFF569CD6))
    var control by mutableStateOf(Color(0xFFC586C0))
    var type by mutableStateOf(Color(0xFF4EC9B0))
    var string by mutableStateOf(Color(0xFFCE9178))
    var number by mutableStateOf(Color(0xFFB5CEA8))
    var comment by mutableStateOf(Color(0xFF6A9955))
    var function by mutableStateOf(Color(0xFFDCDCAA))
    var variable by mutableStateOf(Color(0xFF9CDCFE))
    var constant by mutableStateOf(Color(0xFF4FC1FF))
    var tag by mutableStateOf(Color(0xFF569CD6))
    var attribute by mutableStateOf(Color(0xFF9CDCFE))
    var plain by mutableStateOf(Color(0xFFD4D4D4))
    var heading by mutableStateOf(Color(0xFF569CD6))
    var marker by mutableStateOf(Color(0xFF569CD6))
    var link by mutableStateOf(Color(0xFF4FC1FF))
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

private class Palette(
    val editorBackground: Color,
    val sideBarBackground: Color,
    val activityBarBackground: Color,
    val activityBarInactive: Color,
    val activityBarActive: Color,
    val titleBar: Color,
    val statusBar: Color,
    val foreground: Color,
    val description: Color,
    val editorForeground: Color,
    val lineNumber: Color,
    val cursor: Color,
    val tabActiveBackground: Color,
    val tabInactiveBackground: Color,
    val tabActiveForeground: Color,
    val tabInactiveForeground: Color,
    val tabActiveBorderTop: Color,
    val listSelection: Color,
    val inputBackground: Color,
    val inputForeground: Color,
    val inputPlaceholder: Color,
    val widgetBackground: Color,
    val widgetBorder: Color,
    val separator: Color,
    val focusBorder: Color,
    val error: Color,
    val warning: Color,
    val success: Color,
    val badge: Color,
    val badgeForeground: Color,
    val keyword: Color,
    val control: Color,
    val type: Color,
    val string: Color,
    val number: Color,
    val comment: Color,
    val function: Color,
    val variable: Color,
    val constant: Color,
    val tag: Color,
    val attribute: Color,
    val heading: Color,
    val marker: Color,
    val link: Color
)

private val darkModernPalette = Palette(
    editorBackground = Color(0xFF1E1E1E),
    sideBarBackground = Color(0xFF252526),
    activityBarBackground = Color(0xFF333333),
    activityBarInactive = Color(0xFF858585),
    activityBarActive = Color(0xFFFFFFFF),
    titleBar = Color(0xFF3C3C3C),
    statusBar = Color(0xFF007ACC),
    foreground = Color(0xFFCCCCCC),
    description = Color(0xFF9D9D9D),
    editorForeground = Color(0xFFD4D4D4),
    lineNumber = Color(0xFF858585),
    cursor = Color(0xFFAEAFAD),
    tabActiveBackground = Color(0xFF1E1E1E),
    tabInactiveBackground = Color(0xFF2D2D2D),
    tabActiveForeground = Color(0xFFFFFFFF),
    tabInactiveForeground = Color(0xFF9D9D9D),
    tabActiveBorderTop = Color(0xFF007ACC),
    listSelection = Color(0xFF37373D),
    inputBackground = Color(0xFF3C3C3C),
    inputForeground = Color(0xFFCCCCCC),
    inputPlaceholder = Color(0xFF989898),
    widgetBackground = Color(0xFF252526),
    widgetBorder = Color(0xFF454545),
    separator = Color(0xFF3C3C3C),
    focusBorder = Color(0xFF007FD4),
    error = Color(0xFFF48771),
    warning = Color(0xFFCCA700),
    success = Color(0xFF89D185),
    badge = Color(0xFF4D4D4D),
    badgeForeground = Color(0xFFFFFFFF),
    keyword = Color(0xFF569CD6),
    control = Color(0xFFC586C0),
    type = Color(0xFF4EC9B0),
    string = Color(0xFFCE9178),
    number = Color(0xFFB5CEA8),
    comment = Color(0xFF6A9955),
    function = Color(0xFFDCDCAA),
    variable = Color(0xFF9CDCFE),
    constant = Color(0xFF4FC1FF),
    tag = Color(0xFF569CD6),
    attribute = Color(0xFF9CDCFE),
    heading = Color(0xFF569CD6),
    marker = Color(0xFF569CD6),
    link = Color(0xFF4FC1FF)
)

private val lightModernPalette = Palette(
    editorBackground = Color(0xFFFFFFFF),
    sideBarBackground = Color(0xFFF8F8F8),
    activityBarBackground = Color(0xFFF8F8F8),
    activityBarInactive = Color(0xFF616161),
    activityBarActive = Color(0xFF1F1F1F),
    titleBar = Color(0xFFDDDDDD),
    statusBar = Color(0xFF007ACC),
    foreground = Color(0xFF3B3B3B),
    description = Color(0xFF6F6F6F),
    editorForeground = Color(0xFF000000),
    lineNumber = Color(0xFF6E7681),
    cursor = Color(0xFF000000),
    tabActiveBackground = Color(0xFFFFFFFF),
    tabInactiveBackground = Color(0xFFECECEC),
    tabActiveForeground = Color(0xFF1F1F1F),
    tabInactiveForeground = Color(0xFF6F6F6F),
    tabActiveBorderTop = Color(0xFF007ACC),
    listSelection = Color(0xFFE4E6F1),
    inputBackground = Color(0xFFFFFFFF),
    inputForeground = Color(0xFF3B3B3B),
    inputPlaceholder = Color(0xFF8B8B8B),
    widgetBackground = Color(0xFFF8F8F8),
    widgetBorder = Color(0xFFC8C8C8),
    separator = Color(0xFFE5E5E5),
    focusBorder = Color(0xFF0090F1),
    error = Color(0xFFE51400),
    warning = Color(0xFFBF8803),
    success = Color(0xFF388A34),
    badge = Color(0xFFCCCCCC),
    badgeForeground = Color(0xFF333333),
    keyword = Color(0xFF0000FF),
    control = Color(0xFFAF00DB),
    type = Color(0xFF267F99),
    string = Color(0xFFA31515),
    number = Color(0xFF098658),
    comment = Color(0xFF008000),
    function = Color(0xFF795E26),
    variable = Color(0xFF001080),
    constant = Color(0xFF0070C1),
    tag = Color(0xFF800000),
    attribute = Color(0xFFFF0000),
    heading = Color(0xFF800000),
    marker = Color(0xFF0000FF),
    link = Color(0xFF0066BF)
)

private val highContrastPalette = Palette(
    editorBackground = Color(0xFF000000),
    sideBarBackground = Color(0xFF000000),
    activityBarBackground = Color(0xFF000000),
    activityBarInactive = Color(0xFFCCCCCC),
    activityBarActive = Color(0xFFFFFFFF),
    titleBar = Color(0xFF000000),
    statusBar = Color(0xFF000000),
    foreground = Color(0xFFFFFFFF),
    description = Color(0xFFCCCCCC),
    editorForeground = Color(0xFFFFFFFF),
    lineNumber = Color(0xFFFFFFFF),
    cursor = Color(0xFFFFFFFF),
    tabActiveBackground = Color(0xFF000000),
    tabInactiveBackground = Color(0xFF000000),
    tabActiveForeground = Color(0xFFFFFFFF),
    tabInactiveForeground = Color(0xFFCCCCCC),
    tabActiveBorderTop = Color(0xFFF38518),
    listSelection = Color(0xFF0F4A85),
    inputBackground = Color(0xFF000000),
    inputForeground = Color(0xFFFFFFFF),
    inputPlaceholder = Color(0xFFCCCCCC),
    widgetBackground = Color(0xFF000000),
    widgetBorder = Color(0xFF6FC3DF),
    separator = Color(0xFF6FC3DF),
    focusBorder = Color(0xFFF38518),
    error = Color(0xFFFF6B6B),
    warning = Color(0xFFFFCC00),
    success = Color(0xFF89D185),
    badge = Color(0xFF000000),
    badgeForeground = Color(0xFFFFFFFF),
    keyword = Color(0xFF569CD6),
    control = Color(0xFFC586C0),
    type = Color(0xFF4EC9B0),
    string = Color(0xFFCE9178),
    number = Color(0xFFB5CEA8),
    comment = Color(0xFF7CA668),
    function = Color(0xFFDCDCAA),
    variable = Color(0xFF9CDCFE),
    constant = Color(0xFF4FC1FF),
    tag = Color(0xFF569CD6),
    attribute = Color(0xFF9CDCFE),
    heading = Color(0xFF569CD6),
    marker = Color(0xFF569CD6),
    link = Color(0xFF4FC1FF)
)

fun applyTheme(theme: VsTheme) {
    val palette = when (theme) {
        VsTheme.DARK_MODERN -> darkModernPalette
        VsTheme.LIGHT_MODERN -> lightModernPalette
        VsTheme.HIGH_CONTRAST -> highContrastPalette
    }
    VsColors.editorBackground = palette.editorBackground
    VsColors.sideBarBackground = palette.sideBarBackground
    VsColors.sideBarSectionHeader = palette.sideBarBackground
    VsColors.activityBarBackground = palette.activityBarBackground
    VsColors.activityBarInactive = palette.activityBarInactive
    VsColors.activityBarActive = palette.activityBarActive
    VsColors.titleBarActive = palette.titleBar
    VsColors.titleBarInactive = palette.titleBar
    VsColors.statusBar = palette.statusBar
    VsColors.statusBarNoFolder = if (theme == VsTheme.LIGHT_MODERN) Color(0xFF007ACC) else Color(0xFF68217A)
    VsColors.foreground = palette.foreground
    VsColors.description = palette.description
    VsColors.editorForeground = palette.editorForeground
    VsColors.lineNumber = palette.lineNumber
    VsColors.cursor = palette.cursor
    VsColors.tabActiveBackground = palette.tabActiveBackground
    VsColors.tabInactiveBackground = palette.tabInactiveBackground
    VsColors.tabActiveForeground = palette.tabActiveForeground
    VsColors.tabInactiveForeground = palette.tabInactiveForeground
    VsColors.tabActiveBorderTop = palette.tabActiveBorderTop
    VsColors.tabBorder = palette.sideBarBackground
    VsColors.listSelection = palette.listSelection
    VsColors.listSelectionInactive = palette.listSelection
    VsColors.listHover = palette.listSelection
    VsColors.inputBackground = palette.inputBackground
    VsColors.inputForeground = palette.inputForeground
    VsColors.inputPlaceholder = palette.inputPlaceholder
    VsColors.widgetBackground = palette.widgetBackground
    VsColors.widgetBorder = palette.widgetBorder
    VsColors.separator = palette.separator
    VsColors.focusBorder = palette.focusBorder
    VsColors.error = palette.error
    VsColors.warning = palette.warning
    VsColors.success = palette.success
    VsColors.badge = palette.badge
    VsColors.badgeForeground = palette.badgeForeground
    VsColors.notificationBadge = palette.focusBorder
    VsColors.shadow = Color(0x55000000)
    VsSyntax.keyword = palette.keyword
    VsSyntax.control = palette.control
    VsSyntax.type = palette.type
    VsSyntax.string = palette.string
    VsSyntax.number = palette.number
    VsSyntax.comment = palette.comment
    VsSyntax.function = palette.function
    VsSyntax.variable = palette.variable
    VsSyntax.constant = palette.constant
    VsSyntax.tag = palette.tag
    VsSyntax.attribute = palette.attribute
    VsSyntax.plain = palette.editorForeground
    VsSyntax.heading = palette.heading
    VsSyntax.marker = palette.marker
    VsSyntax.link = palette.link
}

fun vsColorScheme(): ColorScheme = darkColorScheme(
    primary = VsColors.focusBorder,
    onPrimary = Color(0xFFFFFFFF),
    background = VsColors.editorBackground,
    onBackground = VsColors.foreground,
    surface = VsColors.widgetBackground,
    onSurface = VsColors.foreground,
    secondary = VsColors.focusBorder,
    onSecondary = Color(0xFFFFFFFF)
)
