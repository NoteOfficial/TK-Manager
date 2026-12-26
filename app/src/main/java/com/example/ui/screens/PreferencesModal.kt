package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.FilterChip
import com.example.core.TarArchiveEngine
import com.example.data.AppPreferences
import com.example.data.BookmarkRecord
import com.example.data.StorageAccessMode
import com.example.data.WebFileOpenMode
import com.example.i18n.AppStrings
import com.example.ui.components.Neon3DCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras

@Composable
fun PreferencesModal(
    prefs: AppPreferences,
    bookmarks: List<BookmarkRecord>,
    strings: AppStrings,
    hasOverlayPermission: Boolean,
    hasAccessibilityEnabled: Boolean,
    onUpdatePrefs: ((AppPreferences) -> AppPreferences) -> Unit,
    onCleanTemp: () -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    var customDirDraft by remember(prefs.customWorkspaceDir) { mutableStateOf(prefs.customWorkspaceDir) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)

        Surface(
            color = extras.background,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar (56dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .background(extras.surface)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("prefs_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.primaryGlow)
                    }
                    Text(
                        text = strings.preferencesTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = extras.textPrimary
                    )
                }
                HorizontalDivider(color = extras.border)

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Installation & Safety (No Shizuku!)
                    item {
                        PrefGroupCard(title = strings.prefInstallation) {
                            PrefToggleRow(
                                label = strings.prefVerifyApk,
                                checked = prefs.apkVerificationBeforeInstall,
                                onCheckedChange = { c -> onUpdatePrefs { it.copy(apkVerificationBeforeInstall = c) } }
                            )
                            PrefToggleRow(
                                label = strings.prefPreventDelete,
                                checked = prefs.preventAccidentalDeletion,
                                onCheckedChange = { c -> onUpdatePrefs { it.copy(preventAccidentalDeletion = c) } }
                            )
                            PrefToggleRow(
                                label = strings.prefRootInstall,
                                checked = prefs.rootInstallEnabled,
                                onCheckedChange = { c -> onUpdatePrefs { it.copy(rootInstallEnabled = c) } }
                            )
                            PrefToggleRow(
                                label = strings.prefDoubleConfirm,
                                checked = prefs.doubleConfirmationInstall,
                                onCheckedChange = { c -> onUpdatePrefs { it.copy(doubleConfirmationInstall = c) } }
                            )
                        }
                    }

                    // 2. Bookmarks & Bottom Bar
                    item {
                        PrefGroupCard(title = strings.prefBookmarksBar) {
                            PrefToggleRow(
                                label = strings.prefShowBottomBar,
                                checked = prefs.showBottomQuickBar,
                                onCheckedChange = { c -> onUpdatePrefs { it.copy(showBottomQuickBar = c) } }
                            )
                            PrefToggleRow(
                                label = strings.prefRememberPaths,
                                checked = prefs.rememberLastPaths,
                                onCheckedChange = { c -> onUpdatePrefs { it.copy(rememberLastPaths = c) } }
                            )
                            PrefToggleRow(
                                label = strings.prefAutoOpenSplit,
                                checked = prefs.autoOpenSplitOnSelect,
                                onCheckedChange = { c -> onUpdatePrefs { it.copy(autoOpenSplitOnSelect = c) } }
                            )
                            if (bookmarks.isNotEmpty()) {
                                HorizontalDivider(color = extras.border, modifier = Modifier.padding(vertical = 4.dp))
                                bookmarks.forEach { bm ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "★ ${bm.label} (${bm.path})",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 11.sp,
                                            color = extras.textMuted,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedButton(onClick = { onRemoveBookmark(bm.path) }) {
                                            Text("Remove", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. General & Storage
                    item {
                        PrefGroupCard(title = strings.prefGeneral) {
                            PrefToggleRow(
                                label = strings.prefBakBackup,
                                checked = prefs.createBakBackup,
                                onCheckedChange = { c -> onUpdatePrefs { it.copy(createBakBackup = c) } }
                            )
                            PrefToggleRow(
                                label = strings.prefPreserveTime,
                                checked = prefs.preserveFileTimestamp,
                                onCheckedChange = { c -> onUpdatePrefs { it.copy(preserveFileTimestamp = c) } }
                            )
                            PrefToggleRow(
                                label = strings.prefStorageMode,
                                checked = prefs.storageAccessMode == StorageAccessMode.ALL_FILES_FIRST,
                                onCheckedChange = { c ->
                                    onUpdatePrefs {
                                        it.copy(
                                            storageAccessMode = if (c) StorageAccessMode.ALL_FILES_FIRST else StorageAccessMode.SAF_PREFERRED
                                        )
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = customDirDraft,
                                onValueChange = { customDirDraft = it },
                                label = { Text(strings.prefCustomDir) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onUpdatePrefs { it.copy(customWorkspaceDir = customDirDraft.trim()) } },
                                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("Apply Directory", color = extras.background, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = onCleanTemp,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Filled.CleaningServices, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.cleanTemp)
                                }
                            }
                        }
                    }

                    // 4. HTML / Markdown, MCP & Archive Engine (2.26.11)
                    item {
                        PrefGroupCard(title = "Editor, MCP & Archive Engine") {
                            Text("HTML & Markdown default open behavior", fontSize = 12.sp, color = extras.textPrimary)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    WebFileOpenMode.ASK to "Ask",
                                    WebFileOpenMode.EDIT to "Edit",
                                    WebFileOpenMode.PREVIEW to "Preview"
                                ).forEach { (mode, label) ->
                                    FilterChip(
                                        selected = prefs.webFileOpenMode == mode,
                                        onClick = { onUpdatePrefs { it.copy(webFileOpenMode = mode) } },
                                        label = { Text(label, fontSize = 11.5.sp) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            PrefToggleRow(
                                label = "MCP compact mode (reduce token usage)",
                                checked = prefs.mcpCompactMode,
                                onCheckedChange = { c -> onUpdatePrefs { it.copy(mcpCompactMode = c) } }
                            )
                            Text("MCP Tools Page (toggle individual tools)", fontSize = 11.5.sp, color = extras.textMuted)
                            val disabledSet = remember(prefs.mcpDisabledTools) {
                                prefs.mcpDisabledTools.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                            }
                            com.example.core.LanWebServerEngine.ALL_MCP_TOOLS.forEach { toolName ->
                                val enabled = !disabledSet.contains(toolName)
                                PrefToggleRow(
                                    label = "Tool: $toolName",
                                    checked = enabled,
                                    onCheckedChange = { turnOn ->
                                        val next = disabledSet.toMutableSet()
                                        if (turnOn) next.remove(toolName) else next.add(toolName)
                                        onUpdatePrefs { it.copy(mcpDisabledTools = next.sorted().joinToString(",")) }
                                    }
                                )
                            }
                            val ctx = androidx.compose.ui.platform.LocalContext.current
                            OutlinedButton(
                                onClick = {
                                    val res = com.example.core.WorkspaceStorageEngine.resolveAndroidDataAccess(ctx, false)
                                    if (res.safIntent != null) {
                                        runCatching { ctx.startActivity(res.safIntent) }
                                    }
                                    android.widget.Toast.makeText(ctx, res.message, android.widget.Toast.LENGTH_LONG).show()
                                },
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("prefs_coloros_data_btn")
                            ) {
                                Text("Android/data Access (SAF / Legacy Fallback)", fontSize = 11.5.sp)
                            }
                            Text(
                                text = "Archive Engine: Multi-part TAR supported • 7-Zip compatibility ref v${TarArchiveEngine.SEVEN_ZIP_VERSION}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = extras.primaryGlow
                            )
                        }
                    }

                    // 5. App Security & Vault Hardening
                    item {
                        val ctx = androidx.compose.ui.platform.LocalContext.current
                        var pinEnabled by remember { mutableStateOf(com.example.security.AppLockGuard.isPinEnabled(ctx)) }
                        var showPinSetupDialog by remember { mutableStateOf(false) }
                        var pinDraft by remember { mutableStateOf("") }
                        var pinConfirm by remember { mutableStateOf("") }
                        var pinError by remember { mutableStateOf<String?>(null) }

                        PrefGroupCard(title = "Security & Credential Vault") {
                            PrefToggleRow(
                                label = "Block screenshots & recents preview (FLAG_SECURE)",
                                checked = prefs.screenSecureEnabled,
                                onCheckedChange = { c -> onUpdatePrefs { it.copy(screenSecureEnabled = c) } }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        pinDraft = ""
                                        pinConfirm = ""
                                        pinError = null
                                        showPinSetupDialog = true
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("prefs_set_pin_btn")
                                ) {
                                    Text(
                                        if (pinEnabled) "Change App PIN" else "Enable App PIN",
                                        color = extras.background,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp
                                    )
                                }
                                if (pinEnabled) {
                                    OutlinedButton(
                                        onClick = {
                                            com.example.security.AppLockGuard.clearPin(ctx)
                                            pinEnabled = false
                                            android.widget.Toast.makeText(ctx, "App PIN lock disabled", android.widget.Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.height(48.dp).testTag("prefs_clear_pin_btn")
                                    ) {
                                        Text("Disable", fontSize = 11.5.sp)
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    val cleared = com.example.core.NetworkStorageEngine.clearKnownHosts(ctx)
                                    android.widget.Toast.makeText(
                                        ctx,
                                        "Cleared $cleared pinned SSH host key(s)",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                },
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("prefs_reset_ssh_hosts_btn")
                            ) {
                                Text("Reset Pinned SSH Host Keys (TOFU)", fontSize = 11.5.sp)
                            }
                            Text(
                                text = "Active safeguards: Hardware-backed Keystore AES-256-GCM password vault • SSH host-key pinning • HTTPS-only WebDAV with XXE protection • FTP command-character guard • PBKDF2-SHA256 PIN lock.",
                                style = MaterialTheme.typography.bodySmall,
                                color = extras.successGlow
                            )
                            Text(
                                text = "Accessibility Service and Overlay permissions are not used in this build.",
                                fontSize = 11.sp,
                                color = extras.textMuted
                            )
                        }

                        if (showPinSetupDialog) {
                            com.example.ui.components.Neon3DGlassDialog(
                                title = if (pinEnabled) "Change App PIN" else "Enable App PIN Lock",
                                subtitle = "Salted PBKDF2-HMAC-SHA256 • 4–12 digits",
                                onDismiss = { showPinSetupDialog = false }
                            ) {
                                OutlinedTextField(
                                    value = pinDraft,
                                    onValueChange = { if (it.length <= 12) pinDraft = it.filter(Char::isDigit) },
                                    label = { Text("New PIN (4–12 digits)") },
                                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("prefs_pin_input")
                                )
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = pinConfirm,
                                    onValueChange = { if (it.length <= 12) pinConfirm = it.filter(Char::isDigit) },
                                    label = { Text("Confirm PIN") },
                                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("prefs_pin_confirm_input")
                                )
                                if (pinError != null) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(pinError.orEmpty(), fontSize = 11.5.sp, color = extras.warningGlow)
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { showPinSetupDialog = false },
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) { Text("Cancel") }
                                    Button(
                                        onClick = {
                                            when {
                                                pinDraft.length < 4 -> pinError = "PIN must be at least 4 digits."
                                                pinDraft != pinConfirm -> pinError = "PINs do not match."
                                                com.example.security.AppLockGuard.setPin(ctx, pinDraft) -> {
                                                    pinEnabled = true
                                                    showPinSetupDialog = false
                                                    android.widget.Toast.makeText(ctx, "App PIN lock enabled", android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                                else -> pinError = "Unable to save PIN."
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                                        modifier = Modifier.weight(1f).height(48.dp).testTag("prefs_pin_save_btn")
                                    ) {
                                        Text("Save PIN", color = extras.background, fontWeight = FontWeight.Bold)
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
private fun PrefGroupCard(
    title: String,
    content: @Composable () -> Unit
) {
    val extras = LocalNeonExtras.current
    Neon3DCard(cornerRadius = 16.dp) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = extras.primaryGlow)
            content()
        }
    }
}

@Composable
private fun PrefToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val extras = LocalNeonExtras.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = extras.textPrimary,
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
