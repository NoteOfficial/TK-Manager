package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNeonExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.regex.Pattern

private data class AudioTrackMeta(
    val title: String,
    val artist: String,
    val album: String,
    val bitrate: String,
    val coverBitmap: Bitmap?,
    val lyrics: List<LyricLine>,
    val lyricsSource: String
)

private data class LyricLine(
    val timeMs: Int,
    val text: String
)

private enum class RepeatMode { OFF, ALL, ONE }

private val LRC_TAG_PATTERN: Pattern = Pattern.compile("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?]")

private fun parseLyricsText(raw: String): List<LyricLine> {
    val result = mutableListOf<LyricLine>()
    raw.split('\n').forEach { lineRaw ->
        val line = lineRaw.trim()
        if (line.isEmpty()) return@forEach
        val matcher = LRC_TAG_PATTERN.matcher(line)
        val times = mutableListOf<Int>()
        var lastEnd = 0
        while (matcher.find()) {
            val min = matcher.group(1)?.toIntOrNull() ?: 0
            val sec = matcher.group(2)?.toIntOrNull() ?: 0
            val fracStr = matcher.group(3).orEmpty()
            val fracMs = when (fracStr.length) {
                0 -> 0
                1 -> (fracStr.toIntOrNull() ?: 0) * 100
                2 -> (fracStr.toIntOrNull() ?: 0) * 10
                else -> (fracStr.take(3).toIntOrNull() ?: 0)
            }
            times.add(min * 60_000 + sec * 1_000 + fracMs)
            lastEnd = matcher.end()
        }
        val text = line.substring(lastEnd).trim()
        if (times.isNotEmpty()) {
            if (text.isNotEmpty()) times.forEach { t -> result.add(LyricLine(t, text)) }
        } else if (!line.startsWith("[")) {
            result.add(LyricLine(-1, line))
        }
    }
    return if (result.any { it.timeMs >= 0 }) result.sortedBy { it.timeMs } else result
}

private fun extractEmbeddedId3Lyrics(file: File): String {
    if (!file.isFile || file.length() < 128L) return ""
    return runCatching {
        FileInputStream(file).use { fis ->
            val hdr = ByteArray(10)
            if (fis.read(hdr) != 10) return ""
            if (hdr[0] != 'I'.code.toByte() || hdr[1] != 'D'.code.toByte() || hdr[2] != '3'.code.toByte()) return ""
            val major = hdr[3].toInt() and 0xFF
            val tagSize = ((hdr[6].toInt() and 0x7F) shl 21) or
                ((hdr[7].toInt() and 0x7F) shl 14) or
                ((hdr[8].toInt() and 0x7F) shl 7) or
                (hdr[9].toInt() and 0x7F)
            val safeSize = tagSize.coerceIn(0, 512 * 1024)
            val body = ByteArray(safeSize)
            var read = 0
            while (read < safeSize) {
                val n = fis.read(body, read, safeSize - read)
                if (n <= 0) break
                read += n
            }
            var pos = 0
            while (pos + 10 <= read) {
                val id = String(body, pos, 4, StandardCharsets.US_ASCII)
                if (id.isBlank() || id[0] == '\u0000') break
                val fSize = if (major == 4) {
                    ((body[pos + 4].toInt() and 0x7F) shl 21) or
                        ((body[pos + 5].toInt() and 0x7F) shl 14) or
                        ((body[pos + 6].toInt() and 0x7F) shl 7) or
                        (body[pos + 7].toInt() and 0x7F)
                } else {
                    ((body[pos + 4].toInt() and 0xFF) shl 24) or
                        ((body[pos + 5].toInt() and 0xFF) shl 16) or
                        ((body[pos + 6].toInt() and 0xFF) shl 8) or
                        (body[pos + 7].toInt() and 0xFF)
                }
                if (fSize <= 0 || pos + 10 + fSize > read) break
                if (id == "USLT") {
                    val enc = body[pos + 10].toInt() and 0xFF
                    val charset: Charset = when (enc) {
                        1, 2 -> StandardCharsets.UTF_16
                        3 -> StandardCharsets.UTF_8
                        else -> StandardCharsets.ISO_8859_1
                    }
                    // Skip encoding (1) + lang (3) + descriptor up to null terminator
                    var textStart = pos + 14
                    val frameEnd = pos + 10 + fSize
                    if (enc == 1 || enc == 2) {
                        while (textStart + 1 < frameEnd && !(body[textStart] == 0.toByte() && body[textStart + 1] == 0.toByte())) {
                            textStart += 2
                        }
                        textStart += 2
                    } else {
                        while (textStart < frameEnd && body[textStart] != 0.toByte()) textStart++
                        textStart += 1
                    }
                    if (textStart < frameEnd) {
                        return String(body, textStart, frameEnd - textStart, charset).trim()
                    }
                }
                pos += 10 + fSize
            }
            ""
        }
    }.getOrDefault("")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MusicPlayerModal(
    filePath: String,
    onStatusMessage: (String) -> Unit,
    onLocateFile: ((String) -> Unit)? = null,
    onClose: () -> Unit
) {
    val extras = LocalNeonExtras.current
    var activePath by remember(filePath) { mutableStateOf(filePath) }
    val file = remember(activePath) { File(activePath) }
    val isLandscape = LocalConfiguration.current.orientation ==
        android.content.res.Configuration.ORIENTATION_LANDSCAPE

    val siblingTracks by produceState(initialValue = emptyList<File>(), key1 = file.parent) {
        val exts = setOf("mp3", "m4a", "wav", "ogg", "flac", "aac", "opus", "amr", "mid")
        value = withContext(Dispatchers.IO) {
            runCatching {
                file.parentFile?.listFiles()
                    ?.filter { it.isFile && it.extension.lowercase(Locale.US) in exts }
                    ?.sortedBy { it.name.lowercase(Locale.US) }
                    .orEmpty()
            }.getOrDefault(emptyList())
        }
    }

    var meta by remember(activePath) {
        mutableStateOf(AudioTrackMeta(file.nameWithoutExtension, "Unknown Artist", "", "", null, emptyList(), ""))
    }
    var isPlaying by remember { mutableStateOf(false) }
    var durationMs by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableIntStateOf(0) }
    var showFullArt by remember { mutableStateOf(false) }
    var showArtMenu by remember { mutableStateOf(false) }
    var showPlayerMenu by remember { mutableStateOf(false) }
    var showLyricsView by remember { mutableStateOf(false) }
    var showPlaylistSheet by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var playlistFilter by remember { mutableStateOf("") }

    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var repeatMode by remember { mutableStateOf(RepeatMode.ALL) }
    var shuffleEnabled by remember { mutableStateOf(false) }
    var lyricFontSp by remember { mutableFloatStateOf(14f) }
    var autoScrollLyrics by remember { mutableStateOf(true) }

    val player = remember(activePath) { MediaPlayer() }
    val lyricListState = rememberLazyListState()

    fun switchTrack(delta: Int) {
        if (siblingTracks.size <= 1) return
        val curIdx = siblingTracks.indexOfFirst { it.absolutePath == activePath }.coerceAtLeast(0)
        val nextIdx = if (shuffleEnabled && delta > 0) {
            (siblingTracks.indices - curIdx).random()
        } else {
            (curIdx + delta + siblingTracks.size) % siblingTracks.size
        }
        activePath = siblingTracks[nextIdx].absolutePath
    }

    LaunchedEffect(activePath) {
        meta = withContext(Dispatchers.IO) {
            val mmr = MediaMetadataRetriever()
            val (title, artist, album, br, bmp) = try {
                mmr.setDataSource(activePath)
                val t = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: file.nameWithoutExtension
                val a = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: "Unknown Artist"
                val al = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM).orEmpty()
                val b = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()?.let { "${it / 1000} kbps" }.orEmpty()
                val artBytes = mmr.embeddedPicture
                val decoded = artBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                listOf(t, a, al, b, decoded)
            } catch (_: Throwable) {
                listOf(file.nameWithoutExtension, "Unknown Artist", "", "", null)
            } finally {
                runCatching { mmr.release() }
            }

            // Load sidecar .lrc first, then fallback to embedded ID3v2 USLT lyrics
            var lrcSource = ""
            var parsedLyrics = emptyList<LyricLine>()
            val sidecarLrc = file.parentFile?.let { File(it, "${file.nameWithoutExtension}.lrc") }
            if (sidecarLrc != null && sidecarLrc.isFile) {
                val txt = runCatching { sidecarLrc.readText(StandardCharsets.UTF_8) }.getOrDefault("")
                if (txt.isNotBlank()) {
                    parsedLyrics = parseLyricsText(txt)
                    lrcSource = sidecarLrc.name
                }
            }
            if (parsedLyrics.isEmpty()) {
                val embedded = extractEmbeddedId3Lyrics(file)
                if (embedded.isNotBlank()) {
                    parsedLyrics = parseLyricsText(embedded)
                    lrcSource = "Embedded ID3 USLT"
                }
            }
            AudioTrackMeta(
                title = title as String,
                artist = artist as String,
                album = album as String,
                bitrate = br as String,
                coverBitmap = bmp as Bitmap?,
                lyrics = parsedLyrics,
                lyricsSource = lrcSource
            )
        }
    }

    LaunchedEffect(playbackSpeed, isPlaying, activePath) {
        if (isPlaying) {
            runCatching {
                player.playbackParams = PlaybackParams().setSpeed(playbackSpeed)
            }
        }
    }

    DisposableEffect(activePath) {
        runCatching {
            player.setDataSource(activePath)
            player.prepare()
            durationMs = player.duration.coerceAtLeast(0)
            player.setOnCompletionListener {
                when (repeatMode) {
                    RepeatMode.ONE -> {
                        runCatching { player.seekTo(0); player.start() }
                        isPlaying = true
                    }
                    RepeatMode.ALL -> {
                        if (siblingTracks.size > 1) switchTrack(1)
                        else { isPlaying = false; positionMs = 0 }
                    }
                    RepeatMode.OFF -> {
                        isPlaying = false
                        positionMs = 0
                    }
                }
            }
            player.start()
            isPlaying = true
        }.onFailure {
            onStatusMessage("Audio playback error: ${it.message}")
        }
        onDispose {
            runCatching {
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
    }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            positionMs = runCatching { player.currentPosition }.getOrDefault(positionMs)
            delay(250L)
        }
    }

    val activeLyricIndex = remember(meta.lyrics, positionMs) {
        if (meta.lyrics.isEmpty() || meta.lyrics.all { it.timeMs < 0 }) -1
        else meta.lyrics.indexOfLast { it.timeMs in 0..positionMs }
    }

    LaunchedEffect(activeLyricIndex, autoScrollLyrics, showLyricsView) {
        if (showLyricsView && autoScrollLyrics && activeLyricIndex >= 0) {
            runCatching { lyricListState.animateScrollToItem((activeLyricIndex - 2).coerceAtLeast(0)) }
        }
    }

    fun saveCoverArt() {
        val bmp = meta.coverBitmap ?: run {
            onStatusMessage("No embedded album art to save")
            return
        }
        val parent = file.parentFile ?: return
        val outFile = File(parent, "${file.nameWithoutExtension}_cover.png")
        runCatching {
            FileOutputStream(outFile).use { fos -> bmp.compress(Bitmap.CompressFormat.PNG, 100, fos) }
            onStatusMessage("Saved album art: ${outFile.name}")
        }.onFailure {
            onStatusMessage("Failed saving cover: ${it.message}")
        }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler(onBack = onClose)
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
                    IconButton(onClick = onClose, modifier = Modifier.testTag("music_player_close")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.primaryGlow)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Music Player", color = extras.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(file.name, color = extras.textMuted, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(
                        onClick = { showLyricsView = !showLyricsView },
                        modifier = Modifier.testTag("music_lyrics_toggle")
                    ) {
                        Icon(
                            Icons.Filled.Lyrics,
                            contentDescription = "Toggle Lyrics",
                            tint = if (showLyricsView) extras.primaryGlow else extras.textMuted
                        )
                    }
                    IconButton(
                        onClick = { showPlaylistSheet = true },
                        modifier = Modifier.testTag("music_playlist_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "Playlist", tint = extras.textPrimary)
                    }
                    IconButton(
                        onClick = { showSettingsDialog = true },
                        modifier = Modifier.testTag("music_settings_btn")
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = "Player Settings", tint = extras.textPrimary)
                    }
                    Box {
                        IconButton(onClick = { showPlayerMenu = true }, modifier = Modifier.testTag("music_player_menu_btn")) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Player menu", tint = extras.textPrimary)
                        }
                        DropdownMenu(expanded = showPlayerMenu, onDismissRequest = { showPlayerMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Locate Current File") },
                                leadingIcon = { Icon(Icons.Filled.FolderOpen, contentDescription = null) },
                                onClick = {
                                    showPlayerMenu = false
                                    if (onLocateFile != null) {
                                        onLocateFile(activePath)
                                        onClose()
                                    } else {
                                        onStatusMessage("File location: $activePath")
                                    }
                                }
                            )
                            if (meta.coverBitmap != null) {
                                DropdownMenuItem(
                                    text = { Text("Save Album Art (PNG)") },
                                    leadingIcon = { Icon(Icons.Filled.Download, contentDescription = null) },
                                    onClick = {
                                        showPlayerMenu = false
                                        saveCoverArt()
                                    }
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = extras.border)

                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .weight(if (isLandscape && siblingTracks.size > 1) 1.15f else 1f)
                            .fillMaxSize()
                            .padding(if (isLandscape) 12.dp else 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (showLyricsView) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .background(extras.surface, RoundedCornerShape(4.dp))
                                    .border(0.6.dp, extras.border, RoundedCornerShape(4.dp))
                                    .padding(12.dp)
                            ) {
                                Text(
                                    if (meta.lyricsSource.isNotBlank()) "Lyrics • ${meta.lyricsSource}" else "Lyrics",
                                    color = extras.primaryGlow,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                HorizontalDivider(color = extras.border, modifier = Modifier.padding(vertical = 6.dp))
                                if (meta.lyrics.isEmpty()) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text(
                                            "No sidecar .lrc or embedded ID3 USLT lyrics found for this track.",
                                            color = extras.textMuted,
                                            fontSize = 12.5.sp,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                } else {
                                    LazyColumn(state = lyricListState, modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        itemsIndexed(meta.lyrics) { idx, lrc ->
                                            val active = idx == activeLyricIndex
                                            Text(
                                                lrc.text,
                                                fontSize = if (active) (lyricFontSp + 2f).sp else lyricFontSp.sp,
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                                color = if (active) extras.primaryGlow else extras.textMuted,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable(enabled = lrc.timeMs >= 0) {
                                                        positionMs = lrc.timeMs
                                                        runCatching { player.seekTo(lrc.timeMs) }
                                                    }
                                                    .padding(vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        } else {
                            val cover = meta.coverBitmap
                            Box(
                                modifier = Modifier
                                    .size(if (isLandscape) 128.dp else 210.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(extras.surface)
                                    .border(1.dp, extras.border, RoundedCornerShape(6.dp))
                                    .combinedClickable(
                                        onClick = { showLyricsView = true },
                                        onLongClick = { if (cover != null) showFullArt = true }
                                    )
                                    .testTag("music_album_art_box"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (cover != null) {
                                    Image(
                                        bitmap = cover.asImageBitmap(),
                                        contentDescription = "Album art",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(Icons.Filled.AudioFile, contentDescription = "No album art", tint = extras.primaryGlow, modifier = Modifier.size(76.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            if (meta.lyrics.isNotEmpty() && activeLyricIndex in meta.lyrics.indices) {
                                Text(
                                    meta.lyrics[activeLyricIndex].text,
                                    color = extras.primaryGlow,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Text(
                                    if (cover != null) "Tap for lyrics • Long-press to view art" else "Tap box to view lyrics",
                                    color = extras.textMuted,
                                    fontSize = 11.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                        }

                        Text(meta.title, color = extras.textPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOfNotNull(meta.artist, meta.album.ifBlank { null }, meta.bitrate.ifBlank { null }).joinToString(" • "),
                            color = extras.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        Slider(
                            value = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f,
                            onValueChange = { frac ->
                                val target = (frac * durationMs).toInt()
                                positionMs = target
                                runCatching { player.seekTo(target) }
                            },
                            colors = SliderDefaults.colors(thumbColor = extras.primaryGlow, activeTrackColor = extras.primaryGlow),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(formatTime(positionMs), fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = extras.textMuted)
                            Text("${String.format(Locale.US, "%.2fx", playbackSpeed)}", fontFamily = JetBrainsMonoFontFamily, fontSize = 10.5.sp, color = extras.primaryGlow)
                            Text(formatTime(durationMs), fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = extras.textMuted)
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { shuffleEnabled = !shuffleEnabled }) {
                                Icon(Icons.Filled.Shuffle, contentDescription = "Shuffle", tint = if (shuffleEnabled) extras.primaryGlow else extras.textMuted)
                            }
                            IconButton(onClick = { switchTrack(-1) }, enabled = siblingTracks.size > 1) {
                                Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous", tint = extras.textPrimary)
                            }
                            Surface(
                                onClick = {
                                    runCatching {
                                        if (player.isPlaying) { player.pause(); isPlaying = false }
                                        else { player.start(); isPlaying = true }
                                    }
                                },
                                shape = RoundedCornerShape(4.dp),
                                color = extras.primaryGlow,
                                modifier = Modifier.width(124.dp).height(48.dp).testTag("music_play_pause_btn")
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                    Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = "Play/Pause", tint = extras.background)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isPlaying) "PAUSE" else "PLAY", color = extras.background, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                            IconButton(onClick = { switchTrack(1) }, enabled = siblingTracks.size > 1) {
                                Icon(Icons.Filled.SkipNext, contentDescription = "Next", tint = extras.textPrimary)
                            }
                            IconButton(onClick = {
                                repeatMode = when (repeatMode) {
                                    RepeatMode.OFF -> RepeatMode.ALL
                                    RepeatMode.ALL -> RepeatMode.ONE
                                    RepeatMode.ONE -> RepeatMode.OFF
                                }
                            }) {
                                Icon(
                                    if (repeatMode == RepeatMode.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                                    contentDescription = "Repeat mode",
                                    tint = if (repeatMode != RepeatMode.OFF) extras.primaryGlow else extras.textMuted
                                )
                            }
                        }
                    }

                    if (isLandscape && siblingTracks.size > 1) {
                        Column(
                            modifier = Modifier
                                .weight(0.95f)
                                .fillMaxSize()
                                .background(extras.surface)
                                .border(0.6.dp, extras.border)
                        ) {
                            Text("Playlist (${siblingTracks.size})", color = extras.primaryGlow, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(12.dp))
                            HorizontalDivider(color = extras.border, thickness = 0.6.dp)
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                items(siblingTracks, key = { it.absolutePath }) { tr ->
                                    val isCur = tr.absolutePath == activePath
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(if (isCur) extras.primaryGlow.copy(alpha = 0.16f) else extras.surface)
                                            .clickable { activePath = tr.absolutePath }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.AudioFile, contentDescription = null, tint = if (isCur) extras.primaryGlow else extras.textMuted, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(tr.name, color = if (isCur) extras.primaryGlow else extras.textPrimary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    }
                                    HorizontalDivider(color = extras.border, thickness = 0.4.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPlaylistSheet) {
        val filtered = remember(siblingTracks, playlistFilter) {
            val q = playlistFilter.trim().lowercase(Locale.US)
            if (q.isEmpty()) siblingTracks else siblingTracks.filter { it.name.lowercase(Locale.US).contains(q) }
        }
        AlertDialog(
            onDismissRequest = { showPlaylistSheet = false },
            containerColor = extras.surface,
            shape = RoundedCornerShape(4.dp),
            title = { Text("Playlist (${siblingTracks.size})", color = extras.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = playlistFilter,
                        onValueChange = { playlistFilter = it },
                        label = { Text("Filter tracks") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(260.dp)) {
                        items(filtered, key = { it.absolutePath }) { tr ->
                            val isCur = tr.absolutePath == activePath
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isCur) extras.primaryGlow.copy(alpha = 0.14f) else extras.surface)
                                    .clickable {
                                        activePath = tr.absolutePath
                                        showPlaylistSheet = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.AudioFile, contentDescription = null, tint = if (isCur) extras.primaryGlow else extras.textMuted, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(tr.name, color = if (isCur) extras.primaryGlow else extras.textPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            }
                            HorizontalDivider(color = extras.border, thickness = 0.4.dp)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPlaylistSheet = false }) { Text("Close", color = extras.primaryGlow) } }
        )
    }

    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            containerColor = extras.surface,
            shape = RoundedCornerShape(4.dp),
            title = { Text("Player & Lyrics Settings", color = extras.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Playback Speed", color = extras.primaryGlow, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { sp ->
                            val sel = playbackSpeed == sp
                            OutlinedButton(
                                onClick = { playbackSpeed = sp },
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("${sp}x", fontSize = 10.sp, color = if (sel) extras.primaryGlow else extras.textMuted, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Auto-scroll Lyrics", color = extras.textPrimary, fontSize = 13.sp)
                        Switch(checked = autoScrollLyrics, onCheckedChange = { autoScrollLyrics = it })
                    }
                    Text("Lyrics Font Size: ${lyricFontSp.toInt()} sp", color = extras.textMuted, fontSize = 11.5.sp)
                    Slider(value = lyricFontSp, onValueChange = { lyricFontSp = it }, valueRange = 11f..22f)
                }
            },
            confirmButton = { TextButton(onClick = { showSettingsDialog = false }) { Text("Done", color = extras.primaryGlow) } }
        )
    }

    if (showFullArt && meta.coverBitmap != null) {
        Dialog(onDismissRequest = { showFullArt = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            BackHandler(onBack = { showFullArt = false })
            Surface(color = extras.background, modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(56.dp).background(extras.surface).padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { showFullArt = false }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = extras.primaryGlow)
                        }
                        Text("Album Artwork", color = extras.textPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Box {
                            IconButton(onClick = { showArtMenu = true }, modifier = Modifier.testTag("music_art_menu_btn")) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "Artwork options", tint = extras.textPrimary)
                            }
                            DropdownMenu(expanded = showArtMenu, onDismissRequest = { showArtMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Save image file (PNG)") },
                                    leadingIcon = { Icon(Icons.Filled.Download, contentDescription = null) },
                                    onClick = { showArtMenu = false; saveCoverArt() }
                                )
                            }
                        }
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Image(bitmap = meta.coverBitmap!!.asImageBitmap(), contentDescription = "Full-screen album artwork", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
}

private fun formatTime(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format(Locale.US, "%02d:%02d", min, sec)
}
