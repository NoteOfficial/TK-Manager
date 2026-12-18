package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.i18n.AppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import com.example.viewmodel.EditorSession

@Composable
fun CodeEditorOverlay(
    session: EditorSession,
    strings: AppStrings,
    onSave: (String, String) -> Unit,
    onClose: () -> Unit
) {
    val extras = LocalNeonExtras.current
    var textValue by remember(session) {
        mutableStateOf(TextFieldValue(session.content, TextRange(0)))
    }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val lines = remember(textValue.text) { textValue.text.split('\n') }
    val cursorOffset = textValue.selection.start.coerceIn(0, textValue.text.length)
    val prefixText = textValue.text.substring(0, cursorOffset)
    val currentLine = prefixText.count { it == '\n' } + 1
    val currentCol = cursorOffset - (prefixText.lastIndexOf('\n') + 1) + 1
    val matchCount = remember(textValue.text, searchQuery) {
        if (searchQuery.isBlank()) 0
        else Regex(Regex.escape(searchQuery), RegexOption.IGNORE_CASE).findAll(textValue.text).count()
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onClose)

        Surface(
            color = extras.background,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top App Bar (56dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(extras.surface)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("editor_close_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close", tint = extras.primaryGlow)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = session.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = extras.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${session.kind.name} • ${session.subtitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.primaryGlow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { showSearch = !showSearch }) {
                        Icon(Icons.Filled.Search, contentDescription = "Find", tint = extras.textPrimary)
                    }
                    if (session.editable && session.filePath != null) {
                        IconButton(
                            onClick = { onSave(session.filePath, textValue.text) },
                            modifier = Modifier.testTag("editor_save_btn")
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = strings.editorSave, tint = extras.successGlow)
                        }
                    }
                }

                // Cursor / Range Info Strip (34dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .background(extras.surfaceElevated)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = String.format(strings.editorLineCol, currentLine, currentCol, textValue.text.length),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        color = extras.textMuted
                    )
                    Text(
                        text = if (session.editable) "READ/WRITE" else "READ-ONLY",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (session.editable) extras.successGlow else extras.secondaryGlow
                    )
                }

                if (showSearch) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(extras.surface)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(strings.editorFindHint) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "$matchCount hits",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = extras.primaryGlow
                        )
                    }
                }

                HorizontalDivider(color = extras.border)

                // Monospace Gutter + Code Editor Body
                val verticalScroll = rememberScrollState()
                val horizontalScroll = rememberScrollState()
                val codeStyle = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 13.sp,
                    lineHeight = 18.5.sp, // ~1.42x line height
                    color = extras.textPrimary
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(verticalScroll)
                ) {
                    // Line number gutter (44dp)
                    Column(
                        modifier = Modifier
                            .width(44.dp)
                            .background(extras.surface)
                            .padding(vertical = 8.dp, horizontal = 4.dp)
                    ) {
                        val lineCount = lines.size.coerceAtMost(6000)
                        for (idx in 1..lineCount) {
                            Text(
                                text = idx.toString(),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                lineHeight = 18.5.sp,
                                color = if (idx == currentLine) extras.primaryGlow else extras.textMuted,
                                textAlign = TextAlign.End,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .horizontalScroll(horizontalScroll)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        BasicTextField(
                            value = textValue,
                            onValueChange = { next ->
                                if (session.editable) textValue = next
                                else textValue = next.copy(text = textValue.text)
                            },
                            textStyle = codeStyle,
                            cursorBrush = SolidColor(extras.primaryGlow),
                            readOnly = !session.editable,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("code_editor_field")
                        )
                    }
                }

                // Bottom Quick-Insert Bar (42dp)
                if (session.editable) {
                    val symbols = listOf("<", ">", "/", "=", "\"", "{", "}", "(", ")", ";", ":", "->", "  ")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .background(extras.surface)
                            .border(0.8.dp, extras.border)
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        symbols.forEach { sym ->
                            Box(
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(extras.surfaceElevated)
                                    .clickable {
                                        val start = textValue.selection.start.coerceIn(0, textValue.text.length)
                                        val end = textValue.selection.end.coerceIn(0, textValue.text.length)
                                        val minIdx = minOf(start, end)
                                        val maxIdx = maxOf(start, end)
                                        val updated = textValue.text.substring(0, minIdx) + sym + textValue.text.substring(maxIdx)
                                        textValue = TextFieldValue(updated, TextRange(minIdx + sym.length))
                                    }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (sym == "  ") "TAB" else sym,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = extras.primaryGlow
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
