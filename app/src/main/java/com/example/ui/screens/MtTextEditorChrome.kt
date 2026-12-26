package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.WrapText
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowRight
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.FormatIndentDecrease
import androidx.compose.material.icons.filled.FormatIndentIncrease
import androidx.compose.material.icons.filled.FormatLineSpacing
import androidx.compose.material.icons.filled.FormatPaint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.ReadOnlyComposable
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import com.example.viewmodel.EditorKind
import com.example.viewmodel.TextBufferTab
import java.io.File
import java.util.Locale

internal object MtEditorColors {
    val TopBar: Color
        @Composable @ReadOnlyComposable get() = LocalNeonExtras.current.surface
    val SubBar: Color
        @Composable @ReadOnlyComposable get() = LocalNeonExtras.current.surfaceElevated
    val BodyBg: Color
        @Composable @ReadOnlyComposable get() = LocalNeonExtras.current.background
    val GutterDivider: Color
        @Composable @ReadOnlyComposable get() = LocalNeonExtras.current.border
    val MenuBg: Color
        @Composable @ReadOnlyComposable get() = LocalNeonExtras.current.surface
    val DialogBg: Color
        @Composable @ReadOnlyComposable get() = LocalNeonExtras.current.surfaceElevated
    val ActiveDrawerRow: Color
        @Composable @ReadOnlyComposable get() = LocalNeonExtras.current.primaryGlow.copy(alpha = 0.16f)
    val AccentBlue: Color
        @Composable @ReadOnlyComposable get() = LocalNeonExtras.current.primaryGlow
    val AccentBlueSoft: Color
        @Composable @ReadOnlyComposable get() = LocalNeonExtras.current.primaryGlow
    val BrushOrange: Color
        @Composable @ReadOnlyComposable get() = LocalNeonExtras.current.secondaryGlow
    val AmberResults: Color
        @Composable @ReadOnlyComposable get() = LocalNeonExtras.current.warningGlow
    val TextPrimary: Color
        @Composable @ReadOnlyComposable get() = LocalNeonExtras.current.textPrimary
    val TextCode: Color
        @Composable @ReadOnlyComposable get() = LocalNeonExtras.current.textPrimary
    val TextMuted: Color
        @Composable @ReadOnlyComposable get() = LocalNeonExtras.current.textMuted
    val TextDisabled: Color
        @Composable @ReadOnlyComposable get() = LocalNeonExtras.current.textMuted.copy(alpha = 0.45f)
    val LineNum: Color
        @Composable @ReadOnlyComposable get() = LocalNeonExtras.current.textMuted.copy(alpha = 0.72f)
    val SynTag = Color(0xFFD6A954)
    val SynAttr = Color(0xFFB088D8)
    val SynString = Color(0xFF72B886)
    val SynDecl = Color(0xFF69A9C9)
    val SynComment = Color(0xFF888888)
    val SynKeyword = Color(0xFFD6A954)
}

@Composable
internal fun MtEditorMenuRow(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    val fg = if (enabled) MtEditorColors.TextPrimary else MtEditorColors.TextDisabled
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(18.dp))
        Text(
            text = label,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
private fun MtEditorSquareCheckbox(checked: Boolean) {
    Box(
        modifier = Modifier
            .size(18.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(if (checked) MtEditorColors.AccentBlueSoft else Color.Transparent)
            .border(
                width = 1.6.dp,
                color = if (checked) MtEditorColors.AccentBlueSoft else Color(0xFFB0B0B0),
                shape = RoundedCornerShape(2.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
internal fun MtEditorOverflowMenu(
    expanded: Boolean,
    showFileSubmenu: Boolean,
    onToggleFileSubmenu: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    canPrevPos: Boolean,
    canNextPos: Boolean,
    softWrap: Boolean,
    readOnlyMode: Boolean,
    smoothMode: Boolean,
    canReload: Boolean,
    onSaveAs: () -> Unit,
    onExportPlainText: () -> Unit,
    onReloadFile: () -> Unit,
    onStatistics: () -> Unit,
    onSearch: () -> Unit,
    onPrevPosition: () -> Unit,
    onNextPosition: () -> Unit,
    onJumpToLine: () -> Unit,
    onToggleSoftWrap: () -> Unit,
    onToggleReadOnly: () -> Unit,
    onToggleSmoothMode: () -> Unit,
    onPreferences: () -> Unit,
    onCloseFile: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = MtEditorColors.MenuBg,
        modifier = Modifier.width(236.dp)
    ) {
        if (showFileSubmenu) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clickable { onToggleFileSubmenu(false) }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Back",
                    tint = MtEditorColors.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "File",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = MtEditorColors.TextMuted
                )
            }
            HorizontalDivider(color = MtEditorColors.GutterDivider, thickness = 0.8.dp)
            MtEditorMenuRow(Icons.Filled.Save, "Save as") {
                onDismiss()
                onSaveAs()
            }
            MtEditorMenuRow(Icons.Filled.Upload, "Export as plain text") {
                onDismiss()
                onExportPlainText()
            }
            MtEditorMenuRow(Icons.Filled.Refresh, "Reload file", enabled = canReload) {
                onDismiss()
                onReloadFile()
            }
            MtEditorMenuRow(Icons.Filled.Info, "Statistics") {
                onDismiss()
                onStatistics()
            }
        } else {
            MtEditorMenuRow(
                icon = Icons.Filled.Description,
                label = "File",
                trailing = {
                    Icon(
                        imageVector = Icons.Filled.ArrowRight,
                        contentDescription = null,
                        tint = MtEditorColors.TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            ) {
                onToggleFileSubmenu(true)
            }
            MtEditorMenuRow(Icons.Filled.Search, "Search") {
                onDismiss()
                onSearch()
            }
            MtEditorMenuRow(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                label = "Previous position",
                enabled = canPrevPos
            ) {
                onDismiss()
                onPrevPosition()
            }
            MtEditorMenuRow(
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                label = "Next position",
                enabled = canNextPos
            ) {
                onDismiss()
                onNextPosition()
            }
            MtEditorMenuRow(Icons.Filled.FormatLineSpacing, "Jump to line") {
                onDismiss()
                onJumpToLine()
            }
            MtEditorMenuRow(
                icon = Icons.AutoMirrored.Filled.WrapText,
                label = "Soft wrap",
                trailing = { MtEditorSquareCheckbox(softWrap) }
            ) {
                onToggleSoftWrap()
            }
            MtEditorMenuRow(
                icon = Icons.Filled.Visibility,
                label = "Read-only mode",
                trailing = { MtEditorSquareCheckbox(readOnlyMode) }
            ) {
                onToggleReadOnly()
            }
            MtEditorMenuRow(
                icon = Icons.Filled.ShowChart,
                label = "Smooth mode",
                trailing = { MtEditorSquareCheckbox(smoothMode) }
            ) {
                onToggleSmoothMode()
            }
            MtEditorMenuRow(Icons.Filled.Settings, "Preferences") {
                onDismiss()
                onPreferences()
            }
            MtEditorMenuRow(Icons.Filled.Close, "Close file") {
                onDismiss()
                onCloseFile()
            }
        }
    }
}

@Composable
internal fun MtEditorEditMenu(
    expanded: Boolean,
    editable: Boolean,
    onDismiss: () -> Unit,
    onCopyLine: () -> Unit,
    onCutLine: () -> Unit,
    onDeleteLine: () -> Unit,
    onEmptyLine: () -> Unit,
    onReplaceLine: () -> Unit,
    onDuplicateLine: () -> Unit,
    onUppercase: () -> Unit,
    onLowercase: () -> Unit,
    onIncreaseIndent: () -> Unit,
    onDecreaseIndent: () -> Unit,
    onToggleComment: () -> Unit,
    onReformatCode: () -> Unit,
    onCustomize: () -> Unit,
    onMinifyCode: (() -> Unit)? = null,
    onQuickTransferText: (() -> Unit)? = null,
    onOpenColorPicker: (() -> Unit)? = null,
    onMoveLineUp: (() -> Unit)? = null,
    onMoveLineDown: (() -> Unit)? = null,
    onJumpTop: (() -> Unit)? = null,
    onJumpBottom: (() -> Unit)? = null
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = MtEditorColors.MenuBg,
        modifier = Modifier.width(236.dp)
    ) {
        MtEditorMenuRow(Icons.Filled.ContentCopy, "Copy line") { onDismiss(); onCopyLine() }
        MtEditorMenuRow(Icons.Filled.ContentCut, "Cut line", enabled = editable) { onDismiss(); onCutLine() }
        MtEditorMenuRow(Icons.Filled.DeleteOutline, "Delete line", enabled = editable) { onDismiss(); onDeleteLine() }
        MtEditorMenuRow(Icons.Filled.DeleteOutline, "Empty line", enabled = editable) { onDismiss(); onEmptyLine() }
        MtEditorMenuRow(Icons.Filled.FindReplace, "Replace line", enabled = editable) { onDismiss(); onReplaceLine() }
        MtEditorMenuRow(Icons.Filled.ContentCopy, "Duplicate line", enabled = editable) { onDismiss(); onDuplicateLine() }
        if (onMoveLineUp != null) {
            MtEditorMenuRow(Icons.Filled.ArrowUpward, "Move line up", enabled = editable) { onDismiss(); onMoveLineUp() }
        }
        if (onMoveLineDown != null) {
            MtEditorMenuRow(Icons.Filled.ArrowDownward, "Move line down", enabled = editable) { onDismiss(); onMoveLineDown() }
        }
        if (onJumpTop != null) {
            MtEditorMenuRow(Icons.Filled.VerticalAlignTop, "Jump to top") { onDismiss(); onJumpTop() }
        }
        if (onJumpBottom != null) {
            MtEditorMenuRow(Icons.Filled.VerticalAlignBottom, "Jump to bottom") { onDismiss(); onJumpBottom() }
        }
        MtEditorMenuRow(Icons.Filled.TextFields, "Convert to uppercase", enabled = editable) { onDismiss(); onUppercase() }
        MtEditorMenuRow(Icons.Filled.TextFields, "Convert to lowercase", enabled = editable) { onDismiss(); onLowercase() }
        MtEditorMenuRow(Icons.Filled.FormatIndentIncrease, "Increase Indent", enabled = editable) { onDismiss(); onIncreaseIndent() }
        MtEditorMenuRow(Icons.Filled.FormatIndentDecrease, "Decrease Indent", enabled = editable) { onDismiss(); onDecreaseIndent() }
        MtEditorMenuRow(Icons.Filled.Tag, "Toggle comment", enabled = editable) { onDismiss(); onToggleComment() }
        MtEditorMenuRow(Icons.Filled.FormatPaint, "Reformat code", enabled = editable) { onDismiss(); onReformatCode() }
        if (onMinifyCode != null) {
            MtEditorMenuRow(Icons.Filled.FormatPaint, "Minify code", enabled = editable) { onDismiss(); onMinifyCode() }
        }
        if (onQuickTransferText != null) {
            MtEditorMenuRow(Icons.Filled.SwapHoriz, "Text Quick Transfer (LAN)") { onDismiss(); onQuickTransferText() }
        }
        if (onOpenColorPicker != null) {
            MtEditorMenuRow(Icons.Filled.FormatPaint, "Adaptive Color Picker") { onDismiss(); onOpenColorPicker() }
        }
        MtEditorMenuRow(Icons.Filled.Settings, "Customize") { onDismiss(); onCustomize() }
    }
}

@Composable
internal fun MtEditorBufferDrawer(
    buffers: List<TextBufferTab>,
    activeIndex: Int,
    onSelectBuffer: (Int) -> Unit,
    onNewBuffer: () -> Unit,
    onSaveAll: () -> Unit,
    onCloseOthers: () -> Unit,
    onCloseAll: () -> Unit,
    onMinimize: () -> Unit,
    onDismiss: () -> Unit
) {
    var showDrawerMenu by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable(onClick = onDismiss)
    ) {
        Column(
            modifier = Modifier
                .width(308.dp)
                .fillMaxHeight()
                .background(MtEditorColors.BodyBg)
                .clickable(enabled = false) {}
                .testTag("editor_buffer_drawer")
        ) {
            // Drawer Header (#212121)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(MtEditorColors.TopBar)
                    .padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Text Editor",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = MtEditorColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        onNewBuffer()
                        onDismiss()
                    },
                    modifier = Modifier.testTag("editor_drawer_new_buffer")
                ) {
                    Icon(
                        imageVector = Icons.Filled.EditNote,
                        contentDescription = "New buffer",
                        tint = MtEditorColors.TextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Box {
                    IconButton(
                        onClick = { showDrawerMenu = true },
                        modifier = Modifier.testTag("editor_drawer_menu_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Buffer options",
                            tint = MtEditorColors.TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showDrawerMenu,
                        onDismissRequest = { showDrawerMenu = false },
                        containerColor = MtEditorColors.MenuBg
                    ) {
                        DropdownMenuItem(
                            text = { Text("Save all", color = MtEditorColors.TextPrimary) },
                            onClick = {
                                showDrawerMenu = false
                                onSaveAll()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Close others", color = MtEditorColors.TextPrimary) },
                            onClick = {
                                showDrawerMenu = false
                                onCloseOthers()
                                onDismiss()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Close all", color = MtEditorColors.TextPrimary) },
                            onClick = {
                                showDrawerMenu = false
                                onCloseAll()
                            }
                        )
                    }
                }
            }

            // Open Buffer Rows
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                itemsIndexed(buffers, key = { idx, b -> "${b.id}_$idx" }) { idx, buf ->
                    val isActive = idx == activeIndex
                    val ext = File(buf.title).extension.lowercase(Locale.US)
                    val isXml = buf.kind == EditorKind.AXML || ext == "xml" || ext == "axml" || ext == "html" || ext == "htm"
                    val displayName = if (buf.dirty) "*${buf.title}" else buf.title
                    val pathSubtitle = buf.filePath
                        ?: if (buf.apkPath != null && buf.apkEntryName != null) "${buf.apkPath} -> ${buf.apkEntryName}"
                        else buf.subtitle.ifBlank { buf.title }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
                            .background(if (isActive) MtEditorColors.ActiveDrawerRow else Color.Transparent)
                            .clickable {
                                onSelectBuffer(idx)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isXml) Icons.Filled.Code else Icons.Filled.Edit,
                            contentDescription = if (isXml) "XML buffer" else "Text buffer",
                            tint = if (isActive) MtEditorColors.AccentBlueSoft else MtEditorColors.TextPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isActive) MtEditorColors.AccentBlueSoft else MtEditorColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = pathSubtitle,
                                fontSize = 11.sp,
                                color = MtEditorColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Pinned Bottom Blue MINIMIZE button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MtEditorColors.BodyBg)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Button(
                    onClick = onMinimize,
                    shape = RoundedCornerShape(3.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MtEditorColors.AccentBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("editor_drawer_minimize_btn")
                ) {
                    Text(
                        text = "MINIMIZE",
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }
            }
        }
    }
}

@Composable
internal fun MtEditorFindReplaceBar(
    findQuery: String,
    onFindQueryChange: (String) -> Unit,
    replaceQuery: String,
    onReplaceQueryChange: (String) -> Unit,
    showReplaceRow: Boolean,
    matchCount: Int,
    currentMatchDisplay: Int,
    regexError: Boolean,
    matchCase: Boolean,
    wholeWord: Boolean,
    useRegex: Boolean,
    noFormatMode: Boolean,
    findHistory: List<String>,
    replaceHistory: List<String>,
    editable: Boolean,
    onToggleMatchCase: () -> Unit,
    onToggleWholeWord: () -> Unit,
    onToggleRegex: () -> Unit,
    onToggleNoFormat: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onRepClick: () -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit
) {
    var showFindHist by remember { mutableStateOf(false) }
    var showRepHist by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MtEditorColors.SubBar)
    ) {
        HorizontalDivider(color = MtEditorColors.GutterDivider, thickness = 0.8.dp)
        // Row 1: Results: N  |  NF  Cc  W  .*
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val statusLabel = when {
                regexError -> "Invalid regex"
                currentMatchDisplay > 0 && matchCount > 0 -> "Results: $currentMatchDisplay/$matchCount"
                else -> "Results: $matchCount"
            }
            Text(
                text = statusLabel,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (regexError) Color(0xFFEF5350) else MtEditorColors.AmberResults,
                modifier = Modifier.weight(1f)
            )
            if (showReplaceRow) {
                MtFindOptionToggle("NF", noFormatMode, onToggleNoFormat)
            }
            MtFindOptionToggle("Cc", matchCase, onToggleMatchCase)
            MtFindOptionToggle("W", wholeWord, onToggleWholeWord)
            MtFindOptionToggle(".*", useRegex, onToggleRegex)
        }

        // Row 2: Find input + blue underline + history dropdown
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Find",
                fontSize = 13.sp,
                color = MtEditorColors.TextPrimary,
                modifier = Modifier.width(42.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                BasicTextField(
                    value = findQuery,
                    onValueChange = onFindQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = MtEditorColors.TextPrimary,
                        fontSize = 14.sp,
                        fontFamily = JetBrainsMonoFontFamily
                    ),
                    cursorBrush = SolidColor(MtEditorColors.AccentBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .testTag("editor_find_input")
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .background(MtEditorColors.AccentBlue)
                )
            }
            Box {
                IconButton(
                    onClick = { if (findHistory.isNotEmpty()) showFindHist = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ArrowDropDown,
                        contentDescription = "Find history",
                        tint = if (findHistory.isNotEmpty()) MtEditorColors.TextPrimary else MtEditorColors.TextMuted
                    )
                }
                DropdownMenu(
                    expanded = showFindHist,
                    onDismissRequest = { showFindHist = false },
                    containerColor = MtEditorColors.MenuBg
                ) {
                    findHistory.forEach { h ->
                        DropdownMenuItem(
                            text = { Text(h, color = MtEditorColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            onClick = {
                                showFindHist = false
                                onFindQueryChange(h)
                            }
                        )
                    }
                }
            }
        }

        // Row 3: Expandable Replace input
        if (showReplaceRow) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Rep",
                    fontSize = 13.sp,
                    color = MtEditorColors.TextPrimary,
                    modifier = Modifier.width(42.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    BasicTextField(
                        value = replaceQuery,
                        onValueChange = onReplaceQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = MtEditorColors.TextPrimary,
                            fontSize = 14.sp,
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        cursorBrush = SolidColor(MtEditorColors.AccentBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                            .testTag("editor_replace_input")
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.5.dp)
                            .background(MtEditorColors.AccentBlue)
                    )
                }
                Box {
                    IconButton(
                        onClick = { if (replaceHistory.isNotEmpty()) showRepHist = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ArrowDropDown,
                            contentDescription = "Replace history",
                            tint = if (replaceHistory.isNotEmpty()) MtEditorColors.TextPrimary else MtEditorColors.TextMuted
                        )
                    }
                    DropdownMenu(
                        expanded = showRepHist,
                        onDismissRequest = { showRepHist = false },
                        containerColor = MtEditorColors.MenuBg
                    ) {
                        replaceHistory.forEach { h ->
                            DropdownMenuItem(
                                text = { Text(h, color = MtEditorColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                onClick = {
                                    showRepHist = false
                                    onReplaceQueryChange(h)
                                }
                            )
                        }
                    }
                }
            }
        }

        // Row 4: PREV | NEXT | REP | ALL | ×
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(start = 4.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val hasHits = matchCount > 0 && findQuery.isNotEmpty()
            MtFindActionButton("PREV", enabled = hasHits, modifier = Modifier.weight(1f), testTag = "editor_find_prev", onClick = onPrev)
            MtFindActionButton("NEXT", enabled = hasHits, modifier = Modifier.weight(1f), testTag = "editor_find_next", onClick = onNext)
            MtFindActionButton("REP", enabled = editable, modifier = Modifier.weight(1f), testTag = "editor_find_rep", onClick = onRepClick)
            MtFindActionButton("ALL", enabled = editable && hasHits && showReplaceRow, modifier = Modifier.weight(1f), testTag = "editor_find_all", onClick = onReplaceAll)
            IconButton(
                onClick = onClose,
                modifier = Modifier.size(48.dp).testTag("editor_find_close")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close search",
                    tint = MtEditorColors.AccentBlue,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun MtFindOptionToggle(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = if (active) MtEditorColors.AccentBlue else MtEditorColors.TextMuted
        )
    }
}

@Composable
private fun MtFindActionButton(
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) MtEditorColors.AccentBlue else MtEditorColors.TextDisabled
        )
    }
}

@Composable
internal fun MtEditorPathDialog(
    title: String,
    confirmLabel: String,
    initialPath: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pathInput by remember(initialPath) { mutableStateOf(initialPath) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MtEditorColors.DialogBg,
        title = { Text(title, color = MtEditorColors.TextPrimary, fontWeight = FontWeight.SemiBold) },
        text = {
            OutlinedTextField(
                value = pathInput,
                onValueChange = { pathInput = it },
                singleLine = false,
                maxLines = 3,
                label = { Text("Destination path", color = MtEditorColors.TextMuted) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = MtEditorColors.TextPrimary,
                    unfocusedTextColor = MtEditorColors.TextPrimary,
                    focusedBorderColor = MtEditorColors.AccentBlue,
                    unfocusedBorderColor = MtEditorColors.GutterDivider
                ),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(pathInput.trim()) },
                enabled = pathInput.isNotBlank()
            ) {
                Text(confirmLabel, color = MtEditorColors.AccentBlue, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCEL", color = MtEditorColors.TextMuted)
            }
        }
    )
}

@Composable
internal fun MtEditorStatisticsDialog(
    tab: TextBufferTab,
    content: String,
    onDismiss: () -> Unit
) {
    val lines = remember(content) { content.count { it == '\n' } + 1 }
    val chars = content.length
    val words = remember(content) {
        content.trim().takeIf { it.isNotEmpty() }?.split(Regex("\\s+"))?.size ?: 0
    }
    val bytes = remember(content) { content.toByteArray(Charsets.UTF_8).size }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MtEditorColors.DialogBg,
        title = { Text("Statistics", color = MtEditorColors.TextPrimary, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("File: ${tab.title}", color = MtEditorColors.TextPrimary, fontWeight = FontWeight.Medium)
                Text("Path: ${tab.filePath ?: tab.apkPath ?: "Memory"}", fontSize = 12.sp, color = MtEditorColors.TextMuted)
                HorizontalDivider(color = MtEditorColors.GutterDivider, modifier = Modifier.padding(vertical = 4.dp))
                Text("Lines: $lines", color = MtEditorColors.TextPrimary, fontFamily = JetBrainsMonoFontFamily)
                Text("Words: $words", color = MtEditorColors.TextPrimary, fontFamily = JetBrainsMonoFontFamily)
                Text("Characters: $chars", color = MtEditorColors.TextPrimary, fontFamily = JetBrainsMonoFontFamily)
                Text("Size (UTF-8): $bytes bytes", color = MtEditorColors.TextPrimary, fontFamily = JetBrainsMonoFontFamily)
                Text("Encoding: UTF-8", color = MtEditorColors.TextMuted, fontFamily = JetBrainsMonoFontFamily)
                Text("Modified: ${if (tab.dirty) "Yes" else "No"}", color = if (tab.dirty) MtEditorColors.AmberResults else MtEditorColors.TextMuted)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("OK", color = MtEditorColors.AccentBlue, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
internal fun MtEditorCustomizeDialog(
    fontSizeSp: Float,
    tabWidth: Int,
    showBrushFab: Boolean,
    onChangeFontSize: (Float) -> Unit,
    onChangeTabWidth: (Int) -> Unit,
    onChangeShowBrushFab: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MtEditorColors.DialogBg,
        title = { Text("Customize", color = MtEditorColors.TextPrimary, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text("Font size: ${fontSizeSp.toInt()} sp", color = MtEditorColors.TextPrimary, fontSize = 14.sp)
                    Slider(
                        value = fontSizeSp,
                        onValueChange = onChangeFontSize,
                        valueRange = 10f..22f,
                        colors = SliderDefaults.colors(
                            thumbColor = MtEditorColors.AccentBlue,
                            activeTrackColor = MtEditorColors.AccentBlue
                        )
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Tab width", color = MtEditorColors.TextPrimary, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 4).forEach { w ->
                            Surface(
                                onClick = { onChangeTabWidth(w) },
                                shape = RoundedCornerShape(4.dp),
                                color = if (tabWidth == w) MtEditorColors.AccentBlue else MtEditorColors.GutterDivider.copy(alpha = 0.7f),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = "$w spaces",
                                    color = if (tabWidth == w) Color.White else MtEditorColors.TextPrimary,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Show format button", color = MtEditorColors.TextPrimary, fontSize = 14.sp)
                    Switch(
                        checked = showBrushFab,
                        onCheckedChange = onChangeShowBrushFab,
                        colors = SwitchDefaults.colors(checkedTrackColor = MtEditorColors.AccentBlue)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("DONE", color = MtEditorColors.AccentBlue, fontWeight = FontWeight.Bold)
            }
        }
    )
}
