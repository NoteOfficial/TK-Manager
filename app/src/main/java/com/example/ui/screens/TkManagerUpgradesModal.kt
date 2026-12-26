package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.FileAttributesEngine
import com.example.core.RootAndInstallerEngine
import com.example.core.StorageAnalyzerEngine
import com.example.data.AppPreferences
import com.example.data.TkRowDensity
import com.example.ui.components.ApkIconLoader
import com.example.ui.components.MtFileTypeBadge
import com.example.ui.components.MtFolderIcon
import com.example.ui.components.NeonSegmentBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

private fun copyText(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
}

/**
 * MT Manager-grade POSIX Permissions (chmod) Dialog with 3x3 matrix, presets, and recursive option.
 */
@Composable
fun TkPermissionsDialog(
    targetPath: String,
    onResult: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val scope = rememberCoroutineScope()
    val targetFile = remember(targetPath) { File(targetPath) }
    val isDir = targetFile.isDirectory
    var mode by remember(targetPath) { mutableIntStateOf(if (isDir) 0b111_101_101 else 0b110_100_100) }
    var recursive by remember { mutableStateOf(false) }
    var ownerText by remember { mutableStateOf("Reading...") }
    var busy by remember { mutableStateOf(false) }
    var hasRoot by remember { mutableStateOf(false) }

    LaunchedEffect(targetPath) {
        hasRoot = withContext(Dispatchers.IO) { RootAndInstallerEngine.isRootAvailable() }
        val props = withContext(Dispatchers.IO) { FileAttributesEngine.inspect(targetPath, false) }
        mode = props.modeOctal and 0b111_111_111
        ownerText = if (props.uid >= 0) "UID: ${props.uid}  GID: ${props.gid}" else "Standard storage"
    }

    fun toggleBit(bit: Int) {
        mode = mode xor bit
    }

    val octalStr = remember(mode) { FileAttributesEngine.formatOctal(mode) }
    val rwxStr = remember(mode, isDir) { FileAttributesEngine.formatRwx(mode, isDir, false) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = extras.surfaceElevated,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .border(0.8.dp, extras.border, RoundedCornerShape(4.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Permissions", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = extras.textPrimary)
                        Text(targetFile.name, fontSize = 11.sp, color = extras.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                // Live octal + rwx summary strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(extras.background, RoundedCornerShape(4.dp))
                        .border(0.6.dp, extras.border, RoundedCornerShape(4.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(rwxStr, fontFamily = JetBrainsMonoFontFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = extras.primaryGlow)
                    Text("0$octalStr", fontFamily = JetBrainsMonoFontFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = extras.textPrimary)
                }

                // Quick presets
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("644" to 0b110_100_100, "755" to 0b111_101_101, "777" to 0b111_111_111, "600" to 0b110_000_000).forEach { (label, valBits) ->
                        val active = mode == valBits
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .height(38.dp)
                                .background(if (active) extras.primaryGlow.copy(alpha = 0.2f) else extras.background, RoundedCornerShape(4.dp))
                                .border(0.7.dp, if (active) extras.primaryGlow else extras.border, RoundedCornerShape(4.dp))
                                .clickable { mode = valBits },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = if (active) extras.primaryGlow else extras.textPrimary)
                        }
                    }
                }

                // 3x3 Matrix header
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(modifier = Modifier.weight(1.2f))
                    Text("Read", fontSize = 11.sp, color = extras.textMuted, modifier = Modifier.weight(1f))
                    Text("Write", fontSize = 11.sp, color = extras.textMuted, modifier = Modifier.weight(1f))
                    Text("Exec", fontSize = 11.sp, color = extras.textMuted, modifier = Modifier.weight(1f))
                }
                listOf(
                    Triple("Owner", 0b100_000_000, 0b010_000_000) to 0b001_000_000,
                    Triple("Group", 0b000_100_000, 0b000_010_000) to 0b000_001_000,
                    Triple("Others", 0b000_000_100, 0b000_000_010) to 0b000_000_001
                ).forEach { (row, execBit) ->
                    val (label, readBit, writeBit) = row
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, fontSize = 12.5.sp, color = extras.textPrimary, modifier = Modifier.weight(1.2f))
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            Checkbox(checked = (mode and readBit) != 0, onCheckedChange = { toggleBit(readBit) })
                        }
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            Checkbox(checked = (mode and writeBit) != 0, onCheckedChange = { toggleBit(writeBit) })
                        }
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            Checkbox(checked = (mode and execBit) != 0, onCheckedChange = { toggleBit(execBit) })
                        }
                    }
                }

                if (isDir) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Apply recursively to subfolders", fontSize = 12.sp, color = extras.textPrimary)
                        Switch(checked = recursive, onCheckedChange = { recursive = it })
                    }
                }

                Text(
                    text = "$ownerText  •  ${if (hasRoot) "Root fallback ready" else "No Root (shared storage may restrict chmod)"}",
                    fontSize = 10.5.sp,
                    color = extras.textMuted
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Cancel") }
                    Button(
                        enabled = !busy,
                        onClick = {
                            busy = true
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    FileAttributesEngine.applyPermissions(targetPath, mode, recursive)
                                }
                                busy = false
                                onResult(res.message, res.success)
                                if (res.success) onDismiss()
                            }
                        },
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("apply_permissions_btn")
                    ) {
                        Text(if (busy) "Applying..." else "Apply", color = extras.background, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * MT Manager-grade Create Symbolic Link (symlink) Dialog.
 */
@Composable
fun TkCreateSymlinkDialog(
    targetPath: String,
    defaultDestDir: String,
    onResult: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val scope = rememberCoroutineScope()
    val srcFile = remember(targetPath) { File(targetPath) }
    var linkName by remember(targetPath) { mutableStateOf("${srcFile.name}.link") }
    var destDir by remember(defaultDestDir) { mutableStateOf(defaultDestDir) }
    var busy by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = extras.surfaceElevated,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .border(0.8.dp, extras.border, RoundedCornerShape(4.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Link, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(20.dp))
                    Text("Create Symbolic Link", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = extras.textPrimary)
                }
                Text(
                    text = "Target: $targetPath",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.5.sp,
                    color = extras.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                OutlinedTextField(
                    value = linkName,
                    onValueChange = { linkName = it },
                    label = { Text("Link name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = destDir,
                    onValueChange = { destDir = it },
                    label = { Text("Create in folder") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Cancel") }
                    Button(
                        enabled = !busy && linkName.isNotBlank() && destDir.isNotBlank(),
                        onClick = {
                            busy = true
                            val outPath = File(destDir.trim(), linkName.trim()).absolutePath
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    FileAttributesEngine.createSymlink(targetPath, outPath)
                                }
                                busy = false
                                onResult(res.message, res.success)
                                if (res.success) onDismiss()
                            }
                        },
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("create_symlink_btn")
                    ) {
                        Text(if (busy) "Creating..." else "Create", color = extras.background, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Full MT Manager-grade Properties Dialog: metadata, recursive folder stats,
 * POSIX permissions + symlink target, and MD5 / SHA-1 / SHA-256 / CRC32 checksums.
 */
@Composable
fun TkPropertiesDialog(
    targetPath: String,
    onOpenPermissions: (String) -> Unit,
    onStatusNotice: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    var props by remember { mutableStateOf<FileAttributesEngine.FileProperties?>(null) }
    var digest by remember { mutableStateOf<FileAttributesEngine.FullChecksumDigest?>(null) }
    var computingHash by remember { mutableStateOf(false) }

    LaunchedEffect(targetPath) {
        val loaded = withContext(Dispatchers.IO) { FileAttributesEngine.inspect(targetPath, true) }
        props = loaded
        if (!loaded.isDirectory && loaded.exists) {
            computingHash = true
            digest = withContext(Dispatchers.IO) { FileAttributesEngine.computeChecksums(targetPath) }
            computingHash = false
        }
    }

    val numFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = extras.surfaceElevated,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 620.dp)
                .border(0.8.dp, extras.border, RoundedCornerShape(4.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                val p = props
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (p?.isDirectory == true) {
                        MtFolderIcon(color = extras.primaryGlow, sizeDp = 34.dp, folderName = p.name)
                    } else {
                        MtFileTypeBadge(fileName = File(targetPath).name, sizeDp = 34.dp)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(p?.name ?: File(targetPath).name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = extras.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(p?.mimeHint ?: "Inspecting...", fontSize = 11.sp, color = extras.primaryGlow)
                    }
                }
                HorizontalDivider(color = extras.border, modifier = Modifier.padding(vertical = 10.dp))

                if (p == null) {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = extras.primaryGlow, modifier = Modifier.size(28.dp))
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PropRow("Path", p.path, onCopy = { copyText(context, "Path", p.path); onStatusNotice("Path copied") })
                        if (p.isSymlink && p.symlinkTarget.isNotEmpty()) {
                            PropRow("Link →", p.symlinkTarget, onCopy = { copyText(context, "Target", p.symlinkTarget); onStatusNotice("Symlink target copied") })
                        }
                        PropRow(
                            "Size",
                            if (p.isDirectory) {
                                "${ApkIconLoader.formatMtSize(p.folderRecursiveBytes)} (${numFmt.format(p.folderRecursiveBytes)} B)"
                            } else {
                                "${ApkIconLoader.formatMtSize(p.sizeBytes)} (${numFmt.format(p.sizeBytes)} B)"
                            }
                        )
                        if (p.isDirectory) {
                            PropRow("Contains", "${p.folderFilesCount} file(s), ${p.folderDirsCount} folder(s)")
                        }
                        PropRow("Modified", ApkIconLoader.formatMtDate(p.lastModified))
                        PropRow(
                            "Permissions",
                            "${p.rwxString}  (${p.modeString})",
                            onCopy = { copyText(context, "Mode", p.modeString); onStatusNotice("Permission code copied") }
                        )
                        if (p.uid >= 0) {
                            PropRow("Owner / Group", "UID ${p.uid}  /  GID ${p.gid}")
                        }
                        if (!p.isDirectory) {
                            HorizontalDivider(color = extras.border.copy(alpha = 0.6f), modifier = Modifier.padding(vertical = 4.dp))
                            Text("CHECKSUMS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = extras.primaryGlow, letterSpacing = 0.8.sp)
                            if (computingHash) {
                                Text("Computing MD5 / SHA-1 / SHA-256 / CRC32...", fontSize = 11.sp, color = extras.textMuted)
                            } else digest?.let { d ->
                                if (d.error != null) {
                                    Text("Hash unavailable: ${d.error}", fontSize = 11.sp, color = extras.warningGlow)
                                } else {
                                    PropRow("CRC32", d.crc32, mono = true) { copyText(context, "CRC32", d.crc32); onStatusNotice("CRC32 copied") }
                                    PropRow("MD5", d.md5, mono = true) { copyText(context, "MD5", d.md5); onStatusNotice("MD5 copied") }
                                    PropRow("SHA-1", d.sha1, mono = true) { copyText(context, "SHA-1", d.sha1); onStatusNotice("SHA-1 copied") }
                                    PropRow("SHA-256", d.sha256, mono = true) { copyText(context, "SHA-256", d.sha256); onStatusNotice("SHA-256 copied") }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenPermissions(targetPath)
                        },
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Permissions", fontSize = 12.sp)
                    }
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Close", color = extras.background, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PropRow(
    label: String,
    value: String,
    mono: Boolean = false,
    onCopy: (() -> Unit)? = null
) {
    val extras = LocalNeonExtras.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(extras.background, RoundedCornerShape(4.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = extras.textMuted)
            Text(
                text = value,
                fontFamily = if (mono) JetBrainsMonoFontFamily else null,
                fontSize = if (mono) 10.5.sp else 12.sp,
                color = extras.textPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onCopy != null) {
            IconButton(onClick = onCopy) {
                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy $label", tint = extras.primaryGlow, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/**
 * Full MT Manager-style Storage Analyzer Modal for TK Manager:
 *   Overview (category chart) | Largest Files/Folders | Duplicate Finder | Empty Folders Cleaner
 */
@Composable
fun TkStorageAnalyzerModal(
    rootPath: String,
    onLocatePath: (String) -> Unit,
    onStatusNotice: (String) -> Unit,
    onRefreshPanes: () -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val scope = rememberCoroutineScope()
    val cancelFlag = remember { AtomicBoolean(false) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var report by remember { mutableStateOf<StorageAnalyzerEngine.AnalysisReport?>(null) }
    var scanning by remember { mutableStateOf(true) }
    var refreshTick by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        onDispose { cancelFlag.set(true) }
    }

    LaunchedEffect(rootPath, refreshTick) {
        cancelFlag.set(false)
        scanning = true
        report = withContext(Dispatchers.IO) { StorageAnalyzerEngine.analyze(rootPath, cancelFlag) }
        scanning = false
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
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.textPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Storage Analyzer", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = extras.textPrimary)
                        Text(rootPath, fontSize = 10.5.sp, color = extras.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { refreshTick++ }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Rescan", tint = extras.primaryGlow)
                    }
                }
                HorizontalDivider(color = extras.border)

                NeonSegmentBar(
                    items = listOf("OVERVIEW", "LARGEST", "DUPES", "EMPTY"),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )

                val data = report
                if (scanning || data == null) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = extras.primaryGlow)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Scanning files & computing sizes...", fontSize = 13.sp, color = extras.textPrimary)
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(onClick = { cancelFlag.set(true) }) {
                            Text("Stop scan", color = extras.warningGlow)
                        }
                    }
                } else {
                    when (selectedTab) {
                        0 -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(extras.surface, RoundedCornerShape(4.dp))
                                            .border(0.6.dp, extras.border, RoundedCornerShape(4.dp))
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        StatBox("Total Size", ApkIconLoader.formatMtSize(data.totalBytes), extras.primaryGlow)
                                        StatBox("Files", "${data.totalFiles}", extras.textPrimary)
                                        StatBox("Folders", "${data.totalFolders}", extras.textPrimary)
                                        StatBox("Waste", ApkIconLoader.formatMtSize(data.totalDuplicateWasteBytes()), extras.warningGlow)
                                    }
                                    if (data.truncated) {
                                        Text("Scan capped at 30,000 items for speed.", fontSize = 10.5.sp, color = extras.warningGlow, modifier = Modifier.padding(top = 4.dp))
                                    }
                                }
                                items(data.categories) { cat ->
                                    val frac = if (data.totalBytes > 0L) (cat.bytes.toFloat() / data.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                                    val pct = (frac * 100f).toInt()
                                    val barColor = Color(cat.colorHex.toInt())
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(extras.surface, RoundedCornerShape(4.dp))
                                            .border(0.6.dp, extras.border, RoundedCornerShape(4.dp))
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${cat.label} (${cat.count})", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                                            Text("${ApkIconLoader.formatMtSize(cat.bytes)}  •  $pct%", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = extras.textMuted)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(7.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(extras.background)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(frac.coerceAtLeast(0.02f))
                                                    .height(7.dp)
                                                    .background(barColor, RoundedCornerShape(4.dp))
                                            )
                                        }
                                    }
                                }
                                item { Spacer(modifier = Modifier.height(12.dp)) }
                            }
                        }
                        1 -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                item {
                                    Text("LARGEST FOLDERS", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = extras.primaryGlow)
                                }
                                items(data.largestFolders, key = { "lf_${it.path}" }) { item ->
                                    AnalyzerItemRow(item) {
                                        onLocatePath(item.path)
                                        onDismiss()
                                    }
                                }
                                item {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("LARGEST FILES", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = extras.primaryGlow)
                                }
                                items(data.largestFiles, key = { "f_${it.path}" }) { item ->
                                    AnalyzerItemRow(item) {
                                        onLocatePath(item.path)
                                        onDismiss()
                                    }
                                }
                                item { Spacer(modifier = Modifier.height(12.dp)) }
                            }
                        }
                        2 -> {
                            if (data.duplicateGroups.isEmpty()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("No duplicate files found.", color = extras.textMuted, fontSize = 13.sp)
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(data.duplicateGroups, key = { "${it.sha256Short}_${it.fileSize}" }) { grp ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(extras.surface, RoundedCornerShape(4.dp))
                                                .border(0.6.dp, extras.border, RoundedCornerShape(4.dp))
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(
                                                    "${grp.paths.size} copies • ${ApkIconLoader.formatMtSize(grp.fileSize)} each",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = extras.warningGlow
                                                )
                                                Text(grp.sha256Short, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = extras.textMuted)
                                            }
                                            grp.paths.forEachIndexed { idx, p ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            onLocatePath(p)
                                                            onDismiss()
                                                        }
                                                        .padding(vertical = 3.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = p,
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontSize = 10.5.sp,
                                                        color = if (idx == 0) extras.successGlow else extras.textPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    if (idx > 0) {
                                                        IconButton(onClick = {
                                                            val ok = File(p).delete()
                                                            onStatusNotice(if (ok) "Deleted duplicate: ${File(p).name}" else "Delete failed")
                                                            onRefreshPanes()
                                                            refreshTick++
                                                        }) {
                                                            Icon(Icons.Filled.Delete, contentDescription = "Delete duplicate", tint = extras.warningGlow, modifier = Modifier.size(18.dp))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    item { Spacer(modifier = Modifier.height(12.dp)) }
                                }
                            }
                        }
                        else -> {
                            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (data.emptyFolders.isEmpty()) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text("No empty folders found.", color = extras.textMuted, fontSize = 13.sp)
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                val removed = withContext(Dispatchers.IO) {
                                                    StorageAnalyzerEngine.deleteEmptyFolders(data.emptyFolders)
                                                }
                                                onStatusNotice("Removed $removed empty folder(s)")
                                                onRefreshPanes()
                                                refreshTick++
                                            }
                                        },
                                        shape = RoundedCornerShape(4.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = extras.warningGlow),
                                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("clean_empty_folders_btn")
                                    ) {
                                        Icon(Icons.Filled.CleaningServices, contentDescription = null, tint = extras.background, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Clean ${data.emptyFolders.size} Empty Folder(s)", color = extras.background, fontWeight = FontWeight.Bold)
                                    }
                                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        items(data.emptyFolders, key = { it }) { folder ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(extras.surface, RoundedCornerShape(4.dp))
                                                    .clickable {
                                                        onLocatePath(folder)
                                                        onDismiss()
                                                    }
                                                    .padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(Icons.Filled.Folder, contentDescription = null, tint = extras.textMuted, modifier = Modifier.size(18.dp))
                                                Text(folder, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = extras.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
    }
}

@Composable
private fun StatBox(label: String, value: String, valueColor: Color) {
    val extras = LocalNeonExtras.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontFamily = JetBrainsMonoFontFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = valueColor)
        Text(label, fontSize = 10.sp, color = extras.textMuted)
    }
}

@Composable
private fun AnalyzerItemRow(item: StorageAnalyzerEngine.SizedItem, onClick: () -> Unit) {
    val extras = LocalNeonExtras.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(extras.surface, RoundedCornerShape(4.dp))
            .border(0.6.dp, extras.border, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (item.isDirectory) {
            MtFolderIcon(color = extras.primaryGlow, sizeDp = 28.dp, folderName = item.name)
        } else {
            MtFileTypeBadge(fileName = item.name, sizeDp = 28.dp)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(item.name, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.hint, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp, color = extras.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(ApkIconLoader.formatMtSize(item.sizeBytes), fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = extras.primaryGlow)
    }
}

/**
 * TK Manager Layout, Sizing & Display Customization Modal with live preview row.
 */
@Composable
fun TkCustomizeLayoutModal(
    prefs: AppPreferences,
    onUpdatePrefs: ((AppPreferences) -> AppPreferences) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val baseIcon = when (prefs.tkRowDensity) {
        TkRowDensity.COMPACT -> 28f
        TkRowDensity.STANDARD -> 34f
        TkRowDensity.COMFORTABLE -> 40f
    }
    val baseTitle = when (prefs.tkRowDensity) {
        TkRowDensity.COMPACT -> 11.8f
        TkRowDensity.STANDARD -> 13f
        TkRowDensity.COMFORTABLE -> 14.5f
    }
    val baseMeta = when (prefs.tkRowDensity) {
        TkRowDensity.COMPACT -> 9.2f
        TkRowDensity.STANDARD -> 10f
        TkRowDensity.COMFORTABLE -> 11f
    }
    val baseVPad = when (prefs.tkRowDensity) {
        TkRowDensity.COMPACT -> 4.dp
        TkRowDensity.STANDARD -> 6.dp
        TkRowDensity.COMFORTABLE -> 8.dp
    }
    val previewIconDp = (baseIcon * prefs.tkIconScale).coerceIn(22f, 52f).dp
    val previewTitleSp = (baseTitle * prefs.tkFontScale).coerceIn(10f, 18f).sp
    val previewMetaSp = (baseMeta * prefs.tkFontScale).coerceIn(8.5f, 14f).sp

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = extras.surfaceElevated,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 640.dp)
                .border(0.8.dp, extras.border, RoundedCornerShape(4.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Customize TK Manager", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = extras.textPrimary)

                // Live Preview Row
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(extras.background, RoundedCornerShape(4.dp))
                        .border(0.7.dp, extras.primaryGlow.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = baseVPad)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MtFileTypeBadge(fileName = "classes.dex", sizeDp = previewIconDp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("classes.dex", fontSize = previewTitleSp, color = extras.textPrimary, maxLines = 1)
                            val meta = buildString {
                                if (prefs.tkShowFileDate) append("24-12-26 14:20")
                                if (prefs.tkShowFileSize) {
                                    if (isNotEmpty()) append("  ")
                                    append("4.28M")
                                }
                                if (prefs.tkShowPermissionBadge) {
                                    if (isNotEmpty()) append("  ")
                                    append("-rw-r--r--")
                                }
                            }
                            if (meta.isNotEmpty()) {
                                Text(meta, fontSize = previewMetaSp, color = extras.textMuted, maxLines = 1)
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Row Size / Density", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = extras.primaryGlow)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TkRowDensity.entries.forEach { d ->
                            val active = prefs.tkRowDensity == d
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .height(40.dp)
                                    .background(if (active) extras.primaryGlow.copy(alpha = 0.2f) else extras.background, RoundedCornerShape(4.dp))
                                    .border(0.7.dp, if (active) extras.primaryGlow else extras.border, RoundedCornerShape(4.dp))
                                    .clickable { onUpdatePrefs { it.copy(tkRowDensity = d) } },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(d.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (active) extras.primaryGlow else extras.textPrimary)
                            }
                        }
                    }

                    Text("Icon Size: ${(prefs.tkIconScale * 100).toInt()}%", fontSize = 12.sp, color = extras.textPrimary)
                    Slider(
                        value = prefs.tkIconScale,
                        onValueChange = { v -> onUpdatePrefs { it.copy(tkIconScale = v) } },
                        valueRange = 0.80f..1.30f
                    )

                    Text("Text Size: ${(prefs.tkFontScale * 100).toInt()}%", fontSize = 12.sp, color = extras.textPrimary)
                    Slider(
                        value = prefs.tkFontScale,
                        onValueChange = { v -> onUpdatePrefs { it.copy(tkFontScale = v) } },
                        valueRange = 0.85f..1.25f
                    )

                    Text("Dual-Pane Split Ratio", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = extras.primaryGlow)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("40 / 60" to 0.40f, "50 / 50" to 0.50f, "60 / 40" to 0.60f).forEach { (label, ratio) ->
                            val active = kotlin.math.abs(prefs.dualPaneSplitRatio - ratio) < 0.03f
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .height(40.dp)
                                    .background(if (active) extras.primaryGlow.copy(alpha = 0.2f) else extras.background, RoundedCornerShape(4.dp))
                                    .border(0.7.dp, if (active) extras.primaryGlow else extras.border, RoundedCornerShape(4.dp))
                                    .clickable { onUpdatePrefs { it.copy(dualPaneSplitRatio = ratio) } },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, color = if (active) extras.primaryGlow else extras.textPrimary)
                            }
                        }
                    }

                    HorizontalDivider(color = extras.border.copy(alpha = 0.6f))
                    TkToggleLine("Dual-pane side-by-side mode", prefs.dualPaneEnabled) { v -> onUpdatePrefs { it.copy(dualPaneEnabled = v) } }
                    TkToggleLine("Show bottom quick toolbar", prefs.showBottomQuickBar) { v -> onUpdatePrefs { it.copy(showBottomQuickBar = v) } }
                    TkToggleLine("Show file size in rows", prefs.tkShowFileSize) { v -> onUpdatePrefs { it.copy(tkShowFileSize = v) } }
                    TkToggleLine("Show modified date in rows", prefs.tkShowFileDate) { v -> onUpdatePrefs { it.copy(tkShowFileDate = v) } }
                    TkToggleLine("Show disk usage in header", prefs.tkShowHeaderDiskUsage) { v -> onUpdatePrefs { it.copy(tkShowHeaderDiskUsage = v) } }
                    TkToggleLine("Show POSIX permission badge", prefs.tkShowPermissionBadge) { v -> onUpdatePrefs { it.copy(tkShowPermissionBadge = v) } }
                    TkToggleLine("Show hidden files (.*)", prefs.showHiddenFiles) { v -> onUpdatePrefs { it.copy(showHiddenFiles = v) } }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onUpdatePrefs {
                                it.copy(
                                    tkRowDensity = TkRowDensity.STANDARD,
                                    tkIconScale = 1.0f,
                                    tkFontScale = 1.0f,
                                    dualPaneSplitRatio = 0.50f,
                                    tkShowFileSize = true,
                                    tkShowFileDate = true,
                                    tkShowHeaderDiskUsage = true,
                                    tkShowPermissionBadge = false,
                                    showBottomQuickBar = true
                                )
                            }
                        },
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Reset") }
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Done", color = extras.background, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun TkToggleLine(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val extras = LocalNeonExtras.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 12.5.sp, color = extras.textPrimary, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
