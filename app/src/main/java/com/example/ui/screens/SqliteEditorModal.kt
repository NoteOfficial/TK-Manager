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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.SqliteEditorEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class SqliteTab { DATA, SCHEMA, SQL }

@Composable
fun SqliteEditorModal(
    dbPath: String,
    onDismiss: () -> Unit,
    onStatusNotice: (String) -> Unit
) {
    val extras = LocalNeonExtras.current
    val scope = rememberCoroutineScope()
    val dbFile = remember(dbPath) { File(dbPath) }

    var tables by remember { mutableStateOf<List<SqliteEditorEngine.TableInfo>>(emptyList()) }
    var selectedTable by remember { mutableStateOf<String?>(null) }
    var activeTab by remember { mutableStateOf(SqliteTab.DATA) }
    var schema by remember { mutableStateOf<List<SqliteEditorEngine.ColumnInfo>>(emptyList()) }
    var queryResult by remember { mutableStateOf<SqliteEditorEngine.QueryResult?>(null) }
    var sqlText by remember { mutableStateOf("SELECT name, type FROM sqlite_master ORDER BY name;") }
    var sqlResult by remember { mutableStateOf<SqliteEditorEngine.QueryResult?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var pageOffset by remember { mutableIntStateOf(0) }
    val pageSize = 50
    var statusText by remember { mutableStateOf("Loading database...") }

    var editingRow by remember { mutableStateOf<SqliteEditorEngine.RowRecord?>(null) }
    var insertingRow by remember { mutableStateOf(false) }

    fun reloadTables() {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching { SqliteEditorEngine.listTables(dbFile) }
            }
            loaded.onSuccess { list ->
                tables = list
                if (selectedTable == null && list.isNotEmpty()) {
                    selectedTable = list.first().name
                }
                statusText = "${list.size} table(s)/view(s) • Full edit enabled"
            }.onFailure {
                statusText = "Open error: ${it.message}"
            }
        }
    }

    fun reloadTableContent(tbl: String, offset: Int = pageOffset, search: String = searchQuery) {
        scope.launch {
            val (cols, res) = withContext(Dispatchers.IO) {
                val sc = runCatching { SqliteEditorEngine.getTableSchema(dbFile, tbl) }.getOrDefault(emptyList())
                val qr = SqliteEditorEngine.loadRows(dbFile, tbl, search, offset, pageSize)
                sc to qr
            }
            schema = cols
            queryResult = res
            statusText = res.message
        }
    }

    LaunchedEffect(dbPath) { reloadTables() }
    LaunchedEffect(selectedTable, pageOffset) {
        selectedTable?.let { reloadTableContent(it, pageOffset, searchQuery) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        BackHandler {
            when {
                editingRow != null -> editingRow = null
                insertingRow -> insertingRow = false
                else -> onDismiss()
            }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(extras.background)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(extras.surface)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("sqlite_back_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close SQLite editor", tint = extras.textPrimary)
                }
                Icon(Icons.Filled.Storage, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        dbFile.name,
                        color = extras.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(statusText, color = extras.textMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(
                    onClick = {
                        reloadTables()
                        selectedTable?.let { reloadTableContent(it) }
                    },
                    modifier = Modifier.testTag("sqlite_refresh_btn")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh database", tint = extras.primaryGlow)
                }
            }
            HorizontalDivider(color = extras.border, thickness = 0.8.dp)

            // Table selector chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(extras.surfaceElevated)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                tables.forEach { t ->
                    val selected = t.name == selectedTable
                    Surface(
                        color = if (selected) extras.primaryGlow.copy(alpha = 0.22f) else extras.surface,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .border(0.8.dp, if (selected) extras.primaryGlow else extras.border, RoundedCornerShape(4.dp))
                            .clickable {
                                selectedTable = t.name
                                pageOffset = 0
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            "${t.name} (${t.rowCount})",
                            color = if (selected) extras.primaryGlow else extras.textPrimary,
                            fontSize = 11.sp,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                }
            }

            // Tab bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(extras.surface)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SqliteTab.entries.forEach { tab ->
                    val active = tab == activeTab
                    Surface(
                        color = if (active) extras.primaryGlow else extras.surfaceElevated,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .clickable { activeTab = tab }
                            .padding(horizontal = 14.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                tab.name,
                                color = if (active) extras.background else extras.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (activeTab == SqliteTab.DATA && selectedTable != null) {
                    OutlinedButton(
                        onClick = { insertingRow = true },
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.testTag("sqlite_insert_row_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Insert row", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Row", fontSize = 11.sp)
                    }
                }
            }
            HorizontalDivider(color = extras.border, thickness = 0.8.dp)

            when (activeTab) {
                SqliteTab.DATA -> {
                    // Search row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            placeholder = { Text("Filter rows...", fontSize = 12.sp) },
                            modifier = Modifier.weight(1f).testTag("sqlite_search_input")
                        )
                        IconButton(
                            onClick = {
                                pageOffset = 0
                                selectedTable?.let { reloadTableContent(it, 0, searchQuery) }
                            },
                            modifier = Modifier.testTag("sqlite_search_btn")
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = "Search rows", tint = extras.primaryGlow)
                        }
                    }

                    val res = queryResult
                    if (res == null || res.rows.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(
                                if (tables.isEmpty()) "No tables found in database." else "No rows match.",
                                color = extras.textMuted,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            itemsIndexed(res.rows) { idx, row ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (idx % 2 == 0) extras.background else extras.surface)
                                        .clickable { if (res.hasRowId) editingRow = row }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        if (row.rowId >= 0) "ROW #${row.rowId}" else "ROW ${pageOffset + idx + 1}",
                                        color = extras.primaryGlow,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                    val preview = res.columns.indices.joinToString(" | ") { ci ->
                                        val v = row.values.getOrElse(ci) { "" }
                                        "${res.columns[ci]}=${v.take(36)}"
                                    }
                                    Text(
                                        preview,
                                        color = extras.textPrimary,
                                        fontSize = 11.sp,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                HorizontalDivider(color = extras.border, thickness = 0.5.dp)
                            }
                        }
                        // Pagination bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(extras.surface)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = { pageOffset = (pageOffset - pageSize).coerceAtLeast(0) },
                                enabled = pageOffset > 0
                            ) {
                                Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous page")
                            }
                            Text(
                                "${pageOffset + 1}-${(pageOffset + res.rows.size)} / ${res.totalRows}",
                                color = extras.textMuted,
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                            IconButton(
                                onClick = { pageOffset += pageSize },
                                enabled = pageOffset + pageSize < res.totalRows
                            ) {
                                Icon(Icons.Filled.ChevronRight, contentDescription = "Next page")
                            }
                        }
                    }
                }

                SqliteTab.SCHEMA -> {
                    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth().padding(8.dp)) {
                        items(schema) { col ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(extras.surface, RoundedCornerShape(4.dp))
                                    .border(0.6.dp, extras.border, RoundedCornerShape(4.dp))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(col.name, color = extras.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = JetBrainsMonoFontFamily)
                                    Text(
                                        buildString {
                                            append(col.type.ifBlank { "ANY" })
                                            if (col.primaryKey) append(" • PK")
                                            if (col.notNull) append(" • NOT NULL")
                                            if (col.defaultValue != null) append(" • DEFAULT=${col.defaultValue}")
                                        },
                                        color = extras.textMuted,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                }

                SqliteTab.SQL -> {
                    Column(modifier = Modifier.weight(1f).fillMaxWidth().padding(10.dp)) {
                        OutlinedTextField(
                            value = sqlText,
                            onValueChange = { sqlText = it },
                            label = { Text("SQL Statement") },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth().testTag("sqlite_sql_input")
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                scope.launch {
                                    val r = withContext(Dispatchers.IO) { SqliteEditorEngine.executeSql(dbFile, sqlText) }
                                    sqlResult = r
                                    statusText = r.message
                                    onStatusNotice(r.message)
                                    if (r.success && r.columns.isEmpty()) reloadTables()
                                }
                            },
                            shape = RoundedCornerShape(4.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                            modifier = Modifier.fillMaxWidth().testTag("sqlite_run_sql_btn")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Execute SQL")
                        }
                        Spacer(Modifier.height(8.dp))
                        val sr = sqlResult
                        if (sr != null) {
                            Text(
                                sr.message,
                                color = if (sr.success) extras.successGlow else extras.warningGlow,
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                            Spacer(Modifier.height(6.dp))
                            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                itemsIndexed(sr.rows) { _, row ->
                                    Text(
                                        sr.columns.indices.joinToString(" | ") { ci ->
                                            "${sr.columns[ci]}=${row.values.getOrElse(ci) { "" }}"
                                        },
                                        color = extras.textPrimary,
                                        fontSize = 11.sp,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    )
                                    HorizontalDivider(color = extras.border, thickness = 0.5.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Edit existing row dialog
    val activeRow = editingRow
    val tbl = selectedTable
    if (activeRow != null && tbl != null) {
        val cols = queryResult?.columns.orEmpty()
        SqliteRowFormDialog(
            title = "Edit Row #${activeRow.rowId}",
            columns = cols,
            initialValues = activeRow.values,
            initialNulls = activeRow.nullFlags.toList(),
            showDelete = true,
            onDismiss = { editingRow = null },
            onDelete = {
                scope.launch {
                    val r = withContext(Dispatchers.IO) { SqliteEditorEngine.deleteRow(dbFile, tbl, activeRow.rowId) }
                    onStatusNotice(r.message)
                    editingRow = null
                    reloadTableContent(tbl)
                }
            },
            onSave = { vals, nulls ->
                scope.launch {
                    val r = withContext(Dispatchers.IO) {
                        SqliteEditorEngine.updateRow(dbFile, tbl, activeRow.rowId, cols, vals, nulls.toBooleanArray())
                    }
                    onStatusNotice(r.message)
                    editingRow = null
                    reloadTableContent(tbl)
                }
            }
        )
    }

    if (insertingRow && tbl != null) {
        val cols = schema.map { it.name }.ifEmpty { queryResult?.columns.orEmpty() }
        SqliteRowFormDialog(
            title = "Insert into $tbl",
            columns = cols,
            initialValues = List(cols.size) { "" },
            initialNulls = List(cols.size) { false },
            showDelete = false,
            onDismiss = { insertingRow = false },
            onDelete = {},
            onSave = { vals, nulls ->
                scope.launch {
                    val r = withContext(Dispatchers.IO) {
                        SqliteEditorEngine.insertRow(dbFile, tbl, cols, vals, nulls.toBooleanArray())
                    }
                    onStatusNotice(r.message)
                    insertingRow = false
                    reloadTables()
                    reloadTableContent(tbl)
                }
            }
        )
    }
}

@Composable
private fun SqliteRowFormDialog(
    title: String,
    columns: List<String>,
    initialValues: List<String>,
    initialNulls: List<Boolean>,
    showDelete: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSave: (List<String>, List<Boolean>) -> Unit
) {
    val extras = LocalNeonExtras.current
    val values = remember(columns, initialValues) {
        mutableStateListOf<String>().apply {
            columns.indices.forEach { i -> add(initialValues.getOrElse(i) { "" }) }
        }
    }
    val nulls = remember(columns, initialNulls) {
        mutableStateListOf<Boolean>().apply {
            columns.indices.forEach { i -> add(initialNulls.getOrElse(i) { false }) }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extras.surface,
        shape = RoundedCornerShape(4.dp),
        title = { Text(title, color = extras.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            LazyColumn(modifier = Modifier.fillMaxWidth().height(320.dp)) {
                itemsIndexed(columns) { idx, col ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = if (nulls[idx]) "" else values[idx],
                            onValueChange = {
                                nulls[idx] = false
                                values[idx] = it
                            },
                            label = { Text(col, fontSize = 11.sp) },
                            enabled = !nulls[idx],
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(4.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Checkbox(checked = nulls[idx], onCheckedChange = { nulls[idx] = it })
                            Text("NULL", fontSize = 9.sp, color = extras.textMuted)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(values.toList(), nulls.toList()) },
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                modifier = Modifier.testTag("sqlite_save_row_btn")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                if (showDelete) {
                    TextButton(onClick = onDelete, modifier = Modifier.testTag("sqlite_delete_row_btn")) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete row", tint = extras.warningGlow, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("Delete", color = extras.warningGlow)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel", color = extras.textMuted) }
            }
        }
    )
}
