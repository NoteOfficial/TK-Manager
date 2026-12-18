package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Launch
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.WorkspaceStorageEngine
import com.example.service.ActivityRecordTracker
import com.example.service.ApkSplitAccessibilityService
import com.example.ui.components.Neon3DCard
import com.example.ui.components.NeonSegmentBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import com.example.ui.theme.TaskVisualState
import com.example.viewmodel.ExtendedAppDetail
import com.example.viewmodel.InstalledAppItem
import com.example.viewmodel.TkSidebarTool
import com.example.viewmodel.TkToolsState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TkDrawerSheetContent(
    customWorkspaceDir: String,
    openBufferCount: Int,
    onNavigateRoot: () -> Unit,
    onNavigateStorage: () -> Unit,
    onOpenTool: (TkSidebarTool) -> Unit,
    onRestoreTextEditor: () -> Unit,
    onCloseDrawer: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    val storageStats = remember(customWorkspaceDir) {
        runCatching {
            val ext = Environment.getExternalStorageDirectory() ?: WorkspaceStorageEngine.resolveWorkspaceRoot(customWorkspaceDir)
            val sf = StatFs(ext.absolutePath)
            val total = sf.totalBytes.coerceAtLeast(1L)
            val free = sf.availableBytes.coerceAtLeast(0L)
            val used = (total - free).coerceAtLeast(0L)
            Triple(used, total, used.toFloat() / total.toFloat())
        }.getOrDefault(Triple(0L, 1L, 0f))
    }

    Surface(
        color = extras.surface,
        modifier = Modifier
            .fillMaxHeight()
            .width(300.dp)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Text("TK Manager", style = MaterialTheme.typography.titleLarge, color = extras.primaryGlow)
                Text("Workspace & Tools", style = MaterialTheme.typography.bodySmall, color = extras.textMuted)
                HorizontalDivider(color = extras.border, modifier = Modifier.padding(vertical = 8.dp))
                Text("LOCAL", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = extras.secondaryGlow)
            }

            item {
                DrawerActionRow(Icons.Filled.Folder, "Root Directory", "/") {
                    onNavigateRoot()
                    onCloseDrawer()
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(extras.surfaceElevated)
                        .clickable {
                            onNavigateStorage()
                            onCloseDrawer()
                        }
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Storage, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Storage Directory", fontWeight = FontWeight.SemiBold, color = extras.textPrimary, fontSize = 13.5.sp)
                            Text(
                                "${Formatter.formatShortFileSize(context, storageStats.first)} / ${Formatter.formatShortFileSize(context, storageStats.second)}",
                                fontSize = 11.sp,
                                color = extras.textMuted
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { storageStats.third.coerceIn(0f, 1f) },
                        color = extras.primaryGlow,
                        trackColor = extras.background,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }

            item {
                HorizontalDivider(color = extras.border, modifier = Modifier.padding(vertical = 6.dp))
                Text("TOOLS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = extras.secondaryGlow)
            }

            item {
                DrawerActionRow(Icons.Filled.Extension, "Plugin Manager", "injectionSchemes/ & keys/") {
                    onOpenTool(TkSidebarTool.PLUGIN_MANAGER)
                    onCloseDrawer()
                }
            }
            item {
                DrawerActionRow(Icons.Filled.WifiTethering, "Remote Management", "LAN HTTP File Server") {
                    onOpenTool(TkSidebarTool.REMOTE_MANAGEMENT)
                    onCloseDrawer()
                }
            }
            item {
                DrawerActionRow(Icons.Filled.Colorize, "Screen Color Picker", "RGB / HSV / Hex sampler") {
                    onOpenTool(TkSidebarTool.SCREEN_COLOR_PICKER)
                    onCloseDrawer()
                }
            }
            item {
                DrawerActionRow(Icons.Filled.Android, "Extract APK", "User & System App Inspector") {
                    onOpenTool(TkSidebarTool.EXTRACT_APK)
                    onCloseDrawer()
                }
            }
            item {
                DrawerActionRow(
                    Icons.Filled.EditNote,
                    "Text Editor",
                    if (openBufferCount > 0) "$openBufferCount open buffer(s) — Tap to resume" else "Multi-file buffer editor"
                ) {
                    onRestoreTextEditor()
                    onCloseDrawer()
                }
            }
            item {
                DrawerActionRow(Icons.Filled.TrackChanges, "Activity Record", "Current Activity Extra") {
                    onOpenTool(TkSidebarTool.ACTIVITY_RECORD)
                    onCloseDrawer()
                }
            }
            item {
                DrawerActionRow(Icons.Filled.Search, "Smali Instructions", "Dalvik opcode lookup") {
                    onOpenTool(TkSidebarTool.SMALI_INSTRUCTIONS)
                    onCloseDrawer()
                }
            }
        }
    }
}

@Composable
private fun DrawerActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val extras = LocalNeonExtras.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = title, tint = extras.primaryGlow, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
            Text(subtitle, fontSize = 11.sp, color = extras.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun TkSidebarToolModal(
    toolsState: TkToolsState,
    installedApps: List<InstalledAppItem>,
    onClose: () -> Unit,
    onCreatePlugin: (String) -> Unit,
    onTogglePlugin: (com.example.viewmodel.PluginSchemeItem) -> Unit,
    onToggleRemoteServer: (Int) -> Unit,
    onInspectAppDetail: (InstalledAppItem) -> Unit,
    onDismissAppDetail: () -> Unit,
    onExtractApp: (InstalledAppItem) -> Unit,
    onRequestOverlayPerm: () -> Unit
) {
    val tool = toolsState.activeSidebarTool
    if (tool == TkSidebarTool.NONE) return
    val extras = LocalNeonExtras.current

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
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(extras.surface)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("tool_modal_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.primaryGlow)
                    }
                    Text(
                        text = when (tool) {
                            TkSidebarTool.PLUGIN_MANAGER -> "Plugin Manager"
                            TkSidebarTool.REMOTE_MANAGEMENT -> "Remote Management"
                            TkSidebarTool.SCREEN_COLOR_PICKER -> "Screen Color Picker"
                            TkSidebarTool.EXTRACT_APK -> "Extract APK"
                            TkSidebarTool.ACTIVITY_RECORD -> "Activity Record (Current Activity Extra)"
                            TkSidebarTool.SMALI_INSTRUCTIONS -> "Smali Instructions Reference"
                            else -> ""
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = extras.textPrimary
                    )
                }
                HorizontalDivider(color = extras.border)

                when (tool) {
                    TkSidebarTool.PLUGIN_MANAGER -> PluginManagerBody(toolsState, onCreatePlugin, onTogglePlugin)
                    TkSidebarTool.REMOTE_MANAGEMENT -> RemoteManagementBody(toolsState, onToggleRemoteServer)
                    TkSidebarTool.SCREEN_COLOR_PICKER -> ScreenColorPickerBody()
                    TkSidebarTool.EXTRACT_APK -> ExtractApkToolBody(installedApps, onInspectAppDetail, onExtractApp)
                    TkSidebarTool.ACTIVITY_RECORD -> ActivityRecordBody(onRequestOverlayPerm)
                    TkSidebarTool.SMALI_INSTRUCTIONS -> SmaliInstructionsBody()
                    else -> {}
                }
            }
        }
    }

    toolsState.appDetailModal?.let { detail ->
        ExtendedAppDetailDialog(
            detail = detail,
            onDismiss = onDismissAppDetail,
            onExtract = {
                installedApps.find { it.packageName == detail.packageName }?.let(onExtractApp)
                onDismissAppDetail()
            }
        )
    }
}

@Composable
private fun PluginManagerBody(
    toolsState: TkToolsState,
    onCreatePlugin: (String) -> Unit,
    onTogglePlugin: (com.example.viewmodel.PluginSchemeItem) -> Unit
) {
    val extras = LocalNeonExtras.current
    var newName by remember { mutableStateOf("") }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Neon3DCard(cornerRadius = 14.dp) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Injection Schemes & Keys", style = MaterialTheme.typography.titleSmall, color = extras.primaryGlow)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            placeholder = { Text("New scheme name...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                onCreatePlugin(newName)
                                newName = ""
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                            modifier = Modifier.height(52.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add", tint = extras.background)
                        }
                    }
                }
            }
        }
        items(toolsState.pluginSchemes, key = { it.path }) { item ->
            Neon3DCard(taskState = if (item.enabled) TaskVisualState.SUCCESS else TaskVisualState.IDLE, cornerRadius = 12.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.name, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                        Text(item.path, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, color = extras.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Switch(checked = item.enabled, onCheckedChange = { onTogglePlugin(item) })
                }
            }
        }
    }
}

@Composable
private fun RemoteManagementBody(
    toolsState: TkToolsState,
    onToggleServer: (Int) -> Unit
) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    val rs = toolsState.remoteServer
    var portStr by remember { mutableStateOf("8080") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Neon3DCard(
            taskState = if (rs.isRunning) TaskVisualState.SUCCESS else TaskVisualState.IDLE,
            cornerRadius = 16.dp
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("LAN HTTP File Server", style = MaterialTheme.typography.titleMedium, color = extras.textPrimary)
                Text(
                    text = if (rs.isRunning) "Open in browser on same Wi-Fi (token protected):\n${rs.url}" else "Serve /storage/emulated/0/TK Managerv0/ over local Wi-Fi with a per-session access token (keystores & recycle bin blocked).",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    color = if (rs.isRunning) extras.successGlow else extras.textMuted
                )
                if (rs.isRunning && rs.url.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Remote URL", rs.url))
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Tokenized LAN URL", tint = extras.primaryGlow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Copy Tokenized URL", color = extras.primaryGlow, fontWeight = FontWeight.SemiBold)
                    }
                }
                OutlinedTextField(
                    value = portStr,
                    onValueChange = { portStr = it.filter { c -> c.isDigit() } },
                    label = { Text("Port (e.g. 8080)") },
                    enabled = !rs.isRunning,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onToggleServer(portStr.toIntOrNull() ?: 8080) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (rs.isRunning) extras.warningGlow else extras.primaryGlow
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = if (rs.isRunning) "Stop Server" else "Start Remote Server",
                        color = extras.background,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text("Requests served: ${rs.requestCount} • ${rs.lastLog}", style = MaterialTheme.typography.bodySmall, color = extras.textMuted)
            }
        }
    }
}

@Composable
private fun ScreenColorPickerBody() {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    var hue by remember { mutableFloatStateOf(190f) }
    var sat by remember { mutableFloatStateOf(1f) }
    var value by remember { mutableFloatStateOf(1f) }
    var alpha by remember { mutableFloatStateOf(1f) }

    val picked = remember(hue, sat, value, alpha) {
        val hsv = floatArrayOf(hue, sat, value)
        val rgb = android.graphics.Color.HSVToColor((alpha * 255).toInt().coerceIn(0, 255), hsv)
        Color(rgb)
    }
    val hex8 = remember(picked) { String.format(Locale.US, "#%08X", picked.toArgb()) }
    val hex6 = remember(picked) { String.format(Locale.US, "#%06X", picked.toArgb() and 0xFFFFFF) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Neon3DCard(cornerRadius = 16.dp) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(picked)
                            .border(2.dp, extras.border, RoundedCornerShape(14.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(hex8, fontFamily = JetBrainsMonoFontFamily, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = extras.textPrimary)
                        Text("RGB: $hex6", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = extras.textMuted)
                    }
                    IconButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Color", hex8))
                    }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Hex", tint = extras.primaryGlow)
                    }
                }

                Text("Hue: ${hue.toInt()}°", style = MaterialTheme.typography.bodySmall, color = extras.textPrimary)
                Slider(value = hue, onValueChange = { hue = it }, valueRange = 0f..360f)

                Text("Saturation: ${(sat * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = extras.textPrimary)
                Slider(value = sat, onValueChange = { sat = it }, valueRange = 0f..1f)

                Text("Value / Brightness: ${(value * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = extras.textPrimary)
                Slider(value = value, onValueChange = { value = it }, valueRange = 0f..1f)

                Text("Alpha: ${(alpha * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = extras.textPrimary)
                Slider(value = alpha, onValueChange = { alpha = it }, valueRange = 0f..1f)
            }
        }
    }
}

@Composable
private fun ExtractApkToolBody(
    installedApps: List<InstalledAppItem>,
    onInspectDetail: (InstalledAppItem) -> Unit,
    onExtractApp: (InstalledAppItem) -> Unit
) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) } // 0=USER APP, 1=SYSTEM APP
    var query by remember { mutableStateOf("") }

    val filtered = remember(installedApps, tab, query) {
        installedApps.filter { app ->
            val matchesTab = if (tab == 0) !app.isSystem else app.isSystem
            matchesTab && (query.isBlank() || app.label.contains(query, true) || app.packageName.contains(query, true))
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NeonSegmentBar(
            items = listOf("USER APP", "SYSTEM APP"),
            selectedIndex = tab,
            onSelect = { tab = it }
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text("Search ${filtered.size} apps...") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered, key = { it.packageName }) { app ->
                Neon3DCard(cornerRadius = 12.dp, onClick = { onInspectDetail(app) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.label, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                            Text(app.packageName, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = extras.textMuted)
                            Text(
                                "v${app.versionName} (${app.versionCode}) • ${Formatter.formatFileSize(context, app.totalSizeBytes)}",
                                fontSize = 11.sp,
                                color = extras.primaryGlow
                            )
                        }
                        IconButton(onClick = { onExtractApp(app) }) {
                            Icon(Icons.Filled.Download, contentDescription = "Extract APK", tint = extras.successGlow)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtendedAppDetailDialog(
    detail: ExtendedAppDetail,
    onDismiss: () -> Unit,
    onExtract: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }
    var moreExpanded by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Neon3DCard(taskState = TaskVisualState.IDLE, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth(0.92f)) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(detail.label, style = MaterialTheme.typography.titleMedium, color = extras.textPrimary)
                        Text(detail.packageName, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, color = extras.primaryGlow)
                    }
                    Box {
                        IconButton(onClick = { moreExpanded = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "MORE", tint = extras.textPrimary)
                        }
                        DropdownMenu(expanded = moreExpanded, onDismissRequest = { moreExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text("Launch") },
                                leadingIcon = { Icon(Icons.Filled.Launch, contentDescription = null) },
                                onClick = {
                                    moreExpanded = false
                                    context.packageManager.getLaunchIntentForPackage(detail.packageName)?.let {
                                        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        runCatching { context.startActivity(it) }
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Details") },
                                onClick = {
                                    moreExpanded = false
                                    val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${detail.packageName}")).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    runCatching { context.startActivity(i) }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Uninstall") },
                                onClick = {
                                    moreExpanded = false
                                    val i = Intent(Intent.ACTION_DELETE, Uri.parse("package:${detail.packageName}")).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    runCatching { context.startActivity(i) }
                                }
                            )
                        }
                    }
                }

                HorizontalDivider(color = extras.border)

                DetailKv("Version Code", "${detail.versionName} (${detail.versionCode})")
                DetailKv("File Size", Formatter.formatFileSize(context, detail.fileSizeBytes))
                DetailKv("Signature", detail.signatureSummary)
                DetailKv("Protection", detail.protectionSummary)
                DetailKv("Target SDK / Min SDK", "${detail.targetSdk} / ${detail.minSdk}")
                DetailKv("Installed", if (detail.isInstalled) "Yes (UID ${detail.uid})" else "No")
                DetailKv("Data Directory", detail.dataDir)
                DetailKv("APK Path", detail.apkPath)
                DetailKv("First Install", fmt.format(Date(detail.firstInstallTimeMs)))
                DetailKv("Last Update", fmt.format(Date(detail.lastUpdateTimeMs)))

                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Close")
                    }
                    Button(
                        onClick = onExtract,
                        colors = ButtonDefaults.buttonColors(containerColor = extras.successGlow),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("EXTRACT APK", color = extras.background, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailKv(label: String, value: String) {
    val extras = LocalNeonExtras.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 11.5.sp, color = extras.textMuted, modifier = Modifier.width(120.dp))
        Text(value, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = extras.textPrimary, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ActivityRecordBody(onRequestOverlayPerm: () -> Unit) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    val trackerState by ActivityRecordTracker.state.collectAsStateWithLifecycle()
    val a11yEnabled = ApkSplitAccessibilityService.isEnabled(context)
    val overlayGranted = Settings.canDrawOverlays(context)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Neon3DCard(cornerRadius = 14.dp) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Current Activity Extra Controls", style = MaterialTheme.typography.titleSmall, color = extras.primaryGlow)
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Floating Window", color = extras.textPrimary)
                            Text(if (overlayGranted) "Overlay permission active" else "Needs SYSTEM_ALERT_WINDOW", fontSize = 11.sp, color = extras.textMuted)
                        }
                        Switch(
                            checked = trackerState.floatingWindowEnabled,
                            onCheckedChange = { enable ->
                                if (!ActivityRecordTracker.toggleFloatingOverlay(context, enable)) {
                                    onRequestOverlayPerm()
                                }
                            }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Hide Notification", color = extras.textPrimary)
                        Switch(checked = trackerState.hideNotification, onCheckedChange = { ActivityRecordTracker.setHideNotification(it) })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Accessibility Service", color = extras.textPrimary)
                            Text(if (a11yEnabled) "Connected & listening" else "Tap toggle to enable in Settings", fontSize = 11.sp, color = if (a11yEnabled) extras.successGlow else extras.textMuted)
                        }
                        Switch(checked = a11yEnabled, onCheckedChange = { ApkSplitAccessibilityService.openAccessibilitySettings(context) })
                    }
                }
            }
        }

        item {
            Neon3DCard(taskState = TaskVisualState.SUCCESS, cornerRadius = 14.dp) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Active Package / Class Info", style = MaterialTheme.typography.titleSmall, color = extras.successGlow)
                    Text("Package: ${trackerState.currentPackage}", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = extras.textPrimary)
                    Text("Class: ${trackerState.currentClass}", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = extras.primaryGlow)
                }
            }
        }

        items(trackerState.history) { entry ->
            Text(entry, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, color = extras.textMuted, modifier = Modifier.padding(horizontal = 4.dp))
        }
    }
}

@Composable
private fun SmaliInstructionsBody() {
    val extras = LocalNeonExtras.current
    var filter by remember { mutableStateOf("") }
    val opcodes = remember {
        listOf(
            Triple("0x12", "const/4 vA, #+B", "Move 4-bit sign-extended constant (-8..7) into vA."),
            Triple("0x14", "const vAA, #+BBBBBBBB", "Move 32-bit literal constant into vAA."),
            Triple("0x1A", "const-string vAA, string@BBBB", "Load string reference into register vAA."),
            Triple("0x0E", "return-void", "Return from a void method."),
            Triple("0x0F", "return vAA", "Return single-word non-object value in vAA."),
            Triple("0x11", "return-object vAA", "Return object reference in vAA."),
            Triple("0x38", "if-eqz vAA, +BBBB", "Branch to offset if vAA == 0."),
            Triple("0x39", "if-nez vAA, +BBBB", "Branch to offset if vAA != 0."),
            Triple("0x22", "new-instance vAA, type@BBBB", "Allocate new object of specified type into vAA."),
            Triple("0x54", "iget-object vA, vB, field@CCCC", "Read object field from instance vB into vA."),
            Triple("0x5B", "iput-object vA, vB, field@CCCC", "Write object vA into instance field on vB."),
            Triple("0x62", "sget-object vAA, field@BBBB", "Read static object field into vAA."),
            Triple("0x6E", "invoke-virtual {vC..vG}, meth@BBBB", "Invoke virtual instance method."),
            Triple("0x70", "invoke-direct {vC..vG}, meth@BBBB", "Invoke constructor or private method."),
            Triple("0x71", "invoke-static {vC..vG}, meth@BBBB", "Invoke static class method.")
        )
    }
    val shown = opcodes.filter {
        filter.isBlank() || it.second.contains(filter, true) || it.third.contains(filter, true)
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = filter,
            onValueChange = { filter = it },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text("Search opcode or syntax...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shown, key = { it.first + it.second }) { (hex, syntax, desc) ->
                Neon3DCard(cornerRadius = 12.dp) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("$hex  •  $syntax", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = extras.primaryGlow)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(desc, style = MaterialTheme.typography.bodySmall, color = extras.textMuted)
                    }
                }
            }
        }
    }
}
