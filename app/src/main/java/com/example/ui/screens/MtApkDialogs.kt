package com.example.ui.screens

import android.graphics.Bitmap
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.ApkSignerEngine
import com.example.core.WorkspaceStorageEngine
import com.example.core.ZipArchiveEngine
import com.example.ui.components.ApkFileBadgeIcon
import com.example.ui.components.ApkIconLoader
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MtApkQuickInfo(
    val apkPath: String,
    val appName: String,
    val versionName: String,
    val packageName: String,
    val versionCode: Long,
    val fileSizeBytes: Long,
    val lastModifiedMs: Long,
    val signatureSummary: String,
    val protectionSummary: String,
    val targetSdk: Int,
    val minSdk: Int,
    val isInstalled: Boolean = false,
    val installedVersion: String = "",
    val dataDir1: String = "",
    val dataDir2: String = "",
    val installedApkPath: String = "",
    val firstInstallTimeMs: Long = 0L,
    val lastUpdateTimeMs: Long = 0L,
    val uid: Int = 0
)

/**
 * Exact MT Manager-style APK tap info popup (Collages 2 & 5).
 * Bottom bar: FUNCTION (left) | VIEW  INSTALL (right).
 */
@Composable
fun MtApkTapInfoDialog(
    info: MtApkQuickInfo,
    onFunction: () -> Unit,
    onView: () -> Unit,
    onInstall: () -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = extras.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .border(0.8.dp, extras.border, RoundedCornerShape(10.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp, start = 20.dp, end = 20.dp, bottom = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ApkFileBadgeIcon(
                        filePath = info.apkPath,
                        fileSize = info.fileSizeBytes,
                        lastModified = info.lastModifiedMs,
                        isSplitBundle = false,
                        sizeDp = 44.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = info.appName.ifBlank { File(info.apkPath).nameWithoutExtension },
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = extras.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = info.versionName.ifBlank { "1.0" },
                            fontSize = 12.sp,
                            color = extras.textMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MtInfoRow("Package name", info.packageName.ifBlank { "Unknown" })
                    MtInfoRow("Version code", info.versionCode.toString())
                    MtInfoRow("File size", ApkIconLoader.formatMtSize(info.fileSizeBytes))
                    MtInfoRow("Signature", info.signatureSummary.ifBlank { "Unsigned" })
                    MtInfoRow("Protection", info.protectionSummary.ifBlank { "No Detected" })
                    MtInfoRow("Target SDK", apiLevelLabel(info.targetSdk))
                    MtInfoRow("Minimum SDK", apiLevelLabel(info.minSdk))
                    if (info.isInstalled) {
                        HorizontalDivider(color = extras.border.copy(alpha = 0.4f), modifier = Modifier.padding(vertical = 3.dp))
                        MtInfoRow("Installed", info.installedVersion)
                        if (info.dataDir1.isNotEmpty()) MtInfoRow("Data directory 1", info.dataDir1)
                        if (info.dataDir2.isNotEmpty()) MtInfoRow("Data directory 2", info.dataDir2)
                        if (info.installedApkPath.isNotEmpty()) MtInfoRow("APK path", info.installedApkPath)
                        if (info.firstInstallTimeMs > 0L) MtInfoRow("First install", dateFmt.format(Date(info.firstInstallTimeMs)))
                        if (info.lastUpdateTimeMs > 0L) MtInfoRow("Last update", dateFmt.format(Date(info.lastUpdateTimeMs)))
                        if (info.uid > 0) MtInfoRow("UID", info.uid.toString())
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onFunction,
                        modifier = Modifier.testTag("mt_apk_info_function_btn")
                    ) {
                        Text("FUNCTION", color = extras.primaryGlow, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = onView,
                        modifier = Modifier.testTag("mt_apk_info_view_btn")
                    ) {
                        Text("VIEW", color = extras.primaryGlow, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    TextButton(
                        onClick = onInstall,
                        modifier = Modifier.testTag("mt_apk_info_install_btn")
                    ) {
                        Text("INSTALL", color = extras.primaryGlow, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun MtInfoRow(label: String, value: String) {
    val extras = LocalNeonExtras.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = extras.textPrimary,
            modifier = Modifier.width(114.dp)
        )
        Text(
            text = value,
            fontSize = 12.sp,
            color = extras.textMuted,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun apiLevelLabel(sdk: Int): String = when (sdk) {
    0 -> "Unknown"
    21 -> "Android 5 (API 21)"
    22 -> "Android 5.1 (API 22)"
    23 -> "Android 6 (API 23)"
    24 -> "Android 7 (API 24)"
    25 -> "Android 7.1 (API 25)"
    26 -> "Android 8 (API 26)"
    27 -> "Android 8.1 (API 27)"
    28 -> "Android 9 (API 28)"
    29 -> "Android 10 (API 29)"
    30 -> "Android 11 (API 30)"
    31 -> "Android 12 (API 31)"
    32 -> "Android 12L (API 32)"
    33 -> "Android 13 (API 33)"
    34 -> "Android 14 (API 34)"
    35 -> "Android 15 (API 35)"
    36 -> "Android 16 (API 36)"
    else -> "API $sdk"
}

/**
 * Exact 15-item MT Manager APK FUNCTION menu (Collage 4).
 */
@Composable
fun MtApkFunctionMenuDialog(
    onAction: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val items = listOf(
        "SIGN_APK" to "Sign APK",
        "CLONE_APK" to "Clone APK",
        "OPTIMIZE_APK" to "Optimize APK",
        "DEX_REDIVISION" to "Dex Redivision",
        "DEX_ANTI_CONFUSION" to "Dex Anti-Confusion",
        "DECRYPT_DEX_STRINGS" to "Decrypt Dex Strings",
        "RES_CONFUSION" to "Resources Confusion",
        "RES_ANTI_CONFUSION" to "Resources Anti-Confusion",
        "RES_MINIFICATION" to "Resources Minification",
        "XML_BATCH_REPLACE" to "Xml Batch Replacement",
        "XML_TRANSLATION_MODE" to "Xml Translation Mode",
        "KILL_SIG" to "Kill Signature Verification",
        "APK_DATA_MULTIPLEX" to "APK Data Multiplexing",
        "INJECT_DOC_PROVIDER" to "Inject Documents Provider",
        "INJECT_LOGGING" to "Inject Logging"
    )
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = extras.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .border(0.8.dp, extras.border, RoundedCornerShape(8.dp))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 6.dp)
            ) {
                items.forEach { (id, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable { onAction(id) }
                            .padding(horizontal = 20.dp)
                            .testTag("mt_fn_${id.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Normal,
                            color = extras.textPrimary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Exact MT Manager Sign APK dialog (Collage 4) with Signing Key dropdown, Scheme dropdown,
 * Customize V1 signature data filename switch (+ Edit dialog), Remember per-package switch,
 * and MANAGE | CANCEL | OK bar.
 */
@Composable
fun MtSignApkDialog(
    packageName: String,
    profiles: List<ApkSignerEngine.KeyProfile>,
    selectedProfileId: String,
    selectedScheme: ApkSignerEngine.SignScheme,
    onManageKeys: () -> Unit,
    onConfirmSign: (
        profileId: String,
        scheme: ApkSignerEngine.SignScheme,
        customV1Name: String?,
        rememberForPackage: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val safeProfiles = profiles.ifEmpty {
        listOf(ApkSignerEngine.KeyProfile("default", "Default", "CN=ApkSplit Default", true, true, ""))
    }
    var currentProfileId by remember { mutableStateOf(selectedProfileId) }
    var currentScheme by remember { mutableStateOf(selectedScheme) }
    var showKeyMenu by remember { mutableStateOf(false) }
    var showSchemeMenu by remember { mutableStateOf(false) }
    var customV1Enabled by remember { mutableStateOf(false) }
    var customV1Name by remember { mutableStateOf("") }
    var showV1EditDialog by remember { mutableStateOf(false) }
    var rememberForPkg by remember { mutableStateOf(true) }

    val selectedProfile = safeProfiles.firstOrNull { it.id == currentProfileId } ?: safeProfiles.first()

    val schemeLabels = mapOf(
        ApkSignerEngine.SignScheme.V1_V2_V3 to "V1 + V2 + V3",
        ApkSignerEngine.SignScheme.V1_V2 to "V1 + V2",
        ApkSignerEngine.SignScheme.V1_V3 to "V1 + V3",
        ApkSignerEngine.SignScheme.V1 to "V1",
        ApkSignerEngine.SignScheme.V2_V3 to "V2 + V3 (Android 7.0+)",
        ApkSignerEngine.SignScheme.V2 to "V2 (Android 7.0+)",
        ApkSignerEngine.SignScheme.V3 to "V3 (Android 9.0+)"
    )

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = extras.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .border(0.8.dp, extras.border, RoundedCornerShape(10.dp))
        ) {
            Column(modifier = Modifier.padding(top = 18.dp, start = 20.dp, end = 20.dp, bottom = 8.dp)) {
                Text("Sign APK", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                Spacer(modifier = Modifier.height(14.dp))

                // Signing Key dropdown row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Signing Key", fontSize = 13.5.sp, color = extras.textPrimary, modifier = Modifier.width(96.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable { showKeyMenu = true }
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(selectedProfile.displayName, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = extras.textMuted)
                        }
                        DropdownMenu(expanded = showKeyMenu, onDismissRequest = { showKeyMenu = false }) {
                            safeProfiles.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text(p.displayName) },
                                    onClick = {
                                        currentProfileId = p.id
                                        showKeyMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Scheme dropdown row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Scheme", fontSize = 13.5.sp, color = extras.textPrimary, modifier = Modifier.width(96.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable { showSchemeMenu = true }
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(schemeLabels[currentScheme] ?: currentScheme.label, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = extras.textMuted)
                        }
                        DropdownMenu(expanded = showSchemeMenu, onDismissRequest = { showSchemeMenu = false }) {
                            ApkSignerEngine.SignScheme.entries.forEach { sc ->
                                DropdownMenuItem(
                                    text = { Text(schemeLabels[sc] ?: sc.label) },
                                    onClick = {
                                        currentScheme = sc
                                        showSchemeMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clickable {
                            if (!customV1Enabled) {
                                customV1Enabled = true
                                showV1EditDialog = true
                            } else {
                                customV1Enabled = false
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (customV1Enabled && customV1Name.isNotBlank()) "Customize V1 name ($customV1Name)"
                        else "Customize V1 signature data filename",
                        fontSize = 13.sp,
                        color = extras.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = customV1Enabled,
                        onCheckedChange = { checked ->
                            customV1Enabled = checked
                            if (checked) showV1EditDialog = true
                        }
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clickable { rememberForPkg = !rememberForPkg },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Remember signing options for this package\nname: ${packageName.ifBlank { "(unknown)" }}",
                        fontSize = 12.sp,
                        color = extras.primaryGlow,
                        lineHeight = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = rememberForPkg, onCheckedChange = { rememberForPkg = it })
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onManageKeys, modifier = Modifier.testTag("mt_sign_manage_btn")) {
                        Text("MANAGE", color = extras.primaryGlow, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) {
                        Text("CANCEL", color = extras.primaryGlow, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    TextButton(
                        onClick = {
                            onConfirmSign(
                                currentProfileId,
                                currentScheme,
                                if (customV1Enabled && customV1Name.isNotBlank()) customV1Name.trim() else null,
                                rememberForPkg
                            )
                        },
                        modifier = Modifier.testTag("mt_sign_ok_btn")
                    ) {
                        Text("OK", color = extras.primaryGlow, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    }

    if (showV1EditDialog) {
        var draft by remember { mutableStateOf(customV1Name) }
        Dialog(onDismissRequest = { showV1EditDialog = false }) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = extras.surface,
                modifier = Modifier.fillMaxWidth().border(0.8.dp, extras.border, RoundedCornerShape(10.dp))
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("Edit", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Customize the RSA/SF filename generated by V1 signature, leave blank to get information from signing key",
                        fontSize = 12.5.sp,
                        color = extras.textMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showV1EditDialog = false }) {
                            Text("CANCEL", color = extras.primaryGlow, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = {
                            customV1Name = draft.trim()
                            showV1EditDialog = false
                        }) {
                            Text("OK", color = extras.primaryGlow, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Exact MT Manager 2-column compact long-press Context Menu Dialog (Collage 2).
 */
@Composable
fun MtLongPressContextMenuDialog(
    entry: WorkspaceStorageEngine.FileEntry,
    onAdd: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
    onRename: () -> Unit,
    onTools: () -> Unit,
    onCompress: () -> Unit,
    onProperties: () -> Unit,
    onShare: () -> Unit,
    onOpenWith: () -> Unit,
    onAddBookmark: () -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = extras.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .border(0.8.dp, extras.border, RoundedCornerShape(8.dp))
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                Text(
                    text = "Long-press supported with a second long press for a single window operation",
                    fontSize = 10.5.sp,
                    color = extras.textMuted,
                    lineHeight = 13.5.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                )
                HorizontalDivider(color = extras.border.copy(alpha = 0.4f), modifier = Modifier.padding(vertical = 2.dp))
                MtContextMenuRow(Icons.AutoMirrored.Filled.ArrowForward, "Add →", onAdd, Icons.Filled.DriveFileMove, "Move →", onMove)
                MtContextMenuRow(Icons.Filled.Delete, "Delete", onDelete, Icons.Filled.DriveFileRenameOutline, "Rename", onRename)
                MtContextMenuRow(Icons.Filled.Build, "Tools", onTools, Icons.Filled.FolderZip, "Compress", onCompress)
                MtContextMenuRow(Icons.Filled.Info, "Properties", onProperties, Icons.Filled.Share, "Share", onShare)
                MtContextMenuRow(Icons.AutoMirrored.Filled.OpenInNew, "Open with...", onOpenWith, Icons.Filled.BookmarkAdd, "Add bookmark", onAddBookmark)
            }
        }
    }
}

@Composable
private fun MtContextMenuRow(
    leftIcon: ImageVector,
    leftLabel: String,
    onLeft: () -> Unit,
    rightIcon: ImageVector,
    rightLabel: String,
    onRight: () -> Unit
) {
    val extras = LocalNeonExtras.current
    Row(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clickable(onClick = onLeft)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(leftIcon, contentDescription = leftLabel, tint = extras.textPrimary, modifier = Modifier.size(19.dp))
            Text(leftLabel, fontSize = 13.sp, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clickable(onClick = onRight)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(rightIcon, contentDescription = rightLabel, tint = extras.textPrimary, modifier = Modifier.size(19.dp))
            Text(rightLabel, fontSize = 13.sp, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * Exact MT Manager Rename dialog with PASTE | CANCEL | OK (Collage 2).
 */
@Composable
fun MtRenameDialog(
    initialName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val clipboard = LocalClipboardManager.current
    var name by remember { mutableStateOf(initialName) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = extras.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .border(0.8.dp, extras.border, RoundedCornerShape(10.dp))
        ) {
            Column(modifier = Modifier.padding(top = 18.dp, start = 20.dp, end = 20.dp, bottom = 8.dp)) {
                Text("Rename", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("mt_rename_input")
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        val pasted = clipboard.getText()?.text.orEmpty()
                        if (pasted.isNotEmpty()) name = pasted.trim()
                    }) {
                        Text("PASTE", color = extras.primaryGlow, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) {
                        Text("CANCEL", color = extras.primaryGlow, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    TextButton(
                        onClick = { if (name.isNotBlank()) onConfirm(name.trim()) },
                        modifier = Modifier.testTag("mt_rename_ok_btn")
                    ) {
                        Text("OK", color = extras.primaryGlow, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

/**
 * Exact MT Manager "Add" to Archive/APK dialog (Collage 2).
 */
@Composable
fun MtAddArchiveDialog(
    targetArchivePath: String,
    sourceFileName: String,
    onConfirm: (
        renameEntry: String,
        compressionLevel: Int,
        updateMode: ZipArchiveEngine.UpdateMode,
        deleteSourceAfter: Boolean,
        autoSign: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val levels = listOf(
        0 to "Store",
        1 to "Fastest",
        3 to "Fast",
        5 to "Normal",
        7 to "Maximum",
        9 to "Ultra",
        -1 to "APK mode"
    )
    var rename by remember { mutableStateOf(sourceFileName) }
    var selectedLevelIdx by remember {
        mutableIntStateOf(if (targetArchivePath.endsWith(".apk", true)) 6 else 3)
    }
    var selectedUpdateMode by remember { mutableStateOf(ZipArchiveEngine.UpdateMode.REPLACE_ALL) }
    var showLevelMenu by remember { mutableStateOf(false) }
    var showModeMenu by remember { mutableStateOf(false) }
    var deleteSource by remember { mutableStateOf(false) }
    var autoSign by remember { mutableStateOf(targetArchivePath.endsWith(".apk", true)) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = extras.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .border(0.8.dp, extras.border, RoundedCornerShape(10.dp))
        ) {
            Column(modifier = Modifier.padding(top = 18.dp, start = 20.dp, end = 20.dp, bottom = 8.dp)) {
                Text("Add", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = targetArchivePath,
                    fontSize = 11.5.sp,
                    color = extras.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Rename", fontSize = 13.5.sp, color = extras.textPrimary, modifier = Modifier.width(86.dp))
                    OutlinedTextField(
                        value = rename,
                        onValueChange = { rename = it },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Level", fontSize = 13.5.sp, color = extras.textPrimary, modifier = Modifier.width(86.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable { showLevelMenu = true }
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(levels[selectedLevelIdx].second, fontSize = 13.5.sp, color = extras.textPrimary)
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = extras.textMuted)
                        }
                        DropdownMenu(expanded = showLevelMenu, onDismissRequest = { showLevelMenu = false }) {
                            levels.forEachIndexed { idx, (_, label) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = {
                                        selectedLevelIdx = idx
                                        showLevelMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Update mode", fontSize = 13.sp, color = extras.textPrimary, modifier = Modifier.width(86.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable { showModeMenu = true }
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(selectedUpdateMode.label, fontSize = 13.5.sp, color = extras.textPrimary)
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = extras.textMuted)
                        }
                        DropdownMenu(expanded = showModeMenu, onDismissRequest = { showModeMenu = false }) {
                            ZipArchiveEngine.UpdateMode.entries.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(m.label) },
                                    onClick = {
                                        selectedUpdateMode = m
                                        showModeMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clickable { deleteSource = !deleteSource },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Delete source file after compression", fontSize = 12.5.sp, color = extras.textPrimary, modifier = Modifier.weight(1f))
                    Switch(checked = deleteSource, onCheckedChange = { deleteSource = it })
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (targetArchivePath.endsWith(".apk", true)) {
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { autoSign = !autoSign },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = autoSign, onCheckedChange = { autoSign = it })
                            Text("AUTO SIGN", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = extras.primaryGlow)
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) {
                        Text("CANCEL", color = extras.primaryGlow, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    TextButton(
                        onClick = {
                            onConfirm(
                                rename.trim(),
                                levels[selectedLevelIdx].first,
                                selectedUpdateMode,
                                deleteSource,
                                autoSign
                            )
                        },
                        modifier = Modifier.testTag("mt_add_ok_btn")
                    ) {
                        Text("OK", color = extras.primaryGlow, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

/**
 * Exact MT Manager "Open with..." radio dialog for AndroidManifest.xml and res XML files (Collage 5).
 */
@Composable
fun MtXmlOpenWithDialog(
    entryName: String,
    isVectorCandidate: Boolean,
    onSelect: (mode: String) -> Unit, // "DECOMPILE", "STRING_POOL", "VIEW_IMAGE", "XML2SVG", "XML2PNG"
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val options = if (isVectorCandidate) {
        listOf(
            "DECOMPILE" to "Decompile",
            "STRING_POOL" to "String pool",
            "VIEW_IMAGE" to "View image",
            "XML2SVG" to "Xml2Svg",
            "XML2PNG" to "Xml2Png"
        )
    } else {
        listOf(
            "DECOMPILE" to "Decompile",
            "STRING_POOL" to "String pool"
        )
    }
    var selected by remember { mutableStateOf(options.first().first) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = extras.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .border(0.8.dp, extras.border, RoundedCornerShape(10.dp))
        ) {
            Column(modifier = Modifier.padding(top = 18.dp, start = 14.dp, end = 14.dp, bottom = 8.dp)) {
                Text(
                    "Open with...",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = extras.textPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                options.forEach { (id, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                selected = id
                                onSelect(id)
                            }
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selected == id, onClick = {
                            selected = id
                            onSelect(id)
                        })
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(label, fontSize = 14.5.sp, color = extras.textPrimary)
                    }
                }
            }
        }
    }
}

/**
 * VectorDrawable real rendered preview popup with SVG / PNG export actions.
 */
@Composable
fun MtVectorPreviewDialog(
    entryName: String,
    bitmap: Bitmap,
    onExportSvg: () -> Unit,
    onExportPng: () -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = extras.surface,
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .border(0.8.dp, extras.border, RoundedCornerShape(12.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(File(entryName).name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier
                        .size(210.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFEEEEEE))
                        .border(1.dp, extras.border, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = entryName,
                        modifier = Modifier.size(180.dp)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = onExportSvg) {
                        Text("XML2SVG", color = extras.primaryGlow, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = onExportPng) {
                        Text("XML2PNG", color = extras.primaryGlow, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = onDismiss) {
                        Text("CLOSE", color = extras.textMuted, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Exact MT Manager MultiDex Picker Dialog (Collages 1 & 5).
 */
@Composable
fun MtMultiDexPickerDialog(
    dexEntries: List<String>,
    selectedDexEntries: Set<String>,
    onConfirmSelection: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    var draft by remember(dexEntries, selectedDexEntries) {
        mutableStateOf(selectedDexEntries.ifEmpty { dexEntries.toSet() })
    }
    val allSelected = draft.size == dexEntries.size && dexEntries.isNotEmpty()

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = extras.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .border(0.8.dp, extras.border, RoundedCornerShape(10.dp))
                .testTag("multidex_picker_dialog")
        ) {
            Column(modifier = Modifier.padding(top = 18.dp, start = 14.dp, end = 14.dp, bottom = 8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "MultiDex",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = extras.textPrimary
                    )
                    Text(
                        "${draft.size}/${dexEntries.size} selected",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = extras.primaryGlow
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider(color = extras.border.copy(alpha = 0.35f))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    dexEntries.forEach { name ->
                        val checked = name in draft
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .background(if (checked) extras.primaryGlow.copy(alpha = 0.08f) else Color.Transparent)
                                .clickable {
                                    draft = if (checked) draft - name else draft + name
                                }
                                .padding(horizontal = 4.dp)
                                .testTag("multidex_row_$name"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    draft = if (it) draft + name else draft - name
                                }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = name,
                                fontSize = 14.sp,
                                color = if (checked) extras.textPrimary else extras.textMuted,
                                fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal,
                                fontFamily = JetBrainsMonoFontFamily,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        HorizontalDivider(color = extras.border.copy(alpha = 0.16f), thickness = 0.5.dp)
                    }
                }
                HorizontalDivider(color = extras.border.copy(alpha = 0.35f))
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            draft = dexEntries.filter { it !in draft }.toSet()
                        },
                        modifier = Modifier.testTag("multidex_invert_btn")
                    ) {
                        Text(
                            "INVERT SELECTION",
                            color = extras.primaryGlow,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp
                        )
                    }
                    if (!allSelected) {
                        TextButton(
                            onClick = { draft = dexEntries.toSet() },
                            modifier = Modifier.testTag("multidex_all_btn")
                        ) {
                            Text("ALL", color = extras.secondaryGlow, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("multidex_cancel_btn")
                    ) {
                        Text("CANCEL", color = extras.textMuted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    TextButton(
                        enabled = draft.isNotEmpty(),
                        onClick = { onConfirmSelection(draft) },
                        modifier = Modifier.testTag("multidex_ok_btn")
                    ) {
                        Text(
                            "OK",
                            color = if (draft.isNotEmpty()) extras.primaryGlow else extras.textMuted,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}
