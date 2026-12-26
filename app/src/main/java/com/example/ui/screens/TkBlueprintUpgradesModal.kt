package com.example.ui.screens

import android.graphics.Typeface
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.WorkspaceStorageEngine
import com.example.core.ZipArchiveEngine
import com.example.ui.components.ApkIconLoader
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private data class RecycleItem(
    val file: File,
    val displayName: String,
    val sizeBytes: Long,
    val modifiedMs: Long,
    val isDir: Boolean
)

private fun folderSizeQuick(f: File, depth: Int = 0): Long {
    if (!f.isDirectory) return f.length()
    if (depth >= 4) return 0L
    val children = f.listFiles() ?: return 0L
    var sum = 0L
    for (c in children) sum += if (c.isDirectory) folderSizeQuick(c, depth + 1) else c.length()
    return sum
}

@Composable
fun TkRecycleBinModal(
    customWorkspaceDir: String,
    restoreTargetDir: String,
    onNotice: (String) -> Unit,
    onChanged: () -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val scope = rememberCoroutineScope()
    var reloadTick by remember { mutableIntStateOf(0) }

    val recycleDir = remember(customWorkspaceDir) {
        WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, ".recycle")
    }
    val items by produceState(initialValue = emptyList<RecycleItem>(), recycleDir, reloadTick) {
        value = withContext(Dispatchers.IO) {
            (recycleDir.listFiles() ?: emptyArray())
                .sortedByDescending { it.lastModified() }
                .map { f ->
                    RecycleItem(
                        file = f,
                        displayName = f.name,
                        sizeBytes = folderSizeQuick(f),
                        modifiedMs = f.lastModified(),
                        isDir = f.isDirectory
                    )
                }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(color = extras.background, modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(extras.surface)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.textPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Recycle Bin", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                        Text("${items.size} item(s) • Restore to ${File(restoreTargetDir).name}/", fontSize = 11.sp, color = extras.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(
                        enabled = items.isNotEmpty(),
                        onClick = {
                            scope.launch {
                                val deletedCount = withContext(Dispatchers.IO) {
                                    var c = 0
                                    items.forEach { if (it.file.deleteRecursively()) c++ }
                                    c
                                }
                                onNotice("Emptied Recycle Bin ($deletedCount removed)")
                                reloadTick++
                                onChanged()
                            }
                        }
                    ) {
                        Icon(
                            Icons.Filled.DeleteSweep,
                            contentDescription = "Empty Recycle Bin",
                            tint = if (items.isNotEmpty()) extras.warningGlow else extras.textMuted.copy(alpha = 0.4f)
                        )
                    }
                }
                HorizontalDivider(color = extras.border.copy(alpha = 0.5f))
                if (items.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Recycle Bin is empty", fontSize = 14.sp, color = extras.textMuted)
                    }
                } else {
                    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        items(items, key = { it.file.absolutePath }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (item.isDir) Icons.Filled.Folder else Icons.Filled.DeleteForever,
                                    contentDescription = null,
                                    tint = if (item.isDir) extras.secondaryGlow else extras.textMuted,
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.displayName, fontSize = 13.5.sp, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${ApkIconLoader.formatMtDate(item.modifiedMs)}  ${ApkIconLoader.formatMtSize(item.sizeBytes)}",
                                        fontSize = 11.sp,
                                        color = extras.textMuted
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            val res = withContext(Dispatchers.IO) {
                                                WorkspaceStorageEngine.moveFileOrDirectory(item.file.absolutePath, restoreTargetDir, true, false)
                                            }
                                            onNotice(if (res.success) "Restored: ${item.displayName}" else res.message)
                                            reloadTick++
                                            onChanged()
                                        }
                                    }
                                ) {
                                    Icon(Icons.Filled.RestoreFromTrash, contentDescription = "Restore", tint = extras.primaryGlow)
                                }
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            val ok = withContext(Dispatchers.IO) { item.file.deleteRecursively() }
                                            onNotice(if (ok) "Deleted permanently" else "Delete failed")
                                            reloadTick++
                                            onChanged()
                                        }
                                    }
                                ) {
                                    Icon(Icons.Filled.DeleteForever, contentDescription = "Delete Permanently", tint = extras.warningGlow)
                                }
                            }
                            HorizontalDivider(color = extras.border.copy(alpha = 0.25f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TkFontPreviewModal(
    fontPath: String,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val file = remember(fontPath) { File(fontPath) }
    var fontSize by remember { mutableFloatStateOf(24f) }
    var sampleText by remember {
        mutableStateOf("The quick brown fox jumps over the lazy dog.\nআমার সোনার বাংলা, আমি তোমায় ভালোবাসি।\n0123456789  !@#\$%&*()")
    }
    val loadedTypeface by produceState<Pair<Typeface?, String?>>(initialValue = null to null, fontPath) {
        value = withContext(Dispatchers.IO) {
            runCatching { Typeface.createFromFile(file) to null }
                .getOrElse { null to (it.message ?: "Unsupported font file") }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(color = extras.background, modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(extras.surface)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.textPrimary)
                    }
                    Icon(Icons.Filled.FontDownload, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(file.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${ApkIconLoader.formatMtSize(file.length())} • ${file.extension.uppercase(Locale.US)}", fontSize = 11.sp, color = extras.textMuted)
                    }
                }
                HorizontalDivider(color = extras.border.copy(alpha = 0.5f))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val (tf, err) = loadedTypeface
                    if (err != null) {
                        Text("Could not load font: $err", color = extras.warningGlow, fontSize = 13.sp)
                    } else {
                        val composeFamily = remember(tf) { tf?.let { FontFamily(it) } ?: FontFamily.Default }
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = extras.surfaceElevated,
                            modifier = Modifier.fillMaxWidth().border(0.8.dp, extras.border, RoundedCornerShape(4.dp))
                        ) {
                            Text(
                                text = sampleText,
                                fontFamily = composeFamily,
                                fontSize = fontSize.sp,
                                lineHeight = (fontSize * 1.38f).sp,
                                color = extras.textPrimary,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                        Column {
                            Text("Preview size: ${fontSize.toInt()} sp", fontSize = 12.5.sp, color = extras.textMuted)
                            Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 12f..48f)
                        }
                        OutlinedTextField(
                            value = sampleText,
                            onValueChange = { sampleText = it },
                            label = { Text("Custom sample text") },
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = extras.surface,
                            modifier = Modifier.fillMaxWidth().border(0.8.dp, extras.border.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("AaBbCcDdEeFfGgHhIiJjKkLlMmNnOoPpQqRrSsTtUuVvWwXxYyZz", fontFamily = composeFamily, fontSize = 16.sp, color = extras.textPrimary)
                                Text("Path: ${file.absolutePath}", fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily, color = extras.textMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class CompareStatus { ONLY_LEFT, ONLY_RIGHT, DIFF, SAME }

private data class FolderCompareRow(
    val name: String,
    val isDir: Boolean,
    val status: CompareStatus,
    val leftFile: File?,
    val rightFile: File?
)

@Composable
fun TkFolderCompareModal(
    leftPath: String,
    rightPath: String,
    onNotice: (String) -> Unit,
    onChanged: () -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val scope = rememberCoroutineScope()
    var filter by remember { mutableStateOf("ALL") }
    var tick by remember { mutableIntStateOf(0) }

    val rows by produceState(initialValue = emptyList<FolderCompareRow>(), leftPath, rightPath, tick) {
        value = withContext(Dispatchers.IO) {
            val leftMap = (File(leftPath).listFiles() ?: emptyArray()).associateBy { it.name }
            val rightMap = (File(rightPath).listFiles() ?: emptyArray()).associateBy { it.name }
            val allNames = (leftMap.keys + rightMap.keys).sortedBy { it.lowercase(Locale.US) }
            allNames.map { name ->
                val l = leftMap[name]
                val r = rightMap[name]
                val status = when {
                    l != null && r == null -> CompareStatus.ONLY_LEFT
                    l == null && r != null -> CompareStatus.ONLY_RIGHT
                    l != null && r != null -> {
                        if (l.isDirectory && r.isDirectory) CompareStatus.SAME
                        else if (l.isFile && r.isFile && l.length() == r.length()) CompareStatus.SAME
                        else CompareStatus.DIFF
                    }
                    else -> CompareStatus.SAME
                }
                FolderCompareRow(name, (l ?: r)?.isDirectory == true, status, l, r)
            }
        }
    }

    val filtered = remember(rows, filter) {
        when (filter) {
            "DIFF" -> rows.filter { it.status == CompareStatus.DIFF }
            "LEFT" -> rows.filter { it.status == CompareStatus.ONLY_LEFT }
            "RIGHT" -> rows.filter { it.status == CompareStatus.ONLY_RIGHT }
            "SAME" -> rows.filter { it.status == CompareStatus.SAME }
            else -> rows
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(color = extras.background, modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(extras.surface)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.textPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Folder Compare", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                        Text("${File(leftPath).name}  ⇄  ${File(rightPath).name}", fontSize = 11.sp, color = extras.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "ALL" to "All (${rows.size})",
                        "DIFF" to "Diff (${rows.count { it.status == CompareStatus.DIFF }})",
                        "LEFT" to "Only L (${rows.count { it.status == CompareStatus.ONLY_LEFT }})",
                        "RIGHT" to "Only R (${rows.count { it.status == CompareStatus.ONLY_RIGHT }})",
                        "SAME" to "Same (${rows.count { it.status == CompareStatus.SAME }})"
                    ).forEach { (key, label) ->
                        val active = filter == key
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = if (active) extras.primaryGlow else extras.surfaceElevated,
                            modifier = Modifier.minimumInteractiveComponentSize().clickable { filter = key }
                        ) {
                            Text(
                                label,
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) extras.background else extras.textPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(color = extras.border.copy(alpha = 0.5f))
                LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    items(filtered, key = { it.name }) { row ->
                        val badgeColor = when (row.status) {
                            CompareStatus.ONLY_LEFT -> extras.primaryGlow
                            CompareStatus.ONLY_RIGHT -> extras.secondaryGlow
                            CompareStatus.DIFF -> extras.warningGlow
                            CompareStatus.SAME -> extras.successGlow
                        }
                        val statusTag = when (row.status) {
                            CompareStatus.ONLY_LEFT -> "L"
                            CompareStatus.ONLY_RIGHT -> "R"
                            CompareStatus.DIFF -> "≠"
                            CompareStatus.SAME -> "="
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(badgeColor.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(statusTag, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = badgeColor)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(row.name, fontSize = 13.sp, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val meta = buildString {
                                    append("L: ")
                                    append(row.leftFile?.let { if (it.isDirectory) "DIR" else ApkIconLoader.formatMtSize(it.length()) } ?: "—")
                                    append("  |  R: ")
                                    append(row.rightFile?.let { if (it.isDirectory) "DIR" else ApkIconLoader.formatMtSize(it.length()) } ?: "—")
                                }
                                Text(meta, fontSize = 10.5.sp, color = extras.textMuted)
                            }
                            if (row.leftFile != null && row.status != CompareStatus.SAME) {
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            val r = withContext(Dispatchers.IO) {
                                                WorkspaceStorageEngine.copyFileOrDirectory(row.leftFile.absolutePath, rightPath, true, true)
                                            }
                                            onNotice(if (r.success) "Copied → ${row.name}" else r.message)
                                            tick++
                                            onChanged()
                                        }
                                    }
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Copy to Right", tint = extras.primaryGlow, modifier = Modifier.size(18.dp))
                                }
                            }
                            if (row.rightFile != null && row.status != CompareStatus.SAME) {
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            val r = withContext(Dispatchers.IO) {
                                                WorkspaceStorageEngine.copyFileOrDirectory(row.rightFile.absolutePath, leftPath, true, true)
                                            }
                                            onNotice(if (r.success) "Copied ← ${row.name}" else r.message)
                                            tick++
                                            onChanged()
                                        }
                                    }
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Copy to Left", tint = extras.secondaryGlow, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        HorizontalDivider(color = extras.border.copy(alpha = 0.25f))
                    }
                }
            }
        }
    }
}

@Composable
fun TkArchiveIntegrityDialog(
    archiveName: String,
    report: ZipArchiveEngine.IntegrityReport,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = extras.surfaceElevated,
            modifier = Modifier.fillMaxWidth(0.88f).border(0.8.dp, extras.border, RoundedCornerShape(4.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = if (report.valid) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        contentDescription = null,
                        tint = if (report.valid) extras.successGlow else extras.warningGlow,
                        modifier = Modifier.size(22.dp)
                    )
                    Text("Archive Integrity Test", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                }
                Text(archiveName, fontSize = 12.5.sp, color = extras.primaryGlow, maxLines = 1, overflow = TextOverflow.Ellipsis)
                HorizontalDivider(color = extras.border.copy(alpha = 0.45f))
                Text(report.summary, fontSize = 12.5.sp, color = extras.textPrimary)
                if (report.corruptedEntries.isNotEmpty()) {
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(120.dp)) {
                        items(report.corruptedEntries) { bad ->
                            Text("• $bad", fontSize = 11.5.sp, color = extras.warningGlow, fontFamily = JetBrainsMonoFontFamily)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow)
                    ) {
                        Text("OK", color = extras.background, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
