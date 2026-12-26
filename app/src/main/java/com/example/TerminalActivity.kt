package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.RootAndInstallerEngine
import com.example.core.TerminalSessionEngine
import com.example.data.PreferencesRepository
import com.example.ui.theme.ApkSplitTheme
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Standalone Terminal Emulator Activity shown independently in Android Recents.
 * Uses KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Default) without
 * singleLine=true restrictions so KK Keyboard and other IMEs with quick translation commit cleanly.
 */
class TerminalActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialDir = intent?.getStringExtra(EXTRA_INITIAL_DIR) ?: "/storage/emulated/0"
        val initialCmd = intent?.getStringExtra(EXTRA_INITIAL_CMD).orEmpty()
        val titleExtra = intent?.getStringExtra(EXTRA_TITLE) ?: "Terminal Simulator"
        val bootTheme = PreferencesRepository.readBootThemeMode(this)

        setContent {
            ApkSplitTheme(themeMode = bootTheme) {
                val extras = LocalNeonExtras.current
                val scope = rememberCoroutineScope()
                val engine = remember(initialDir) { TerminalSessionEngine(initialDir, "/storage/emulated/0") }
                val lines = remember { mutableStateListOf<String>() }
                var cwd by remember { mutableStateOf(engine.currentDir) }
                var command by remember { mutableStateOf(initialCmd) }
                var useRoot by remember { mutableStateOf(false) }
                var rootAvailable by remember { mutableStateOf(false) }
                var busy by remember { mutableStateOf(false) }
                val listState = rememberLazyListState()

                LaunchedEffect(Unit) {
                    rootAvailable = withContext(Dispatchers.IO) { RootAndInstallerEngine.isRootAvailable() }
                    lines.add("ApkSplit dev Terminal • cwd: $cwd")
                    if (initialCmd.isNotBlank()) {
                        lines.add("Preset ready (tap Run or edit): $initialCmd")
                    }
                }

                LaunchedEffect(lines.size) {
                    if (lines.isNotEmpty()) listState.animateScrollToItem(lines.lastIndex)
                }

                fun runCommand(raw: String) {
                    val clean = raw.trimEnd('\n', '\r')
                    if (clean.isBlank() || busy) return
                    if (clean.trim() == "clear") {
                        lines.clear()
                        command = ""
                        return
                    }
                    busy = true
                    lines.add("${if (useRoot && rootAvailable) "#" else "$"} $clean")
                    command = ""
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            engine.execute(clean, useRoot, rootAvailable)
                        }
                        cwd = res.cwd
                        if (res.output.isNotBlank()) {
                            res.output.split('\n').forEach { lines.add(it) }
                        }
                        if (res.exitCode != 0) {
                            lines.add("[exit ${res.exitCode}]")
                        }
                        busy = false
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(extras.background)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(extras.surface)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { finish() }, modifier = Modifier.testTag("terminal_close_btn")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close terminal", tint = extras.textPrimary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(titleExtra, color = extras.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(cwd, color = extras.textMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontFamily = JetBrainsMonoFontFamily)
                        }
                        if (rootAvailable) {
                            Surface(
                                color = if (useRoot) extras.warningGlow.copy(alpha = 0.25f) else extras.surfaceElevated,
                                shape = RoundedCornerShape(4.dp),
                                onClick = { useRoot = !useRoot },
                                modifier = Modifier.padding(end = 4.dp).border(0.6.dp, extras.border, RoundedCornerShape(4.dp))
                            ) {
                                Text(
                                    if (useRoot) "ROOT" else "USER",
                                    color = if (useRoot) extras.warningGlow else extras.textMuted,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                        IconButton(onClick = { lines.clear() }, modifier = Modifier.testTag("terminal_clear_btn")) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear terminal", tint = extras.textMuted)
                        }
                    }
                    HorizontalDivider(color = extras.border, thickness = 0.8.dp)

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        items(lines) { line ->
                            Text(
                                line,
                                color = when {
                                    line.startsWith("$ ") || line.startsWith("# ") -> extras.primaryGlow
                                    line.startsWith("[exit ") -> extras.warningGlow
                                    else -> extras.textPrimary
                                },
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMonoFontFamily,
                                lineHeight = 16.sp
                            )
                        }
                    }

                    HorizontalDivider(color = extras.border, thickness = 0.8.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(extras.surface)
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // KK keyboard IME-friendly input: no singleLine restriction & autoCorrectEnabled=false
                        OutlinedTextField(
                            value = command,
                            onValueChange = { next ->
                                if (next.endsWith("\n")) {
                                    runCommand(next)
                                } else {
                                    command = next
                                }
                            },
                            placeholder = { Text("Enter shell or ssh command...", fontSize = 12.sp) },
                            maxLines = 3,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.None,
                                autoCorrectEnabled = false,
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Default
                            ),
                            modifier = Modifier.weight(1f).testTag("terminal_input")
                        )
                        IconButton(
                            onClick = { runCommand(command) },
                            enabled = !busy,
                            modifier = Modifier.testTag("terminal_run_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Run command", tint = extras.primaryGlow)
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                }
            }
        }
    }

    companion object {
        const val EXTRA_INITIAL_DIR = "extra_initial_dir"
        const val EXTRA_INITIAL_CMD = "extra_initial_cmd"
        const val EXTRA_TITLE = "extra_title"
    }
}
