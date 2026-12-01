package app.fittok.mobile

import android.content.Context
import android.Manifest
import android.content.pm.PackageManager
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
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
            override fun onConnected(room: Room) { status("Twilio connected"); room.remoteParticipants.forEach { attachParticipant(it, remoteView) } }
            override fun onConnectFailure(room: Room, twilioException: TwilioException) { status("Twilio connection failed: ${twilioException.message}") }
            override fun onDisconnected(room: Room, twilioException: TwilioException?) { status("Call ended") }
            override fun onParticipantConnected(room: Room, participant: RemoteParticipant) { attachParticipant(participant, remoteView) }
            override fun onParticipantDisconnected(room: Room, participant: RemoteParticipant) { status("Partner left") }
            override fun onReconnected(room: Room) { status("Twilio reconnected") }
            override fun onReconnecting(room: Room, twilioException: TwilioException) { status("Reconnecting…") }
            override fun onRecordingStarted(room: Room) {}
            override fun onRecordingStopped(room: Room) {}
        })
    }

    private fun attachParticipant(participant: RemoteParticipant, remoteView: VideoView) {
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

    fun close() { room?.disconnect(); video?.release(); audio?.release(); camera?.stopCapture(); camera?.dispose(); room = null }
}

@Composable
fun TwilioVideoCallScreen(token: String, conversationId: String, onClose: () -> Unit) {
    val context = LocalContext.current; val controller = remember { TwilioVideoCallController(context) }; var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED && ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }; var localView by remember { mutableStateOf<VideoView?>(null) }; var remoteView by remember { mutableStateOf<VideoView?>(null) }; var status by remember { mutableStateOf("Requesting camera and microphone…") }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result -> granted = result.values.all { it } }
    LaunchedEffect(Unit) { if (!granted) permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)) }
    LaunchedEffect(granted, localView, remoteView) { if (granted && localView != null && remoteView != null) { runCatching { val response = ApiClient.service.twilioVideoToken("Bearer $token", mapOf("roomName" to "fittok-$conversationId")); controller.connect(response.token, response.roomName, localView!!, remoteView!!, { status = it }) }.onFailure { status = "Twilio unavailable: ${it.message ?: "check Render variables"}" } } }
    DisposableEffect(Unit) { onDispose { controller.close() } }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { Text("FitTok video call"); Text(status); AndroidView(factory = { FrameLayout(it).apply { val remote = VideoView(it); val local = VideoView(it); remoteView = remote; localView = local; addView(remote, FrameLayout.LayoutParams(-1, -1)); addView(local, FrameLayout.LayoutParams(320, 420, android.view.Gravity.TOP or android.view.Gravity.END)) } }, modifier = Modifier.fillMaxWidth().weight(1f)); Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { Button(onClick = { onClose() }, modifier = Modifier.weight(1f)) { Text("End call") } } }
}
