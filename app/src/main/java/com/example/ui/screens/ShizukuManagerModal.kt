package com.example.ui.screens

import android.content.pm.PackageManager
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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.core.ShizukuEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.File

@Composable
fun ShizukuManagerModal(
    activeLocalDir: String = "",
    onFilesChanged: () -> Unit = {},
    onNotice: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val extras = LocalNeonExtras.current
    val scope = rememberCoroutineScope()

    var snapshot by remember {
        mutableStateOf(
            ShizukuEngine.Snapshot(
                status = ShizukuEngine.Status.STOPPED,
                isInstalled = false,
                binderAlive = false,
                apiVersion = -1,
                uid = -1
            )
        )
    }
    var protectedDir by remember { mutableStateOf("/storage/emulated/0/Android/data") }
    var dirEntries by remember { mutableStateOf<List<Pair<String, Boolean>>>(emptyList()) }
    var dirError by remember { mutableStateOf<String?>(null) }
    var cmdInput by remember { mutableStateOf("id && uname -r") }
    var cmdOutput by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    val refreshStatus: () -> Unit = {
        scope.launch {
            snapshot = withContext(Dispatchers.IO) { ShizukuEngine.getSnapshot(context) }
        }
    }

    LaunchedEffect(Unit) {
        snapshot = withContext(Dispatchers.IO) { ShizukuEngine.getSnapshot(context) }
    }

    DisposableEffect(Unit) {
        val permListener = Shizuku.OnRequestPermissionResultListener { reqCode, grantResult ->
            if (reqCode == ShizukuEngine.REQUEST_CODE_PERMISSION) {
                refreshStatus()
                onNotice(
                    if (grantResult == PackageManager.PERMISSION_GRANTED) "Shizuku permission granted"
                    else "Shizuku permission denied"
                )
            }
        }
        val binderReceived = Shizuku.OnBinderReceivedListener { refreshStatus() }
        val binderDead = Shizuku.OnBinderDeadListener { refreshStatus() }
        runCatching {
            Shizuku.addRequestPermissionResultListener(permListener)
            Shizuku.addBinderReceivedListener(binderReceived)
            Shizuku.addBinderDeadListener(binderDead)
        }
        onDispose {
            runCatching {
                Shizuku.removeRequestPermissionResultListener(permListener)
                Shizuku.removeBinderReceivedListener(binderReceived)
                Shizuku.removeBinderDeadListener(binderDead)
            }
        }
    }

    val isReady = snapshot.status == ShizukuEngine.Status.READY_SHELL ||
        snapshot.status == ShizukuEngine.Status.READY_ROOT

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
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Shizuku Manager", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                        Text("Binder API v13.1.5 • Non-root privileged access", fontSize = 11.sp, color = extras.textMuted)
                    }
                    IconButton(onClick = refreshStatus, modifier = Modifier.testTag("shizuku_refresh_btn")) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh status", tint = extras.textPrimary)
                    }
                }
                HorizontalDivider(color = extras.border.copy(alpha = 0.5f))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Status card
                    val accent = if (isReady) extras.successGlow else extras.warningGlow
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = extras.surfaceElevated,
                        modifier = Modifier.fillMaxWidth().border(0.8.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    imageVector = if (isReady) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(snapshot.status.title, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = extras.textPrimary)
                            }
                            Text(snapshot.status.detail, fontSize = 12.sp, color = extras.textMuted)
                            if (snapshot.binderAlive) {
                                Text(
                                    "Binder Version: ${snapshot.apiVersion}  •  UID: ${snapshot.uid}",
                                    fontSize = 11.sp,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = extras.primaryGlow
                                )
                            }
                        }
                    }

                    // Action buttons
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (snapshot.status == ShizukuEngine.Status.NO_PERMISSION) {
                            Button(
                                onClick = {
                                    val requested = ShizukuEngine.requestPermission()
                                    if (!requested) onNotice("Could not open Shizuku permission prompt")
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("shizuku_request_perm_btn")
                            ) {
                                Text("Request Permission", color = extras.background, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                        if (snapshot.isInstalled) {
                            OutlinedButton(
                                onClick = {
                                    if (!ShizukuEngine.openShizukuApp(context)) {
                                        onNotice("Could not launch Shizuku app")
                                    }
                                },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("shizuku_open_app_btn")
                            ) {
                                Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Shizuku", fontSize = 12.sp)
                            }
                        }
                    }

                    // Protected directory inspector (explicit user action)
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = extras.surface,
                        modifier = Modifier.fillMaxWidth().border(0.8.dp, extras.border.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Protected Directory Browser (Android/data)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = protectedDir,
                                    onValueChange = { protectedDir = it },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    enabled = isReady && !busy,
                                    onClick = {
                                        busy = true
                                        dirError = null
                                        scope.launch {
                                            val (items, err) = withContext(Dispatchers.IO) {
                                                ShizukuEngine.listProtectedDirectory(protectedDir.trim())
                                            }
                                            busy = false
                                            dirEntries = items
                                            dirError = err
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                                    modifier = Modifier.height(48.dp).testTag("shizuku_list_dir_btn")
                                ) {
                                    Text("LIST", color = extras.background, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                            if (dirError != null) {
                                Text(dirError.orEmpty(), fontSize = 11.5.sp, color = extras.warningGlow)
                            }
                            if (dirEntries.isNotEmpty()) {
                                Text("${dirEntries.size} entries", fontSize = 11.sp, color = extras.textMuted)
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    dirEntries.take(60).forEach { (name, isDir) ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(enabled = isDir) {
                                                    val next = if (protectedDir.endsWith("/")) "$protectedDir$name" else "$protectedDir/$name"
                                                    protectedDir = next
                                                    busy = true
                                                    scope.launch {
                                                        val (items, err) = withContext(Dispatchers.IO) {
                                                            ShizukuEngine.listProtectedDirectory(next)
                                                        }
                                                        busy = false
                                                        dirEntries = items
                                                        dirError = err
                                                    }
                                                }
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (isDir) Icons.Filled.Folder else Icons.Filled.InsertDriveFile,
                                                contentDescription = null,
                                                tint = if (isDir) extras.secondaryGlow else extras.textMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(name, fontSize = 12.5.sp, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                            if (!isDir && activeLocalDir.isNotBlank()) {
                                                IconButton(
                                                    onClick = {
                                                        val remoteFile = if (protectedDir.endsWith("/")) "$protectedDir$name" else "$protectedDir/$name"
                                                        val dest = File(activeLocalDir, name)
                                                        scope.launch {
                                                            val r = withContext(Dispatchers.IO) {
                                                                ShizukuEngine.pullProtectedFile(remoteFile, dest)
                                                            }
                                                            onNotice(if (r.success) "Pulled $name → ${File(activeLocalDir).name}/" else r.error.ifBlank { "Pull failed" })
                                                            if (r.success) onFilesChanged()
                                                        }
                                                    }
                                                ) {
                                                    Icon(Icons.Filled.Download, contentDescription = "Pull to active pane", tint = extras.primaryGlow, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Privileged shell runner (explicit user action)
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = extras.surface,
                        modifier = Modifier.fillMaxWidth().border(0.8.dp, extras.border.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Terminal, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(18.dp))
                                Text("Shizuku Shell Command", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                            }
                            OutlinedTextField(
                                value = cmdInput,
                                onValueChange = { cmdInput = it },
                                label = { Text("Command (explicit user execution)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                enabled = isReady && !busy && cmdInput.isNotBlank(),
                                onClick = {
                                    busy = true
                                    scope.launch {
                                        val res = withContext(Dispatchers.IO) {
                                            ShizukuEngine.execShellCommand(cmdInput.trim())
                                        }
                                        busy = false
                                        cmdOutput = buildString {
                                            if (res.output.isNotBlank()) append(res.output)
                                            if (res.error.isNotBlank()) {
                                                if (isNotEmpty()) append("\n")
                                                append("[stderr] ").append(res.error)
                                            }
                                            if (isEmpty()) append("(exit ${res.exitCode})")
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("shizuku_exec_btn")
                            ) {
                                Text(if (busy) "Running..." else "Execute via Shizuku", color = extras.background, fontWeight = FontWeight.Bold)
                            }
                            if (cmdOutput.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 180.dp)
                                        .background(extras.background, RoundedCornerShape(4.dp))
                                        .border(0.6.dp, extras.border, RoundedCornerShape(4.dp))
                                        .padding(10.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    Text(cmdOutput, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = extras.textPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
