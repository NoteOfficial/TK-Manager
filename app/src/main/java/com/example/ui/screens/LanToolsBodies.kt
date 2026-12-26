package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.example.core.LanQuickTransferEngine
import com.example.core.LanWebServerEngine
import com.example.core.WorkspaceStorageEngine
import com.example.ui.components.Neon3DCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import com.example.ui.theme.TaskVisualState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

@Composable
fun QuickTransferToolBody(
    initialFilePath: String? = null,
    customWorkspaceDir: String = "",
    onStatusNotice: (String) -> Unit = {}
) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember { LanQuickTransferEngine.getInstance() }

    var tick by remember { mutableIntStateOf(0) }
    var targetIp by remember { mutableStateOf("") }
    var targetPort by remember { mutableStateOf(LanQuickTransferEngine.DEFAULT_TRANSFER_PORT.toString()) }
    var targetPin by remember { mutableStateOf(engine.pairPin) }
    var filePathInput by remember(initialFilePath) { mutableStateOf(initialFilePath.orEmpty()) }
    var textInput by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    DisposableEffect(engine) {
        val listener = object : LanQuickTransferEngine.EventListener {
            override fun onStateUpdated() {
                scope.launch(Dispatchers.Main) { tick++ }
            }
            override fun onTextReceived(sender: String, text: String) {
                scope.launch(Dispatchers.Main) {
                    tick++
                    onStatusNotice("Received text from $sender")
                }
            }
            override fun onFileReceived(savedFile: File) {
                scope.launch(Dispatchers.Main) {
                    tick++
                    onStatusNotice("Received ${savedFile.name}")
                }
            }
        }
        engine.addListener(listener)
        onDispose { engine.removeListener(listener) }
    }

    val isRunning = remember(tick) { engine.isRunning }
    val localIp = remember(tick) { LanWebServerEngine.getLocalIpAddress() }
    val activePort = remember(tick) { engine.activePort }
    val myPin = remember(tick) { engine.pairPin }
    val peers = remember(tick) { engine.peers }
    val history = remember(tick) { engine.history }
    val lastText = remember(tick) { engine.lastReceivedText }
    val lastSender = remember(tick) { engine.lastReceivedTextSender }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Neon3DCard(
                taskState = if (isRunning) TaskVisualState.SUCCESS else TaskVisualState.IDLE,
                cornerRadius = 4.dp
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "LAN File Quick Transfer",
                        style = MaterialTheme.typography.titleMedium,
                        color = extras.textPrimary
                    )
                    Text(
                        if (isRunning) {
                            "Listening on $localIp:$activePort • Pairing PIN: $myPin"
                        } else {
                            "Two instances on the same Wi-Fi/LAN can exchange files and text snippets directly."
                        },
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        color = if (isRunning) extras.successGlow else extras.textMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (isRunning) {
                                    engine.stop()
                                } else {
                                    val dir = WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "QuickTransfer")
                                    engine.start(dir)
                                }
                                tick++
                            },
                            shape = RoundedCornerShape(4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRunning) extras.warningGlow else extras.primaryGlow
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("qt_toggle_btn")
                        ) {
                            Text(
                                if (isRunning) "Stop Receiver" else "Start Receiver",
                                color = extras.background,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                engine.regeneratePin()
                                targetPin = engine.pairPin
                                tick++
                            },
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("qt_regen_pin_btn")
                        ) {
                            Text("New PIN", color = extras.primaryGlow)
                        }
                    }
                    if (isRunning) {
                        OutlinedButton(
                            onClick = {
                                engine.broadcastPresenceAsync()
                                Toast.makeText(context, "Broadcast sent on LAN", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Scan LAN peers", tint = extras.primaryGlow, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Announce / Refresh LAN Peers", color = extras.primaryGlow)
                        }
                    }
                }
            }
        }

        if (peers.isNotEmpty()) {
            item {
                Neon3DCard(cornerRadius = 4.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Discovered LAN Peers", style = MaterialTheme.typography.titleSmall, color = extras.primaryGlow)
                        peers.forEach { peer ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(extras.surfaceElevated, RoundedCornerShape(4.dp))
                                    .border(0.6.dp, extras.border, RoundedCornerShape(4.dp))
                                    .clickable {
                                        targetIp = peer.ip
                                        targetPort = peer.port.toString()
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.Devices, contentDescription = peer.name, tint = extras.successGlow, modifier = Modifier.size(20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(peer.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                                    Text("${peer.ip}:${peer.port}", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, color = extras.textMuted)
                                }
                                Text("SELECT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = extras.primaryGlow)
                            }
                        }
                    }
                }
            }
        }

        item {
            Neon3DCard(cornerRadius = 4.dp) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Send File or Text", style = MaterialTheme.typography.titleSmall, color = extras.primaryGlow)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = targetIp,
                            onValueChange = { targetIp = it.trim() },
                            label = { Text("Peer IP") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("qt_peer_ip_input")
                        )
                        OutlinedTextField(
                            value = targetPort,
                            onValueChange = { targetPort = it.filter(Char::isDigit) },
                            label = { Text("Port") },
                            singleLine = true,
                            modifier = Modifier.width(96.dp)
                        )
                    }
                    OutlinedTextField(
                        value = targetPin,
                        onValueChange = { targetPin = it.filter(Char::isDigit).take(8) },
                        label = { Text("Receiver Pairing PIN") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("qt_peer_pin_input")
                    )
                    OutlinedTextField(
                        value = filePathInput,
                        onValueChange = { filePathInput = it },
                        label = { Text("File path to send") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("qt_file_path_input")
                    )
                    Button(
                        onClick = {
                            val file = File(filePathInput.trim())
                            val port = targetPort.toIntOrNull() ?: LanQuickTransferEngine.DEFAULT_TRANSFER_PORT
                            busy = true
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    engine.sendFile(targetIp, port, targetPin, file)
                                }
                                busy = false
                                tick++
                                onStatusNotice(res.message)
                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = !busy && targetIp.isNotBlank() && filePathInput.isNotBlank(),
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("qt_send_file_btn")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = "Send file", tint = extras.background, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (busy) "Sending..." else "Send File to Peer", color = extras.background, fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider(color = extras.border, modifier = Modifier.padding(vertical = 2.dp))
                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        label = { Text("Quick text snippet") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            val port = targetPort.toIntOrNull() ?: LanQuickTransferEngine.DEFAULT_TRANSFER_PORT
                            busy = true
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    engine.sendText(targetIp, port, targetPin, textInput)
                                }
                                busy = false
                                tick++
                                onStatusNotice(res.message)
                                Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = !busy && targetIp.isNotBlank() && textInput.isNotBlank(),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("qt_send_text_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send text", tint = extras.primaryGlow, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Send Text Snippet", color = extras.primaryGlow, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (lastText.isNotBlank()) {
            item {
                Neon3DCard(taskState = TaskVisualState.SUCCESS, cornerRadius = 4.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Text("Last Received Text ($lastSender)", style = MaterialTheme.typography.titleSmall, color = extras.successGlow, modifier = Modifier.weight(1f))
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Quick Transfer", lastText))
                                    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy received text", tint = extras.primaryGlow, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(lastText, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = extras.textPrimary, maxLines = 6, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        item {
            Neon3DCard(cornerRadius = 4.dp) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Transfer History", style = MaterialTheme.typography.titleSmall, color = extras.secondaryGlow, modifier = Modifier.weight(1f))
                        if (history.isNotEmpty()) {
                            TextButton(onClick = { engine.clearHistory(); tick++ }) {
                                Text("Clear", color = extras.warningGlow, fontSize = 11.5.sp)
                            }
                        }
                    }
                    if (history.isEmpty()) {
                        Text("No transfers yet.", fontSize = 11.5.sp, color = extras.textMuted)
                    } else {
                        history.take(30).forEach { log ->
                            Text(
                                "[${log.time}] ${log.direction}/${log.kind}: ${log.summary}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.5.sp,
                                color = if (log.direction == "IN") extras.successGlow else extras.textPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuickTransferTextDialog(
    textToSend: String,
    customWorkspaceDir: String = "",
    onInsertReceivedText: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember { LanQuickTransferEngine.getInstance() }
    var tick by remember { mutableIntStateOf(0) }
    var targetIp by remember { mutableStateOf("") }
    var targetPort by remember { mutableStateOf(LanQuickTransferEngine.DEFAULT_TRANSFER_PORT.toString()) }
    var targetPin by remember { mutableStateOf(engine.pairPin) }
    var statusMsg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    val isRunning = remember(tick) { engine.isRunning }
    val peers = remember(tick) { engine.peers }
    val received = remember(tick) { engine.lastReceivedText }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extras.surface,
        shape = RoundedCornerShape(4.dp),
        title = { Text("Text Quick Transfer (LAN)", color = extras.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (isRunning) "Receiver ON: ${LanWebServerEngine.getLocalIpAddress()}:${engine.activePort} (PIN ${engine.pairPin})"
                    else "Shares settings with Sidebar File Quick Transfer.",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.5.sp,
                    color = if (isRunning) extras.successGlow else extras.textMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (isRunning) engine.stop()
                            else engine.start(WorkspaceStorageEngine.getSubfolder(customWorkspaceDir, "QuickTransfer"))
                            tick++
                        },
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(if (isRunning) "Stop" else "Start Listener", fontSize = 11.5.sp, color = extras.primaryGlow)
                    }
                    if (isRunning) {
                        OutlinedButton(
                            onClick = { engine.broadcastPresenceAsync(); tick++ },
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Scan", fontSize = 11.5.sp, color = extras.primaryGlow)
                        }
                    }
                }
                if (peers.isNotEmpty()) {
                    peers.take(3).forEach { peer ->
                        Text(
                            "• ${peer.name} (${peer.ip}:${peer.port})",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = extras.successGlow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    targetIp = peer.ip
                                    targetPort = peer.port.toString()
                                }
                                .padding(vertical = 4.dp)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = targetIp,
                        onValueChange = { targetIp = it.trim() },
                        label = { Text("Peer IP") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = targetPort,
                        onValueChange = { targetPort = it.filter(Char::isDigit) },
                        label = { Text("Port") },
                        singleLine = true,
                        modifier = Modifier.width(84.dp)
                    )
                }
                OutlinedTextField(
                    value = targetPin,
                    onValueChange = { targetPin = it.filter(Char::isDigit).take(8) },
                    label = { Text("Pairing PIN") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (received.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            onInsertReceivedText(received)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Insert Received (${received.length} chars)", fontSize = 11.5.sp, color = extras.successGlow)
                    }
                }
                if (statusMsg.isNotBlank()) {
                    Text(statusMsg, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, color = extras.primaryGlow)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val port = targetPort.toIntOrNull() ?: LanQuickTransferEngine.DEFAULT_TRANSFER_PORT
                    busy = true
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            engine.sendText(targetIp, port, targetPin, textToSend)
                        }
                        busy = false
                        statusMsg = res.message
                        Toast.makeText(context, res.message, Toast.LENGTH_SHORT).show()
                        tick++
                    }
                },
                enabled = !busy && targetIp.isNotBlank() && textToSend.isNotBlank(),
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow)
            ) {
                Text(if (busy) "Sending..." else "Send (${textToSend.length})", color = extras.background, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = extras.textMuted) }
        }
    )
}

private data class SftpProfile(
    val id: String,
    val label: String,
    val host: String,
    val port: Int,
    val username: String
)

private fun parseSftpProfiles(json: String): List<SftpProfile> {
    if (json.isBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(json)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val host = obj.optString("host").trim()
                if (host.isNotEmpty()) {
                    add(
                        SftpProfile(
                            id = obj.optString("id", "$host-$i"),
                            label = obj.optString("label", host),
                            host = host,
                            port = obj.optInt("port", 22).coerceIn(1, 65535),
                            username = obj.optString("username", "root")
                        )
                    )
                }
            }
        }
    }.getOrDefault(emptyList())
}

private fun encodeSftpProfiles(list: List<SftpProfile>): String {
    val arr = JSONArray()
    list.forEach { p ->
        arr.put(
            JSONObject()
                .put("id", p.id)
                .put("label", p.label)
                .put("host", p.host)
                .put("port", p.port)
                .put("username", p.username)
        )
    }
    return arr.toString()
}

@Composable
fun SftpSshToolBody(
    sftpProfilesJson: String,
    onSaveProfilesJson: (String) -> Unit,
    onOpenSshTerminal: (title: String, command: String) -> Unit
) {
    val extras = LocalNeonExtras.current
    val profiles = remember(sftpProfilesJson) { parseSftpProfiles(sftpProfilesJson) }
    var label by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var portStr by remember { mutableStateOf("22") }
    var user by remember { mutableStateOf("root") }

    fun buildSshCommand(pUser: String, pHost: String, pPort: Int): String {
        val safeUser = pUser.trim().replace(Regex("[^A-Za-z0-9._-]"), "")
        val safeHost = pHost.trim().replace(Regex("[^A-Za-z0-9.:\\[\\]-]"), "")
        val target = if (safeUser.isNotEmpty()) "$safeUser@$safeHost" else safeHost
        return "ssh -p $pPort $target"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Neon3DCard(cornerRadius = 4.dp) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("SFTP / Quick SSH Terminal", style = MaterialTheme.typography.titleMedium, color = extras.textPrimary)
                    Text(
                        "Save network storage SFTP hosts and launch a standalone SSH terminal session directly in Recents.",
                        fontSize = 11.5.sp,
                        color = extras.textMuted
                    )
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        label = { Text("Profile name (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = host,
                            onValueChange = { host = it.trim() },
                            label = { Text("Host / IP") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("sftp_host_input")
                        )
                        OutlinedTextField(
                            value = portStr,
                            onValueChange = { portStr = it.filter(Char::isDigit).take(5) },
                            label = { Text("Port") },
                            singleLine = true,
                            modifier = Modifier.width(88.dp)
                        )
                    }
                    OutlinedTextField(
                        value = user,
                        onValueChange = { user = it.trim() },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val pPort = (portStr.toIntOrNull() ?: 22).coerceIn(1, 65535)
                                val cmd = buildSshCommand(user, host, pPort)
                                onOpenSshTerminal("SSH: ${label.ifBlank { host }}", cmd)
                            },
                            enabled = host.isNotBlank(),
                            shape = RoundedCornerShape(4.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("sftp_open_ssh_btn")
                        ) {
                            Icon(Icons.Filled.Terminal, contentDescription = "Open SSH Terminal", tint = extras.background, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open SSH", color = extras.background, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                val pPort = (portStr.toIntOrNull() ?: 22).coerceIn(1, 65535)
                                val next = profiles + SftpProfile(
                                    id = System.currentTimeMillis().toString(),
                                    label = label.ifBlank { "$user@$host" },
                                    host = host,
                                    port = pPort,
                                    username = user.ifBlank { "root" }
                                )
                                onSaveProfilesJson(encodeSftpProfiles(next))
                                label = ""
                                host = ""
                                portStr = "22"
                            },
                            enabled = host.isNotBlank(),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.height(48.dp).testTag("sftp_save_profile_btn")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Save profile", tint = extras.primaryGlow, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save", color = extras.primaryGlow)
                        }
                    }
                }
            }
        }

        if (profiles.isEmpty()) {
            item {
                Text("No saved SFTP/SSH profiles yet.", fontSize = 12.sp, color = extras.textMuted, modifier = Modifier.padding(4.dp))
            }
        } else {
            items(profiles, key = { it.id }) { profile ->
                Neon3DCard(cornerRadius = 4.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(profile.label, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                            Text(
                                "${profile.username}@${profile.host}:${profile.port}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = extras.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                onOpenSshTerminal(
                                    "SSH: ${profile.label}",
                                    buildSshCommand(profile.username, profile.host, profile.port)
                                )
                            },
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Filled.Terminal, contentDescription = "Launch SSH", tint = extras.primaryGlow, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("SSH", color = extras.primaryGlow, fontSize = 12.sp)
                        }
                        IconButton(
                            onClick = {
                                val next = profiles.filterNot { it.id == profile.id }
                                onSaveProfilesJson(encodeSftpProfiles(next))
                            }
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete profile", tint = extras.warningGlow, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
