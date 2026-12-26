package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.core.FileListExportEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun FileListExportModal(
    targetPath: String,
    isArchive: Boolean,
    exportDir: File,
    onStatusNotice: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val targetFile = remember(targetPath) { File(targetPath) }

    var format by remember { mutableStateOf(FileListExportEngine.ExportFormat.TREE_VIEW) }
    var includeSize by remember { mutableStateOf(true) }
    var includeHidden by remember { mutableStateOf(false) }
    var outputText by remember { mutableStateOf("Generating file list...") }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(targetPath, isArchive, format, includeSize, includeHidden) {
        busy = true
        outputText = withContext(Dispatchers.IO) {
            if (isArchive) {
                FileListExportEngine.exportArchive(targetFile, format, includeSize)
            } else {
                FileListExportEngine.exportDirectory(targetFile, format, includeHidden, includeSize, 5)
            }
        }
        busy = false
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
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("export_list_close")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.primaryGlow)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Export File List", color = extras.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(
                            "${if (isArchive) "Archive: " else ""}${targetFile.name}",
                            color = extras.primaryGlow,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HorizontalDivider(color = extras.border)

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        FileListExportEngine.ExportFormat.TREE_VIEW to "TREE",
                        FileListExportEngine.ExportFormat.FLAT_LIST to "FLAT",
                        FileListExportEngine.ExportFormat.MARKDOWN_TREE to "MARKDOWN"
                    ).forEach { (fmt, label) ->
                        val active = format == fmt
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .background(if (active) extras.primaryGlow.copy(alpha = 0.2f) else extras.surface, RoundedCornerShape(4.dp))
                                .border(0.8.dp, if (active) extras.primaryGlow else extras.border, RoundedCornerShape(4.dp))
                                .clickable { format = fmt },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = if (active) extras.primaryGlow else extras.textMuted)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { includeSize = !includeSize }) {
                        Checkbox(checked = includeSize, onCheckedChange = { includeSize = it })
                        Text("Sizes", color = extras.textPrimary, fontSize = 12.sp)
                    }
                    if (!isArchive) {
                        Spacer(Modifier.width(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { includeHidden = !includeHidden }) {
                            Checkbox(checked = includeHidden, onCheckedChange = { includeHidden = it })
                            Text("Hidden", color = extras.textPrimary, fontSize = 12.sp)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .background(extras.surface, RoundedCornerShape(4.dp))
                        .border(0.6.dp, extras.border, RoundedCornerShape(4.dp))
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(
                        outputText,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = extras.textPrimary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("File List", outputText))
                            onStatusNotice("Copied file list to clipboard")
                        },
                        enabled = !busy,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy", tint = extras.primaryGlow)
                        Spacer(Modifier.width(6.dp))
                        Text("Copy", color = extras.primaryGlow)
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                val ext = if (format == FileListExportEngine.ExportFormat.MARKDOWN_TREE) "md" else "txt"
                                val outFile = File(exportDir, "${targetFile.nameWithoutExtension}_list_${FileListExportEngine.timestampSuffix()}.$ext")
                                val res = withContext(Dispatchers.IO) { FileListExportEngine.saveToFile(outFile, outputText) }
                                onStatusNotice(res.message)
                            }
                        },
                        enabled = !busy,
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("export_list_save_btn")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = "Save file", tint = extras.background)
                        Spacer(Modifier.width(6.dp))
                        Text("Save File", color = extras.background, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
