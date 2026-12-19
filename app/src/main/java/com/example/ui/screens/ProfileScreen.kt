package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AnimationMode
import com.example.data.AppLanguage
import com.example.data.AppPreferences
import com.example.data.HistoryRecord
import com.example.data.ThemeMode
import com.example.i18n.AppStrings
import com.example.ui.components.DexLogoRendererSlot
import com.example.ui.components.Neon3DCard
import com.example.ui.components.Neon3DGlassDialog
import com.example.ui.components.NeonSegmentBar
import com.example.ui.theme.BlueBg
import com.example.ui.theme.BluePrimary
import com.example.ui.theme.DarkBg
import com.example.ui.theme.DarkPrimary
import com.example.ui.theme.GoldBg
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LightBg
import com.example.ui.theme.LightPrimary
import com.example.ui.theme.LocalNeonExtras
import com.example.ui.theme.TaskVisualState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Immutable developer support coordinates (cannot be modified from UI or Preferences)
private const val IMMUTABLE_DEV_EMAIL = "tkofficial68@gmail.com"
private const val IMMUTABLE_DEV_TELEGRAM = "https://t.me/tkParsonalChatBot"

@Composable
fun ProfileScreen(
    prefs: AppPreferences,
    history: List<HistoryRecord>,
    logoPreviewState: TaskVisualState,
    strings: AppStrings,
    onOpenPreferences: () -> Unit,
    onCycleLogoState: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onUpdatePrefs: ((AppPreferences) -> AppPreferences) -> Unit,
    onDeleteHistoryItem: (Long) -> Unit,
    onClearHistory: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    var selectedSection by remember { mutableIntStateOf(0) } // 0=History, 1=Theme, 2=Tutorial, 3=Customize
    var activeInfoDialog by remember { mutableStateOf<String?>(null) } // "ABOUT" | "DEV" | "SECURITY"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(extras.background)
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            // Immutable Developer Block with top-corner Settings button
            Neon3DCard(
                taskState = TaskVisualState.IDLE,
                cornerRadius = 20.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    // Top-corner Settings Button (48.dp touch target)
                    IconButton(
                        onClick = onOpenPreferences,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .testTag("profile_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = strings.preferencesTitle,
                            tint = extras.primaryGlow,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Centered Photo inside 3D Neon Ring
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.sweepGradient(
                                        listOf(extras.primaryGlow, extras.secondaryGlow, extras.primaryGlow)
                                    )
                                )
                                .padding(3.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_dev_profile_1797571067938),
                                contentDescription = strings.devName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = strings.devName,
                            style = MaterialTheme.typography.titleLarge,
                            color = extras.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = strings.devRole,
                            style = MaterialTheme.typography.bodySmall,
                            color = extras.primaryGlow,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Two support buttons: Left = Email, Right = Telegram
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                                        data = Uri.parse("mailto:$IMMUTABLE_DEV_EMAIL")
                                        putExtra(Intent.EXTRA_SUBJECT, "ApkSplit dev v1.1.0 Support")
                                    }
                                    runCatching { context.startActivity(intent) }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dev_support_email_btn")
                            ) {
                                Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp), tint = extras.primaryGlow)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.supportEmail, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                            }

                            Button(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(IMMUTABLE_DEV_TELEGRAM))
                                    runCatching { context.startActivity(intent) }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dev_support_telegram_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp), tint = extras.background)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.supportTelegram, fontWeight = FontWeight.Bold, color = extras.background)
                            }
                        }
                    }
                }
            }
        }

        // DEX / Code-driven Logo Renderer Slot
        item {
            DexLogoRendererSlot(
                title = strings.logoSlotTitle,
                subtitle = strings.logoSlotSubtitle,
                activeState = logoPreviewState,
                onCycleState = onCycleLogoState
            )
        }

        // 3 Quick Info Section Buttons: About, Developer info, Security info
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = { activeInfoDialog = "ABOUT" },
                    shape = RoundedCornerShape(12.dp),
                    color = extras.surfaceElevated,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .border(1.dp, extras.border, RoundedCornerShape(12.dp))
                        .testTag("profile_about_btn")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = "About", tint = extras.primaryGlow, modifier = Modifier.size(18.dp))
                        Text("About", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Surface(
                    onClick = { activeInfoDialog = "DEV" },
                    shape = RoundedCornerShape(12.dp),
                    color = extras.surfaceElevated,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .border(1.dp, extras.border, RoundedCornerShape(12.dp))
                        .testTag("profile_dev_info_btn")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = "Developer info", tint = extras.secondaryGlow, modifier = Modifier.size(18.dp))
                        Text("Developer info", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Surface(
                    onClick = { activeInfoDialog = "SECURITY" },
                    shape = RoundedCornerShape(12.dp),
                    color = extras.surfaceElevated,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .border(1.dp, extras.border, RoundedCornerShape(12.dp))
                        .testTag("profile_security_info_btn")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = "Security info", tint = extras.successGlow, modifier = Modifier.size(18.dp))
                        Text("Security info", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // 4 Sections Segment Selector
        item {
            NeonSegmentBar(
                items = listOf(
                    strings.sectionHistory,
                    strings.sectionTheme,
                    strings.sectionTutorial,
                    strings.sectionCustomize
                ),
                selectedIndex = selectedSection,
                onSelect = { selectedSection = it },
                modifier = Modifier.clip(RoundedCornerShape(12.dp))
            )
        }

        when (selectedSection) {
            0 -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.History, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(20.dp))
                            Text(strings.sectionHistory, style = MaterialTheme.typography.titleMedium, color = extras.textPrimary)
                        }
                        if (history.isNotEmpty()) {
                            TextButton(onClick = onClearHistory) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.clearHistory)
                            }
                        }
                    }
                }
                if (history.isEmpty()) {
                    item {
                        Neon3DCard(cornerRadius = 14.dp) {
                            Text(
                                text = strings.noHistoryYet,
                                style = MaterialTheme.typography.bodyMedium,
                                color = extras.textMuted,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(history, key = { it.id }) { item ->
                        HistoryRowCard(item = item, onDelete = { onDeleteHistoryItem(item.id) })
                    }
                }
            }

            1 -> {
                item {
                    ThemeAndLanguageSection(
                        prefs = prefs,
                        strings = strings,
                        onSelectTheme = onSelectTheme,
                        onSelectLanguage = onSelectLanguage
                    )
                }
            }

            2 -> {
                item {
                    TutorialSection(language = prefs.language)
                }
            }

            else -> {
                item {
                    CustomizeSection(
                        prefs = prefs,
                        strings = strings,
                        onUpdatePrefs = onUpdatePrefs
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    ProfileInfoDialogHost(
        activeInfoDialog = activeInfoDialog,
        strings = strings,
        onDismiss = { activeInfoDialog = null }
    )
}

@Composable
private fun HistoryRowCard(item: HistoryRecord, onDelete: () -> Unit) {
    val extras = LocalNeonExtras.current
    val fmt = remember { SimpleDateFormat("MM-dd HH:mm:ss", Locale.US) }
    val state = when (item.status) {
        "SUCCESS" -> TaskVisualState.SUCCESS
        "WARNING_FAIL" -> TaskVisualState.WARNING_FAIL
        else -> TaskVisualState.IDLE
    }
    Neon3DCard(taskState = state, cornerRadius = 12.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${item.operationType} • ${item.title}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = extras.glowForState(state)
                )
                Text(
                    text = item.details,
                    style = MaterialTheme.typography.bodySmall,
                    color = extras.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = fmt.format(Date(item.timestampMs)) + if (item.targetPath.isNotEmpty()) " • ${item.targetPath}" else "",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.5.sp,
                    color = extras.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = extras.textMuted, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun ThemeAndLanguageSection(
    prefs: AppPreferences,
    strings: AppStrings,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit
) {
    val extras = LocalNeonExtras.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Neon3DCard(cornerRadius = 16.dp) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Palette, contentDescription = null, tint = extras.primaryGlow)
                    Text(strings.sectionTheme, style = MaterialTheme.typography.titleMedium, color = extras.textPrimary)
                }

                val themes = listOf(
                    Triple(ThemeMode.DARK, strings.themeDark, DarkBg to DarkPrimary),
                    Triple(ThemeMode.LIGHT, strings.themeLight, LightBg to LightPrimary),
                    Triple(ThemeMode.BLUE, strings.themeBlue, BlueBg to BluePrimary),
                    Triple(ThemeMode.GOLDEN, strings.themeGolden, GoldBg to GoldPrimary)
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    themes.forEach { (mode, label, colors) ->
                        val active = prefs.themeMode == mode
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.first,
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = if (active) 2.2.dp else 1.dp,
                                    color = if (active) colors.second else extras.border,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onSelectTheme(mode) }
                                .testTag("theme_card_${mode.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(colors.second)
                                )
                                Text(
                                    text = label,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (mode == ThemeMode.LIGHT) Color(0xFF0F172A) else Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text("Language / ভাষা", style = MaterialTheme.typography.titleSmall, color = extras.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = prefs.language == AppLanguage.ENGLISH,
                        onClick = { onSelectLanguage(AppLanguage.ENGLISH) },
                        label = { Text(strings.languageEnglish) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("lang_en_chip")
                    )
                    FilterChip(
                        selected = prefs.language == AppLanguage.BANGLA,
                        onClick = { onSelectLanguage(AppLanguage.BANGLA) },
                        label = { Text(strings.languageBangla) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("lang_bn_chip")
                    )
                }
            }
        }
    }
}

@Composable
private fun TutorialSection(language: AppLanguage) {
    val extras = LocalNeonExtras.current
    val isBn = language == AppLanguage.BANGLA
    val items = listOf(
        Triple(
            if (isBn) "১. TK ম্যানেজার (ডুয়াল-প্যান)" else "1. TK Manager (Dual-Pane)",
            if (isBn) "বাম ও ডান প্যানে একসাথে ফাইল ব্রাউজ, কপি, মুভ, রিনেম, ZIP কমপ্রেস এবং /storage/emulated/0/TK Managerv0/ ওয়ার্কস্পেস পরিচালনা করুন।"
            else "Browse left & right panes side-by-side, copy/move/compress/extract, and manage the /storage/emulated/0/TK Managerv0/ workspace.",
            0
        ),
        Triple(
            if (isBn) "২. C / F / M / S ব্যাজ নির্দেশিকা" else "2. C / F / M / S Procedural Badges",
            if (isBn) "C = DEX/SO ক্লাস ও বাইনারি, M = ম্যানিফেস্ট/XML, S = সিগনেচার/ARSC/APK, F = সাধারণ ফাইল ও অ্যাসেট।"
            else "C = DEX/SO Classes & Native Libs, M = Manifest/XML, S = Signatures/ARSC/APK, F = Files & Assets.",
            1
        ),
        Triple(
            if (isBn) "৩. ApkSplit মার্জার ও ইন্সপেক্টর" else "3. ApkSplit Merger & Inspector",
            if (isBn) ".apks, .xapk বা একাধিক .apk নির্বাচন করে একটি স্ট্যান্ডঅ্যালোন APK-তে মার্জ করুন এবং AXML, DEX ও সিগনেচার পরীক্ষা করুন।"
            else "Analyze .apks, .xapk, or multi-APK splits, merge into a universal APK with optional auto-sign, and inspect AXML/DEX/ARSC.",
            2
        ),
        Triple(
            if (isBn) "৪. ইনস্টল অগ্রাধিকার (Root > System)" else "4. Install Priority (Root > System)",
            if (isBn) "সক্রিয় ও উপলব্ধ থাকলে Root (su) আগে ব্যবহার হয়; অন্যথায় FileProvider ও PackageInstaller দিয়ে সিস্টেম ইনস্টলার চলে।"
            else "Uses Root (su) first when enabled & available, falling back cleanly to Android PackageInstaller / FileProvider.",
            3
        )
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { (title, body, diagramKind) ->
            Neon3DCard(cornerRadius = 14.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TutorialDiagramCanvas(kind = diagramKind, modifier = Modifier.size(56.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.School, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(16.dp))
                            Text(title, style = MaterialTheme.typography.titleSmall, color = extras.textPrimary)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(body, style = MaterialTheme.typography.bodySmall, color = extras.textMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun TutorialDiagramCanvas(kind: Int, modifier: Modifier = Modifier) {
    val extras = LocalNeonExtras.current
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(extras.background.copy(alpha = 0.7f))
            .border(1.dp, extras.border, RoundedCornerShape(12.dp))
    ) {
        val w = size.width
        val h = size.height
        when (kind) {
            0 -> { // Dual pane diagram
                drawRoundRect(extras.primaryGlow, Offset(w * 0.12f, h * 0.18f), Size(w * 0.34f, h * 0.64f), CornerRadius(6f, 6f), style = Stroke(2.dp.toPx()))
                drawRoundRect(extras.secondaryGlow, Offset(w * 0.54f, h * 0.18f), Size(w * 0.34f, h * 0.64f), CornerRadius(6f, 6f), style = Stroke(2.dp.toPx()))
            }
            1 -> { // 4 badge grid
                drawCircle(extras.primaryGlow, w * 0.14f, Offset(w * 0.32f, h * 0.32f))
                drawCircle(extras.secondaryGlow, w * 0.14f, Offset(w * 0.68f, h * 0.32f))
                drawCircle(extras.successGlow, w * 0.14f, Offset(w * 0.32f, h * 0.68f))
                drawCircle(extras.textMuted, w * 0.14f, Offset(w * 0.68f, h * 0.68f))
            }
            2 -> { // Merge arrow diagram
                drawLine(extras.primaryGlow, Offset(w * 0.2f, h * 0.28f), Offset(w * 0.5f, h * 0.5f), 2.5.dp.toPx())
                drawLine(extras.secondaryGlow, Offset(w * 0.2f, h * 0.72f), Offset(w * 0.5f, h * 0.5f), 2.5.dp.toPx())
                drawLine(extras.successGlow, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.84f, h * 0.5f), 3.dp.toPx())
            }
            else -> { // Shield priority
                drawCircle(extras.successGlow, w * 0.28f, Offset(w * 0.5f, h * 0.5f), style = Stroke(2.5.dp.toPx()))
                drawCircle(extras.primaryGlow, w * 0.12f, Offset(w * 0.5f, h * 0.5f))
            }
        }
    }
}

@Composable
private fun CustomizeSection(
    prefs: AppPreferences,
    strings: AppStrings,
    onUpdatePrefs: ((AppPreferences) -> AppPreferences) -> Unit
) {
    val extras = LocalNeonExtras.current
    Neon3DCard(cornerRadius = 16.dp) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Tune, contentDescription = null, tint = extras.primaryGlow)
                Text(strings.sectionCustomize, style = MaterialTheme.typography.titleMedium, color = extras.textPrimary)
            }

            SliderRow(
                label = "${strings.customSizeScale}: ${String.format(Locale.US, "%.2fx", prefs.uiScale)}",
                value = prefs.uiScale,
                range = 0.85f..1.20f,
                onValueChange = { v -> onUpdatePrefs { it.copy(uiScale = v) } }
            )
            SliderRow(
                label = "${strings.customHighlightIntensity}: ${(prefs.highlightIntensity * 100).toInt()}%",
                value = prefs.highlightIntensity,
                range = 0.20f..1.00f,
                onValueChange = { v -> onUpdatePrefs { it.copy(highlightIntensity = v) } }
            )
            SliderRow(
                label = "${strings.customSmoothness}: ${String.format(Locale.US, "%.2fx", prefs.animationSmoothness)}",
                value = prefs.animationSmoothness,
                range = 0.50f..1.50f,
                onValueChange = { v -> onUpdatePrefs { it.copy(animationSmoothness = v) } }
            )
            SliderRow(
                label = "${strings.customDualPaneRatio}: ${(prefs.dualPaneSplitRatio * 100).toInt()}% / ${100 - (prefs.dualPaneSplitRatio * 100).toInt()}%",
                value = prefs.dualPaneSplitRatio,
                range = 0.35f..0.65f,
                onValueChange = { v -> onUpdatePrefs { it.copy(dualPaneSplitRatio = v) } }
            )

            Text(strings.customAnimMode, style = MaterialTheme.typography.titleSmall, color = extras.textPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnimationMode.entries.forEach { mode ->
                    FilterChip(
                        selected = prefs.animationMode == mode,
                        onClick = { onUpdatePrefs { it.copy(animationMode = mode) } },
                        label = { Text(mode.name, fontSize = 11.5.sp) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val extras = LocalNeonExtras.current
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall, color = extras.textPrimary)
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = extras.primaryGlow,
                activeTrackColor = extras.primaryGlow
            )
        )
    }
}

@Composable
private fun ProfileInfoDialogHost(
    activeInfoDialog: String?,
    strings: AppStrings,
    onDismiss: () -> Unit
) {
    if (activeInfoDialog == null) return
    val extras = LocalNeonExtras.current
    val title = when (activeInfoDialog) {
        "ABOUT" -> "About ApkSplit dev"
        "DEV" -> "Developer Info"
        else -> "Security & Privacy Info"
    }
    Neon3DGlassDialog(title = title, onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (activeInfoDialog) {
                "ABOUT" -> {
                    Text("ApkSplit dev • v1.1.0", fontWeight = FontWeight.Bold, color = extras.primaryGlow, fontSize = 13.5.sp)
                    Text(
                        "Dual-pane Android file manager, binary AntiSplit merger, DEX/Smali editor, ARSC string editor, and real apksig V1/V2/V3 APK signer.\n\n" +
                        "Architecture: Hybrid Kotlin/Jetpack Compose UI + pure Java binary engines executing off the main thread.\n" +
                        "Supported Signing Keys: Default, TK OFFICIAL.\n" +
                        "Install Priority: Root (su) > System Installer (PackageInstaller / FileProvider).",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = extras.textPrimary
                    )
                }
                "DEV" -> {
                    Text(strings.devName, fontWeight = FontWeight.Bold, color = extras.primaryGlow, fontSize = 14.sp)
                    Text(strings.devRole, fontSize = 12.sp, color = extras.secondaryGlow)
                    Text(
                        "Email (locked): $IMMUTABLE_DEV_EMAIL\n" +
                        "Telegram (locked): $IMMUTABLE_DEV_TELEGRAM\n\n" +
                        "Package: com.tkofficialdev.apksplitdev\n" +
                        "Contact coordinates are compiled directly into the app and cannot be modified at runtime.",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = extras.textPrimary
                    )
                }
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = extras.successGlow, modifier = Modifier.size(18.dp))
                        Text("Local-Only Processing • Zero Telemetry", fontWeight = FontWeight.Bold, color = extras.successGlow, fontSize = 12.5.sp)
                    }
                    Text(
                        "• All APK inspection, AntiSplit merging, DEX/Smali editing, ARSC rewriting, and apksig signing run strictly on-device.\n" +
                        "• Cleartext outbound traffic is disabled (usesCleartextTraffic=false).\n" +
                        "• App backup is disabled (allowBackup=false) and internal receivers/providers are non-exported.\n" +
                        "• No dynamic code loading (.dex/.jar/.so) from external sources.\n" +
                        "• Atomic Temp/ staging, .bak rollback backups, and signature verification after signing.\n\n" +
                        "Permissions Used:\n" +
                        "• All-Files Access: Required to manage /storage/emulated/0/TK Managerv0/ workspace.\n" +
                        "• Install Unknown Apps: Required to install merged/signed APKs via Android PackageInstaller.\n" +
                        "• Query All Packages: Required to list installed apps for AntiSplit / extraction.\n" +
                        "• Notifications (Android 13+): Optional progress alerts for long-running tasks.",
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp,
                        color = extras.textPrimary
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow)
                ) {
                    Text("Close", color = extras.background, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
