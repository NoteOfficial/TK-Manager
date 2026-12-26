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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SubdirectoryArrowRight
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.SmaliDexEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras

internal val DexBadgeClassBlue = Color(0xFF2B7CE9)
internal val DexBadgeFieldAmber = Color(0xFFE09119)
internal val DexBadgeMethodRed = Color(0xFFE24C4C)
internal val DexBadgeStringGreen = Color(0xFF39A853)

@Composable
internal fun DexCircleBadge(letter: String, color: Color, sizeDp: Dp = 24.dp) {
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter,
            color = Color.White,
            fontSize = (sizeDp.value * 0.50f).sp,
            fontWeight = FontWeight.Bold
        )
    }
}

private sealed class DexTreeRow {
    data class Folder(val fullPrefix: String, val name: String, val depth: Int, val count: Int) : DexTreeRow()
    data class ClassItem(val cls: SmaliDexEngine.DexClassInfo, val depth: Int) : DexTreeRow()
}

@Composable
internal fun DexFolderTile(sizeDp: Dp = 30.dp) {
    val extras = LocalNeonExtras.current
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(6.dp))
            .background(extras.surfaceElevated),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Folder,
            contentDescription = null,
            tint = extras.textPrimary.copy(alpha = 0.88f),
            modifier = Modifier.size(sizeDp * 0.62f)
        )
    }
}

@Composable
internal fun DexFlatCheckbox(
    checked: Boolean,
    onToggle: () -> Unit,
    label: String,
    labelColor: Color = Color.Unspecified
) {
    val extras = LocalNeonExtras.current
    val resolvedLabelColor = if (labelColor == Color.Unspecified) extras.textPrimary else labelColor
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (checked) extras.primaryGlow else Color.Transparent)
                .border(
                    width = 1.6.dp,
                    color = if (checked) extras.primaryGlow else extras.textMuted,
                    shape = RoundedCornerShape(2.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = if (extras.isDark) extras.background else Color.White,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = resolvedLabelColor
        )
    }
}

@Composable
internal fun DexExplorerPackageTree(
    classes: List<SmaliDexEngine.DexClassInfo>,
    filterQuery: String,
    onOpenClass: (String) -> Unit,
    classOriginMap: Map<String, String> = emptyMap(),
    showOriginBadge: Boolean = false
) {
    val extras = LocalNeonExtras.current
    val expandedPrefixes = remember { mutableStateMapOf<String, Boolean>() }
    var expandEpoch by remember { mutableIntStateOf(0) }

    val rows = remember(classes, filterQuery, expandEpoch) {
        if (filterQuery.isNotBlank()) {
            classes.filter {
                it.descriptor.contains(filterQuery, true) || it.simpleName.contains(filterQuery, true)
            }.take(300).map { DexTreeRow.ClassItem(it, 0) }
        } else {
            val out = mutableListOf<DexTreeRow>()
            fun buildLevel(prefix: String, depth: Int, list: List<SmaliDexEngine.DexClassInfo>) {
                val folders = linkedMapOf<String, MutableList<SmaliDexEngine.DexClassInfo>>()
                val direct = mutableListOf<SmaliDexEngine.DexClassInfo>()
                for (c in list) {
                    val pkg = c.packageName.trim('.').trim()
                    val rel = when {
                        prefix.isEmpty() -> pkg
                        pkg == prefix -> ""
                        pkg.startsWith("$prefix.") -> pkg.removePrefix("$prefix.")
                        else -> ""
                    }
                    if (rel.isEmpty()) {
                        direct.add(c)
                    } else {
                        val seg = rel.substringBefore('.')
                        val childPrefix = if (prefix.isEmpty()) seg else "$prefix.$seg"
                        folders.getOrPut(childPrefix) { mutableListOf() }.add(c)
                    }
                }
                folders.entries.sortedBy { it.key.lowercase() }.forEach { (childPrefix, subList) ->
                    val segName = childPrefix.substringAfterLast('.')
                    out.add(DexTreeRow.Folder(childPrefix, segName, depth, subList.size))
                    if (expandedPrefixes[childPrefix] == true) {
                        buildLevel(childPrefix, depth + 1, subList)
                    }
                }
                direct.sortedBy { it.simpleName.lowercase() }.forEach { cls ->
                    out.add(DexTreeRow.ClassItem(cls, depth))
                }
            }
            buildLevel("", 0, classes)
            out
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(extras.background)
    ) {
        items(
            rows,
            key = {
                when (it) {
                    is DexTreeRow.Folder -> "fld_${it.fullPrefix}"
                    is DexTreeRow.ClassItem -> "cls_${it.cls.descriptor}_${classOriginMap[it.cls.descriptor].orEmpty()}"
                }
            }
        ) { row ->
            when (row) {
                is DexTreeRow.Folder -> {
                    val isExp = expandedPrefixes[row.fullPrefix] == true
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable {
                                expandedPrefixes[row.fullPrefix] = !isExp
                                expandEpoch++
                            }
                            .padding(start = (6 + row.depth * 18).dp, end = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isExp) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = if (isExp) "Collapse" else "Expand",
                            tint = extras.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        DexFolderTile(sizeDp = 30.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = row.name,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Normal,
                            color = extras.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is DexTreeRow.ClassItem -> {
                    val originDex = classOriginMap[row.cls.descriptor]
                    val shortTag = originDex?.let {
                        val num = it.removePrefix("classes").removeSuffix(".dex")
                        if (num.isEmpty()) "d1" else "d$num"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable { onOpenClass(row.cls.descriptor) }
                            .padding(start = (28 + row.depth * 18).dp, end = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DexCircleBadge("C", DexBadgeClassBlue, sizeDp = 28.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = row.cls.simpleName,
                            fontSize = 14.5.sp,
                            color = extras.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (showOriginBadge && shortTag != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = shortTag,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = extras.primaryGlow
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DexSearchResultsTree(
    hits: List<SmaliDexEngine.SearchHit>,
    originMap: Map<String, String>,
    isMultiDexActive: Boolean,
    onOpenClass: (String) -> Unit
) {
    val extras = LocalNeonExtras.current
    val grouped = remember(hits) {
        val map = linkedMapOf<String, MutableList<SmaliDexEngine.SearchHit>>()
        for (h in hits) {
            val desc = h.classDescriptor
            val pkg = if (desc.startsWith("L") && desc.contains("/")) {
                desc.removePrefix("L").substringBeforeLast('/').replace('/', '.')
            } else {
                h.location.ifBlank { "(default)" }
            }
            map.getOrPut(pkg) { mutableListOf() }.add(h)
        }
        map.entries.toList()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(extras.background)
    ) {
        grouped.forEach { (pkgName, pkgHits) ->
            item(key = "sr_pkg_$pkgName") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.SubdirectoryArrowRight,
                        contentDescription = null,
                        tint = extras.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    DexFolderTile(sizeDp = 30.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = pkgName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = extras.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            items(pkgHits.distinctBy { it.classDescriptor + "|" + it.preview }, key = { "sr_${pkgName}_${it.classDescriptor}_${it.preview.hashCode()}" }) { hit ->
                val simpleName = if (hit.classDescriptor.isNotEmpty()) {
                    hit.classDescriptor.substringAfterLast('/').removeSuffix(";")
                } else {
                    hit.location
                }
                val originDex = originMap[hit.classDescriptor]
                val hitTag = originDex?.let {
                    val n = it.removePrefix("classes").removeSuffix(".dex")
                    if (n.isEmpty()) "d1" else "d$n"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clickable { if (hit.classDescriptor.isNotEmpty()) onOpenClass(hit.classDescriptor) }
                        .padding(start = 36.dp, end = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DexCircleBadge("C", DexBadgeClassBlue, sizeDp = 28.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = simpleName,
                                fontSize = 14.5.sp,
                                color = extras.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isMultiDexActive && hitTag != null) {
                                Text(
                                    text = hitTag,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    color = extras.primaryGlow,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (hit.preview.isNotBlank() && hit.preview != simpleName) {
                            Text(
                                text = hit.preview,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = extras.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

internal data class SmaliNavSymbol(
    val kind: Char, // 'C', 'F', 'M'
    val title: String,
    val subtitle: String,
    val rawSignature: String,
    val lineNumber: Int
)

internal fun parseSmaliNavSymbols(classDescriptor: String, smaliContent: String): List<SmaliNavSymbol> {
    val result = mutableListOf<SmaliNavSymbol>()
    val simpleName = classDescriptor.substringAfterLast('/').removeSuffix(";")
    result.add(SmaliNavSymbol('C', simpleName, classDescriptor, classDescriptor, 1))
    val lines = smaliContent.split('\n')
    for (idx in lines.indices) {
        val t = lines[idx].trim()
        when {
            t.startsWith(".field ") -> {
                val spec = t.substringAfterLast(' ').substringBefore('=').trim()
                val name = spec.substringBefore(':')
                val type = spec.substringAfter(':', "")
                result.add(SmaliNavSymbol('F', name, type, "$classDescriptor->$spec", idx + 1))
            }
            t.startsWith(".method ") -> {
                val spec = t.substringAfterLast(' ').trim()
                val name = spec.substringBefore('(')
                val sig = "(" + spec.substringAfter('(', "")
                result.add(SmaliNavSymbol('M', name, sig, "$classDescriptor->$spec", idx + 1))
            }
        }
    }
    return result
}

@Composable
internal fun DexNavigationPopupDialog(
    classDescriptor: String,
    smaliContent: String,
    onJumpToLine: (Int) -> Unit,
    onOpenMemberMenu: (SmaliNavSymbol) -> Unit,
    onSwitchTab: () -> Unit,
    onOpenPreferences: () -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val allSymbols = remember(classDescriptor, smaliContent) {
        parseSmaliNavSymbols(classDescriptor, smaliContent)
    }
    var filter by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }

    val filtered = remember(allSymbols, filter) {
        if (filter.isBlank()) allSymbols
        else allSymbols.filter { it.title.contains(filter, true) || it.subtitle.contains(filter, true) }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = extras.surfaceElevated,
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .heightIn(max = 560.dp)
                .border(0.8.dp, extras.border, RoundedCornerShape(4.dp))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showSearch) {
                        OutlinedTextField(
                            value = filter,
                            onValueChange = { filter = it },
                            placeholder = { Text("Filter class/field/method...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { filter = ""; showSearch = false }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear", tint = extras.textMuted)
                        }
                    } else {
                        Text(
                            "Navigation",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = extras.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { showSearch = true }) {
                            Icon(Icons.Filled.Search, contentDescription = "Search symbols", tint = extras.textPrimary)
                        }
                    }
                }
                HorizontalDivider(color = extras.border.copy(alpha = 0.35f))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 120.dp, max = 420.dp)
                ) {
                    items(filtered, key = { "${it.kind}_${it.lineNumber}_${it.title}" }) { sym ->
                        val badgeColor = when (sym.kind) {
                            'C' -> DexBadgeClassBlue
                            'F' -> DexBadgeFieldAmber
                            else -> DexBadgeMethodRed
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .clickable { onOpenMemberMenu(sym) }
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DexCircleBadge(sym.kind.toString(), badgeColor, sizeDp = 24.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = highlightQuery(sym.title, filter, extras.primaryGlow),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = extras.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = sym.subtitle,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.5.sp,
                                    color = extras.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(onClick = {
                                onJumpToLine(sym.lineNumber)
                                onDismiss()
                            }) {
                                Text("L${sym.lineNumber}", fontSize = 10.5.sp, color = extras.primaryGlow)
                            }
                        }
                        HorizontalDivider(color = extras.border.copy(alpha = 0.2f), thickness = 0.5.dp)
                    }
                }

                HorizontalDivider(color = extras.border, thickness = 0.8.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { onDismiss(); onSwitchTab() }) {
                        Text("SWITCH", color = extras.primaryGlow, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = { onDismiss(); onOpenPreferences() }) {
                        Text("PREFERENCES", color = extras.primaryGlow, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    }
                    TextButton(onClick = onDismiss) {
                        Text("CLOSE", color = extras.primaryGlow, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    }
                }
            }
        }
    }
}

private fun highlightQuery(text: String, query: String, color: Color): AnnotatedString {
    if (query.isBlank()) return AnnotatedString(text)
    val start = text.indexOf(query, ignoreCase = true)
    if (start < 0) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        addStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold), start, start + query.length)
    }
}

@Composable
internal fun DexMemberActionMenuDialog(
    symbol: SmaliNavSymbol,
    onJumpToLine: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val clipboard = LocalClipboardManager.current
    val classDot = symbol.rawSignature.substringBefore("->").removePrefix("L").removeSuffix(";").replace('/', '.')
    val memberName = symbol.title

    val actions: List<Pair<String, () -> Unit>> = when (symbol.kind) {
        'C' -> listOf(
            "Jump to declaration (L${symbol.lineNumber})" to { onJumpToLine(symbol.lineNumber) },
            "Copy class signature" to { clipboard.setText(AnnotatedString(symbol.rawSignature)) },
            "Copy Java class name" to { clipboard.setText(AnnotatedString(classDot)) },
            "Copy as Frida snippet" to {
                clipboard.setText(AnnotatedString("Java.perform(() => {\n  const cls = Java.use('$classDot');\n});"))
            },
            "Copy as Xposed snippet" to {
                clipboard.setText(AnnotatedString("XposedHelpers.findClass(\"$classDot\", lpparam.classLoader);"))
            }
        )
        'F' -> listOf(
            "Jump to field (L${symbol.lineNumber})" to { onJumpToLine(symbol.lineNumber) },
            "Copy field signature" to { clipboard.setText(AnnotatedString(symbol.rawSignature)) },
            "Copy field get code" to { clipboard.setText(AnnotatedString("iget-object v0, p0, ${symbol.rawSignature}")) },
            "Copy field put code" to { clipboard.setText(AnnotatedString("iput-object v0, p0, ${symbol.rawSignature}")) },
            "Copy as Frida snippet" to {
                clipboard.setText(AnnotatedString("Java.use('$classDot').$memberName.value"))
            },
            "Copy as Xposed snippet" to {
                clipboard.setText(AnnotatedString("XposedHelpers.getObjectField(thisObject, \"$memberName\");"))
            }
        )
        else -> listOf(
            "Jump to method (L${symbol.lineNumber})" to { onJumpToLine(symbol.lineNumber) },
            "Copy method signature" to { clipboard.setText(AnnotatedString(symbol.rawSignature)) },
            "Copy method invoke code" to { clipboard.setText(AnnotatedString("invoke-virtual {p0}, ${symbol.rawSignature}")) },
            "Copy as Frida snippet" to {
                clipboard.setText(AnnotatedString("Java.use('$classDot').$memberName.implementation = function() {\n  return this.$memberName.apply(this, arguments);\n};"))
            },
            "Copy as Xposed snippet" to {
                clipboard.setText(AnnotatedString("XposedHelpers.findAndHookMethod(\"$classDot\", lpparam.classLoader, \"$memberName\", new XC_MethodHook() {});"))
            }
        )
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = extras.surfaceElevated,
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .border(0.8.dp, extras.border, RoundedCornerShape(4.dp))
        ) {
            Column(modifier = Modifier.padding(vertical = 10.dp)) {
                Text(
                    "Menu",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = extras.textPrimary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
                Text(
                    symbol.title,
                    fontSize = 12.sp,
                    color = extras.primaryGlow,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
                )
                HorizontalDivider(color = extras.border, thickness = 0.8.dp, modifier = Modifier.padding(vertical = 4.dp))
                actions.forEach { (label, action) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable {
                                action()
                                onDismiss()
                            }
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, fontSize = 14.5.sp, color = extras.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
internal fun DexMtSearchDialog(
    initialQuery: String,
    initialScope: SmaliDexEngine.SearchScope,
    initialMatchCase: Boolean,
    initialRegex: Boolean,
    initialExact: Boolean,
    history: List<String>,
    onDeleteHistory: (String) -> Unit,
    onSearch: (query: String, scope: SmaliDexEngine.SearchScope, matchCase: Boolean, regex: Boolean, exact: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var findQuery by remember { mutableStateOf(initialQuery) }
    var path by remember { mutableStateOf("/") }
    var excludeList by remember { mutableStateOf(false) }
    var scopeSel by remember { mutableStateOf(initialScope) }
    var searchSubdirs by remember { mutableStateOf(true) }
    var matchCase by remember { mutableStateOf(initialMatchCase) }
    var useRegex by remember { mutableStateOf(initialRegex) }
    var exactMatch by remember { mutableStateOf(initialExact) }
    var showHistoryMenu by remember { mutableStateOf(false) }
    var showTypeMenu by remember { mutableStateOf(false) }
    val favorites = remember { mutableStateOf(listOf("https://", "MainActivity", "CONTROL_URL")) }
    var showFavoritesOnly by remember { mutableStateOf(false) }
    val extras = LocalNeonExtras.current
    val accentBlue = extras.primaryGlow

    val scopeLabels = mapOf(
        SmaliDexEngine.SearchScope.SMALI to "Smali",
        SmaliDexEngine.SearchScope.CLASS to "Class name",
        SmaliDexEngine.SearchScope.FIELD to "Field name",
        SmaliDexEngine.SearchScope.METHOD to "Method name",
        SmaliDexEngine.SearchScope.STRING to "String",
        SmaliDexEngine.SearchScope.INTEGER to "Integer"
    )

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = extras.surfaceElevated,
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .border(0.8.dp, extras.border, RoundedCornerShape(4.dp))
                .testTag("dex_mt_search_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(top = 22.dp, start = 22.dp, end = 22.dp, bottom = 10.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Search", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)

                // Text to find + accent underline + history dropdown (with "My favorites")
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text("Text to find", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = extras.textMuted)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            BasicTextField(
                                value = findQuery,
                                onValueChange = { findQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(color = extras.textPrimary, fontSize = 15.sp),
                                cursorBrush = SolidColor(accentBlue),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                                    .testTag("dex_mt_search_input")
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.8.dp)
                                    .background(accentBlue)
                            )
                        }
                        Box {
                            IconButton(
                                onClick = {
                                    showFavoritesOnly = false
                                    showHistoryMenu = true
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ArrowDropDown,
                                    contentDescription = "Search history",
                                    tint = extras.textMuted
                                )
                            }
                            DropdownMenu(
                                expanded = showHistoryMenu,
                                onDismissRequest = { showHistoryMenu = false },
                                containerColor = extras.surface,
                                modifier = Modifier.width(260.dp)
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = if (showFavoritesOnly) "Back to history" else "My favorites",
                                                color = accentBlue,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Icon(
                                                imageVector = Icons.Filled.Favorite,
                                                contentDescription = null,
                                                tint = accentBlue,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    },
                                    onClick = { showFavoritesOnly = !showFavoritesOnly }
                                )
                                val itemsToShow = if (showFavoritesOnly) favorites.value else history
                                itemsToShow.forEach { h ->
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = h,
                                                    color = extras.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (!showFavoritesOnly) {
                                                    IconButton(
                                                        onClick = { onDeleteHistory(h) },
                                                        modifier = Modifier.size(36.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Close,
                                                            contentDescription = "Delete",
                                                            tint = extras.textMuted,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        },
                                        onClick = {
                                            findQuery = h
                                            showHistoryMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Path + Exclude list checkbox
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Path", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = extras.textMuted)
                        DexFlatCheckbox(
                            checked = excludeList,
                            onToggle = { excludeList = !excludeList },
                            label = "Exclude list",
                            labelColor = accentBlue
                        )
                    }
                    BasicTextField(
                        value = path,
                        onValueChange = { path = it },
                        singleLine = true,
                        textStyle = TextStyle(color = extras.textPrimary, fontSize = 15.sp),
                        cursorBrush = SolidColor(accentBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(extras.border)
                    )
                }

                // Search type dropdown
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Search type",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = extras.textPrimary,
                        modifier = Modifier.width(102.dp)
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable { showTypeMenu = true },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = scopeLabels[scopeSel] ?: scopeSel.name,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = extras.textPrimary
                            )
                            Icon(
                                imageVector = Icons.Filled.ArrowDropDown,
                                contentDescription = null,
                                tint = extras.textMuted
                            )
                        }
                        DropdownMenu(
                            expanded = showTypeMenu,
                            onDismissRequest = { showTypeMenu = false },
                            containerColor = extras.surface
                        ) {
                            SmaliDexEngine.SearchScope.entries.forEach { sc ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = scopeLabels[sc] ?: sc.name,
                                            color = if (sc == scopeSel) accentBlue else extras.textPrimary,
                                            fontWeight = if (sc == scopeSel) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        scopeSel = sc
                                        showTypeMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Checkboxes
                Column {
                    DexFlatCheckbox(searchSubdirs, { searchSubdirs = !searchSubdirs }, "Search subdirectories")
                    DexFlatCheckbox(matchCase, { matchCase = !matchCase }, "Match case")
                    DexFlatCheckbox(useRegex, { useRegex = !useRegex }, "Regex")
                    DexFlatCheckbox(exactMatch, { exactMatch = !exactMatch }, "Exactly match")
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("CANCEL", color = accentBlue, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(
                        onClick = {
                            if (findQuery.isNotEmpty()) {
                                onSearch(findQuery, scopeSel, matchCase, useRegex, exactMatch)
                                onDismiss()
                            }
                        },
                        modifier = Modifier.testTag("dex_mt_search_ok_btn")
                    ) {
                        Text("OK", color = accentBlue, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun DexMtReplaceDialog(
    initialFind: String,
    onReplace: (find: String, replace: String, matchCase: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var findTxt by remember { mutableStateOf(initialFind) }
    var replaceTxt by remember { mutableStateOf("") }
    var matchCase by remember { mutableStateOf(false) }
    var useRegex by remember { mutableStateOf(false) }
    var searchType by remember { mutableStateOf("String") }
    var showTypeMenu by remember { mutableStateOf(false) }
    val extras = LocalNeonExtras.current
    val accentBlue = extras.primaryGlow

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = extras.surfaceElevated,
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .border(0.8.dp, extras.border, RoundedCornerShape(4.dp))
        ) {
            Column(
                modifier = Modifier.padding(top = 22.dp, start = 22.dp, end = 22.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Replace", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                Column {
                    Text("Text to find", fontSize = 13.sp, color = extras.textMuted)
                    BasicTextField(
                        value = findTxt,
                        onValueChange = { findTxt = it },
                        singleLine = true,
                        textStyle = TextStyle(color = extras.textPrimary, fontSize = 15.sp),
                        cursorBrush = SolidColor(accentBlue),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                    )
                    Box(modifier = Modifier.fillMaxWidth().height(1.5.dp).background(accentBlue))
                }
                Column {
                    Text("Replace with", fontSize = 13.sp, color = extras.textMuted)
                    BasicTextField(
                        value = replaceTxt,
                        onValueChange = { replaceTxt = it },
                        singleLine = true,
                        textStyle = TextStyle(color = extras.textPrimary, fontSize = 15.sp),
                        cursorBrush = SolidColor(accentBlue),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                    )
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(extras.border))
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Search type", fontSize = 14.sp, color = extras.textPrimary, modifier = Modifier.width(102.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().height(48.dp).clickable { showTypeMenu = true },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(searchType, fontSize = 14.5.sp, color = extras.textPrimary)
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = extras.textMuted)
                        }
                        DropdownMenu(
                            expanded = showTypeMenu,
                            onDismissRequest = { showTypeMenu = false },
                            containerColor = extras.surface
                        ) {
                            listOf("Smali", "String").forEach { t ->
                                DropdownMenuItem(
                                    text = { Text(t, color = extras.textPrimary) },
                                    onClick = { searchType = t; showTypeMenu = false }
                                )
                            }
                        }
                    }
                }
                DexFlatCheckbox(matchCase, { matchCase = !matchCase }, "Match case")
                DexFlatCheckbox(useRegex, { useRegex = !useRegex }, "Regex")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) {
                        Text("CANCEL", color = accentBlue, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }
                    TextButton(onClick = {
                        if (findTxt.isNotEmpty()) {
                            onReplace(findTxt, replaceTxt, matchCase)
                            onDismiss()
                        }
                    }) {
                        Text("OK", color = accentBlue, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun DexStringEditDialog(
    original: String,
    currentValue: String,
    onSearchString: (String) -> Unit,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    var draft by remember(original, currentValue) { mutableStateOf(currentValue) }
    val accentBlue = extras.primaryGlow
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = extras.surfaceElevated,
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .border(0.8.dp, extras.border, RoundedCornerShape(4.dp))
        ) {
            Column(modifier = Modifier.padding(top = 22.dp, start = 22.dp, end = 22.dp, bottom = 10.dp)) {
                Text("Edit", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                Spacer(modifier = Modifier.height(12.dp))
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    textStyle = TextStyle(color = extras.textPrimary, fontSize = 15.sp),
                    cursorBrush = SolidColor(accentBlue),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp, max = 180.dp)
                )
                Box(modifier = Modifier.fillMaxWidth().height(1.5.dp).background(accentBlue))
                Spacer(modifier = Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        onSearchString(original)
                        onDismiss()
                    }) {
                        Text("SEARCH", color = accentBlue, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) {
                        Text("CANCEL", color = accentBlue, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }
                    TextButton(onClick = {
                        onSave(draft)
                        onDismiss()
                    }) {
                        Text("OK", color = accentBlue, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun DexStringFilterDialog(
    initialQuery: String,
    initialMatchCase: Boolean,
    initialRegex: Boolean,
    initialExact: Boolean,
    onApply: (String, Boolean, Boolean, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val accentBlue = extras.primaryGlow
    var q by remember { mutableStateOf(initialQuery) }
    var mc by remember { mutableStateOf(initialMatchCase) }
    var rx by remember { mutableStateOf(initialRegex) }
    var ex by remember { mutableStateOf(initialExact) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onDismiss)
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = extras.surfaceElevated,
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .border(0.8.dp, extras.border, RoundedCornerShape(4.dp))
        ) {
            Column(
                modifier = Modifier.padding(top = 22.dp, start = 22.dp, end = 22.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Filter", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text("Text to filter", fontSize = 13.sp, color = extras.textMuted)
                    BasicTextField(
                        value = q,
                        onValueChange = { q = it },
                        singleLine = true,
                        textStyle = TextStyle(color = extras.textPrimary, fontSize = 15.sp),
                        cursorBrush = SolidColor(accentBlue),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                    )
                    Box(modifier = Modifier.fillMaxWidth().height(1.5.dp).background(accentBlue))
                }
                DexFlatCheckbox(mc, { mc = !mc }, "Match case")
                DexFlatCheckbox(rx, { rx = !rx }, "Regex")
                DexFlatCheckbox(ex, { ex = !ex }, "Exactly match")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { onApply("", false, false, false); onDismiss() }) {
                        Text("CLEAR", color = extras.textMuted, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }
                    TextButton(onClick = onDismiss) {
                        Text("CANCEL", color = accentBlue, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }
                    TextButton(onClick = { onApply(q, mc, rx, ex); onDismiss() }) {
                        Text("OK", color = accentBlue, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun DexCompilingProgressDialog(label: String) {
    val extras = LocalNeonExtras.current
    val accentBlue = extras.primaryGlow
    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = extras.surfaceElevated,
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .border(0.8.dp, extras.border, RoundedCornerShape(4.dp))
        ) {
            Row(
                modifier = Modifier.padding(22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                CircularProgressIndicator(color = accentBlue, modifier = Modifier.size(32.dp), strokeWidth = 3.dp)
                Column {
                    Text("Compiling...", fontSize = 15.5.sp, fontWeight = FontWeight.Medium, color = extras.textPrimary)
                    Text(label, fontSize = 12.5.sp, color = extras.textMuted)
                }
            }
        }
    }
}
