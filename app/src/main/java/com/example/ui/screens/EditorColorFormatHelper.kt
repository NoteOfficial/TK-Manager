package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import java.util.Locale
import java.util.regex.Pattern

enum class ColorTokenFormat(val label: String) {
    HEX_RGB("#RRGGBB"),
    HEX_ARGB("#AARRGGBB"),
    HEX_SHORT("#RGB"),
    JAVA_0X("0xAARRGGBB"),
    CSS_RGB("rgb()"),
    CSS_RGBA("rgba()"),
    COLOR_RGB("Color.rgb"),
    COLOR_ARGB("Color.argb")
}

data class DetectedColorToken(
    val start: Int,
    val end: Int,
    val argb: Int,
    val format: ColorTokenFormat,
    val raw: String
)

private val COLOR_PATTERNS: List<Pair<ColorTokenFormat, Pattern>> = listOf(
    ColorTokenFormat.HEX_ARGB to Pattern.compile("#([0-9A-Fa-f]{8})\\b"),
    ColorTokenFormat.HEX_RGB to Pattern.compile("#([0-9A-Fa-f]{6})\\b"),
    ColorTokenFormat.HEX_SHORT to Pattern.compile("#([0-9A-Fa-f]{3})\\b"),
    ColorTokenFormat.JAVA_0X to Pattern.compile("0[xX]([0-9A-Fa-f]{8})\\b"),
    ColorTokenFormat.CSS_RGBA to Pattern.compile("rgba\\(\\s*(\\d{1,3})\\s*,\\s*(\\d{1,3})\\s*,\\s*(\\d{1,3})\\s*,\\s*([0-9.]+)\\s*\\)"),
    ColorTokenFormat.CSS_RGB to Pattern.compile("rgb\\(\\s*(\\d{1,3})\\s*,\\s*(\\d{1,3})\\s*,\\s*(\\d{1,3})\\s*\\)"),
    ColorTokenFormat.COLOR_ARGB to Pattern.compile("Color\\.argb\\(\\s*(\\d{1,3})\\s*,\\s*(\\d{1,3})\\s*,\\s*(\\d{1,3})\\s*,\\s*(\\d{1,3})\\s*\\)"),
    ColorTokenFormat.COLOR_RGB to Pattern.compile("Color\\.rgb\\(\\s*(\\d{1,3})\\s*,\\s*(\\d{1,3})\\s*,\\s*(\\d{1,3})\\s*\\)")
)

fun detectColorTokenAt(text: String, cursor: Int): DetectedColorToken? {
    val lineStart = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
    val lineEnd = text.indexOf('\n', cursor.coerceIn(0, text.length)).let { if (it < 0) text.length else it }
    val line = text.substring(lineStart, lineEnd)
    val relCursor = (cursor - lineStart).coerceIn(0, line.length)

    var bestMatch: DetectedColorToken? = null
    for ((fmt, pat) in COLOR_PATTERNS) {
        val m = pat.matcher(line)
        while (m.find()) {
            val s = m.start()
            val e = m.end()
            val token = runCatching { parseArgb(fmt, m) }.getOrNull() ?: continue
            val candidate = DetectedColorToken(lineStart + s, lineStart + e, token, fmt, m.group(0).orEmpty())
            if (relCursor in s..e) return candidate
            if (bestMatch == null) bestMatch = candidate
        }
    }
    return bestMatch
}

private fun parseArgb(fmt: ColorTokenFormat, m: java.util.regex.Matcher): Int? = when (fmt) {
    ColorTokenFormat.HEX_ARGB, ColorTokenFormat.JAVA_0X -> m.group(1)?.toLong(16)?.toInt()
    ColorTokenFormat.HEX_RGB -> (0xFF000000L or (m.group(1)?.toLong(16) ?: return null)).toInt()
    ColorTokenFormat.HEX_SHORT -> {
        val h = m.group(1) ?: return null
        val r = "${h[0]}${h[0]}".toInt(16)
        val g = "${h[1]}${h[1]}".toInt(16)
        val b = "${h[2]}${h[2]}".toInt(16)
        android.graphics.Color.argb(255, r, g, b)
    }
    ColorTokenFormat.CSS_RGB, ColorTokenFormat.COLOR_RGB -> {
        val r = (m.group(1)?.toInt() ?: return null).coerceIn(0, 255)
        val g = (m.group(2)?.toInt() ?: return null).coerceIn(0, 255)
        val b = (m.group(3)?.toInt() ?: return null).coerceIn(0, 255)
        android.graphics.Color.argb(255, r, g, b)
    }
    ColorTokenFormat.CSS_RGBA -> {
        val r = (m.group(1)?.toInt() ?: return null).coerceIn(0, 255)
        val g = (m.group(2)?.toInt() ?: return null).coerceIn(0, 255)
        val b = (m.group(3)?.toInt() ?: return null).coerceIn(0, 255)
        val aFloat = (m.group(4)?.toFloat() ?: return null).coerceIn(0f, 1f)
        android.graphics.Color.argb((aFloat * 255f).toInt(), r, g, b)
    }
    ColorTokenFormat.COLOR_ARGB -> {
        val a = (m.group(1)?.toInt() ?: return null).coerceIn(0, 255)
        val r = (m.group(2)?.toInt() ?: return null).coerceIn(0, 255)
        val g = (m.group(3)?.toInt() ?: return null).coerceIn(0, 255)
        val b = (m.group(4)?.toInt() ?: return null).coerceIn(0, 255)
        android.graphics.Color.argb(a, r, g, b)
    }
}

fun formatColorToken(color: Color, format: ColorTokenFormat): String {
    val argb = color.toArgb()
    val a = (argb ushr 24) and 0xFF
    val r = (argb ushr 16) and 0xFF
    val g = (argb ushr 8) and 0xFF
    val b = argb and 0xFF
    return when (format) {
        ColorTokenFormat.HEX_RGB -> String.format(Locale.US, "#%02X%02X%02X", r, g, b)
        ColorTokenFormat.HEX_ARGB -> String.format(Locale.US, "#%02X%02X%02X%02X", a, r, g, b)
        ColorTokenFormat.HEX_SHORT -> String.format(Locale.US, "#%X%X%X", r / 17, g / 17, b / 17)
        ColorTokenFormat.JAVA_0X -> String.format(Locale.US, "0x%02X%02X%02X%02X", a, r, g, b)
        ColorTokenFormat.CSS_RGB -> "rgb($r, $g, $b)"
        ColorTokenFormat.CSS_RGBA -> String.format(Locale.US, "rgba(%d, %d, %d, %.2f)", r, g, b, a / 255f)
        ColorTokenFormat.COLOR_RGB -> "Color.rgb($r, $g, $b)"
        ColorTokenFormat.COLOR_ARGB -> "Color.argb($a, $r, $g, $b)"
    }
}

@Composable
fun AdaptiveColorPickerDialog(
    initial: DetectedColorToken?,
    onApply: (replacement: String, replaceRange: IntRange?) -> Unit,
    onDismiss: () -> Unit
) {
    val extras = LocalNeonExtras.current
    val initArgb = initial?.argb ?: android.graphics.Color.rgb(33, 150, 243)
    var format by remember { mutableStateOf(initial?.format ?: ColorTokenFormat.HEX_RGB) }
    var a by remember { mutableFloatStateOf(((initArgb ushr 24) and 0xFF).toFloat()) }
    var r by remember { mutableFloatStateOf(((initArgb ushr 16) and 0xFF).toFloat()) }
    var g by remember { mutableFloatStateOf(((initArgb ushr 8) and 0xFF).toFloat()) }
    var b by remember { mutableFloatStateOf((initArgb and 0xFF).toFloat()) }

    val color = Color(r.toInt() / 255f, g.toInt() / 255f, b.toInt() / 255f, a.toInt() / 255f)
    val previewStr = remember(color, format) { formatColorToken(color, format) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = extras.surface,
        shape = RoundedCornerShape(4.dp),
        title = {
            Text(
                if (initial != null) "Color Picker (${initial.format.label})" else "Adaptive Color Picker",
                color = extras.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .background(color, RoundedCornerShape(4.dp))
                        .border(0.8.dp, extras.border, RoundedCornerShape(4.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        previewStr,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if ((r * 0.299 + g * 0.587 + b * 0.114) > 140) Color.Black else Color.White
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(ColorTokenFormat.HEX_RGB, ColorTokenFormat.HEX_ARGB, ColorTokenFormat.JAVA_0X, ColorTokenFormat.CSS_RGBA).forEach { fmt ->
                        val active = format == fmt
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .background(if (active) extras.primaryGlow.copy(alpha = 0.2f) else extras.background, RoundedCornerShape(4.dp))
                                .border(0.6.dp, if (active) extras.primaryGlow else extras.border, RoundedCornerShape(4.dp))
                                .clickable { format = fmt },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(fmt.label.take(7), fontSize = 9.5.sp, color = if (active) extras.primaryGlow else extras.textMuted)
                        }
                    }
                }
                Text("R: ${r.toInt()}  G: ${g.toInt()}  B: ${b.toInt()}  A: ${a.toInt()}", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, color = extras.textMuted)
                Slider(value = r, onValueChange = { r = it }, valueRange = 0f..255f)
                Slider(value = g, onValueChange = { g = it }, valueRange = 0f..255f)
                Slider(value = b, onValueChange = { b = it }, valueRange = 0f..255f)
                Slider(value = a, onValueChange = { a = it }, valueRange = 0f..255f)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val range = initial?.let { it.start until it.end }
                    onApply(previewStr, range)
                    onDismiss()
                },
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(containerColor = extras.primaryGlow)
            ) {
                Text(if (initial != null) "Update" else "Insert", color = extras.background, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = extras.textMuted) }
        }
    )
}
