package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DesignServices
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.automirrored.filled.OpenInNew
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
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
import com.example.security.ProfileIdentityGuard
import com.example.ui.components.Neon3DCard
import com.example.ui.components.Neon3DGlassDialog
import com.example.ui.components.NeonSegmentBar
import com.example.ui.components.mtPressScale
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
    val logoVerified = remember(context) { ProfileIdentityGuard.verifyLogoIntegrity(context) }

    val pulseTransition = rememberInfiniteTransition(label = "profile_neon_pulse")
    val neonGlowPulse by pulseTransition.animateFloat(
        initialValue = 0.62f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (extras.animationMode == AnimationMode.MINIMAL) 2200 else 1800,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "profile_glow_alpha"
    )
    val nameShift by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 600f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (extras.animationMode == AnimationMode.MINIMAL) 6000 else 3600,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "profile_name_color_shift"
    )
    val animatedNameColors = remember(extras.primaryGlow, extras.secondaryGlow, extras.successGlow) {
        listOf(
            extras.primaryGlow,
            Color(0xFFC3A6F2),
            Color(0xFFF0A6C4),
            extras.successGlow,
            extras.secondaryGlow,
            extras.primaryGlow
        )
    }

    val emailInteraction = remember { MutableInteractionSource() }
    val tgInteraction = remember { MutableInteractionSource() }
    val aboutInteraction = remember { MutableInteractionSource() }
    val devInteraction = remember { MutableInteractionSource() }
    val secInteraction = remember { MutableInteractionSource() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(extras.background)
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            // Immutable Locked Developer Block with Square B&W Logo + 3D Neon Name
            Neon3DCard(
                taskState = TaskVisualState.IDLE,
                cornerRadius = 22.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    // Top-left Lock Integrity Badge
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = (if (logoVerified) extras.successGlow else extras.warningGlow).copy(alpha = 0.14f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .border(
                                0.8.dp,
                                (if (logoVerified) extras.successGlow else extras.warningGlow).copy(alpha = 0.55f),
                                RoundedCornerShape(8.dp)
                            )
                            .testTag("profile_logo_lock_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Locked Official Brand",
                                tint = if (logoVerified) extras.successGlow else extras.warningGlow,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (logoVerified) "VERIFIED" else "CHECK",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (logoVerified) extras.successGlow else extras.warningGlow
                            )
                        }
                    }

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
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Locked Square Black & White TK OFFICIAL Logo with soft animated frame + Lock Seal
                        Box(
                            modifier = Modifier
                                .size(116.dp)
                                .testTag("profile_official_logo")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(106.dp)
                                    .align(Alignment.Center)
                                    .shadow(
                                        elevation = 14.dp,
                                        shape = RoundedCornerShape(20.dp),
                                        ambientColor = extras.primaryGlow.copy(alpha = 0.35f * neonGlowPulse),
                                        spotColor = extras.secondaryGlow.copy(alpha = 0.4f * neonGlowPulse)
                                    )
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(
                                        Brush.linearGradient(
                                            colors = listOf(
                                                extras.primaryGlow.copy(alpha = neonGlowPulse),
                                                extras.secondaryGlow.copy(alpha = 0.82f),
                                                extras.successGlow.copy(alpha = 0.72f)
                                            )
                                        )
                                    )
                                    .padding(3.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.tk_official_logo),
                                    contentDescription = ProfileIdentityGuard.LOCKED_DEV_NAME,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(17.dp))
                                        .background(Color.Black)
                                )
                            }
                            // Top-right padlock seal keeps bottom TK OFFICIAL lettering unobstructed
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .align(Alignment.TopEnd)
                                    .shadow(6.dp, CircleShape)
                                    .clip(CircleShape)
                                    .background(if (logoVerified) extras.successGlow else extras.warningGlow)
                                    .border(2.dp, extras.surfaceElevated, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Locked Logo",
                                    tint = extras.background,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Smoothly animated soft color-shifting 3D stylized name
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = ProfileIdentityGuard.LOCKED_PROFILE_DISPLAY_NAME,
                                fontSize = 18.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = extras.primaryGlow.copy(alpha = 0.30f * neonGlowPulse),
                                textAlign = TextAlign.Center,
                                style = TextStyle(
                                    shadow = Shadow(
                                        color = extras.primaryGlow.copy(alpha = 0.55f * neonGlowPulse),
                                        offset = Offset(0f, 3f),
                                        blurRadius = 16f
                                    )
                                ),
                                modifier = Modifier.padding(top = 2.dp)
                            )
                            Text(
                                text = ProfileIdentityGuard.LOCKED_PROFILE_DISPLAY_NAME,
                                fontSize = 18.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                                style = TextStyle(
                                    brush = Brush.linearGradient(
                                        colors = animatedNameColors,
                                        start = Offset(nameShift - 200f, 0f),
                                        end = Offset(nameShift + 260f, 60f)
                                    ),
                                    shadow = Shadow(
                                        color = extras.primaryGlow.copy(alpha = 0.45f * neonGlowPulse),
                                        offset = Offset(0f, 0f),
                                        blurRadius = 12f
                                    )
                                ),
                                modifier = Modifier.testTag("profile_display_name")
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "${ProfileIdentityGuard.LOCKED_DEV_NAME} • ${ProfileIdentityGuard.LOCKED_DEV_ORIGIN} 🇧🇩",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = extras.primaryGlow,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Two locked support buttons: Left = Email, Right = Telegram
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                                        data = Uri.parse("mailto:${ProfileIdentityGuard.LOCKED_DEV_EMAIL}")
                                        putExtra(Intent.EXTRA_SUBJECT, "ApkSplit dev v1.1.0 Support")
                                    }
                                    runCatching { context.startActivity(intent) }
                                },
                                interactionSource = emailInteraction,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .mtPressScale(emailInteraction)
                                    .testTag("dev_support_email_btn")
                            ) {
                                Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(18.dp), tint = extras.primaryGlow)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.supportEmail, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                            }

                            Button(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(ProfileIdentityGuard.LOCKED_DEV_TELEGRAM_URL))
                                    runCatching { context.startActivity(intent) }
                                },
                                interactionSource = tgInteraction,
                                colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .mtPressScale(tgInteraction)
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

        // 3 Quick Info Section Buttons: About, Developer info, Security info
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = { activeInfoDialog = "ABOUT" },
                    interactionSource = aboutInteraction,
                    shape = RoundedCornerShape(14.dp),
                    color = extras.surfaceElevated,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .mtPressScale(aboutInteraction, 0.94f)
                        .border(1.dp, extras.primaryGlow.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .testTag("profile_about_btn")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = "About", tint = extras.primaryGlow, modifier = Modifier.size(19.dp))
                        Text("About", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Surface(
                    onClick = { activeInfoDialog = "DEV" },
                    interactionSource = devInteraction,
                    shape = RoundedCornerShape(14.dp),
                    color = extras.surfaceElevated,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .mtPressScale(devInteraction, 0.94f)
                        .border(1.dp, extras.secondaryGlow.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .testTag("profile_dev_info_btn")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = "Developer info", tint = extras.secondaryGlow, modifier = Modifier.size(19.dp))
                        Text("Developer info", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Surface(
                    onClick = { activeInfoDialog = "SECURITY" },
                    interactionSource = secInteraction,
                    shape = RoundedCornerShape(14.dp),
                    color = extras.surfaceElevated,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .mtPressScale(secInteraction, 0.94f)
                        .border(1.dp, extras.successGlow.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .testTag("profile_security_info_btn")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Icon(Icons.Filled.VerifiedUser, contentDescription = "Security info", tint = extras.successGlow, modifier = Modifier.size(19.dp))
                        Text("Security info", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = extras.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

        item {
            AnimatedContent(
                targetState = selectedSection,
                transitionSpec = {
                    val dur = if (extras.animationMode == AnimationMode.MINIMAL) 0 else 220
                    (fadeIn(tween(dur)) + slideInVertically(tween(dur)) { it / 14 }) togetherWith
                        (fadeOut(tween(dur / 2)) + slideOutVertically(tween(dur / 2)) { -it / 18 })
                },
                label = "profile_section_transition"
            ) { section ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (section) {
                        0 -> {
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
                            if (history.isEmpty()) {
                                Neon3DCard(cornerRadius = 14.dp) {
                                    Text(
                                        text = strings.noHistoryYet,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = extras.textMuted,
                                        modifier = Modifier.padding(18.dp)
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    history.forEach { item ->
                                        HistoryRowCard(item = item, onDelete = { onDeleteHistoryItem(item.id) })
                                    }
                                }
                            }
                        }
                        1 -> ThemeAndLanguageSection(
                            prefs = prefs,
                            strings = strings,
                            onSelectTheme = onSelectTheme,
                            onSelectLanguage = onSelectLanguage
                        )
                        2 -> TutorialSection(language = prefs.language)
                        else -> CustomizeSection(
                            prefs = prefs,
                            strings = strings,
                            onUpdatePrefs = onUpdatePrefs
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
    }

    ProfileInfoDialogHost(
        activeInfoDialog = activeInfoDialog,
        logoVerified = logoVerified,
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
                        val cardInteraction = remember { MutableInteractionSource() }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.first,
                            onClick = { onSelectTheme(mode) },
                            interactionSource = cardInteraction,
                            modifier = Modifier
                                .weight(1f)
                                .height(68.dp)
                                .mtPressScale(cardInteraction, 0.93f)
                                .border(
                                    width = if (active) 2.2.dp else 1.dp,
                                    color = if (active) colors.second else extras.border,
                                    shape = RoundedCornerShape(12.dp)
                                )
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
            if (isBn) "৩. AntiSplit মার্জার ও কনভার্টার" else "3. AntiSplit Merger & Converter",
            if (isBn) ".apks, .xapk, .apkm বা ইনস্টলড স্প্লিট অ্যাপ নির্বাচন করে সরাসরি একটি স্ট্যান্ডঅ্যালোন APK-তে মার্জ করুন।"
            else "Pick .apks, .xapk, .apkm bundles or installed split apps and merge them cleanly into a standalone APK.",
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
            0 -> {
                drawRoundRect(extras.primaryGlow, Offset(w * 0.12f, h * 0.18f), Size(w * 0.34f, h * 0.64f), CornerRadius(6f, 6f), style = Stroke(2.dp.toPx()))
                drawRoundRect(extras.secondaryGlow, Offset(w * 0.54f, h * 0.18f), Size(w * 0.34f, h * 0.64f), CornerRadius(6f, 6f), style = Stroke(2.dp.toPx()))
            }
            1 -> {
                drawCircle(extras.primaryGlow, w * 0.14f, Offset(w * 0.32f, h * 0.32f))
                drawCircle(extras.secondaryGlow, w * 0.14f, Offset(w * 0.68f, h * 0.32f))
                drawCircle(extras.successGlow, w * 0.14f, Offset(w * 0.32f, h * 0.68f))
                drawCircle(extras.textMuted, w * 0.14f, Offset(w * 0.68f, h * 0.68f))
            }
            2 -> {
                drawLine(extras.primaryGlow, Offset(w * 0.2f, h * 0.28f), Offset(w * 0.5f, h * 0.5f), 2.5.dp.toPx())
                drawLine(extras.secondaryGlow, Offset(w * 0.2f, h * 0.72f), Offset(w * 0.5f, h * 0.5f), 2.5.dp.toPx())
                drawLine(extras.successGlow, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.84f, h * 0.5f), 3.dp.toPx())
            }
            else -> {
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
    logoVerified: Boolean,
    onDismiss: () -> Unit
) {
    if (activeInfoDialog == null) return
    val extras = LocalNeonExtras.current
    val context = LocalContext.current
    val title = when (activeInfoDialog) {
        "ABOUT" -> "About ApkSplit dev"
        "DEV" -> "Developer Info"
        else -> "Security & Privacy Info"
    }
    Neon3DGlassDialog(title = title, subtitle = "ApkSplit dev • v1.1.0", onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activeInfoDialog) {
                "ABOUT" -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = extras.primaryGlow.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, extras.primaryGlow.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.apksplit_app_logo),
                                contentDescription = "ApkSplit dev logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(11.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("ApkSplit dev", fontWeight = FontWeight.ExtraBold, color = extras.primaryGlow, fontSize = 15.sp)
                                Text("Version 1.1.0 (110) • By Mr TK", fontSize = 11.sp, color = extras.textMuted)
                            }
                        }
                    }

                    Text("Features", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = extras.secondaryGlow)
                    val featureLines = listOf(
                        "• Dual-pane TK Manager (50/50 side-by-side browsing)",
                        "• Inline dual-pane APK VIEW (browse inside active pane)",
                        "• Real Java AntiSplit Engine (.apks/.xapk/.apkm → universal APK)",
                        "• Installed Apps split merger & APK extractor",
                        "• Dex Editor Plus with MultiDex multi-select & merge",
                        "• Smali disassembly, syntax highlighting & compile back to DEX",
                        "• Cross-DEX Search & String Pool editor/replacer",
                        "• AXML / XML / AndroidManifest decompile & pretty formatter",
                        "• ARSC string pool viewer, filter & editor",
                        "• Real apksig V1 / V2 / V3 APK signer (Default & TK OFFICIAL)",
                        "• Global MT-style live loading dialog & notifications",
                        "• 4 Themes (Dark, Light, Blue, Golden) + English & Bangla",
                        "• Atomic Temp staging, .bak rollback backups & Root > System install"
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(extras.background.copy(alpha = 0.6f))
                            .border(0.8.dp, extras.border, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        featureLines.forEach { f ->
                            Text(f, fontSize = 11.5.sp, lineHeight = 16.sp, color = extras.textPrimary)
                        }
                    }

                    HorizontalDivider(color = extras.border.copy(alpha = 0.4f))

                    // Security Summary Row
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = extras.successGlow, modifier = Modifier.size(16.dp))
                        Text(
                            "Offline local processing • No ads or tracking • Play-safe permissions",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = extras.successGlow
                        )
                    }

                    // Developer Line
                    Text(
                        "Developer: ${ProfileIdentityGuard.LOCKED_DEV_NAME} • ${ProfileIdentityGuard.LOCKED_DEV_ORIGIN} 🇧🇩",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = extras.textPrimary
                    )

                    // Designer & Planner Credit + Clickable Telegram Link
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = extras.secondaryGlow.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, extras.secondaryGlow.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.DesignServices, contentDescription = null, tint = extras.secondaryGlow, modifier = Modifier.size(16.dp))
                                Text(
                                    "Design & Planning",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = extras.secondaryGlow
                                )
                            }
                            Text(
                                "${ProfileIdentityGuard.PLANNER_NAME} • ${ProfileIdentityGuard.PLANNER_ORIGIN} 🇧🇩",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = extras.textPrimary
                            )
                            val plannerBtnInteraction = remember { MutableInteractionSource() }
                            Button(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(ProfileIdentityGuard.PLANNER_TELEGRAM_URL))
                                    runCatching { context.startActivity(intent) }
                                },
                                interactionSource = plannerBtnInteraction,
                                colors = ButtonDefaults.buttonColors(containerColor = extras.secondaryGlow),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .mtPressScale(plannerBtnInteraction)
                                    .testTag("about_planner_telegram_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = extras.background, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "Contact ${ProfileIdentityGuard.PLANNER_TELEGRAM_HANDLE}",
                                    color = extras.background,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp
                                )
                            }
                        }
                    }
                }

                "DEV" -> {
                    // Highlighted Developer Identity Banner
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = extras.primaryGlow.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.2.dp, extras.primaryGlow.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.tk_official_logo),
                                contentDescription = ProfileIdentityGuard.LOCKED_DEV_NAME,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.Black)
                                    .border(1.5.dp, extras.primaryGlow, RoundedCornerShape(14.dp))
                            )
                            Text(
                                text = ProfileIdentityGuard.LOCKED_DEV_NAME,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = extras.primaryGlow
                            )
                            Text(
                                text = ProfileIdentityGuard.LOCKED_PROFILE_DISPLAY_NAME,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = extras.textPrimary
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = extras.successGlow.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "🇧🇩 ${ProfileIdentityGuard.LOCKED_DEV_ORIGIN}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = extras.successGlow,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Bio / Details
                    Text(
                        "Developer From Bangladesh building practical file management, APK editing, and media tools.",
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = extras.textPrimary
                    )

                    // Other Apps Section with Clickable Link Buttons
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Apps, contentDescription = null, tint = extras.secondaryGlow, modifier = Modifier.size(18.dp))
                        Text(
                            "My Other Apps",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = extras.secondaryGlow
                        )
                    }
                    ProfileIdentityGuard.OTHER_APPS.forEachIndexed { idx, app ->
                        val appBtnInteraction = remember { MutableInteractionSource() }
                        Surface(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(app.url))
                                runCatching { context.startActivity(intent) }
                            },
                            interactionSource = appBtnInteraction,
                            shape = RoundedCornerShape(12.dp),
                            color = extras.surfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .mtPressScale(appBtnInteraction, 0.96f)
                                .border(1.dp, extras.primaryGlow.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
                                .testTag("dev_other_app_btn_$idx")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = extras.primaryGlow, modifier = Modifier.size(19.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.title, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = extras.primaryGlow)
                                    Text(app.description, fontSize = 11.sp, color = extras.textMuted)
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = extras.primaryGlow.copy(alpha = 0.16f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text("Open", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = extras.primaryGlow)
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = "Open ${app.title}",
                                            tint = extras.primaryGlow,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Contact Buttons (raw links hidden behind buttons)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val devEmailInteraction = remember { MutableInteractionSource() }
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = Uri.parse("mailto:${ProfileIdentityGuard.LOCKED_DEV_EMAIL}")
                                    putExtra(Intent.EXTRA_SUBJECT, "ApkSplit dev v1.1.0 Support")
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            interactionSource = devEmailInteraction,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .mtPressScale(devEmailInteraction)
                        ) {
                            Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp), tint = extras.primaryGlow)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Email", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = extras.textPrimary)
                        }

                        val devTgInteraction = remember { MutableInteractionSource() }
                        Button(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(ProfileIdentityGuard.LOCKED_DEV_TELEGRAM_URL))
                                runCatching { context.startActivity(intent) }
                            },
                            interactionSource = devTgInteraction,
                            colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .mtPressScale(devTgInteraction)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp), tint = extras.background)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Telegram", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = extras.background)
                        }
                    }
                    Text(
                        "Package: com.tkofficialdev.apksplitdev",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        color = extras.textMuted
                    )
                }

                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = extras.successGlow, modifier = Modifier.size(18.dp))
                        Text("Local-Only Processing • Zero Telemetry", fontWeight = FontWeight.Bold, color = extras.successGlow, fontSize = 12.5.sp)
                    }
                    Text(
                        "• All file editing, AntiSplit merging, DEX/Smali editing, ARSC updates, and APK signing run locally on your device.\n" +
                        "• Brand logo check: ${if (logoVerified) "VERIFIED (SHA-256 matched)" else "WARNING (mismatch)"}.\n" +
                        "• Accessibility Service & Floating Overlay permissions are removed to prevent Google Play Protect blocks.\n" +
                        "• Cleartext HTTP traffic and Android app backups are disabled.\n" +
                        "• No external code loading (.dex/.jar/.so).\n" +
                        "• Note: For public distribution, sign the release APK with your own fixed release keystore instead of a debug key.\n\n" +
                        "Permissions Used:\n" +
                        "• All-Files Access: Needed for /storage/emulated/0/TK Managerv0/ file operations.\n" +
                        "• Install Packages: Needed to hand merged/signed APKs to Android PackageInstaller.\n" +
                        "• Query Packages: Needed to list installed apps for AntiSplit / extraction.\n" +
                        "• Notifications (Android 13+): Optional task progress notifications.",
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp,
                        color = extras.textPrimary
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                val closeInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = onDismiss,
                    interactionSource = closeInteraction,
                    colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow),
                    modifier = Modifier
                        .height(48.dp)
                        .mtPressScale(closeInteraction)
                ) {
                    Text("Close", color = extras.background, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

