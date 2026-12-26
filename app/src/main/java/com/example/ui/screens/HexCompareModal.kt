package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.HexCompareEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Composable
fun HexCompareModal(
    leftPath: String,
    rightPath: String,
    createBackup: Boolean = true,
    onStatusMessage: (String) -> Unit,
    onClose: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val scope = rememberCoroutineScope()
    val leftFile = remember(leftPath) { File(leftPath) }
    val rightFile = remember(rightPath) { File(rightPath) }

    var windowOffset by remember { mutableLongStateOf(0L) }
    var hexWindow by remember { mutableStateOf<HexCompareEngine.HexWindow?>(null) }
    var totalDiffsText by remember { mutableStateOf("Scanning...") }
    var reloadNonce by remember { mutableIntStateOf(0) }

    val leftEdits = remember { mutableStateMapOf<Long, Byte>() }
    val rightEdits = remember { mutableStateMapOf<Long, Byte>() }

    var showJumpDialog by remember { mutableStateOf(false) }
    var jumpInput by remember { mutableStateOf("0") }
    var editTarget by remember { mutableStateOf<Pair<Boolean, Long>?>(null) } // isLeft to offset
    var editHexInput by remember { mutableStateOf("") }
    var alignedMode by remember { mutableStateOf(false) }

    LaunchedEffect(leftPath, rightPath, windowOffset, reloadNonce) {
        hexWindow = withContext(Dispatchers.IO) {
            HexCompareEngine.readWindow(leftFile, rightFile, windowOffset, HexCompareEngine.DEFAULT_WINDOW_BYTES)
        }
    }

    LaunchedEffect(leftPath, rightPath, reloadNonce) {
        totalDiffsText = withContext(Dispatchers.IO) {
            val count = runCatching {
                HexCompareEngine.countTotalDiffsCapped(leftFile, rightFile, 9999)
            }.getOrDefault(-1)
            when {
                count < 0 -> "Err"
                count >= 9999 -> "9999+ diffs"
                else -> "$count diff(s)"
            }
        }
    }

    fun saveAll() {
        scope.launch {
            val msg = withContext(Dispatchers.IO) {
                val rL = if (leftEdits.isNotEmpty()) {
                    HexCompareEngine.applyByteEditsAtomic(leftFile, leftEdits.toMap(), createBackup)
                } else null
                val rR = if (rightEdits.isNotEmpty()) {
                    HexCompareEngine.applyByteEditsAtomic(rightFile, rightEdits.toMap(), createBackup)
                } else null
                buildString {
                    if (rL != null) append("L: ${rL.message}")
                    if (rL != null && rR != null) append(" | ")
                    if (rR != null) append("R: ${rR.message}")
                    if (rL == null && rR == null) append("No pending byte edits")
                }
            }
            leftEdits.clear()
            rightEdits.clear()
            reloadNonce++
            onStatusMessage(msg)
        }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onClose)
        Surface(
            color = extras.background,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(extras.surface)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("hex_compare_close")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.primaryGlow)
                    }
                    Icon(Icons.Filled.CompareArrows, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("HEX Compare & Edit", color = extras.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                        val pending = leftEdits.size + rightEdits.size
                        Text(
                            "$totalDiffsText" + if (pending > 0) " • $pending edit(s)" else "",
                            color = if (pending > 0) extras.warningGlow else extras.textMuted,
                            fontSize = 10.5.sp,
                            fontFamily = JetBrainsMonoFontFamily,
                            maxLines = 1
                        )
                    }
                    TextButton(
                        onClick = { alignedMode = !alignedMode },
                        modifier = Modifier.testTag("hex_aligned_toggle")
                    ) {
                        Text(
                            if (alignedMode) "ALIGN" else "RAW",
                            color = if (alignedMode) extras.successGlow else extras.textMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = { showJumpDialog = true }, modifier = Modifier.testTag("hex_jump_btn")) {
                        Icon(Icons.Filled.Search, contentDescription = "Jump to offset", tint = extras.textPrimary)
                    }
                    IconButton(
                        onClick = {
                            scope.launch {
                                val prev = withContext(Dispatchers.IO) {
                                    HexCompareEngine.findPreviousDiff(leftFile, rightFile, windowOffset)
                                }
                                if (prev >= 0L) {
                                    windowOffset = (prev / HexCompareEngine.BYTES_PER_ROW) * HexCompareEngine.BYTES_PER_ROW
                                } else {
                                    onStatusMessage("No earlier difference found")
                                }
                            }
                        },
                        modifier = Modifier.testTag("hex_prev_diff_btn")
                    ) {
                        Icon(Icons.Filled.ArrowUpward, contentDescription = "Previous diff", tint = extras.primaryGlow)
                    }
                    IconButton(
                        onClick = {
                            scope.launch {
                                val next = withContext(Dispatchers.IO) {
                                    HexCompareEngine.findNextDiff(leftFile, rightFile, windowOffset + HexCompareEngine.BYTES_PER_ROW)
                                }
                                if (next >= 0L) {
                                    windowOffset = (next / HexCompareEngine.BYTES_PER_ROW) * HexCompareEngine.BYTES_PER_ROW
                                } else {
                                    onStatusMessage("No further difference found")
                                }
                            }
                        },
                        modifier = Modifier.testTag("hex_next_diff_btn")
                    ) {
                        Icon(Icons.Filled.ArrowDownward, contentDescription = "Next diff", tint = extras.primaryGlow)
                    }
                    IconButton(
                        onClick = { saveAll() },
                        enabled = leftEdits.isNotEmpty() || rightEdits.isNotEmpty(),
                        modifier = Modifier.testTag("hex_save_btn")
                    ) {
                        Icon(
                            Icons.Filled.Save,
                            contentDescription = "Save edits",
                            tint = if (leftEdits.isNotEmpty() || rightEdits.isNotEmpty()) extras.successGlow else extras.textMuted
                        )
                    }
                }
                HorizontalDivider(color = extras.border)

                // File headers
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(extras.surfaceElevated)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "OFFSET",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = extras.textMuted,
                        modifier = Modifier.width(64.dp)
                    )
                    Text(
                        "L: ${leftFile.name}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = extras.primaryGlow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "R: ${rightFile.name}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = extras.secondaryGlow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider(color = extras.border)

                val win = hexWindow
                if (win == null) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("Loading hex slices...", color = extras.textMuted, fontFamily = JetBrainsMonoFontFamily)
                    }
                } else if (alignedMode) {
                    val alignedRows = remember(win, windowOffset) {
                        HexCompareEngine.buildAlignedDiffRows(win.leftBytes, win.rightBytes, win.offset, HexCompareEngine.BYTES_PER_ROW)
                    }
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(alignedRows.size) { idx ->
                            val row = alignedRows[idx]
                            val (tag, tint) = when (row.type) {
                                HexCompareEngine.AlignedDiffType.INSERT -> "+" to extras.successGlow
                                HexCompareEngine.AlignedDiffType.DELETE -> "-" to extras.warningGlow
                                HexCompareEngine.AlignedDiffType.REPLACE -> "~" to extras.secondaryGlow
                                HexCompareEngine.AlignedDiffType.EQUAL -> "=" to extras.textMuted
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (row.type == HexCompareEngine.AlignedDiffType.EQUAL) extras.background
                                        else tint.copy(alpha = 0.12f),
                                        RoundedCornerShape(4.dp)
                                    )
                                    .padding(vertical = 3.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(tag, color = tint, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 10.sp, modifier = Modifier.width(12.dp))
                                Text(
                                    text = if (row.leftOffset >= 0) String.format(Locale.US, "%06X", row.leftOffset) else "------",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 9.5.sp,
                                    color = tint,
                                    modifier = Modifier.width(46.dp)
                                )
                                Text(
                                    text = row.leftBytes.joinToString(" ") { HexCompareEngine.formatByteHex(it.toInt()) }.ifEmpty { "(inserted)" },
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 9.5.sp,
                                    color = if (row.leftBytes.isEmpty()) extras.textMuted else extras.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = row.rightBytes.joinToString(" ") { HexCompareEngine.formatByteHex(it.toInt()) }.ifEmpty { "(deleted)" },
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 9.5.sp,
                                    color = if (row.rightBytes.isEmpty()) extras.textMuted else extras.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                } else {
                    val maxLen = maxOf(win.leftBytes.size, win.rightBytes.size)
                    val rowCount = ((maxLen + HexCompareEngine.BYTES_PER_ROW - 1) / HexCompareEngine.BYTES_PER_ROW).coerceAtLeast(1)
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(rowCount) { rowIdx ->
                            val rowStart = rowIdx * HexCompareEngine.BYTES_PER_ROW
                            val absOffset = win.offset + rowStart
                            var rowHasDiff = false
                            for (b in 0 until HexCompareEngine.BYTES_PER_ROW) {
                                val bi = rowStart + b
                                val pos = absOffset + b
                                val lByte = leftEdits[pos] ?: win.leftBytes.getOrNull(bi)
                                val rByte = rightEdits[pos] ?: win.rightBytes.getOrNull(bi)
                                if (lByte != rByte) {
                                    rowHasDiff = true
                                    break
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (rowHasDiff) extras.warningGlow.copy(alpha = 0.08f) else extras.background,
                                        RoundedCornerShape(4.dp)
                                    )
                                    .padding(vertical = 3.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%06X", absOffset),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    color = if (rowHasDiff) extras.warningGlow else extras.textMuted,
                                    modifier = Modifier.width(52.dp)
                                )
                                // Left pane bytes
                                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    for (b in 0 until HexCompareEngine.BYTES_PER_ROW) {
                                        val bi = rowStart + b
                                        val pos = absOffset + b
                                        val edited = leftEdits[pos]
                                        val raw = edited ?: win.leftBytes.getOrNull(bi)
                                        val rRaw = rightEdits[pos] ?: win.rightBytes.getOrNull(bi)
                                        val diff = raw != rRaw
                                        val label = raw?.let { HexCompareEngine.formatByteHex(it.toInt()) } ?: "--"
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .background(
                                                    when {
                                                        edited != null -> extras.successGlow.copy(alpha = 0.25f)
                                                        diff -> extras.warningGlow.copy(alpha = 0.22f)
                                                        else -> extras.surface
                                                    },
                                                    RoundedCornerShape(2.dp)
                                                )
                                                .clickable(enabled = raw != null) {
                                                    editTarget = true to pos
                                                    editHexInput = label
                                                }
                                                .padding(vertical = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 9.sp,
                                                color = if (diff) extras.warningGlow else extras.textPrimary,
                                                fontWeight = if (diff || edited != null) FontWeight.Bold else FontWeight.Normal
                                            )
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(20.dp)
                                        .background(extras.border)
                                )
                                // Right pane bytes
                                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    for (b in 0 until HexCompareEngine.BYTES_PER_ROW) {
                                        val bi = rowStart + b
                                        val pos = absOffset + b
                                        val edited = rightEdits[pos]
                                        val raw = edited ?: win.rightBytes.getOrNull(bi)
                                        val lRaw = leftEdits[pos] ?: win.leftBytes.getOrNull(bi)
                                        val diff = raw != lRaw
                                        val label = raw?.let { HexCompareEngine.formatByteHex(it.toInt()) } ?: "--"
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .background(
                                                    when {
                                                        edited != null -> extras.successGlow.copy(alpha = 0.25f)
                                                        diff -> extras.warningGlow.copy(alpha = 0.22f)
                                                        else -> extras.surface
                                                    },
                                                    RoundedCornerShape(2.dp)
                                                )
                                                .clickable(enabled = raw != null) {
                                                    editTarget = false to pos
                                                    editHexInput = label
                                                }
                                                .padding(vertical = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 9.sp,
                                                color = if (diff) extras.warningGlow else extras.textPrimary,
                                                fontWeight = if (diff || edited != null) FontWeight.Bold else FontWeight.Normal
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom paging strip
                    HorizontalDivider(color = extras.border)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(extras.surface)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = { windowOffset = (windowOffset - HexCompareEngine.DEFAULT_WINDOW_BYTES).coerceAtLeast(0L) },
                            enabled = windowOffset > 0L
                        ) { Text("Prev 16KB", fontSize = 11.5.sp) }
                        Text(
                            text = "0x${windowOffset.toString(16).uppercase(Locale.US)}  •  Tap any byte to edit",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp,
                            color = extras.textMuted
                        )
                        val maxSize = maxOf(win.leftTotalSize, win.rightTotalSize)
                        TextButton(
                            onClick = { windowOffset += HexCompareEngine.DEFAULT_WINDOW_BYTES },
                            enabled = windowOffset + HexCompareEngine.DEFAULT_WINDOW_BYTES < maxSize
                        ) { Text("Next 16KB", fontSize = 11.5.sp) }
                    }
                }
            }
        }
    }

    if (showJumpDialog) {
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            shape = RoundedCornerShape(4.dp),
            containerColor = extras.surface,
            title = { Text("Jump to Offset (Hex)", color = extras.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = jumpInput,
                    onValueChange = { jumpInput = it },
                    label = { Text("e.g. 0x100 or 2A0") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = jumpInput.trim().removePrefix("0x").removePrefix("0X")
                        val parsed = cleaned.toLongOrNull(16)
                        if (parsed != null && parsed >= 0L) {
                            windowOffset = (parsed / HexCompareEngine.BYTES_PER_ROW) * HexCompareEngine.BYTES_PER_ROW
                        }
                        showJumpDialog = false
                    },
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow)
                ) { Text("Jump", color = extras.background, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showJumpDialog = false }) { Text("Cancel") } }
        )
    }

    val editing = editTarget
    if (editing != null) {
        val (isLeft, offset) = editing
        AlertDialog(
            onDismissRequest = { editTarget = null },
            shape = RoundedCornerShape(4.dp),
            containerColor = extras.surface,
            title = {
                Text(
                    "Edit ${if (isLeft) "LEFT" else "RIGHT"} @ 0x${offset.toString(16).uppercase(Locale.US)}",
                    color = extras.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = editHexInput,
                    onValueChange = { if (it.length <= 4) editHexInput = it.uppercase(Locale.US) },
                    label = { Text("Hex Byte (00–FF)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = HexCompareEngine.parseHexByte(editHexInput)
                        if (parsed != null) {
                            if (isLeft) leftEdits[offset] = parsed else rightEdits[offset] = parsed
                        }
                        editTarget = null
                    },
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow)
                ) { Text("Apply", color = extras.background, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editTarget = null }) { Text("Cancel") } }
        )
    }
}
