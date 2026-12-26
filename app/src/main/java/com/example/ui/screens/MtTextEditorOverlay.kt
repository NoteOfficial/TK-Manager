package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.CodeFormatEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.EditorKind
import com.example.viewmodel.TextBufferTab
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.regex.Pattern

@Composable
fun MultiBufferTextEditorOverlay(
    buffers: List<TextBufferTab>,
    activeIndex: Int,
    onSelectBuffer: (Int) -> Unit,
    onCloseBuffer: (Int) -> Unit,
    onMinimize: () -> Unit,
    onUpdateContent: (String, Int) -> Unit,
    onUpdateOptions: (softWrap: Boolean?, readOnly: Boolean?, smooth: Boolean?) -> Unit,
    onSave: () -> Unit,
    onOpenBulkReplace: () -> Unit,
    onOpenPreferences: () -> Unit,
    onNewBuffer: () -> Unit = {},
    onReloadBuffer: () -> Unit = {},
    onSaveAs: (String) -> Unit = {},
    onExportPlainText: (String) -> Unit = {},
    onCloseAllBuffers: () -> Unit = {},
    onCloseOtherBuffers: (Int) -> Unit = {},
    onSaveAllBuffers: () -> Unit = {},
    onPinBookmark: (String) -> Unit = {}
) {
    val active = buffers.getOrNull(activeIndex) ?: return
    val clipboard = LocalClipboardManager.current
    val density = LocalDensity.current
    val editorScope = rememberCoroutineScope()

    var fieldValue by remember(active.id) {
        mutableStateOf(
            TextFieldValue(
                text = active.content,
                selection = TextRange(active.cursorIndex.coerceIn(0, active.content.length))
            )
        )
    }
    LaunchedEffect(active.content) {
        if (fieldValue.text != active.content) {
            val safePos = fieldValue.selection.start.coerceIn(0, active.content.length)
            fieldValue = fieldValue.copy(text = active.content, selection = TextRange(safePos))
        }
    }

    val undoStack = remember(active.id) { mutableStateListOf<String>() }
    val redoStack = remember(active.id) { mutableStateListOf<String>() }
    val cursorHistory = remember(active.id) {
        mutableStateListOf(active.cursorIndex.coerceIn(0, active.content.length))
    }
    var historyPtr by remember(active.id) { mutableIntStateOf(0) }

    var showBufferDrawer by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showFileSubmenu by remember { mutableStateOf(false) }
    var showEditMenu by remember { mutableStateOf(false) }
    var showFindBar by remember { mutableStateOf(false) }
    var showReplaceRow by remember { mutableStateOf(false) }

    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var matchCase by remember { mutableStateOf(false) }
    var wholeWord by remember { mutableStateOf(false) }
    var useRegex by remember { mutableStateOf(false) }
    var noFormatMode by remember { mutableStateOf(false) }
    var activeHitIndex by remember { mutableIntStateOf(-1) }
    val findHistory = remember { mutableStateListOf<String>() }
    val replaceHistory = remember { mutableStateListOf<String>() }

    var showJumpDialog by remember { mutableStateOf(false) }
    var jumpLineInput by remember { mutableStateOf("") }
    var showSaveAsDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showStatsDialog by remember { mutableStateOf(false) }
    var showReplaceLineDialog by remember { mutableStateOf(false) }
    var replaceLineDraft by remember { mutableStateOf("") }
    var showCustomizeDialog by remember { mutableStateOf(false) }
    var showQuickTransferDialog by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }

    var fontSizeSp by remember { mutableFloatStateOf(13f) }
    var tabWidth by remember { mutableIntStateOf(4) }
    var showBrushFab by remember { mutableStateOf(false) }
    var formatError by remember(active.id) { mutableStateOf<CodeFormatEngine.FormatResult?>(null) }
    var formatErrorWasMinify by remember(active.id) { mutableStateOf(false) }

    val lineHeightSp = remember(fontSizeSp) { (fontSizeSp * 1.46f).coerceAtLeast(16f) }
    val editorVerticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()

    val canEdit = active.editable && !active.readOnlyMode
    val canReload = active.filePath != null || (active.apkPath != null && active.apkEntryName != null)
    val ext = remember(active.title) { File(active.title).extension.lowercase(Locale.US) }
    val formatBadge = remember(active.kind, ext) {
        when {
            active.kind == EditorKind.AXML -> "AXML"
            active.kind == EditorKind.HEX -> "HEX"
            active.kind == EditorKind.DEX_SMALI -> "SMALI"
            ext.isNotEmpty() -> ext.uppercase(Locale.US)
            else -> "TXT"
        }
    }

    fun recordFindHistory(q: String) {
        if (q.isNotBlank()) {
            findHistory.remove(q)
            findHistory.add(0, q)
            if (findHistory.size > 15) findHistory.removeAt(findHistory.lastIndex)
        }
    }

    fun recordReplaceHistory(q: String) {
        if (q.isNotBlank()) {
            replaceHistory.remove(q)
            replaceHistory.add(0, q)
            if (replaceHistory.size > 15) replaceHistory.removeAt(replaceHistory.lastIndex)
        }
    }

    fun applyTextMutation(newText: String, newCursor: Int) {
        if (!canEdit) return
        if (newText == fieldValue.text) return
        if (undoStack.size > 50) undoStack.removeAt(0)
        undoStack.add(fieldValue.text)
        redoStack.clear()
        val safeCursor = newCursor.coerceIn(0, newText.length)
        fieldValue = TextFieldValue(newText, TextRange(safeCursor))
        onUpdateContent(newText, safeCursor)
    }

    fun scrollToLine(lineNumber: Int) {
        val target = lineNumber.coerceAtLeast(1)
        val pxPerLine = with(density) { lineHeightSp.sp.toPx() }
        val offsetPx = ((target - 3).coerceAtLeast(0) * pxPerLine).toInt()
        editorScope.launch {
            editorVerticalScroll.animateScrollTo(offsetPx)
        }
    }

    fun lineBoundsForCursor(text: String, pos: Int): Pair<Int, Int> {
        val safe = pos.coerceIn(0, text.length)
        val start = text.lastIndexOf('\n', (safe - 1).coerceAtLeast(0))
            .let { if (safe == 0 || it < 0) 0 else it + 1 }
        val end = text.indexOf('\n', safe).let { if (it < 0) text.length else it }
        return start to end
    }

    fun selectedLineRangeBounds(text: String, sel: TextRange): Pair<Int, Int> {
        val s = minOf(sel.start, sel.end).coerceIn(0, text.length)
        val e = maxOf(sel.start, sel.end).coerceIn(s, text.length)
        val lineStart = lineBoundsForCursor(text, s).first
        val lineEnd = lineBoundsForCursor(text, if (e > s && text.getOrNull(e - 1) == '\n') e - 1 else e).second
        return lineStart to lineEnd
    }

    // Real Find/Replace match computation (only runs when Find bar is visible to keep typing instant)
    val searchState = remember(showFindBar, fieldValue.text, findQuery, matchCase, wholeWord, useRegex) {
        if (!showFindBar || findQuery.isEmpty()) emptyList<IntRange>() to false
        else computeEditorMatches(fieldValue.text, findQuery, matchCase, wholeWord, useRegex)
    }
    val matches = searchState.first
    val regexError = searchState.second
    LaunchedEffect(matches.size, findQuery, showFindBar) {
        activeHitIndex = if (matches.isEmpty()) -1 else activeHitIndex.coerceIn(0, matches.lastIndex)
    }

    fun selectMatch(idx: Int) {
        if (matches.isEmpty()) return
        val wrapped = ((idx % matches.size) + matches.size) % matches.size
        activeHitIndex = wrapped
        val range = matches[wrapped]
        fieldValue = fieldValue.copy(selection = TextRange(range.first, range.last + 1))
        val line = fieldValue.text.substring(0, range.first).count { it == '\n' } + 1
        scrollToLine(line)
    }

    val syntaxVisual = remember(active.title, active.kind) {
        SyntaxHighlightTransformation(
            ext = ext,
            kind = active.kind
        )
    }

    val defaultExportDir = remember(active.filePath, active.apkPath) {
        active.filePath?.let { File(it).parent }
            ?: active.apkPath?.let { File(it).parent }
            ?: "/storage/emulated/0/Download"
    }

    fun runCodeTransform(minify: Boolean, strict: Boolean) {
        if (!canEdit) return
        val res = if (minify) {
            CodeFormatEngine.minify(fieldValue.text, active.title, strict)
        } else {
            CodeFormatEngine.format(fieldValue.text, active.title, strict)
        }
        if (res.success) {
            formatError = null
            applyTextMutation(res.output, 0)
            scrollToLine(1)
        } else {
            formatErrorWasMinify = minify
            formatError = res
            if (res.errorLine > 0) scrollToLine(res.errorLine)
        }
    }

    fun reformatCurrentBuffer() {
        runCodeTransform(minify = false, strict = true)
    }

    fun minifyCurrentBuffer() {
        runCodeTransform(minify = true, strict = true)
    }

    Dialog(onDismissRequest = onMinimize, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler {
            when {
                showBufferDrawer -> showBufferDrawer = false
                showFindBar -> showFindBar = false
                else -> onMinimize()
            }
        }
        Surface(
            color = MtEditorColors.BodyBg,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // 1. Exact MT Manager Top Toolbar (#212121, 56.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .background(MtEditorColors.TopBar)
                            .padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { showBufferDrawer = true },
                            modifier = Modifier.testTag("editor_open_drawer_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Menu,
                                contentDescription = "Open Buffers",
                                tint = MtEditorColors.TextPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(
                            onClick = {
                                val target = active.filePath ?: active.apkPath
                                if (!target.isNullOrBlank()) onPinBookmark(target)
                            },
                            modifier = Modifier.testTag("editor_pin_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = "Bookmark file",
                                tint = MtEditorColors.TextPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            enabled = canEdit && undoStack.isNotEmpty(),
                            onClick = {
                                if (undoStack.isNotEmpty()) {
                                    redoStack.add(fieldValue.text)
                                    val prev = undoStack.removeAt(undoStack.lastIndex)
                                    val pos = fieldValue.selection.start.coerceIn(0, prev.length)
                                    fieldValue = TextFieldValue(prev, TextRange(pos))
                                    onUpdateContent(prev, pos)
                                }
                            },
                            modifier = Modifier.testTag("xml_editor_undo_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = "Undo",
                                tint = if (canEdit && undoStack.isNotEmpty()) MtEditorColors.TextPrimary else MtEditorColors.TextDisabled,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                        IconButton(
                            enabled = canEdit && redoStack.isNotEmpty(),
                            onClick = {
                                if (redoStack.isNotEmpty()) {
                                    undoStack.add(fieldValue.text)
                                    val next = redoStack.removeAt(redoStack.lastIndex)
                                    val pos = fieldValue.selection.start.coerceIn(0, next.length)
                                    fieldValue = TextFieldValue(next, TextRange(pos))
                                    onUpdateContent(next, pos)
                                }
                            },
                            modifier = Modifier.testTag("xml_editor_redo_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Redo,
                                contentDescription = "Redo",
                                tint = if (canEdit && redoStack.isNotEmpty()) MtEditorColors.TextPrimary else MtEditorColors.TextDisabled,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                        IconButton(
                            enabled = canEdit,
                            onClick = onSave,
                            modifier = Modifier.testTag("multi_editor_save")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Save,
                                contentDescription = "Save",
                                tint = when {
                                    !canEdit -> MtEditorColors.TextDisabled
                                    active.dirty -> MtEditorColors.AccentBlue
                                    else -> MtEditorColors.TextPrimary
                                },
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showEditMenu = true },
                                modifier = Modifier.testTag("editor_edit_menu_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Edit menu",
                                    tint = MtEditorColors.TextPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            MtEditorEditMenu(
                                expanded = showEditMenu,
                                editable = canEdit,
                                onDismiss = { showEditMenu = false },
                                onCopyLine = {
                                    val (s, e) = lineBoundsForCursor(fieldValue.text, fieldValue.selection.start)
                                    val sel = if (fieldValue.selection.start != fieldValue.selection.end) {
                                        fieldValue.text.substring(
                                            minOf(fieldValue.selection.start, fieldValue.selection.end),
                                            maxOf(fieldValue.selection.start, fieldValue.selection.end)
                                        )
                                    } else {
                                        fieldValue.text.substring(s, e)
                                    }
                                    clipboard.setText(AnnotatedString(sel))
                                },
                                onCutLine = {
                                    val (s, e) = lineBoundsForCursor(fieldValue.text, fieldValue.selection.start)
                                    val lineText = fieldValue.text.substring(s, e)
                                    clipboard.setText(AnnotatedString(lineText))
                                    val cutEnd = if (e < fieldValue.text.length && fieldValue.text[e] == '\n') e + 1 else e
                                    val cutStart = if (cutEnd == e && s > 0 && fieldValue.text[s - 1] == '\n') s - 1 else s
                                    applyTextMutation(fieldValue.text.removeRange(cutStart, cutEnd), cutStart)
                                },
                                onDeleteLine = {
                                    val (s, e) = lineBoundsForCursor(fieldValue.text, fieldValue.selection.start)
                                    val delEnd = if (e < fieldValue.text.length && fieldValue.text[e] == '\n') e + 1 else e
                                    val delStart = if (delEnd == e && s > 0 && fieldValue.text[s - 1] == '\n') s - 1 else s
                                    applyTextMutation(fieldValue.text.removeRange(delStart, delEnd), delStart)
                                },
                                onEmptyLine = {
                                    val (s, e) = lineBoundsForCursor(fieldValue.text, fieldValue.selection.start)
                                    applyTextMutation(fieldValue.text.replaceRange(s, e, ""), s)
                                },
                                onReplaceLine = {
                                    val (s, e) = lineBoundsForCursor(fieldValue.text, fieldValue.selection.start)
                                    replaceLineDraft = fieldValue.text.substring(s, e)
                                    showReplaceLineDialog = true
                                },
                                onDuplicateLine = {
                                    val (s, e) = lineBoundsForCursor(fieldValue.text, fieldValue.selection.start)
                                    val lineText = fieldValue.text.substring(s, e)
                                    val insert = "\n$lineText"
                                    applyTextMutation(fieldValue.text.replaceRange(e, e, insert), e + 1)
                                },
                                onUppercase = {
                                    val sel = fieldValue.selection
                                    val (s, e) = if (sel.start != sel.end) {
                                        minOf(sel.start, sel.end) to maxOf(sel.start, sel.end)
                                    } else {
                                        lineBoundsForCursor(fieldValue.text, sel.start)
                                    }
                                    val upper = fieldValue.text.substring(s, e).uppercase(Locale.US)
                                    applyTextMutation(fieldValue.text.replaceRange(s, e, upper), s + upper.length)
                                },
                                onLowercase = {
                                    val sel = fieldValue.selection
                                    val (s, e) = if (sel.start != sel.end) {
                                        minOf(sel.start, sel.end) to maxOf(sel.start, sel.end)
                                    } else {
                                        lineBoundsForCursor(fieldValue.text, sel.start)
                                    }
                                    val lower = fieldValue.text.substring(s, e).lowercase(Locale.US)
                                    applyTextMutation(fieldValue.text.replaceRange(s, e, lower), s + lower.length)
                                },
                                onIncreaseIndent = {
                                    val pad = " ".repeat(tabWidth)
                                    val (s, e) = selectedLineRangeBounds(fieldValue.text, fieldValue.selection)
                                    val indented = fieldValue.text.substring(s, e).split('\n').joinToString("\n") { pad + it }
                                    applyTextMutation(fieldValue.text.replaceRange(s, e, indented), s + pad.length)
                                },
                                onDecreaseIndent = {
                                    val (s, e) = selectedLineRangeBounds(fieldValue.text, fieldValue.selection)
                                    val dedented = fieldValue.text.substring(s, e).split('\n').joinToString("\n") { line ->
                                        when {
                                            line.startsWith("\t") -> line.drop(1)
                                            else -> {
                                                var dropCount = 0
                                                while (dropCount < tabWidth && dropCount < line.length && line[dropCount] == ' ') dropCount++
                                                line.drop(dropCount)
                                            }
                                        }
                                    }
                                    applyTextMutation(fieldValue.text.replaceRange(s, e, dedented), s)
                                },
                                onToggleComment = {
                                    val (s, e) = lineBoundsForCursor(fieldValue.text, fieldValue.selection.start)
                                    val raw = fieldValue.text.substring(s, e)
                                    val toggled = toggleCommentLine(raw, active.kind, ext)
                                    applyTextMutation(fieldValue.text.replaceRange(s, e, toggled), s + toggled.length)
                                },
                                onReformatCode = { reformatCurrentBuffer() },
                                onMinifyCode = { minifyCurrentBuffer() },
                                onQuickTransferText = { showQuickTransferDialog = true },
                                onOpenColorPicker = { showColorPicker = true },
                                onCustomize = { showCustomizeDialog = true },
                                onMoveLineUp = {
                                    val t = fieldValue.text
                                    val (s, e) = lineBoundsForCursor(t, fieldValue.selection.start)
                                    if (s > 0) {
                                        val (ps, pe) = lineBoundsForCursor(t, s - 1)
                                        val prevLine = t.substring(ps, pe)
                                        val curLine = t.substring(s, e)
                                        val swapped = "$curLine\n$prevLine"
                                        applyTextMutation(t.replaceRange(ps, e, swapped), ps)
                                    }
                                },
                                onMoveLineDown = {
                                    val t = fieldValue.text
                                    val (s, e) = lineBoundsForCursor(t, fieldValue.selection.start)
                                    if (e < t.length) {
                                        val (ns, ne) = lineBoundsForCursor(t, e + 1)
                                        val curLine = t.substring(s, e)
                                        val nextLine = t.substring(ns, ne)
                                        val swapped = "$nextLine\n$curLine"
                                        applyTextMutation(t.replaceRange(s, ne, swapped), s + nextLine.length + 1)
                                    }
                                },
                                onJumpTop = {
                                    fieldValue = fieldValue.copy(selection = TextRange(0))
                                    scrollToLine(1)
                                },
                                onJumpBottom = {
                                    val len = fieldValue.text.length
                                    val totalLines = fieldValue.text.count { it == '\n' } + 1
                                    fieldValue = fieldValue.copy(selection = TextRange(len))
                                    scrollToLine(totalLines)
                                }
                            )
                        }
                        Box {
                            IconButton(
                                onClick = {
                                    showFileSubmenu = false
                                    showOverflowMenu = true
                                },
                                modifier = Modifier.testTag("editor_overflow_menu")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "Overflow menu",
                                    tint = MtEditorColors.TextPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            MtEditorOverflowMenu(
                                expanded = showOverflowMenu,
                                showFileSubmenu = showFileSubmenu,
                                onToggleFileSubmenu = { showFileSubmenu = it },
                                onDismiss = {
                                    showOverflowMenu = false
                                    showFileSubmenu = false
                                },
                                canPrevPos = historyPtr > 0,
                                canNextPos = historyPtr < cursorHistory.lastIndex,
                                softWrap = active.softWrap,
                                readOnlyMode = active.readOnlyMode,
                                smoothMode = active.smoothMode,
                                canReload = canReload,
                                onSaveAs = { showSaveAsDialog = true },
                                onExportPlainText = { showExportDialog = true },
                                onReloadFile = onReloadBuffer,
                                onStatistics = { showStatsDialog = true },
                                onSearch = {
                                    showFindBar = true
                                    val sel = fieldValue.selection
                                    if (sel.start != sel.end) {
                                        val selectedText = fieldValue.text.substring(
                                            minOf(sel.start, sel.end),
                                            maxOf(sel.start, sel.end)
                                        )
                                        if (!selectedText.contains('\n')) findQuery = selectedText
                                    }
                                },
                                onPrevPosition = {
                                    if (historyPtr > 0) {
                                        historyPtr--
                                        val pos = cursorHistory[historyPtr].coerceIn(0, fieldValue.text.length)
                                        fieldValue = fieldValue.copy(selection = TextRange(pos))
                                        scrollToLine(fieldValue.text.substring(0, pos).count { it == '\n' } + 1)
                                    }
                                },
                                onNextPosition = {
                                    if (historyPtr < cursorHistory.lastIndex) {
                                        historyPtr++
                                        val pos = cursorHistory[historyPtr].coerceIn(0, fieldValue.text.length)
                                        fieldValue = fieldValue.copy(selection = TextRange(pos))
                                        scrollToLine(fieldValue.text.substring(0, pos).count { it == '\n' } + 1)
                                    }
                                },
                                onJumpToLine = { showJumpDialog = true },
                                onToggleSoftWrap = { onUpdateOptions(!active.softWrap, null, null) },
                                onToggleReadOnly = { onUpdateOptions(null, !active.readOnlyMode, null) },
                                onToggleSmoothMode = { onUpdateOptions(null, null, !active.smoothMode) },
                                onPreferences = onOpenPreferences,
                                onCloseFile = { onCloseBuffer(activeIndex) }
                            )
                        }
                    }

                    // 2. Exact Sub-header strip (#2B2B2B, 28.dp): filename | line:col  FMT
                    val pos = fieldValue.selection.start.coerceIn(0, fieldValue.text.length)
                    val prefix = fieldValue.text.substring(0, pos)
                    val lineNum = prefix.count { it == '\n' } + 1
                    val colNum = pos - (prefix.lastIndexOf('\n').takeIf { it >= 0 }?.plus(1) ?: 0) + 1

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .background(MtEditorColors.SubBar)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (active.dirty) "*${active.title}" else active.title,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = MtEditorColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "$lineNum:$colNum  $formatBadge",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = MtEditorColors.TextPrimary,
                            maxLines = 1,
                            modifier = Modifier
                                .clickable {
                                    jumpLineInput = lineNum.toString()
                                    showJumpDialog = true
                                }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                    }

                    // Strict-mode format/minify error banner with optional permissive fallback
                    formatError?.let { err ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF4A2525))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Ln ${err.errorLine}, Col ${err.errorCol}: ${err.errorMessage}",
                                fontSize = 11.sp,
                                color = Color(0xFFFFD6D6),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (err.recoverable) {
                                TextButton(
                                    onClick = { runCodeTransform(minify = formatErrorWasMinify, strict = false) },
                                    modifier = Modifier.testTag("editor_format_permissive_btn")
                                ) {
                                    Text("Force", color = Color(0xFFFFC107), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            TextButton(onClick = { formatError = null }) {
                                Text("Hide", color = Color.White, fontSize = 11.sp)
                            }
                        }
                    }

                    // 3. Code Editor Body with Single-Node Cached Line-Number Gutter & Vertical Divider
                    val lineCount = remember(fieldValue.text) {
                        fieldValue.text.count { it == '\n' } + 1
                    }
                    val gutterText = remember(lineCount, lineNum) {
                        val cap = lineCount.coerceAtMost(15000)
                        val sb = StringBuilder(cap * 5)
                        var activeStart = 0
                        var activeEnd = 0
                        for (i in 1..cap) {
                            val s = sb.length
                            sb.append(i)
                            val e = sb.length
                            if (i == lineNum) {
                                activeStart = s
                                activeEnd = e
                            }
                            if (i < cap) sb.append('\n')
                        }
                        AnnotatedString.Builder(sb.toString()).apply {
                            if (activeEnd > activeStart) {
                                addStyle(
                                    SpanStyle(
                                        color = Color(0xFF42A5F5),
                                        fontWeight = FontWeight.Bold
                                    ),
                                    activeStart,
                                    activeEnd
                                )
                            }
                        }.toAnnotatedString()
                    }
                    val gutterWidthDp = remember(lineCount) {
                        when {
                            lineCount >= 10000 -> 50.dp
                            lineCount >= 1000 -> 44.dp
                            else -> 38.dp
                        }
                    }
                    val alignedLineHeightStyle = remember {
                        LineHeightStyle(
                            alignment = LineHeightStyle.Alignment.Proportional,
                            trim = LineHeightStyle.Trim.None
                        )
                    }
                    val flatPlatformTextStyle = remember {
                        PlatformTextStyle(includeFontPadding = false)
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(editorVerticalScroll)
                        ) {
                            Text(
                                text = gutterText,
                                style = TextStyle(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = (fontSizeSp - 1.5f).coerceAtLeast(9.5f).sp,
                                    lineHeight = lineHeightSp.sp,
                                    color = MtEditorColors.LineNum,
                                    textAlign = TextAlign.End,
                                    platformStyle = flatPlatformTextStyle,
                                    lineHeightStyle = alignedLineHeightStyle
                                ),
                                modifier = Modifier
                                    .width(gutterWidthDp)
                                    .background(MtEditorColors.BodyBg)
                                    .padding(top = 6.dp, bottom = 24.dp, end = 6.dp, start = 2.dp)
                            )
                            // Subtle vertical gutter divider
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(MtEditorColors.GutterDivider)
                            )
                            val contentBoxMod = if (active.softWrap) {
                                Modifier.weight(1f).padding(start = 6.dp, end = 10.dp, top = 6.dp, bottom = 24.dp)
                            } else {
                                Modifier.weight(1f).horizontalScroll(horizontalScroll).padding(start = 6.dp, end = 10.dp, top = 6.dp, bottom = 24.dp)
                            }
                            Box(modifier = contentBoxMod) {
                                BasicTextField(
                                    value = fieldValue,
                                    onValueChange = { next ->
                                        val prevText = fieldValue.text
                                        val prevCursor = fieldValue.selection.start
                                        val textChanged = next.text != prevText
                                        var adjusted = next
                                        // Smart Auto-Indent when inserting a single newline
                                        if (canEdit && textChanged && next.text.length == prevText.length + 1) {
                                            val insertPos = (next.selection.start - 1).coerceIn(0, prevText.length)
                                            if (next.text.getOrNull(insertPos) == '\n') {
                                                val lineStart = prevText.lastIndexOf('\n', (insertPos - 1).coerceAtLeast(0))
                                                    .let { if (insertPos == 0 || it < 0) 0 else it + 1 }
                                                val prevLine = prevText.substring(lineStart, insertPos)
                                                val indent = prevLine.takeWhile { it == ' ' || it == '\t' }
                                                val trimmed = prevLine.trimEnd()
                                                val extra = if (trimmed.endsWith("{") || trimmed.endsWith("(") || trimmed.endsWith("[") ||
                                                    (ext in setOf("py", "yml", "yaml") && trimmed.endsWith(":"))
                                                ) " ".repeat(tabWidth) else ""
                                                val addIndent = indent + extra
                                                if (addIndent.isNotEmpty()) {
                                                    val withIndent = next.text.substring(0, insertPos + 1) + addIndent + next.text.substring(insertPos + 1)
                                                    adjusted = TextFieldValue(withIndent, TextRange(insertPos + 1 + addIndent.length))
                                                }
                                            }
                                        }
                                        if (canEdit && textChanged) {
                                            if (undoStack.size > 50) undoStack.removeAt(0)
                                            undoStack.add(prevText)
                                            redoStack.clear()
                                        }
                                        fieldValue = if (!canEdit) {
                                            fieldValue.copy(selection = next.selection)
                                        } else {
                                            adjusted
                                        }
                                        val newCursor = fieldValue.selection.start
                                        if (kotlin.math.abs(newCursor - prevCursor) > 12) {
                                            if (historyPtr < cursorHistory.lastIndex) {
                                                cursorHistory.subList(historyPtr + 1, cursorHistory.size).clear()
                                            }
                                            cursorHistory.add(newCursor)
                                            historyPtr = cursorHistory.lastIndex
                                        }
                                        onUpdateContent(fieldValue.text, newCursor)
                                    },
                                    readOnly = !canEdit,
                                    visualTransformation = syntaxVisual,
                                    textStyle = TextStyle(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = fontSizeSp.sp,
                                        lineHeight = lineHeightSp.sp,
                                        color = MtEditorColors.TextCode,
                                        platformStyle = flatPlatformTextStyle,
                                        lineHeightStyle = alignedLineHeightStyle
                                    ),
                                    cursorBrush = SolidColor(MtEditorColors.AccentBlue),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("editor_code_field")
                                )
                            }
                        }

                        // Floating Orange Brush FAB peeking from right edge (reformats code)
                        if (showBrushFab && canEdit) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .offset(x = 8.dp)
                                    .size(48.dp)
                                    .clickable(onClick = { reformatCurrentBuffer() })
                                    .testTag("xml_editor_format_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .shadow(6.dp, CircleShape)
                                        .background(MtEditorColors.BrushOrange, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Brush,
                                        contentDescription = "Reformat code",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 4. Bottom Quick-Symbol Bar (#212121, 48.dp): → / + - * = < > ...
                    val quickSymbols = remember(tabWidth) {
                        listOf(
                            "→" to " ".repeat(tabWidth),
                            "/" to "/",
                            "+" to "+",
                            "-" to "-",
                            "*" to "*",
                            "=" to "=",
                            "<" to "<",
                            ">" to ">",
                            "\"" to "\"",
                            ":" to ":",
                            ";" to ";",
                            "(" to "(",
                            ")" to ")",
                            "{" to "{",
                            "}" to "}",
                            "_" to "_"
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .background(MtEditorColors.TopBar)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        quickSymbols.forEach { (label, insertText) ->
                            Box(
                                modifier = Modifier
                                    .width(48.dp)
                                    .height(48.dp)
                                    .clickable(enabled = canEdit) {
                                        val s = minOf(fieldValue.selection.start, fieldValue.selection.end).coerceIn(0, fieldValue.text.length)
                                        val e = maxOf(fieldValue.selection.start, fieldValue.selection.end).coerceIn(s, fieldValue.text.length)
                                        val updated = fieldValue.text.replaceRange(s, e, insertText)
                                        applyTextMutation(updated, s + insertText.length)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (canEdit) MtEditorColors.TextPrimary else MtEditorColors.TextDisabled
                                )
                            }
                        }
                    }

                    // 5. Find / Replace Panel docked directly above IME
                    if (showFindBar) {
                        MtEditorFindReplaceBar(
                            findQuery = findQuery,
                            onFindQueryChange = { findQuery = it },
                            replaceQuery = replaceQuery,
                            onReplaceQueryChange = { replaceQuery = it },
                            showReplaceRow = showReplaceRow,
                            matchCount = matches.size,
                            currentMatchDisplay = if (activeHitIndex >= 0 && matches.isNotEmpty()) activeHitIndex + 1 else 0,
                            regexError = regexError,
                            matchCase = matchCase,
                            wholeWord = wholeWord,
                            useRegex = useRegex,
                            noFormatMode = noFormatMode,
                            findHistory = findHistory,
                            replaceHistory = replaceHistory,
                            editable = canEdit,
                            onToggleMatchCase = { matchCase = !matchCase },
                            onToggleWholeWord = { wholeWord = !wholeWord },
                            onToggleRegex = { useRegex = !useRegex },
                            onToggleNoFormat = { noFormatMode = !noFormatMode },
                            onPrev = {
                                recordFindHistory(findQuery)
                                selectMatch(if (activeHitIndex <= 0) matches.lastIndex else activeHitIndex - 1)
                            },
                            onNext = {
                                recordFindHistory(findQuery)
                                selectMatch(activeHitIndex + 1)
                            },
                            onRepClick = {
                                if (!showReplaceRow) {
                                    showReplaceRow = true
                                } else if (canEdit && matches.isNotEmpty() && findQuery.isNotEmpty()) {
                                    recordFindHistory(findQuery)
                                    recordReplaceHistory(replaceQuery)
                                    val idx = activeHitIndex.coerceIn(0, matches.lastIndex)
                                    val range = matches[idx]
                                    val replacement = if (noFormatMode) replaceQuery else replaceQuery.replace("\\n", "\n").replace("\\t", "\t")
                                    val updated = fieldValue.text.replaceRange(range.first, range.last + 1, replacement)
                                    applyTextMutation(updated, range.first + replacement.length)
                                }
                            },
                            onReplaceAll = {
                                if (canEdit && matches.isNotEmpty() && findQuery.isNotEmpty()) {
                                    recordFindHistory(findQuery)
                                    recordReplaceHistory(replaceQuery)
                                    val replacement = if (noFormatMode) replaceQuery else replaceQuery.replace("\\n", "\n").replace("\\t", "\t")
                                    val sb = StringBuilder(fieldValue.text)
                                    for (m in matches.asReversed()) {
                                        sb.replace(m.first, m.last + 1, replacement)
                                    }
                                    applyTextMutation(sb.toString(), 0)
                                    activeHitIndex = -1
                                }
                            },
                            onClose = {
                                showFindBar = false
                                showReplaceRow = false
                            }
                        )
                    }
                }

                // 6. Left Buffer Drawer Overlay
                if (showBufferDrawer) {
                    MtEditorBufferDrawer(
                        buffers = buffers,
                        activeIndex = activeIndex,
                        onSelectBuffer = onSelectBuffer,
                        onNewBuffer = onNewBuffer,
                        onSaveAll = onSaveAllBuffers,
                        onCloseOthers = { onCloseOtherBuffers(activeIndex) },
                        onCloseAll = onCloseAllBuffers,
                        onMinimize = onMinimize,
                        onDismiss = { showBufferDrawer = false }
                    )
                }
            }
        }
    }

    if (showJumpDialog) {
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            containerColor = MtEditorColors.DialogBg,
            title = { Text("Jump to line", color = MtEditorColors.TextPrimary, fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = jumpLineInput,
                    onValueChange = { jumpLineInput = it.filter { c -> c.isDigit() } },
                    placeholder = { Text("Line number (1..)", color = MtEditorColors.TextMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MtEditorColors.TextPrimary,
                        unfocusedTextColor = MtEditorColors.TextPrimary,
                        focusedBorderColor = MtEditorColors.AccentBlue,
                        unfocusedBorderColor = MtEditorColors.GutterDivider
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val targetLine = (jumpLineInput.toIntOrNull() ?: 1).coerceAtLeast(1)
                    var curLine = 1
                    var offset = 0
                    for (i in fieldValue.text.indices) {
                        if (curLine >= targetLine) {
                            offset = i
                            break
                        }
                        if (fieldValue.text[i] == '\n') curLine++
                    }
                    fieldValue = fieldValue.copy(selection = TextRange(offset))
                    showJumpDialog = false
                    scrollToLine(targetLine)
                }) {
                    Text("JUMP", color = MtEditorColors.AccentBlue, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showJumpDialog = false }) {
                    Text("CANCEL", color = MtEditorColors.TextMuted)
                }
            }
        )
    }

    if (showReplaceLineDialog) {
        AlertDialog(
            onDismissRequest = { showReplaceLineDialog = false },
            containerColor = MtEditorColors.DialogBg,
            title = { Text("Replace line", color = MtEditorColors.TextPrimary, fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = replaceLineDraft,
                    onValueChange = { replaceLineDraft = it },
                    singleLine = false,
                    maxLines = 4,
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
                TextButton(onClick = {
                    val (s, e) = lineBoundsForCursor(fieldValue.text, fieldValue.selection.start)
                    applyTextMutation(fieldValue.text.replaceRange(s, e, replaceLineDraft), s + replaceLineDraft.length)
                    showReplaceLineDialog = false
                }) {
                    Text("REPLACE", color = MtEditorColors.AccentBlue, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showReplaceLineDialog = false }) {
                    Text("CANCEL", color = MtEditorColors.TextMuted)
                }
            }
        )
    }

    if (showSaveAsDialog) {
        MtEditorPathDialog(
            title = "Save as",
            confirmLabel = "SAVE",
            initialPath = active.filePath ?: File(defaultExportDir, active.title).absolutePath,
            onConfirm = { dest ->
                showSaveAsDialog = false
                onSaveAs(dest)
            },
            onDismiss = { showSaveAsDialog = false }
        )
    }

    if (showQuickTransferDialog) {
        val sel = fieldValue.selection
        val payload = if (sel.start != sel.end) {
            fieldValue.text.substring(minOf(sel.start, sel.end), maxOf(sel.start, sel.end))
        } else {
            fieldValue.text
        }
        QuickTransferTextDialog(
            textToSend = payload,
            onInsertReceivedText = { incoming ->
                if (canEdit) {
                    val s = minOf(fieldValue.selection.start, fieldValue.selection.end).coerceIn(0, fieldValue.text.length)
                    val e = maxOf(fieldValue.selection.start, fieldValue.selection.end).coerceIn(0, fieldValue.text.length)
                    applyTextMutation(fieldValue.text.replaceRange(s, e, incoming), s + incoming.length)
                }
            },
            onDismiss = { showQuickTransferDialog = false }
        )
    }

    if (showExportDialog) {
        val baseName = File(active.title).nameWithoutExtension.ifBlank { "export" }
        MtEditorPathDialog(
            title = "Export as plain text",
            confirmLabel = "EXPORT",
            initialPath = File(defaultExportDir, "${baseName}.txt").absolutePath,
            onConfirm = { dest ->
                showExportDialog = false
                onExportPlainText(dest)
            },
            onDismiss = { showExportDialog = false }
        )
    }

    if (showStatsDialog) {
        MtEditorStatisticsDialog(
            tab = active,
            content = fieldValue.text,
            onDismiss = { showStatsDialog = false }
        )
    }

    if (showColorPicker) {
        val detected = remember(fieldValue.text, fieldValue.selection.start) {
            detectColorTokenAt(fieldValue.text, fieldValue.selection.start)
        }
        AdaptiveColorPickerDialog(
            initial = detected,
            onApply = { replacement, replaceRange ->
                if (canEdit) {
                    if (replaceRange != null) {
                        val s = replaceRange.first.coerceIn(0, fieldValue.text.length)
                        val e = (replaceRange.last + 1).coerceIn(s, fieldValue.text.length)
                        applyTextMutation(
                            fieldValue.text.replaceRange(s, e, replacement),
                            s + replacement.length
                        )
                    } else {
                        val s = minOf(fieldValue.selection.start, fieldValue.selection.end).coerceIn(0, fieldValue.text.length)
                        val e = maxOf(fieldValue.selection.start, fieldValue.selection.end).coerceIn(s, fieldValue.text.length)
                        applyTextMutation(
                            fieldValue.text.replaceRange(s, e, replacement),
                            s + replacement.length
                        )
                    }
                }
            },
            onDismiss = { showColorPicker = false }
        )
    }

    if (showCustomizeDialog) {
        MtEditorCustomizeDialog(
            fontSizeSp = fontSizeSp,
            tabWidth = tabWidth,
            showBrushFab = showBrushFab,
            onChangeFontSize = { fontSizeSp = it },
            onChangeTabWidth = { tabWidth = it },
            onChangeShowBrushFab = { showBrushFab = it },
            onDismiss = { showCustomizeDialog = false }
        )
    }
}

private fun computeEditorMatches(
    text: String,
    query: String,
    matchCase: Boolean,
    wholeWord: Boolean,
    useRegex: Boolean
): Pair<List<IntRange>, Boolean> {
    if (query.isEmpty()) return emptyList<IntRange>() to false
    return runCatching {
        val patternText = when {
            useRegex && wholeWord -> "\\b(?:$query)\\b"
            useRegex -> query
            wholeWord -> "\\b${Pattern.quote(query)}\\b"
            else -> Pattern.quote(query)
        }
        val flags = if (matchCase) 0 else (Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE)
        val matcher = Pattern.compile(patternText, flags).matcher(text)
        val list = mutableListOf<IntRange>()
        while (matcher.find() && list.size < 5000) {
            if (matcher.end() > matcher.start()) {
                list.add(matcher.start() until matcher.end())
            }
        }
        list to false
    }.getOrElse {
        emptyList<IntRange>() to true
    }
}

private fun toggleCommentLine(line: String, kind: EditorKind, ext: String): String {
    val trimmed = line.trim()
    val leading = line.takeWhile { it == ' ' || it == '\t' }
    return when {
        kind == EditorKind.AXML || ext in setOf("xml", "axml", "html", "htm", "svg") -> {
            if (trimmed.startsWith("<!--") && trimmed.endsWith("-->") && trimmed.length >= 7) {
                leading + trimmed.removePrefix("<!--").removeSuffix("-->").trim()
            } else {
                "$leading<!-- $trimmed -->"
            }
        }
        ext in setOf("py", "sh", "bash", "properties", "ini", "yml", "yaml", "toml", "smali") || kind == EditorKind.DEX_SMALI -> {
            if (trimmed.startsWith("# ")) leading + trimmed.removePrefix("# ")
            else if (trimmed.startsWith("#")) leading + trimmed.removePrefix("#")
            else "$leading# $trimmed"
        }
        else -> {
            if (trimmed.startsWith("// ")) leading + trimmed.removePrefix("// ")
            else if (trimmed.startsWith("//")) leading + trimmed.removePrefix("//")
            else "$leading// $trimmed"
        }
    }
}

private fun prettyFormatXmlSafe(input: String, tabWidth: Int): String {
    val trimmed = input.trim()
    if (!trimmed.startsWith("<")) return input
    val indentUnit = " ".repeat(tabWidth.coerceIn(2, 8))
    val sb = StringBuilder()
    var indent = 0
    val tokens = trimmed.replace(Regex(">\\s*<"), ">\n<").split('\n')
    for (raw in tokens) {
        val line = raw.trim()
        if (line.isEmpty()) continue
        if (line.startsWith("</")) {
            indent = (indent - 1).coerceAtLeast(0)
        }
        repeat(indent) { sb.append(indentUnit) }
        sb.append(line).append('\n')
        if (line.startsWith("<") && !line.startsWith("</") && !line.startsWith("<?") &&
            !line.startsWith("<!") && !line.endsWith("/>") && !line.contains("</")
        ) {
            indent++
        }
    }
    return sb.toString().trimEnd()
}

private fun prettyFormatJsonSafe(input: String, tabWidth: Int): String {
    val indentUnit = " ".repeat(tabWidth.coerceIn(2, 8))
    val sb = StringBuilder()
    var indent = 0
    var inQuotes = false
    var escape = false
    for (c in input) {
        if (escape) {
            sb.append(c)
            escape = false
            continue
        }
        if (c == '\\' && inQuotes) {
            sb.append(c)
            escape = true
            continue
        }
        if (c == '"') {
            inQuotes = !inQuotes
            sb.append(c)
            continue
        }
        if (inQuotes) {
            sb.append(c)
            continue
        }
        when (c) {
            '{', '[' -> {
                sb.append(c).append('\n')
                indent++
                repeat(indent) { sb.append(indentUnit) }
            }
            '}', ']' -> {
                sb.append('\n')
                indent = (indent - 1).coerceAtLeast(0)
                repeat(indent) { sb.append(indentUnit) }
                sb.append(c)
            }
            ',' -> {
                sb.append(c).append('\n')
                repeat(indent) { sb.append(indentUnit) }
            }
            ':' -> sb.append(": ")
            ' ', '\n', '\r', '\t' -> {}
            else -> sb.append(c)
        }
    }
    return sb.toString()
}

private class SyntaxHighlightTransformation(
    private val ext: String,
    private val kind: EditorKind
) : VisualTransformation {
    private var lastHash: Int = 0
    private var lastLen: Int = -1
    private var lastResult: AnnotatedString? = null

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val hash = raw.hashCode()
        val cached = lastResult
        if (cached != null && lastLen == raw.length && lastHash == hash) {
            return TransformedText(cached, OffsetMapping.Identity)
        }

        val builder = AnnotatedString.Builder(raw)
        val largeThreshold = 45_000
        val windowSize = 22_000
        if (raw.length > largeThreshold) {
            // Fast head + tail windowed highlighting keeps scrolling to the end of large files instant
            highlightRange(builder, raw, 0, windowSize.coerceAtMost(raw.length))
            val tailStart = (raw.length - windowSize).coerceAtLeast(windowSize)
            if (tailStart < raw.length) {
                highlightRange(builder, raw, tailStart, raw.length)
            }
        } else {
            highlightRange(builder, raw, 0, raw.length)
        }

        val styled = builder.toAnnotatedString()
        lastHash = hash
        lastLen = raw.length
        lastResult = styled
        return TransformedText(styled, OffsetMapping.Identity)
    }

    private fun highlightRange(builder: AnnotatedString.Builder, raw: String, startOffset: Int, endOffset: Int) {
        val slice = if (startOffset == 0 && endOffset == raw.length) raw else raw.substring(startOffset, endOffset)
        if (ext == "lua" || ext == "aly") {
            highlightLuaFast(builder, slice, startOffset)
            return
        }

        fun applyPattern(pattern: Pattern, style: SpanStyle) {
            val m = pattern.matcher(slice)
            var count = 0
            while (m.find() && count < 1500) {
                builder.addStyle(style, startOffset + m.start(), startOffset + m.end())
                count++
            }
        }

        when {
            kind == EditorKind.AXML || ext in setOf("xml", "axml", "html", "htm", "svg") -> {
                applyPattern(PAT_XML_DECL, STYLE_DECL)
                applyPattern(PAT_XML_TAG, STYLE_TAG)
                applyPattern(PAT_XML_ATTR, STYLE_ATTR)
                applyPattern(PAT_DQUOTE_STR, STYLE_STRING)
                applyPattern(PAT_XML_COMMENT, STYLE_COMMENT)
            }
            ext == "json" -> {
                applyPattern(PAT_JSON_KEY, STYLE_TAG)
                applyPattern(PAT_JSON_STR, STYLE_STRING)
                applyPattern(PAT_JSON_LIT, STYLE_DECL_BOLD)
            }
            ext in setOf("py", "php", "sh", "bash") -> {
                applyPattern(PAT_SCRIPT_KW, STYLE_KEYWORD)
                applyPattern(PAT_ANY_STR, STYLE_STRING)
                applyPattern(PAT_HASH_SLASH_COMMENT, STYLE_COMMENT)
            }
            ext == "smali" || kind == EditorKind.DEX_SMALI -> {
                applyPattern(PAT_SMALI_KW, STYLE_KEYWORD)
                applyPattern(PAT_SMALI_REG, STYLE_ATTR)
                applyPattern(PAT_DQUOTE_STR, STYLE_STRING)
                applyPattern(PAT_HASH_COMMENT, STYLE_COMMENT)
            }
            ext in setOf("java", "kt", "kts", "js", "ts", "c", "cpp", "h", "gradle") -> {
                applyPattern(PAT_C_STYLE_KW, STYLE_KEYWORD)
                applyPattern(PAT_ANY_STR, STYLE_STRING)
                applyPattern(PAT_C_STYLE_COMMENT, STYLE_COMMENT)
            }
            ext == "css" -> {
                applyPattern(PAT_CSS_PROP, STYLE_ATTR)
                applyPattern(PAT_ANY_STR, STYLE_STRING)
                applyPattern(PAT_C_STYLE_COMMENT, STYLE_COMMENT)
            }
            ext == "sql" -> {
                applyPattern(PAT_SQL_KW, STYLE_KEYWORD)
                applyPattern(PAT_ANY_STR, STYLE_STRING)
                applyPattern(PAT_SQL_COMMENT, STYLE_COMMENT)
            }
            ext in setOf("properties", "ini", "cfg", "yml", "yaml", "toml") -> {
                applyPattern(PAT_PROP_KEY, STYLE_TAG)
                applyPattern(PAT_ANY_STR, STYLE_STRING)
                applyPattern(PAT_HASH_COMMENT, STYLE_COMMENT)
            }
        }
    }

    private fun highlightLuaFast(builder: AnnotatedString.Builder, s: String, baseOffset: Int) {
        val n = s.length
        var i = 0
        while (i < n) {
            val c = s[i]
            // Comments: -- and --[[ ... ]]
            if (c == '-' && i + 1 < n && s[i + 1] == '-') {
                val start = i
                if (i + 3 < n && s[i + 2] == '[' && s[i + 3] == '[') {
                    val close = s.indexOf("]]", i + 4)
                    i = if (close >= 0) close + 2 else n
                } else {
                    val nl = s.indexOf('\n', i + 2)
                    i = if (nl >= 0) nl else n
                }
                builder.addStyle(STYLE_COMMENT, baseOffset + start, baseOffset + i)
                continue
            }
            // Long bracket string: [[ ... ]]
            if (c == '[' && i + 1 < n && s[i + 1] == '[') {
                val start = i
                val close = s.indexOf("]]", i + 2)
                i = if (close >= 0) close + 2 else n
                builder.addStyle(STYLE_STRING, baseOffset + start, baseOffset + i)
                continue
            }
            // Quoted string: '...' or "..."
            if (c == '"' || c == '\'') {
                val quote = c
                val start = i
                i++
                while (i < n) {
                    val ch = s[i]
                    if (ch == '\\' && i + 1 < n) {
                        i += 2
                    } else if (ch == quote || ch == '\n') {
                        if (ch == quote) i++
                        break
                    } else {
                        i++
                    }
                }
                builder.addStyle(STYLE_STRING, baseOffset + start, baseOffset + i)
                continue
            }
            // Numbers
            if (c in '0'..'9') {
                val start = i
                i++
                while (i < n && (s[i].isLetterOrDigit() || s[i] == '.')) i++
                builder.addStyle(STYLE_DECL, baseOffset + start, baseOffset + i)
                continue
            }
            // Identifiers & Keywords
            if (c.isLetter() || c == '_') {
                val start = i
                i++
                while (i < n && (s[i].isLetterOrDigit() || s[i] == '_')) i++
                val word = s.substring(start, i)
                when {
                    word in LUA_KEYWORDS -> builder.addStyle(STYLE_KEYWORD, baseOffset + start, baseOffset + i)
                    word in LUA_BUILTINS -> builder.addStyle(STYLE_ATTR, baseOffset + start, baseOffset + i)
                }
                continue
            }
            i++
        }
    }

    private companion object {
        val STYLE_DECL = SpanStyle(color = MtEditorColors.SynDecl)
        val STYLE_DECL_BOLD = SpanStyle(color = MtEditorColors.SynDecl, fontWeight = FontWeight.SemiBold)
        val STYLE_TAG = SpanStyle(color = MtEditorColors.SynTag)
        val STYLE_ATTR = SpanStyle(color = MtEditorColors.SynAttr)
        val STYLE_STRING = SpanStyle(color = MtEditorColors.SynString)
        val STYLE_KEYWORD = SpanStyle(color = MtEditorColors.SynKeyword)
        val STYLE_COMMENT = SpanStyle(color = MtEditorColors.SynComment, fontStyle = FontStyle.Italic)

        val PAT_XML_DECL: Pattern = Pattern.compile("<\\?xml|\\?>", Pattern.MULTILINE)
        val PAT_XML_TAG: Pattern = Pattern.compile("</?[A-Za-z0-9_:-]+|/?>", Pattern.MULTILINE)
        val PAT_XML_ATTR: Pattern = Pattern.compile("[A-Za-z0-9_:-]+(?==)", Pattern.MULTILINE)
        val PAT_DQUOTE_STR: Pattern = Pattern.compile("\"[^\"]*\"", Pattern.MULTILINE)
        val PAT_XML_COMMENT: Pattern = Pattern.compile("<!--.*?-->", Pattern.DOTALL)

        val PAT_JSON_KEY: Pattern = Pattern.compile("\"[^\"]+\"\\s*:", Pattern.MULTILINE)
        val PAT_JSON_STR: Pattern = Pattern.compile(":\\s*\"[^\"]*\"", Pattern.MULTILINE)
        val PAT_JSON_LIT: Pattern = Pattern.compile("\\b(true|false|null)\\b", Pattern.MULTILINE)

        val PAT_SCRIPT_KW: Pattern = Pattern.compile("\\b(def|class|import|from|return|if|else|elif|for|while|function|echo|public|private|true|false|null|None)\\b", Pattern.MULTILINE)
        val PAT_ANY_STR: Pattern = Pattern.compile("\"[^\"]*\"|'[^']*'", Pattern.MULTILINE)
        val PAT_HASH_SLASH_COMMENT: Pattern = Pattern.compile("(#|//).*$", Pattern.MULTILINE)

        val PAT_SMALI_KW: Pattern = Pattern.compile("\\.(class|super|source|method|end method|field|locals|registers|line|param|prologue)\\b", Pattern.MULTILINE)
        val PAT_SMALI_REG: Pattern = Pattern.compile("\\b[vp][0-9]+\\b", Pattern.MULTILINE)
        val PAT_HASH_COMMENT: Pattern = Pattern.compile("#.*$", Pattern.MULTILINE)

        val PAT_C_STYLE_KW: Pattern = Pattern.compile("\\b(package|import|class|interface|object|fun|val|var|let|const|function|return|if|else|when|switch|case|for|while|do|try|catch|finally|throw|new|public|private|protected|internal|override|static|final|void|int|long|float|double|boolean|true|false|null|async|await|export|default)\\b", Pattern.MULTILINE)
        val PAT_C_STYLE_COMMENT: Pattern = Pattern.compile("//.*$|/\\*.*?\\*/", Pattern.MULTILINE or Pattern.DOTALL)
        val PAT_CSS_PROP: Pattern = Pattern.compile("[A-Za-z-]+(?=\\s*:)", Pattern.MULTILINE)
        val PAT_SQL_KW: Pattern = Pattern.compile("\\b(SELECT|FROM|WHERE|INSERT|INTO|VALUES|UPDATE|SET|DELETE|CREATE|TABLE|ALTER|DROP|JOIN|LEFT|RIGHT|INNER|ON|AND|OR|NOT|NULL|PRIMARY|KEY|ORDER|BY|GROUP|LIMIT|AS|DISTINCT)\\b", Pattern.CASE_INSENSITIVE or Pattern.MULTILINE)
        val PAT_SQL_COMMENT: Pattern = Pattern.compile("--.*$|/\\*.*?\\*/", Pattern.MULTILINE or Pattern.DOTALL)
        val PAT_PROP_KEY: Pattern = Pattern.compile("^[A-Za-z0-9_.-]+(?=\\s*[=:])", Pattern.MULTILINE)

        val LUA_KEYWORDS = hashSetOf(
            "and", "break", "do", "else", "elseif", "end", "false", "for",
            "function", "goto", "if", "in", "local", "nil", "not", "or",
            "repeat", "return", "then", "true", "until", "while", "import", "require"
        )
        val LUA_BUILTINS = hashSetOf(
            "print", "pairs", "ipairs", "next", "tonumber", "tostring", "type",
            "string", "table", "math", "os", "io", "coroutine", "pcall", "xpcall",
            "activity", "service", "loadlayout", "import", "luajava", "this"
        )
    }
}
