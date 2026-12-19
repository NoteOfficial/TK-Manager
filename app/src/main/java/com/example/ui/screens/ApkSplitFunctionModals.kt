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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.ApkSignerEngine
import com.example.ui.components.Neon3DCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import com.example.ui.theme.TaskVisualState

@Composable
fun KeystoreManagerModal(
    profiles: List<ApkSignerEngine.KeyProfile>,
    selectedProfileId: String,
    onSelectProfile: (String) -> Unit,
    onCreateCustomKey: (displayName: String, cn: String, org: String, country: String, years: Int) -> Unit,
    onImportKeystore: (displayName: String, path: String, storePass: String, alias: String, keyPass: String) -> Unit,
    onDeleteProfile: (String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    val extras = LocalNeonExtras.current
    var showCreateForm by remember { mutableStateOf(false) }
    var showImportForm by remember { mutableStateOf(false) }

    var newName by remember { mutableStateOf("") }
    var newCn by remember { mutableStateOf("") }
    var newOrg by remember { mutableStateOf("TK Official Dev") }
    var newCountry by remember { mutableStateOf("BD") }
    var newYears by remember { mutableStateOf("25") }

    var impName by remember { mutableStateOf("") }
    var impPath by remember { mutableStateOf("/storage/emulated/0/TK Managerv0/keystore/") }
    var impStorePass by remember { mutableStateOf("") }
    var impAlias by remember { mutableStateOf("") }
    var impKeyPass by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = extras.background) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Key, contentDescription = null, tint = extras.primaryGlow)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Keystore Manager (/keystore/)",
                        style = MaterialTheme.typography.titleMedium,
                        color = extras.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClose, modifier = Modifier.testTag("close_keystore_manager")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = extras.textPrimary)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showCreateForm = !showCreateForm; showImportForm = false },
                        colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = extras.background)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Create Key", color = extras.background, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { showImportForm = !showImportForm; showCreateForm = false },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Import .jks/.p12")
                    }
                }

                if (showCreateForm) {
                    Neon3DCard(cornerRadius = 14.dp) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Generate RSA-2048 X.509 Keypair", style = MaterialTheme.typography.titleSmall, color = extras.primaryGlow)
                            OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Profile Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = newCn, onValueChange = { newCn = it }, label = { Text("Common Name (CN)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = newOrg, onValueChange = { newOrg = it }, label = { Text("Org (O)") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = newCountry, onValueChange = { newCountry = it }, label = { Text("C") }, singleLine = true, modifier = Modifier.width(72.dp))
                                OutlinedTextField(value = newYears, onValueChange = { newYears = it }, label = { Text("Yrs") }, singleLine = true, modifier = Modifier.width(72.dp))
                            }
                            Button(
                                onClick = {
                                    onCreateCustomKey(newName, newCn, newOrg, newCountry, newYears.toIntOrNull() ?: 25)
                                    showCreateForm = false
                                    newName = ""
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = extras.successGlow),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Generate & Save (.pk8/.der)", color = extras.background, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (showImportForm) {
                    Neon3DCard(cornerRadius = 14.dp) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Import PKCS12 / JKS / BKS Keystore", style = MaterialTheme.typography.titleSmall, color = extras.secondaryGlow)
                            OutlinedTextField(value = impName, onValueChange = { impName = it }, label = { Text("Profile Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = impPath, onValueChange = { impPath = it }, label = { Text("Keystore File Path") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = impStorePass, onValueChange = { impStorePass = it }, label = { Text("Store Pass") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = impAlias, onValueChange = { impAlias = it }, label = { Text("Key Alias") }, singleLine = true, modifier = Modifier.weight(1f))
                            }
                            OutlinedTextField(value = impKeyPass, onValueChange = { impKeyPass = it }, label = { Text("Key Password (blank = store pass)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Button(
                                onClick = {
                                    onImportKeystore(impName, impPath, impStorePass, impAlias, impKeyPass)
                                    showImportForm = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Import Keystore", color = extras.background, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(profiles, key = { it.id }) { p ->
                        val active = p.id == selectedProfileId
                        Neon3DCard(
                            taskState = if (active) TaskVisualState.SUCCESS else TaskVisualState.IDLE,
                            cornerRadius = 12.dp,
                            onClick = { onSelectProfile(p.id) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(p.displayName, fontWeight = FontWeight.Bold, color = if (active) extras.primaryGlow else extras.textPrimary)
                                        if (p.builtIn) {
                                            Surface(color = extras.secondaryGlow.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                                Text("BUILT-IN", fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily, color = extras.secondaryGlow, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                            }
                                        }
                                    }
                                    Text(p.distinguishedName, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = extras.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = if (p.sha256Fingerprint.isNotEmpty()) "SHA-256: ${p.sha256Fingerprint.take(24)}..." else "Key generated lazily on first sign",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.5.sp,
                                        color = extras.textMuted
                                    )
                                }
                                if (!p.builtIn) {
                                    IconButton(onClick = { onDeleteProfile(p.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete Key", tint = extras.warningGlow)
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
fun CloneApkDialog(
    onConfirm: (newPackage: String, newLabel: String) -> Unit,
    onDismiss: () -> Unit,
    initialPackage: String = "com.clone.apksplit.app"
) {
    BackHandler { onDismiss() }
    val extras = LocalNeonExtras.current
    var pkg by remember(initialPackage) { mutableStateOf(initialPackage.ifBlank { "com.clone.apksplit.app" }) }
    var label by remember { mutableStateOf("") }
    var useOldMethod by remember { mutableStateOf(false) }
    var autoSign by remember { mutableStateOf(true) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = extras.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .border(0.8.dp, extras.border, RoundedCornerShape(10.dp))
        ) {
            Column(
                modifier = Modifier.padding(top = 18.dp, start = 20.dp, end = 20.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Clone APK", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                OutlinedTextField(
                    value = pkg,
                    onValueChange = { pkg = it },
                    label = { Text("New package name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("clone_pkg_input")
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Optional app label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clickable { useOldMethod = !useOldMethod },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Use old cloning method", fontSize = 13.5.sp, color = extras.textPrimary)
                    Switch(checked = useOldMethod, onCheckedChange = { useOldMethod = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clickable { autoSign = !autoSign }
                            .padding(end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = autoSign, onCheckedChange = { autoSign = it })
                        Text("AUTO SIGN", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = extras.primaryGlow)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) {
                        Text("CANCEL", color = extras.primaryGlow, fontWeight = FontWeight.Bold)
                    }
                    TextButton(
                        onClick = { if (pkg.isNotBlank()) onConfirm(pkg.trim(), label.trim()) },
                        modifier = Modifier.testTag("clone_apk_ok_btn")
                    ) {
                        Text("OK", color = extras.primaryGlow, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun DexRedivisionDialog(
    onConfirm: (maxMethodsPerDex: Int) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    val extras = LocalNeonExtras.current
    var limit by remember { mutableStateOf("60000") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extras.surface,
        title = { Text("DEX Redivision (dexlib2)", color = extras.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Rebalances classes across classes.dex, classes2.dex... respecting Android's 65,536-method DEX ceiling.", fontSize = 12.sp, color = extras.textMuted)
                OutlinedTextField(value = limit, onValueChange = { limit = it }, label = { Text("Max methods per DEX (1000..65535)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(limit.toIntOrNull() ?: 60000) },
                colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow)
            ) {
                Text("Redivide DEX", color = extras.background, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun XmlBatchReplaceDialog(
    onConfirm: (search: String, replace: String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    val extras = LocalNeonExtras.current
    var search by remember { mutableStateOf("") }
    var replace by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extras.surface,
        title = { Text("XML Batch Replacement / Translation", color = extras.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = search, onValueChange = { search = it }, label = { Text("Find Text / String") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = replace, onValueChange = { replace = it }, label = { Text("Replace With") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { if (search.isNotEmpty()) onConfirm(search, replace) },
                colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow)
            ) {
                Text("Patch Manifest", color = extras.background, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun InjectComponentDialog(
    kind: String, // "DOC_PROVIDER" | "LOGGING"
    onConfirm: (value: String) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    val extras = LocalNeonExtras.current
    val isDoc = kind == "DOC_PROVIDER"
    var value by remember { mutableStateOf(if (isDoc) "documents" else "TkLogProbe") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extras.surface,
        title = { Text(if (isDoc) "Inject DocumentsProvider" else "Inject Debug Logging", color = extras.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isDoc) "Injects an exported MANAGE_DOCUMENTS provider component into binary AndroidManifest.xml."
                    else "Enables android:debuggable=true and embeds assets/tk_log_config.json with log tag.",
                    fontSize = 12.sp,
                    color = extras.textMuted
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text(if (isDoc) "Authority Suffix" else "Logcat Tag") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(value) },
                colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow)
            ) {
                Text("Inject & Sign", color = extras.background, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun KillSignatureVerificationDialog(
    onConfirm: (
        disclaimerAccepted: Boolean,
        injectedClass: String,
        injectedLib: String,
        injectedAsset: String,
        autoSign: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    val extras = LocalNeonExtras.current
    var acceptedDisclaimer by remember { mutableStateOf(false) }
    var useOriginalApk by remember { mutableStateOf(true) }
    var injectedClass by remember { mutableStateOf("bin.mt.signature.KillerApplication") }
    var injectedLib by remember { mutableStateOf("SignatureKiller") }
    var injectedAsset by remember { mutableStateOf("assets/origin.apk") }
    var extractPath by remember { mutableStateOf("files/origin.apk") }
    var autoSign by remember { mutableStateOf(true) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = extras.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .border(1.dp, extras.warningGlow.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
        ) {
            Column(
                modifier = Modifier.padding(top = 18.dp, start = 20.dp, end = 20.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = extras.warningGlow)
                    Text("Kill Signature Verification", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                }

                OutlinedTextField(
                    value = injectedClass,
                    onValueChange = { injectedClass = it },
                    label = { Text("Injected class name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clickable { useOriginalApk = !useOriginalApk },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Using original apk to bypass", fontSize = 13.5.sp, color = extras.textPrimary)
                    Switch(checked = useOriginalApk, onCheckedChange = { useOriginalApk = it })
                }
                OutlinedTextField(
                    value = injectedLib,
                    onValueChange = { injectedLib = it },
                    label = { Text("Injected so library name") },
                    singleLine = true,
                    enabled = useOriginalApk,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = injectedAsset,
                    onValueChange = { injectedAsset = it },
                    label = { Text("Injected original apk path") },
                    singleLine = true,
                    enabled = useOriginalApk,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = extractPath,
                    onValueChange = { extractPath = it },
                    label = { Text("Original apk extraction path") },
                    singleLine = true,
                    enabled = useOriginalApk,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Disclaimer: For authorized APP security testing only. Android 11-16 V2/V3/V4 signature checks, Play Integrity, and server-side verification cannot be universally bypassed by repackaging.",
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    color = extras.textMuted
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { acceptedDisclaimer = !acceptedDisclaimer },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = acceptedDisclaimer, onCheckedChange = { acceptedDisclaimer = it })
                    Text("I confirm authorized security testing", fontSize = 12.sp, color = extras.textPrimary)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.clickable { autoSign = !autoSign },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = autoSign, onCheckedChange = { autoSign = it })
                        Text("AUTO SIGN", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = extras.primaryGlow)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) {
                        Text("CANCEL", color = extras.primaryGlow, fontWeight = FontWeight.Bold)
                    }
                    TextButton(
                        enabled = acceptedDisclaimer,
                        onClick = { onConfirm(acceptedDisclaimer, injectedClass, injectedLib, injectedAsset, autoSign) },
                        modifier = Modifier.testTag("kill_sig_execute_btn")
                    ) {
                        Text("OK", color = if (acceptedDisclaimer) extras.warningGlow else extras.textMuted, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
