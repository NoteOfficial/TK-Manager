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
import com.example.data.AppPreferences
import com.example.data.BookmarkRecord
import com.example.data.StorageAccessMode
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

                    // 4. Optional System Permissions
                    item {
                        PrefGroupCard(title = strings.prefOptionalPermissions) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(strings.prefOverlayPerm, style = MaterialTheme.typography.bodyMedium, color = extras.textPrimary)
                                    Text(
                                        text = if (hasOverlayPermission) "Granted" else "Not granted",
                                        fontSize = 11.sp,
                                        color = if (hasOverlayPermission) extras.successGlow else extras.textMuted
                                    )
                                }
                                OutlinedButton(onClick = onRequestOverlayPermission, modifier = Modifier.height(48.dp)) {
                                    Text(if (hasOverlayPermission) "Manage" else "Grant")
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(strings.prefAccessibilityPerm, style = MaterialTheme.typography.bodyMedium, color = extras.textPrimary)
                                    Text(
                                        text = if (hasAccessibilityEnabled) "Enabled" else "Optional (Disabled)",
                                        fontSize = 11.sp,
                                        color = if (hasAccessibilityEnabled) extras.successGlow else extras.textMuted
                                    )
                                }
                                OutlinedButton(onClick = onOpenAccessibilitySettings, modifier = Modifier.height(48.dp)) {
                                    Text("Settings")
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
