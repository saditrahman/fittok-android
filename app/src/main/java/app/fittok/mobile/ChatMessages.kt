package app.fittok.mobile

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import io.socket.client.Socket
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.UUID

internal fun List<MessageApi>.upsert(msg: MessageApi): List<MessageApi> {
    val previous = find { it._id == msg._id }
    if (previous == null) return (this + msg).sortedBy { it.createdAt }
    // A delayed HTTP response must not undo a newer delivery/read acknowledgement.
    return map { if (it._id == msg._id) msg.copy(delivered = it.delivered || msg.delivered, read = it.read || msg.read) else it }
}

internal fun mergeHistory(
    before: List<MessageApi>, now: List<MessageApi>, history: List<MessageApi>, replace: Boolean
): List<MessageApi> {
    val old = before.associateBy { it._id }
    val current = now.associateBy { it._id }
    val removed = old.keys - current.keys
    val newer = if (replace) now.filter { old[it._id] != it } else now
    return (newer + history.filterNot { it._id in removed }).distinctBy { it._id }.sortedBy { it.createdAt }
}

internal val MessageApi.receipt: String
    get() = when { read -> "Seen"; delivered -> "Delivered"; else -> "Sent" }

@Composable
internal fun MessageBubble(msg: MessageApi, mine: Boolean, theme: ChatTheme, onActions: () -> Unit) {
    val color = if (mine) theme.onOutgoing else theme.text
    val time = remember(msg.createdAt) {
        runCatching { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
            .withZone(ZoneId.systemDefault()).format(Instant.parse(msg.createdAt)) }.getOrDefault("")
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        Surface(
            onClick = onActions,
            modifier = Modifier.widthIn(max = 290.dp),
            shape = RoundedCornerShape(20.dp, 20.dp, if (mine) 4.dp else 20.dp, if (mine) 20.dp else 4.dp),
            color = if (mine) theme.outgoing else theme.surface, contentColor = color
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                when {
                    msg.type == "gif" && msg.mediaUrl.isNotBlank() ->
                        AsyncImage(msg.mediaUrl, "GIF", Modifier.width(200.dp).height(140.dp))
                    msg.type == "voice" && msg.mediaUrl.isNotBlank() -> VoicePlayer(msg.mediaUrl, color)
                    else -> Text(msg.text, fontSize = 16.sp)
                }
                if (msg.reactions.isNotEmpty()) {
                    Text(msg.reactions.values.groupingBy { it }.eachCount().entries.joinToString("  ") { (emoji, count) ->
                        if (count == 1) emoji else "$emoji $count"
                    }, Modifier.padding(top = 6.dp))
                }
            }
        }
        Text(listOfNotNull(time.takeIf { it.isNotBlank() }, msg.receipt.takeIf { mine }).joinToString("  ·  "),
            fontSize = 11.sp, color = theme.muted, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

@Composable
private fun VoicePlayer(url: String, color: Color) {
    val context = LocalContext.current
    var player by remember(url) { mutableStateOf<ExoPlayer?>(null) }
    var playing by remember(url) { mutableStateOf(false) }
    var failed by remember(url) { mutableStateOf(false) }
    DisposableEffect(url) { onDispose { player?.release() } }
    androidx.lifecycle.compose.LifecycleResumeEffect(url) { onPauseOrDispose { player?.pause() } }
    TextButton(onClick = {
        if (playing) player?.pause() else {
            val audio = player ?: ExoPlayer.Builder(context).build().also {
                player = it
                it.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
                    override fun onPlayerError(error: androidx.media3.common.PlaybackException) { failed = true }
                })
                it.setMediaItem(MediaItem.fromUri(url))
            }
            if (audio.playbackState == Player.STATE_ENDED) audio.seekTo(0)
            failed = false
            audio.prepare()
            audio.play()
        }
    }) {
        Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = color)
        Text(when { failed -> "Retry playback"; playing -> "Pause"; else -> "Voice note" }, color = color)
    }
}

@Composable
internal fun ReactionPicker(
    msg: MessageApi, owner: String, close: () -> Unit, select: (String) -> Unit, delete: () -> Unit
) {
    val selected = msg.reactions[owner]
    AlertDialog(
        onDismissRequest = close, title = { Text("React to message") },
        text = {
            Column {
                listOf("❤️", "😂", "🔥", "💪", "👏", "👍").chunked(3).forEach { emojis ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        emojis.forEach { emoji ->
                            Surface(onClick = { select(if (emoji == selected) "" else emoji) }, shape = CircleShape,
                                color = if (emoji == selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent) {
                                Text(emoji, fontSize = 26.sp, modifier = Modifier.padding(12.dp))
                            }
                        }
                    }
                }
                if (selected != null) TextButton(onClick = { select("") }) { Text("Remove my reaction") }
                if (msg.sender?._id == owner) TextButton(onClick = delete) { Text("Delete for everyone", color = MaterialTheme.colorScheme.error) }
            }
        }, confirmButton = { TextButton(onClick = close) { Text("Close") } }
    )
}

private class Recording(val recorder: MediaRecorder, val file: File) {
    fun finish(keep: Boolean): File? {
        val stopped = runCatching { recorder.stop() }.isSuccess
        recorder.release()
        if (stopped && keep && file.length() > 0) return file
        file.delete()
        return null
    }
}

@Composable
internal fun Composer(
    auth: String, thread: String, socket: Socket, active: Boolean, theme: ChatTheme,
    onMessage: (MessageApi) -> Unit, status: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }
    var gifs by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failedSend by remember { mutableStateOf<Map<String, String>?>(null) }
    var lastTyping by remember { mutableLongStateOf(0L) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun stopTyping() {
        if (lastTyping > 0 && socket.connected()) socket.emit("typing_stop", JSONObject().put("conversationId", thread))
        lastTyping = 0
    }
    fun changeText(value: String) {
        text = value
        if (value.isBlank()) stopTyping()
        else if (active && socket.connected() && (lastTyping == 0L || SystemClock.elapsedRealtime() - lastTyping > 1800L)) {
            socket.emit("typing_start", JSONObject().put("conversationId", thread))
            lastTyping = SystemClock.elapsedRealtime()
        }
    }
    LaunchedEffect(text) { if (lastTyping > 0) { delay(2800); stopTyping() } }
    DisposableEffect(active) {
        onDispose {
            stopTyping()
            recording?.finish(false)
            recording = null
        }
    }
    fun send(payload: Map<String, String>, file: File? = null) {
        if (busy) { file?.delete(); return }
        stopTyping()
        busy = true
        val draft = text
        status("")
        scope.launch {
            try {
                val body = payload.toMutableMap()
                if (file != null) {
                    checkUploadSize(file.length())
                    val audio = MultipartBody.Part.createFormData("audio", file.name, file.asRequestBody("audio/mp4".toMediaType()))
                    body["mediaUrl"] = requireNotNull(ApiClient.service.uploadMessageAudio(auth, audio)["url"]?.takeIf { it.isNotBlank() })
                }
                if ("clientMessageId" !in body) body["clientMessageId"] = UUID.randomUUID().toString()
                failedSend = body
                onMessage(ApiClient.service.sendMessage(auth, thread, body))
                if (body["type"] == "text" && text == draft && draft.trim() == body["text"]) text = ""
                failedSend = null
                status("")
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { status(uploadProblem(e, if (file != null && failedSend == null) "Voice upload failed. Record a new note." else "Couldn’t send message.")) }
            finally { file?.delete(); busy = false }
        }
    }
    @Suppress("DEPRECATION")
    fun startRecording() {
        if (recording != null || busy) return
        var output: File? = null
        var recorder: MediaRecorder? = null
        try {
            val file = File.createTempFile("fittok-voice-", ".m4a", context.cacheDir)
            output = file
            val mic = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
            recorder = mic
            mic.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(file.absolutePath)
                setMaxFileSize(MAX_UPLOAD_BYTES)
                setOnInfoListener { source, what, _ ->
                    if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED && source === recording?.recorder) {
                        recording?.finish(false)
                        recording = null
                        status("Voice notes are limited to 10 MB. Please record a shorter note.")
                    }
                }
                prepare()
                start()
            }
            recording = Recording(mic, file)
            status("")
        } catch (_: Exception) {
            recorder?.release()
            output?.delete()
            status("Couldn’t start the microphone.")
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) startRecording() else status("Allow microphone access to record voice notes.")
    }
    if (gifs) GifDialog(auth.removePrefix("Bearer "), { gifs = false }) { url ->
        gifs = false
        send(mapOf("type" to "gif", "mediaUrl" to url))
    }
    failedSend?.takeIf { !busy }?.let { previous ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { send(previous) }) { Text("Retry failed message", color = theme.muted) }
            TextButton(onClick = { failedSend = null; status("") }) { Text("Dismiss", color = theme.muted) }
        }
    }
    Row(Modifier.fillMaxWidth().background(theme.surface).padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        val capture = recording
        if (capture != null) {
            IconButton(onClick = { capture.finish(false); recording = null }) { Icon(Icons.Default.Close, "Discard", tint = theme.text) }
            Text("Recording · 10 MB max", Modifier.weight(1f), color = theme.text)
            IconButton(onClick = {
                recording = null
                val file = capture.finish(true)
                if (file != null) send(mapOf("type" to "voice"), file) else status("Note too short. Try again.")
            }) { Icon(Icons.AutoMirrored.Filled.Send, "Send voice note", tint = theme.text) }
        } else {
            IconButton(enabled = !busy, onClick = { gifs = true }) { Icon(Icons.Default.GifBox, "Find GIF", tint = theme.text) }
            OutlinedTextField(text, { if (it.length <= 1000) changeText(it) else status("Messages can have up to 1,000 characters.") },
                modifier = Modifier.weight(1f), placeholder = { Text("Message", color = theme.muted) },
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = theme.text, unfocusedTextColor = theme.text,
                    cursorColor = theme.muted, unfocusedBorderColor = theme.muted.copy(alpha = 0.5f), focusedBorderColor = theme.muted),
                shape = RoundedCornerShape(24.dp), maxLines = 4)
            when {
                busy -> CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp), color = theme.muted)
                text.isBlank() -> IconButton(onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startRecording()
                    else permission.launch(Manifest.permission.RECORD_AUDIO)
                }) { Icon(Icons.Default.Mic, "Record voice note, 10 MB maximum", tint = theme.text) }
                else -> IconButton(onClick = {
                    val same = failedSend?.takeIf { it["type"] == "text" && it["text"] == text.trim() }
                    send(same ?: mapOf("type" to "text", "text" to text.trim()))
                }, modifier = Modifier.padding(start = 4.dp).background(theme.outgoing, CircleShape)) {
                    Icon(Icons.AutoMirrored.Filled.Send, "Send message", tint = theme.onOutgoing)
                }
            }
        }
    }
}
