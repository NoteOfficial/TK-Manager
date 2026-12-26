package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.SoEditorEngine
import com.example.ui.components.NeonSegmentBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Composable
fun SoEditorModal(
    soPath: String,
    createBackup: Boolean = true,
    onStatusNotice: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val file = remember(soPath) { File(soPath) }

    var summary by remember { mutableStateOf<SoEditorEngine.ElfSummary?>(null) }
    var loading by remember { mutableStateOf(true) }
    var activeTab by remember { mutableIntStateOf(0) } // 0=INFO, 1=ASM, 2=PSEUDO, 3=CFG, 4=DART/STR
    var filterText by remember { mutableStateOf("") }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var editingString by remember { mutableStateOf<SoEditorEngine.StringItem?>(null) }
    var draftString by remember { mutableStateOf("") }

    LaunchedEffect(soPath, reloadNonce) {
        loading = true
        summary = withContext(Dispatchers.IO) { SoEditorEngine.analyze(file) }
        loading = false
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            color = extras.background,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(extras.surface)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("so_editor_close")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.primaryGlow)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            file.name,
                            color = extras.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sub = summary?.let {
                            if (it.valid) "${it.arch} • ${if (it.is64Bit) "ELF64" else "ELF32"}${if (it.isFlutterDart) " • Flutter/Dart" else ""}"
                            else it.error
                        } ?: "Analyzing ELF binary..."
                        Text(sub, color = extras.primaryGlow, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, maxLines = 1)
                    }
                    IconButton(onClick = { reloadNonce++ }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Reload SO", tint = extras.textPrimary)
                    }
                }
                HorizontalDivider(color = extras.border)

                NeonSegmentBar(
                    items = listOf("INFO", "ASM", "PSEUDO", "CFG", "STRINGS"),
                    selectedIndex = activeTab,
                    onSelect = { activeTab = it }
                )

                val sum = summary
                if (loading || sum == null) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("Parsing ELF headers & disassembling...", color = extras.textMuted, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp)
                    }
                } else if (!sum.valid) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                        Text(sum.error, color = extras.warningGlow, fontSize = 13.sp)
                    }
                } else {
                    when (activeTab) {
                        0 -> LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(extras.surface, RoundedCornerShape(4.dp))
                                        .border(0.6.dp, extras.border, RoundedCornerShape(4.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("ELF Header Overview", color = extras.primaryGlow, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("Arch: ${sum.arch} (${if (sum.littleEndian) "Little Endian" else "Big Endian"})", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = extras.textPrimary)
                                    Text("Entry Point: 0x${java.lang.Long.toHexString(sum.entryPoint)} • File Size: ${sum.fileSize} B", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = extras.textMuted)
                                    Text("Sections: ${sum.sections.size} • Symbols: ${sum.symbols.size} • Blocks: ${sum.cfgBlocks.size}", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = extras.textMuted)
                                    if (sum.isFlutterDart) {
                                        Text(
                                            "Flutter / Dart Snapshot Detected (${sum.flutterSymbols.size} symbols)",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = extras.successGlow
                                        )
                                    }
                                }
                            }
                            if (sum.neededLibs.isNotEmpty()) {
                                item {
                                    Text("Linked Dependencies (${sum.neededLibs.size})", color = extras.secondaryGlow, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text(sum.neededLibs.joinToString(" • "), fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, color = extras.textMuted)
                                }
                            }
                            item { Text("Sections (${sum.sections.size})", color = extras.primaryGlow, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                            items(sum.sections) { sec ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(extras.surface, RoundedCornerShape(4.dp))
                                        .border(0.5.dp, extras.border, RoundedCornerShape(4.dp))
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Memory, contentDescription = null, tint = if (sec.isExecutable) extras.successGlow else extras.textMuted, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sec.name.ifBlank { "<unnamed>" }, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                                        Text("vaddr=0x${java.lang.Long.toHexString(sec.vaddr)} off=0x${java.lang.Long.toHexString(sec.offset)} size=${sec.size} B", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = extras.textMuted)
                                    }
                                }
                            }
                        }

                        1 -> LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth().padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            items(sum.disassembly) { line ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (line.isBranch || line.isCall) extras.surface else extras.background)
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        String.format(Locale.US, "%06x", line.address),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.sp,
                                        color = extras.textMuted,
                                        modifier = Modifier.width(62.dp)
                                    )
                                    Text(
                                        line.hexBytes.take(8),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.sp,
                                        color = extras.textMuted,
                                        modifier = Modifier.width(74.dp)
                                    )
                                    Text(
                                        line.mnemonic,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            line.isReturn -> extras.warningGlow
                                            line.isCall -> extras.successGlow
                                            line.isBranch -> extras.secondaryGlow
                                            else -> extras.primaryGlow
                                        },
                                        modifier = Modifier.width(56.dp)
                                    )
                                    Text(
                                        line.operands,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = extras.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        2 -> Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.End
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("SO Pseudocode", sum.pseudocode))
                                        onStatusNotice("Copied pseudocode")
                                    },
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy pseudocode", tint = extras.primaryGlow, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Copy Pseudo-C", color = extras.primaryGlow, fontSize = 11.5.sp)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                    .background(extras.surface, RoundedCornerShape(4.dp))
                                    .border(0.6.dp, extras.border, RoundedCornerShape(4.dp))
                                    .verticalScroll(rememberScrollState())
                                    .horizontalScroll(rememberScrollState())
                                    .padding(10.dp)
                            ) {
                                Text(
                                    sum.pseudocode,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp,
                                    color = extras.textPrimary
                                )
                            }
                        }

                        3 -> LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(sum.cfgBlocks, key = { it.id }) { bb ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(extras.surface, RoundedCornerShape(4.dp))
                                        .border(0.8.dp, if (bb.summary == "return") extras.warningGlow else extras.primaryGlow.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        "BB#${bb.id}  0x${java.lang.Long.toHexString(bb.startAddr)} → 0x${java.lang.Long.toHexString(bb.endAddr)}  [${bb.insnCount} insn • ${bb.summary}]",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = extras.primaryGlow
                                    )
                                    val edges = if (bb.successors.isEmpty()) "exit"
                                    else bb.successors.joinToString(", ") { "0x${java.lang.Long.toHexString(it)}" }
                                    Text("Edges → $edges", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, color = extras.textMuted)
                                }
                            }
                        }

                        4 -> {
                            val filtered = remember(sum.strings, filterText) {
                                val q = filterText.trim().lowercase(Locale.US)
                                if (q.isEmpty()) sum.strings
                                else sum.strings.filter { it.value.lowercase(Locale.US).contains(q) }
                            }
                            Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                OutlinedTextField(
                                    value = filterText,
                                    onValueChange = { filterText = it },
                                    label = { Text("Filter strings / Flutter URIs") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .testTag("so_string_filter")
                                )
                                LazyColumn(
                                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(filtered) { item ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(extras.surface, RoundedCornerShape(4.dp))
                                                .border(0.5.dp, if (item.isDartHint) extras.successGlow else extras.border, RoundedCornerShape(4.dp))
                                                .clickable {
                                                    editingString = item
                                                    draftString = item.value
                                                }
                                                .padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "0x${java.lang.Long.toHexString(item.fileOffset)}${if (item.isDartHint) " • Dart/URL" else ""}",
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontSize = 10.sp,
                                                    color = if (item.isDartHint) extras.successGlow else extras.textMuted
                                                )
                                                Text(item.value, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, color = extras.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            }
                                            Icon(Icons.Filled.Edit, contentDescription = "Patch string", tint = extras.primaryGlow, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingString?.let { target ->
        val oldByteLen = remember(target) { target.value.toByteArray(Charsets.UTF_8).size }
        val newByteLen = remember(draftString) { draftString.toByteArray(Charsets.UTF_8).size }
        val fits = newByteLen <= oldByteLen
        AlertDialog(
            onDismissRequest = { editingString = null },
            containerColor = extras.surface,
            shape = RoundedCornerShape(4.dp),
            title = { Text("Patch SO / Dart String", color = extras.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Offset: 0x${java.lang.Long.toHexString(target.fileOffset)} • Capacity: $newByteLen / $oldByteLen bytes (padded safely with NUL)",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.5.sp,
                        color = if (fits) extras.successGlow else extras.warningGlow
                    )
                    OutlinedTextField(
                        value = draftString,
                        onValueChange = { draftString = it },
                        label = { Text("Replacement text") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val patched = draftString
                        editingString = null
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                SoEditorEngine.patchStringInPlace(file, target.fileOffset, target.value, patched, createBackup)
                            }
                            onStatusNotice(res.message)
                            if (res.success) reloadNonce++
                        }
                    },
                    enabled = fits,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow)
                ) { Text("Patch Binary", color = extras.background, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { editingString = null }) { Text("Cancel", color = extras.textMuted) }
            }
        )
    }
}
