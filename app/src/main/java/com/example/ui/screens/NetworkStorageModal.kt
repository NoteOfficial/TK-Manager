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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.NetworkStorageEngine
import com.example.ui.components.ApkIconLoader
import com.example.ui.components.Neon3DGlassDialog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun NetworkStorageModal(
    activeLocalDir: String,
    onNotice: (String) -> Unit,
    onFilesChanged: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val extras = LocalNeonExtras.current
    val scope = rememberCoroutineScope()

    var profiles by remember { mutableStateOf<List<NetworkStorageEngine.ConnectionProfile>>(emptyList()) }
    var profilesLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        profiles = withContext(Dispatchers.IO) { NetworkStorageEngine.loadProfiles(context) }
        profilesLoaded = true
    }
    var activeProfile by remember { mutableStateOf<NetworkStorageEngine.ConnectionProfile?>(null) }
    var currentRemotePath by remember { mutableStateOf("/") }
    var remoteEntries by remember { mutableStateOf<List<NetworkStorageEngine.RemoteEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var editingProfile by remember { mutableStateOf<NetworkStorageEngine.ConnectionProfile?>(null) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showUploadPicker by remember { mutableStateOf(false) }
    var showSshExecDialog by remember { mutableStateOf(false) }

    fun loadRemote(profile: NetworkStorageEngine.ConnectionProfile, path: String) {
        isLoading = true
        errorMsg = null
        scope.launch {
            val res = withContext(Dispatchers.IO) { NetworkStorageEngine.listDirectory(profile, path) }
            isLoading = false
            if (res.success) {
                currentRemotePath = path.ifBlank { "/" }
                remoteEntries = res.data.orEmpty()
            } else {
                errorMsg = res.message
            }
        }
    }

    LaunchedEffect(activeProfile) {
        activeProfile?.let { loadRemote(it, it.remotePath) }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler {
            if (activeProfile != null) {
                activeProfile = null
                remoteEntries = emptyList()
                errorMsg = null
            } else onDismiss()
        }
        Surface(color = extras.background, modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(extras.surface)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        if (activeProfile != null) {
                            activeProfile = null
                            remoteEntries = emptyList()
                            errorMsg = null
                        } else onDismiss()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.textPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            activeProfile?.name ?: "Network Storage",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = extras.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            activeProfile?.let { "${it.protocol.label} • $currentRemotePath" }
                                ?: "SFTP / SSH • SMB • WebDAV (HTTPS) • FTP",
                            fontSize = 11.sp,
                            color = extras.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val curProf = activeProfile
                    if (curProf != null) {
                        if (curProf.protocol == NetworkStorageEngine.Protocol.SFTP) {
                            IconButton(onClick = { showSshExecDialog = true }) {
                                Icon(Icons.Filled.Terminal, contentDescription = "SSH Command", tint = extras.primaryGlow)
                            }
                        }
                        IconButton(onClick = { showUploadPicker = true }) {
                            Icon(Icons.Filled.Upload, contentDescription = "Upload from active pane", tint = extras.primaryGlow)
                        }
                        IconButton(onClick = { loadRemote(curProf, currentRemotePath) }) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = extras.textPrimary)
                        }
                    } else {
                        IconButton(
                            onClick = {
                                editingProfile = null
                                showProfileDialog = true
                            },
                            modifier = Modifier.testTag("add_network_connection_btn")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add Connection", tint = extras.primaryGlow)
                        }
                    }
                }
                HorizontalDivider(color = extras.border.copy(alpha = 0.5f))

                if (activeProfile == null) {
                    if (!profilesLoaded) {
                        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = extras.primaryGlow)
                        }
                    } else if (profiles.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Filled.Cloud, contentDescription = null, tint = extras.textMuted, modifier = Modifier.size(44.dp))
                                Text("No saved remote connections", fontSize = 14.sp, color = extras.textPrimary, fontWeight = FontWeight.Medium)
                                Text(
                                    "Add a real SFTP/SSH, WebDAV (HTTPS), FTP, or SMB (NAS) server to browse, download, and upload files directly.",
                                    fontSize = 12.sp,
                                    color = extras.textMuted
                                )
                                Button(
                                    onClick = { editingProfile = null; showProfileDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Add Connection", color = extras.background, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            items(profiles, key = { it.id }) { prof ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { activeProfile = prof }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Cloud, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(26.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(prof.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                                        Text(
                                            "${prof.protocol.label} • ${prof.username}@${prof.host}:${prof.port}",
                                            fontSize = 11.sp,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = extras.textMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { editingProfile = prof; showProfileDialog = true }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = extras.textMuted, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = {
                                        val updated = profiles.filterNot { it.id == prof.id }
                                        profiles = updated
                                        scope.launch(Dispatchers.IO) {
                                            NetworkStorageEngine.saveProfiles(context, updated)
                                        }
                                        onNotice("Removed ${prof.name}")
                                    }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = extras.warningGlow, modifier = Modifier.size(18.dp))
                                    }
                                }
                                HorizontalDivider(color = extras.border.copy(alpha = 0.25f))
                            }
                        }
                    }
                } else {
                    val prof = activeProfile!!
                    if (currentRemotePath != "/") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val trimmed = currentRemotePath.trimEnd('/')
                                    val parent = trimmed.substringBeforeLast('/', "").ifEmpty { "/" }
                                    loadRemote(prof, parent)
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = "Parent", tint = extras.primaryGlow, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("..", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = extras.primaryGlow)
                        }
                        HorizontalDivider(color = extras.border.copy(alpha = 0.25f))
                    }
                    when {
                        isLoading -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = extras.primaryGlow)
                            }
                        }
                        errorMsg != null -> {
                            Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(errorMsg.orEmpty(), fontSize = 13.sp, color = extras.warningGlow)
                                    OutlinedButton(onClick = { loadRemote(prof, currentRemotePath) }, modifier = Modifier.height(48.dp)) {
                                        Text("Retry")
                                    }
                                }
                            }
                        }
                        remoteEntries.isEmpty() -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Empty remote directory", fontSize = 13.sp, color = extras.textMuted)
                            }
                        }
                        else -> {
                            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                items(remoteEntries, key = { it.fullPath }) { entry ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                if (entry.isDirectory) loadRemote(prof, entry.fullPath)
                                            }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (entry.isDirectory) Icons.Filled.Folder else Icons.Filled.InsertDriveFile,
                                            contentDescription = null,
                                            tint = if (entry.isDirectory) extras.secondaryGlow else extras.textMuted,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(entry.name, fontSize = 13.5.sp, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                if (entry.isDirectory) "Directory" else ApkIconLoader.formatMtSize(entry.sizeBytes),
                                                fontSize = 11.sp,
                                                color = extras.textMuted
                                            )
                                        }
                                        if (!entry.isDirectory) {
                                            IconButton(onClick = {
                                                scope.launch {
                                                    val dest = File(activeLocalDir, entry.name)
                                                    val r = withContext(Dispatchers.IO) {
                                                        NetworkStorageEngine.downloadFile(prof, entry.fullPath, dest)
                                                    }
                                                    onNotice(r.message)
                                                    if (r.success) onFilesChanged()
                                                }
                                            }) {
                                                Icon(Icons.Filled.Download, contentDescription = "Download", tint = extras.primaryGlow, modifier = Modifier.size(20.dp))
                                            }
                                        }
                                        IconButton(onClick = {
                                            scope.launch {
                                                val r = withContext(Dispatchers.IO) {
                                                    NetworkStorageEngine.deleteEntry(prof, entry)
                                                }
                                                onNotice(r.message)
                                                if (r.success) loadRemote(prof, currentRemotePath)
                                            }
                                        }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = extras.warningGlow, modifier = Modifier.size(19.dp))
                                        }
                                    }
                                    HorizontalDivider(color = extras.border.copy(alpha = 0.2f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProfileDialog) {
        NetworkProfileEditorDialog(
            existing = editingProfile,
            onSave = { prof ->
                val updated = profiles.filterNot { it.id == prof.id } + prof
                profiles = updated
                scope.launch(Dispatchers.IO) {
                    NetworkStorageEngine.saveProfiles(context, updated)
                }
                showProfileDialog = false
                onNotice("Saved ${prof.name}")
            },
            onDismiss = { showProfileDialog = false }
        )
    }

    if (showUploadPicker && activeProfile != null) {
        val prof = activeProfile!!
        val localFiles by produceState<List<File>>(initialValue = emptyList(), key1 = activeLocalDir) {
            value = withContext(Dispatchers.IO) {
                (File(activeLocalDir).listFiles() ?: emptyArray())
                    .filter { it.isFile }
                    .sortedBy { it.name.lowercase() }
            }
        }
        Neon3DGlassDialog(
            title = "Upload to ${prof.name}",
            subtitle = "From: ${File(activeLocalDir).name}/ → $currentRemotePath",
            onDismiss = { showUploadPicker = false }
        ) {
            if (localFiles.isEmpty()) {
                Text("No files in active local folder.", fontSize = 13.sp, color = extras.textMuted)
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)) {
                    items(localFiles, key = { it.absolutePath }) { f ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showUploadPicker = false
                                    scope.launch {
                                        val r = withContext(Dispatchers.IO) {
                                            NetworkStorageEngine.uploadFile(prof, f, currentRemotePath)
                                        }
                                        onNotice(r.message)
                                        if (r.success) loadRemote(prof, currentRemotePath)
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.InsertDriveFile, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(f.name, fontSize = 13.sp, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(ApkIconLoader.formatMtSize(f.length()), fontSize = 10.5.sp, color = extras.textMuted)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSshExecDialog && activeProfile != null) {
        val prof = activeProfile!!
        var cmd by remember { mutableStateOf("uname -a && ls -la $currentRemotePath") }
        var output by remember { mutableStateOf("") }
        var running by remember { mutableStateOf(false) }
        Neon3DGlassDialog(
            title = "SSH Remote Command",
            subtitle = "${prof.username}@${prof.host}:${prof.port}",
            onDismiss = { showSshExecDialog = false }
        ) {
            OutlinedTextField(
                value = cmd,
                onValueChange = { cmd = it },
                label = { Text("Command") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Button(
                enabled = !running && cmd.isNotBlank(),
                onClick = {
                    running = true
                    scope.launch {
                        val r = withContext(Dispatchers.IO) {
                            NetworkStorageEngine.execSshCommand(prof, cmd)
                        }
                        running = false
                        output = if (r.success) r.data.orEmpty() else r.message
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(if (running) "Running..." else "Execute", color = extras.background, fontWeight = FontWeight.Bold)
            }
            if (output.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = extras.surface,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp).border(0.8.dp, extras.border, RoundedCornerShape(4.dp))
                ) {
                    Text(
                        output,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = extras.textPrimary,
                        modifier = Modifier.padding(10.dp).verticalScroll(rememberScrollState())
                    )
                }
            }
        }
    }
}

@Composable
private fun NetworkProfileEditorDialog(
    existing: NetworkStorageEngine.ConnectionProfile?,
    onSave: (NetworkStorageEngine.ConnectionProfile) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    var protocol by remember { mutableStateOf(existing?.protocol ?: NetworkStorageEngine.Protocol.SFTP) }
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var host by remember { mutableStateOf(existing?.host.orEmpty()) }
    var port by remember { mutableStateOf((existing?.port ?: protocol.defaultPort).toString()) }
    var username by remember { mutableStateOf(existing?.username.orEmpty()) }
    var password by remember { mutableStateOf(existing?.password.orEmpty()) }
    var remotePath by remember { mutableStateOf(existing?.remotePath ?: "/") }

    Neon3DGlassDialog(
        title = if (existing == null) "New Connection" else "Edit Connection",
        subtitle = protocol.label,
        onDismiss = onDismiss
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NetworkStorageEngine.Protocol.entries.forEach { proto ->
                    val sel = protocol == proto
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (sel) extras.primaryGlow else extras.surface,
                        modifier = Modifier.minimumInteractiveComponentSize().clickable {
                            protocol = proto
                            if (existing == null) port = proto.defaultPort.toString()
                        }
                    ) {
                        Text(
                            proto.label,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (sel) extras.background else extras.textPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = host,
                onValueChange = { host = it },
                label = {
                    Text(
                        when (protocol) {
                            NetworkStorageEngine.Protocol.WEBDAV -> "HTTPS URL or Host"
                            NetworkStorageEngine.Protocol.SMB -> "Server/Share (e.g. 192.168.1.5/share)"
                            else -> "Host / IP"
                        }
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = port, onValueChange = { port = it.filter(Char::isDigit) }, label = { Text("Port") }, singleLine = true, modifier = Modifier.weight(0.35f))
                OutlinedTextField(value = remotePath, onValueChange = { remotePath = it }, label = { Text("Remote Path") }, singleLine = true, modifier = Modifier.weight(0.65f))
            }
            OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (protocol == NetworkStorageEngine.Protocol.WEBDAV) {
                Text("Tip: Android cleartext HTTP is blocked by security policy; use HTTPS WebDAV URLs.", fontSize = 10.5.sp, color = extras.textMuted)
            } else if (protocol == NetworkStorageEngine.Protocol.SMB) {
                Text("Tip: Use server/share format (defaults to share 'shared' if omitted). Port 445.", fontSize = 10.5.sp, color = extras.textMuted)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(48.dp)) { Text("Cancel") }
                Button(
                    enabled = host.isNotBlank(),
                    onClick = {
                        onSave(
                            NetworkStorageEngine.ConnectionProfile(
                                id = existing?.id ?: java.util.UUID.randomUUID().toString(),
                                name = name.ifBlank { host.trim() },
                                protocol = protocol,
                                host = host.trim(),
                                port = port.toIntOrNull() ?: protocol.defaultPort,
                                username = username.trim(),
                                password = password,
                                remotePath = remotePath.ifBlank { "/" }
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("Save", color = extras.background, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
