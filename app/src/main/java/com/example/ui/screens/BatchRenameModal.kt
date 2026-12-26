package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.BatchRenameEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun BatchRenameModal(
    selectedPaths: List<String>,
    onDismiss: () -> Unit,
    onCompleted: (String) -> Unit
) {
    val extras = LocalNeonExtras.current
    val scope = rememberCoroutineScope()
    val files = remember(selectedPaths) { selectedPaths.map { File(it) }.filter { it.exists() } }

    var pattern by remember { mutableStateOf("{name}.{ext}") }
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var startIndexText by remember { mutableStateOf("1") }
    var busy by remember { mutableStateOf(false) }

    val startIndex = startIndexText.toIntOrNull() ?: 1
    val preview = remember(files, pattern, findText, replaceText, startIndex) {
        BatchRenameEngine.previewPattern(files, pattern, findText, replaceText, startIndex)
    }
    val hasConflict = preview.any { it.conflict }
    val swapCount = preview.count { it.swapOrCycle }

    BackHandler { onDismiss() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extras.surface,
        shape = RoundedCornerShape(4.dp),
        title = {
            Text(
                "Batch Rename (${files.size} items)",
                color = extras.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Tokens: {name} {ext} {index} {index2} {index3}",
                    color = extras.textMuted,
                    fontSize = 10.sp
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = { Text("Pattern") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("batch_rename_pattern")
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = findText,
                        onValueChange = { findText = it },
                        label = { Text("Find") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = replaceText,
                        onValueChange = { replaceText = it },
                        label = { Text("Replace") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = startIndexText,
                        onValueChange = { startIndexText = it.filter { c -> c.isDigit() } },
                        label = { Text("#") },
                        singleLine = true,
                        modifier = Modifier.width(64.dp)
                    )
                }
                if (swapCount > 0) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Swap/cycle detected ($swapCount): safe 2-phase UUID staging enabled.",
                        color = extras.successGlow,
                        fontSize = 11.sp
                    )
                }
                if (hasConflict) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "External conflict found! Adjust pattern before renaming.",
                        color = extras.warningGlow,
                        fontSize = 11.sp
                    )
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .background(extras.background, RoundedCornerShape(4.dp))
                        .border(0.6.dp, extras.border, RoundedCornerShape(4.dp))
                ) {
                    items(preview) { item ->
                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp)) {
                            Text(
                                item.oldName,
                                color = extras.textMuted,
                                fontSize = 10.sp,
                                fontFamily = JetBrainsMonoFontFamily,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "→ ${item.newName}",
                                    color = when {
                                        item.conflict -> extras.warningGlow
                                        item.swapOrCycle -> extras.secondaryGlow
                                        else -> extras.successGlow
                                    },
                                    fontSize = 11.sp,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (item.swapOrCycle) {
                                    Text("SWAP", color = extras.secondaryGlow, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        HorizontalDivider(color = extras.border, thickness = 0.4.dp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    busy = true
                    scope.launch {
                        val res = withContext(Dispatchers.IO) { BatchRenameEngine.executeSwapSafe(preview) }
                        busy = false
                        onCompleted(res.message)
                    }
                },
                enabled = !busy && !hasConflict && preview.isNotEmpty(),
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                modifier = Modifier.testTag("batch_rename_confirm")
            ) {
                Text(if (busy) "Renaming..." else "Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = extras.textMuted) }
        }
    )
}
