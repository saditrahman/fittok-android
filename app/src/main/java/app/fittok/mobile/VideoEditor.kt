package app.fittok.mobile

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.net.toUri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.common.util.UnstableApi
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private val editorInk = Color(0xFF17231F)
private val editorMuted = Color(0xFF718079)
private val editorMint = Color(0xFFE2F4E9)
private val editorCoral = Color(0xFFFF765E)

@Composable
@OptIn(UnstableApi::class)
fun VideoEditorScreen(padding: PaddingValues, token: String = "", onExported: (File, VideoEditState, String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var audioUri by remember { mutableStateOf<Uri?>(null) }
    var videoName by remember { mutableStateOf("") }
    var audioName by remember { mutableStateOf("") }
    var duration by remember { mutableFloatStateOf(60f) }
    var start by remember { mutableFloatStateOf(0f) }
    var end by remember { mutableFloatStateOf(60f) }
    var speed by remember { mutableFloatStateOf(1f) }
    var rotation by remember { mutableFloatStateOf(0f) }
    var muted by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var overlayText by remember { mutableStateOf("") }
    var sticker by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("none") }
    var textPosition by remember { mutableStateOf("center") }
    var selectedSoundId by remember { mutableStateOf("") }
    var selectedSoundTitle by remember { mutableStateOf("") }
    var selectedSoundUrl by remember { mutableStateOf("") }
    var sounds by remember { mutableStateOf(emptyList<SoundApi>()) }
    var showSounds by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        videoUri = uri; videoName = displayName(context, uri); duration = readDurationSeconds(context, uri).coerceAtLeast(1f); start = 0f; end = duration
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> uri?.let { audioUri = it; audioName = displayName(context, it); muted = true } }

    LazyColumn(contentPadding = PaddingValues(20.dp, padding.calculateTopPadding() + 12.dp, 20.dp, padding.calculateBottomPadding() + 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Text("Create a post", fontSize = 28.sp, fontWeight = FontWeight.Bold); Text("Edit your video before it leaves your phone.", color = editorMuted, modifier = Modifier.padding(top = 4.dp)) }
        item { Button(onClick = { videoPicker.launch("video/*") }, colors = ButtonDefaults.buttonColors(containerColor = editorInk), modifier = Modifier.fillMaxWidth()) { Text(if (videoUri == null) "Choose video" else "Change video") }; if (videoName.isNotBlank()) Text("Selected: $videoName", color = editorMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp)) }
        item { Card(colors = CardDefaults.cardColors(containerColor = editorMint)) { Column(Modifier.padding(16.dp)) { Text("Timeline", fontWeight = FontWeight.Bold); Text("Start ${start.toInt()}s · End ${end.toInt()}s · ${(end - start).toInt()}s clip", color = editorMuted, fontSize = 12.sp); Text("Trim start", fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp)); Slider(value = start, onValueChange = { start = it.coerceAtMost(end - 1f) }, valueRange = 0f..duration); Text("Trim end", fontSize = 12.sp); Slider(value = end, onValueChange = { end = it.coerceAtLeast(start + 1f) }, valueRange = 1f..duration) } } }
        item { Card(colors = CardDefaults.cardColors(containerColor = Color.White)) { Column(Modifier.padding(16.dp)) { Text("Sound & motion", fontWeight = FontWeight.Bold); Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) { TextButton(onClick = { muted = !muted }) { Text(if (muted) "Original audio muted" else "Mute original audio") }; TextButton(onClick = { audioPicker.launch("audio/*") }) { Text(if (audioUri == null) "Add audio" else "Change audio") } }; TextButton(onClick = { showSounds = true; scope.launch { sounds = runCatching { ApiClient.service.sounds("Bearer $token").sounds }.getOrDefault(emptyList()) } }) { Text(if (selectedSoundTitle.isBlank()) "Choose FitTok sound" else "Sound: $selectedSoundTitle") }; if (audioName.isNotBlank()) Text("Added: $audioName", color = editorMuted, fontSize = 12.sp); Text("Speed: ${"%.1f".format(speed)}×", fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp)); Slider(value = speed, onValueChange = { speed = it }, valueRange = .5f..2f, steps = 5); Text("Rotation: ${rotation.toInt()}°", fontSize = 12.sp); Row { listOf(0f, 90f, 180f, 270f).forEach { value -> TextButton(onClick = { rotation = value }) { Text("${value.toInt()}°", color = if (rotation == value) editorInk else editorMuted, fontWeight = if (rotation == value) FontWeight.Bold else FontWeight.Normal) } } } } } }
        item { Card(colors = CardDefaults.cardColors(containerColor = editorMint)) { Column(Modifier.padding(16.dp)) { Text("Overlay & filter", fontWeight = FontWeight.Bold); OutlinedTextField(overlayText, { overlayText = it.take(80) }, label = { Text("Overlay text") }, modifier = Modifier.fillMaxWidth(), singleLine = true); OutlinedTextField(sticker, { sticker = it.take(8) }, label = { Text("Sticker / emoji") }, modifier = Modifier.fillMaxWidth(), singleLine = true); Text("Filter", fontSize = 12.sp); Row { listOf("none", "vivid", "warm", "mono").forEach { value -> TextButton(onClick = { filter = value }) { Text(value, color = if (filter == value) editorInk else editorMuted, fontWeight = if (filter == value) FontWeight.Bold else FontWeight.Normal) } } }; Text("Text position", fontSize = 12.sp); Row { listOf("top", "center", "bottom").forEach { value -> TextButton(onClick = { textPosition = value }) { Text(value, color = if (textPosition == value) editorInk else editorMuted, fontWeight = if (textPosition == value) FontWeight.Bold else FontWeight.Normal) } } } } } }
        item { OutlinedTextField(title, { title = it }, label = { Text("Post title") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
        item { Button(enabled = videoUri != null && title.isNotBlank() && !exporting, onClick = { val uri = videoUri ?: return@Button; exporting = true; status = "Exporting edited video…"; scope.launch { try { val edit = VideoEditState(start, end, muted, speed, rotation, overlayText, sticker, filter, textPosition, selectedSoundId, selectedSoundTitle); val downloadedSound = if (audioUri == null && selectedSoundUrl.isNotBlank()) downloadAudio(context, selectedSoundUrl) else null; val output = exportEditedVideo(context, uri, audioUri ?: downloadedSound?.toUri(), edit); downloadedSound?.delete(); status = "Uploading edited video…"; onExported(output, edit, title.trim()) } catch (error: Exception) { status = "Export failed: ${error.message ?: "unsupported media"}" } finally { exporting = false } } }, colors = ButtonDefaults.buttonColors(containerColor = editorCoral), modifier = Modifier.fillMaxWidth()) { Text(if (exporting) "Exporting…" else "Export & upload") }; if (status.isNotBlank()) Text(status, color = editorMuted, fontSize = 12.sp) }
    }
    if (showSounds) AlertDialog(onDismissRequest = { showSounds = false }, title = { Text("Choose a FitTok sound") }, text = { LazyColumn { items(sounds.size) { index -> val sound = sounds[index]; TextButton(onClick = { selectedSoundId = sound._id; selectedSoundTitle = sound.title; selectedSoundUrl = sound.audioUrl; showSounds = false }, modifier = Modifier.fillMaxWidth()) { Column(Modifier.fillMaxWidth()) { Text(sound.title, fontWeight = FontWeight.Bold); Text(sound.artist.ifBlank { "Original sound" }, color = editorMuted, fontSize = 12.sp) } } } } }, confirmButton = { TextButton(onClick = { showSounds = false }) { Text("Close") } })
}

data class VideoEditState(val trimStartSeconds: Float, val trimEndSeconds: Float, val muted: Boolean, val playbackRate: Float, val rotationDegrees: Float, val overlayText: String = "", val sticker: String = "", val filter: String = "none", val textPosition: String = "center", val soundId: String = "", val soundTitle: String = "")

@OptIn(UnstableApi::class)
suspend fun exportEditedVideo(context: Context, videoUri: Uri, audioUri: Uri?, edit: VideoEditState): File = withContext(Dispatchers.Main) {
    val output = File.createTempFile("fittok-edited-", ".mp4", context.cacheDir)
    val clipping = MediaItem.ClippingConfiguration.Builder().setStartPositionMs((edit.trimStartSeconds * 1000).toLong()).setEndPositionMs((edit.trimEndSeconds * 1000).toLong()).build()
    val media = MediaItem.Builder().setUri(videoUri).setClippingConfiguration(clipping).build()
    val effects = Effects(emptyList(), listOf(ScaleAndRotateTransformation.Builder().setRotationDegrees(edit.rotationDegrees).build()))
    val speedProvider = object : SpeedProvider { override fun getNextSpeedChangeTimeUs(timeUs: Long) = C.TIME_END_OF_SOURCE; override fun getSpeed(timeUs: Long) = edit.playbackRate }
    val video = EditedMediaItem.Builder(media).setRemoveAudio(edit.muted || audioUri != null).setEffects(effects).setSpeed(speedProvider).build()
    val videoSequence = EditedMediaItemSequence.withAudioAndVideoFrom(listOf(video))
    val sequences = if (audioUri != null) { val audio = EditedMediaItem.Builder(MediaItem.fromUri(audioUri)).build(); val audioSequence = EditedMediaItemSequence.withAudioFrom(listOf(audio)).buildUpon().setIsLooping(true).build(); listOf(videoSequence, audioSequence) } else listOf(videoSequence)
    val composition = Composition.Builder(sequences).build()
    kotlinx.coroutines.suspendCancellableCoroutine<File> { continuation ->
        val transformer = Transformer.Builder(context).addListener(object : Transformer.Listener { override fun onCompleted(composition: Composition, result: ExportResult) { if (continuation.isActive) continuation.resume(output) {} }; override fun onError(composition: Composition, result: ExportResult, exception: ExportException) { if (continuation.isActive) continuation.resumeWithException(exception) } }).build()
        transformer.start(composition, output.absolutePath)
    }
}

private fun displayName(context: Context, uri: Uri): String { val cursor = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null); cursor?.use { if (it.moveToFirst()) return it.getString(0) }; return uri.lastPathSegment ?: "media" }
private fun readDurationSeconds(context: Context, uri: Uri): Float { return try { android.media.MediaMetadataRetriever().run { setDataSource(context, uri); val value = extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 60000; release(); value / 1000f } } catch (_: Exception) { 60f } }

private suspend fun downloadAudio(context: Context, url: String): File = withContext(Dispatchers.IO) { val file = File.createTempFile("fittok-sound-", ".audio", context.cacheDir); URL(url).openStream().use { input -> FileOutputStream(file).use { output -> input.copyTo(output) } }; file }

