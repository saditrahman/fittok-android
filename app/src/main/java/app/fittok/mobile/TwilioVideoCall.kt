package app.fittok.mobile

import android.content.Context
import android.Manifest
import android.content.pm.PackageManager
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import com.twilio.video.CameraCapturer
import com.twilio.video.ConnectOptions
import com.twilio.video.LocalAudioTrack
import com.twilio.video.LocalVideoTrack
import com.twilio.video.RemoteParticipant
import com.twilio.video.RemoteVideoTrack
import com.twilio.video.RemoteVideoTrackPublication
import com.twilio.video.Room
import com.twilio.video.Video
import com.twilio.video.VideoView
import com.twilio.video.TwilioException
import tvi.webrtc.Camera2Enumerator

class TwilioVideoCallController(private val context: Context) {
    private var room: Room? = null
    private var camera: CameraCapturer? = null
    private var audio: LocalAudioTrack? = null
    private var video: LocalVideoTrack? = null

    fun connect(accessToken: String, roomName: String, localView: VideoView, remoteView: VideoView, status: (String) -> Unit) {
        val enumerator = Camera2Enumerator(context)
        val cameraId = enumerator.deviceNames.firstOrNull { enumerator.isFrontFacing(it) } ?: enumerator.deviceNames.firstOrNull()
        if (cameraId == null) { status("No camera available"); return }
        val capturer = CameraCapturer(context, cameraId)
        camera = capturer
        audio = LocalAudioTrack.create(context, true)
        video = LocalVideoTrack.create(context, true, capturer)
        video?.addSink(localView)
        val options = ConnectOptions.Builder(accessToken).roomName(roomName).audioTracks(listOfNotNull(audio)).videoTracks(listOfNotNull(video)).build()
        room = Video.connect(context, options, object : Room.Listener {
            override fun onConnected(room: Room) {
                status(if (room.remoteParticipants.isEmpty()) "Ringing… waiting for the other person" else "Connected")
                room.remoteParticipants.forEach { attachParticipant(it, remoteView, status) }
            }
            override fun onConnectFailure(room: Room, twilioException: TwilioException) { status("Twilio connection failed: ${twilioException.message}") }
            override fun onDisconnected(room: Room, twilioException: TwilioException?) { status("Call ended") }
            override fun onParticipantConnected(room: Room, participant: RemoteParticipant) { attachParticipant(participant, remoteView, status) }
            override fun onParticipantDisconnected(room: Room, participant: RemoteParticipant) { status("Partner left") }
            override fun onReconnected(room: Room) { status("Twilio reconnected") }
            override fun onReconnecting(room: Room, twilioException: TwilioException) { status("Reconnecting…") }
            override fun onRecordingStarted(room: Room) {}
            override fun onRecordingStopped(room: Room) {}
        })
    }

    private fun attachParticipant(participant: RemoteParticipant, remoteView: VideoView, status: (String) -> Unit) {
        status("Connected")
        participant.remoteVideoTracks.firstOrNull()?.remoteVideoTrack?.addSink(remoteView)
        participant.setListener(object : RemoteParticipant.Listener {
            override fun onAudioTrackPublished(participant: RemoteParticipant, publication: com.twilio.video.RemoteAudioTrackPublication) {}
            override fun onAudioTrackUnpublished(participant: RemoteParticipant, publication: com.twilio.video.RemoteAudioTrackPublication) {}
            override fun onAudioTrackSubscribed(participant: RemoteParticipant, publication: com.twilio.video.RemoteAudioTrackPublication, remoteAudioTrack: com.twilio.video.RemoteAudioTrack) {}
            override fun onAudioTrackSubscriptionFailed(participant: RemoteParticipant, publication: com.twilio.video.RemoteAudioTrackPublication, twilioException: TwilioException) {}
            override fun onAudioTrackUnsubscribed(participant: RemoteParticipant, publication: com.twilio.video.RemoteAudioTrackPublication, remoteAudioTrack: com.twilio.video.RemoteAudioTrack) {}
            override fun onVideoTrackPublished(participant: RemoteParticipant, publication: RemoteVideoTrackPublication) {}
            override fun onVideoTrackUnpublished(participant: RemoteParticipant, publication: RemoteVideoTrackPublication) {}
            override fun onVideoTrackSubscribed(participant: RemoteParticipant, publication: RemoteVideoTrackPublication, remoteVideoTrack: RemoteVideoTrack) { remoteVideoTrack.addSink(remoteView) }
            override fun onVideoTrackSubscriptionFailed(participant: RemoteParticipant, publication: RemoteVideoTrackPublication, twilioException: TwilioException) {}
            override fun onVideoTrackUnsubscribed(participant: RemoteParticipant, publication: RemoteVideoTrackPublication, remoteVideoTrack: RemoteVideoTrack) { remoteVideoTrack.removeSink(remoteView) }
            override fun onDataTrackPublished(participant: RemoteParticipant, publication: com.twilio.video.RemoteDataTrackPublication) {}
            override fun onDataTrackUnpublished(participant: RemoteParticipant, publication: com.twilio.video.RemoteDataTrackPublication) {}
            override fun onDataTrackSubscribed(participant: RemoteParticipant, publication: com.twilio.video.RemoteDataTrackPublication, remoteDataTrack: com.twilio.video.RemoteDataTrack) {}
            override fun onDataTrackSubscriptionFailed(participant: RemoteParticipant, publication: com.twilio.video.RemoteDataTrackPublication, twilioException: TwilioException) {}
            override fun onDataTrackUnsubscribed(participant: RemoteParticipant, publication: com.twilio.video.RemoteDataTrackPublication, remoteDataTrack: com.twilio.video.RemoteDataTrack) {}
            override fun onAudioTrackEnabled(participant: RemoteParticipant, publication: com.twilio.video.RemoteAudioTrackPublication) {}
            override fun onAudioTrackDisabled(participant: RemoteParticipant, publication: com.twilio.video.RemoteAudioTrackPublication) {}
            override fun onVideoTrackEnabled(participant: RemoteParticipant, publication: RemoteVideoTrackPublication) {}
            override fun onVideoTrackDisabled(participant: RemoteParticipant, publication: RemoteVideoTrackPublication) {}
        })
    }

    fun setMuted(muted: Boolean) { audio?.enable(!muted) }
    fun setCameraEnabled(enabled: Boolean) { video?.enable(enabled) }
    fun close() { room?.disconnect(); video?.release(); audio?.release(); camera?.stopCapture(); camera?.dispose(); room = null }
}

private fun formatCallTime(seconds: Int): String {
    val minutes = seconds / 60
    val remainder = seconds % 60
    return "%02d:%02d".format(minutes, remainder)
}

@Composable
fun TwilioVideoCallScreen(token: String, conversationId: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val controller = remember { TwilioVideoCallController(context) }
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED && ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }
    var localView by remember { mutableStateOf<VideoView?>(null) }
    var remoteView by remember { mutableStateOf<VideoView?>(null) }
    var status by remember { mutableStateOf("Requesting camera and microphone…") }
    var elapsedSeconds by remember { mutableStateOf(0) }
    var muted by remember { mutableStateOf(false) }
    var cameraEnabled by remember { mutableStateOf(true) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result -> granted = result.values.all { it } }
    LaunchedEffect(Unit) { if (!granted) permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)) }
    LaunchedEffect(granted, localView, remoteView) { if (granted && localView != null && remoteView != null) { runCatching { val response = ApiClient.service.twilioVideoToken("Bearer $token", mapOf("roomName" to "fittok-$conversationId")); controller.connect(response.token, response.roomName, localView!!, remoteView!!, { status = it }) }.onFailure { status = "Twilio unavailable: ${it.message ?: "check Render variables"}" } } }
    LaunchedEffect(status) {
        if (status == "Connected" || status.contains("Ringing") || status.contains("Connecting")) {
            while (true) { delay(1000); elapsedSeconds += 1 }
        }
    }
    DisposableEffect(Unit) { onDispose { controller.close() } }
    Column(Modifier.fillMaxSize().background(Color(0xFF101214)), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF171A1F))) {
            AndroidView(
                factory = { FrameLayout(it).apply {
                    val remote = VideoView(it)
                    val local = VideoView(it)
                    remoteView = remote
                    localView = local
                    addView(remote, FrameLayout.LayoutParams(-1, -1))
                    addView(local, FrameLayout.LayoutParams(280, 360, android.view.Gravity.TOP or android.view.Gravity.END).apply { setMargins(0, 24, 18, 0) })
                } },
                modifier = Modifier.fillMaxSize()
            )
            Column(Modifier.align(Alignment.TopStart).padding(18.dp)) {
                Text("FitTok video call", color = Color.White)
                Text(status, color = Color.White)
                if (status == "Connected") Text(formatCallTime(elapsedSeconds), color = Color.White)
                else if (status.contains("Ringing") || status.contains("Connecting")) Text(formatCallTime(elapsedSeconds), color = Color.White)
            }
            if (status.contains("Ringing") || status.contains("Connecting") || status.startsWith("Twilio unavailable")) {
                Text("Your camera preview is in the top-right. Keep this screen open while the other person joins.", color = Color.White, modifier = Modifier.align(Alignment.Center).padding(28.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { muted = !muted; controller.setMuted(muted) }, modifier = Modifier.weight(1f)) { Text(if (muted) "Unmute" else "Mute") }
            OutlinedButton(onClick = { cameraEnabled = !cameraEnabled; controller.setCameraEnabled(cameraEnabled) }, modifier = Modifier.weight(1f)) { Text(if (cameraEnabled) "Camera off" else "Camera on") }
        }
        Button(onClick = { status = "Call ended"; onClose() }, modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)) { Text("End call") }
        Spacer(Modifier.size(2.dp))
    }
}
