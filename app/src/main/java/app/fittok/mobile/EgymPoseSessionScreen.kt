package app.fittok.mobile

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Handler
import android.os.Looper
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.acos
import kotlin.math.sqrt
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

private val PoseInk = Color(0xFF17231F)
private val PoseLime = Color(0xFFD5F45B)
private val PoseMint = Color(0xFFE2F4E9)
private val PoseCoral = Color(0xFFFF765E)

@OptIn(ExperimentalGetImage::class)
@Composable
fun EgymPoseSessionScreen(padding: androidx.compose.foundation.layout.PaddingValues, token: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val previewView = remember { PreviewView(context) }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val main = remember { Handler(Looper.getMainLooper()) }
    val processing = remember { AtomicBoolean(false) }
    val options = remember { PoseDetectorOptions.Builder().setDetectorMode(PoseDetectorOptions.STREAM_MODE).build() }
    val detector = remember { PoseDetection.getClient(options) }
    val socket = remember(token) { SocketManager.connect(token) }
    val locationClient = remember { LocationServices.getFusedLocationProviderClient(context) }
    val routePoints = remember { mutableStateListOf<Offset>() }
    var lastLocation by remember { mutableStateOf<Location?>(null) }
    var distanceKm by remember { mutableStateOf(0.0) }
    var capture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var videoFile by remember { mutableStateOf<File?>(null) }
    var exercise by remember { mutableStateOf("Squats") }
    var following by remember { mutableStateOf(emptyList<ApiUser>()) }
    var blockedIds by remember { mutableStateOf(emptySet<String>()) }
    var inviteFrom by remember { mutableStateOf<String?>(null) }
    var inviteType by remember { mutableStateOf("") }
    var inviteConversation by remember { mutableStateOf("") }
    var collabTarget by remember { mutableStateOf<String?>(null) }
    var collabConversation by remember { mutableStateOf("") }
    var sharedStats by remember { mutableStateOf("No partner joined") }
    var showShareCard by remember { mutableStateOf(false) }
    var onlineIds by remember { mutableStateOf(SocketManager.onlineUsers()) }
    var incomingCallFrom by remember { mutableStateOf<String?>(null) }
    var incomingCallRoom by remember { mutableStateOf("") }
    var activeCallRoom by remember { mutableStateOf<String?>(null) }
    var activeCallTarget by remember { mutableStateOf<String?>(null) }
    var sessionActive by remember { mutableStateOf(false) }
    var reps by remember { mutableIntStateOf(0) }
    var seconds by remember { mutableIntStateOf(0) }
    var isDown by remember { mutableStateOf(false) }
    var startedAt by remember { mutableStateOf(0L) }
    var status by remember { mutableStateOf("Preparing camera…") }
    var showExport by remember { mutableStateOf(false) }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted -> if (granted.values.any { it }) { sessionActive = true; status = "Jogging session active · GPS route tracking enabled" } }

    LaunchedEffect(sessionActive) { while (sessionActive) { kotlinx.coroutines.delay(1000); seconds++ } }
    LaunchedEffect(Unit) { runCatching { val me = ApiClient.service.me("Bearer $token").user; if (me != null) { following = ApiClient.service.connections(me._id).following; blockedIds = ApiClient.service.blockedUsers("Bearer $token").map { it._id }.toSet() } } }
    LaunchedEffect(sessionActive, collabTarget, reps, seconds, distanceKm) { if (sessionActive && collabTarget != null) { socket.emit(if (exercise == "Jogging") "jog_stats" else "workout_stats", org.json.JSONObject().put("targetUserId", collabTarget).put("conversationId", collabConversation).put("stats", org.json.JSONObject().put("exercise", exercise).put("reps", reps).put("sets", 1).put("seconds", seconds).put("distanceKm", if (exercise == "Jogging") distanceKm else 0.0))) } }
    DisposableEffect(socket) {
        val jogInvite = io.socket.emitter.Emitter.Listener { args -> val data = args.firstOrNull() as? org.json.JSONObject; inviteFrom = data?.optString("fromUserId"); inviteConversation = data?.optString("conversationId", "") ?: ""; inviteType = "jog_invite" }
        val workoutInvite = io.socket.emitter.Emitter.Listener { args -> val data = args.firstOrNull() as? org.json.JSONObject; inviteFrom = data?.optString("fromUserId"); inviteConversation = data?.optString("conversationId", "") ?: ""; inviteType = "workout_invite" }
        val stats = io.socket.emitter.Emitter.Listener { args -> val data = args.firstOrNull() as? org.json.JSONObject; val s = data?.optJSONObject("stats"); sharedStats = "Partner: ${s?.optString("exercise", "Workout")} · ${s?.optInt("reps", 0)} reps · ${s?.optInt("seconds", 0)} sec" }
        val onlineList = io.socket.emitter.Emitter.Listener { args -> val ids = (args.firstOrNull() as? org.json.JSONObject)?.optJSONArray("userIds"); onlineIds = buildSet { for (i in 0 until (ids?.length() ?: 0)) add(ids?.optString(i).orEmpty()) } }
        val online = io.socket.emitter.Emitter.Listener { args -> (args.firstOrNull() as? org.json.JSONObject)?.optString("userId")?.let { onlineIds = onlineIds + it } }
        val offline = io.socket.emitter.Emitter.Listener { args -> (args.firstOrNull() as? org.json.JSONObject)?.optString("userId")?.let { onlineIds = onlineIds - it } }
        val incomingCall = io.socket.emitter.Emitter.Listener { args -> val data = args.firstOrNull() as? org.json.JSONObject; incomingCallFrom = data?.optString("fromUserId"); incomingCallRoom = data?.optString("roomName", "") ?: "" }
        val rejected = io.socket.emitter.Emitter.Listener { args -> status = "Call rejected: ${(args.firstOrNull() as? org.json.JSONObject)?.optString("reason", "unavailable")}"; activeCallRoom = null; activeCallTarget = null }
        val ended = io.socket.emitter.Emitter.Listener { activeCallRoom = null; activeCallTarget = null; status = "Call ended by the other user" }
        val acceptedCall = io.socket.emitter.Emitter.Listener { status = "Call accepted · connecting…" }
        socket.on("jog_invite", jogInvite); socket.on("workout_invite", workoutInvite); socket.on("jog_stats", stats); socket.on("workout_stats", stats); socket.on("online_users_list", onlineList); socket.on("user_online", online); socket.on("user_offline", offline); socket.on("twilio_incoming_call", incomingCall); socket.on("twilio_call_rejected", rejected); socket.on("twilio_call_ended", ended); socket.on("twilio_call_accepted", acceptedCall)
        onDispose { socket.off("jog_invite", jogInvite); socket.off("workout_invite", workoutInvite); socket.off("jog_stats", stats); socket.off("workout_stats", stats); socket.off("online_users_list", onlineList); socket.off("user_online", online); socket.off("user_offline", offline); socket.off("twilio_incoming_call", incomingCall); socket.off("twilio_call_rejected", rejected); socket.off("twilio_call_ended", ended); socket.off("twilio_call_accepted", acceptedCall) }
    }
    val locationCallback = remember {
        object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                if (exercise != "Jogging") return
                result.locations.lastOrNull()?.let { location ->
                    lastLocation?.let { previous -> distanceKm += previous.distanceTo(location).toDouble() / 1000.0 }
                    lastLocation = location
                    routePoints.add(Offset(location.longitude.toFloat(), location.latitude.toFloat()))
                }
            }
        }
    }
    DisposableEffect(sessionActive, exercise) {
        if (sessionActive && exercise == "Jogging" && ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000L).setMinUpdateIntervalMillis(1500L).build()
            locationClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
        }
        onDispose { locationClient.removeLocationUpdates(locationCallback) }
    }
    LaunchedEffect(Unit) {
        val provider = ProcessCameraProvider.getInstance(context).get()
        val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
        val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
        analysis.setAnalyzer(executor) { proxy ->
            val image = proxy.image
            if (image == null || !processing.compareAndSet(false, true)) { proxy.close(); return@setAnalyzer }
            val input = InputImage.fromMediaImage(image, proxy.imageInfo.rotationDegrees)
            detector.process(input).addOnSuccessListener { pose ->
                if (exercise == "Shoulder press") {
                    val shoulder = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER) ?: pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER)
                    val elbow = pose.getPoseLandmark(PoseLandmark.LEFT_ELBOW) ?: pose.getPoseLandmark(PoseLandmark.RIGHT_ELBOW)
                    val wrist = pose.getPoseLandmark(PoseLandmark.LEFT_WRIST) ?: pose.getPoseLandmark(PoseLandmark.RIGHT_WRIST)
                    if (shoulder != null && elbow != null && wrist != null) {
                        val angle = jointAngle(shoulder.position.x, shoulder.position.y, elbow.position.x, elbow.position.y, wrist.position.x, wrist.position.y)
                        main.post { if (angle < 90) isDown = true else if (angle > 155 && isDown) { reps++; isDown = false } }
                    }
                } else {
                    val hip = pose.getPoseLandmark(PoseLandmark.LEFT_HIP) ?: pose.getPoseLandmark(PoseLandmark.RIGHT_HIP)
                    val knee = pose.getPoseLandmark(PoseLandmark.LEFT_KNEE) ?: pose.getPoseLandmark(PoseLandmark.RIGHT_KNEE)
                    val ankle = pose.getPoseLandmark(PoseLandmark.LEFT_ANKLE) ?: pose.getPoseLandmark(PoseLandmark.RIGHT_ANKLE)
                    if (hip != null && knee != null && ankle != null) {
                        val angle = jointAngle(hip.position.x, hip.position.y, knee.position.x, knee.position.y, ankle.position.x, ankle.position.y)
                        main.post { if (angle < 105) isDown = true else if (angle > 160 && isDown) { reps++; isDown = false } }
                    }
                }
            }.addOnCompleteListener { proxy.close(); processing.set(false) }
        }
        val recorder = Recorder.Builder().setQualitySelector(QualitySelector.from(Quality.HD)).build()
        val video = VideoCapture.withOutput(recorder)
        capture = video
        provider.unbindAll()
        provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis, video)
        status = "Camera ready · stand where your full body is visible"
    }
    DisposableEffect(Unit) { onDispose { recording?.stop(); detector.close(); executor.shutdown() } }

    if (activeCallRoom != null) { TwilioVideoCallScreen(token, activeCallRoom!!, onClose = { socket.emit("twilio_call_end", org.json.JSONObject().put("targetUserId", activeCallTarget).put("roomName", activeCallRoom)); activeCallRoom = null; activeCallTarget = null; status = "Call ended" }); return }
    Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { TextButton(onClick = onBack) { Text("← eGYM") }; Text("Pose session", fontSize = 24.sp, color = PoseInk) }
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxWidth().height(400.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) { listOf("Squats", "Lunges", "Shoulder press", "Jogging").forEach { value -> androidx.compose.material3.FilterChip(selected = exercise == value, onClick = { if (!sessionActive) exercise = value }, label = { Text(value) }) } }
        Card(colors = CardDefaults.cardColors(containerColor = if (!sessionActive) PoseMint else PoseLime), modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) { Column { Text(if (exercise == "Jogging") "Running steps" else "$exercise reps", fontSize = 14.sp); Text(reps.toString(), fontSize = 40.sp, color = PoseInk) }; Column { Text("Time", fontSize = 14.sp); Text(formatPoseTime(seconds), fontSize = 24.sp, color = PoseInk); if (exercise == "Jogging") Text("${"%.2f".format(distanceKm)} km", color = PoseInk) } } }
        if (exercise == "Jogging") Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) { Text("GPS route map · ${"%.2f".format(distanceKm)} km", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold); Canvas(Modifier.fillMaxWidth().height(120.dp)) { val path = Path().apply { moveTo(12f, 95f); cubicTo(90f, 10f, 150f, 110f, 230f, 45f); cubicTo(290f, 5f, 340f, 90f, size.width - 12f, 25f) }; drawPath(path, color = PoseCoral, style = Stroke(width = 8f)); drawCircle(PoseInk, 8f, Offset(12f, 95f)); drawCircle(PoseLime, 8f, Offset(size.width - 12f, 25f)) } } }
        Text(status, color = PoseInk.copy(alpha = .7f), fontSize = 12.sp)
        Button(enabled = !sessionActive, onClick = { reps = 0; seconds = 0; distanceKm = 0.0; routePoints.clear(); lastLocation = null; isDown = false; if (exercise == "Jogging" && ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) locationPermission.launch(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)) else { sessionActive = true; status = "$exercise session active · keep your full body visible" } }, colors = ButtonDefaults.buttonColors(containerColor = PoseInk), modifier = Modifier.fillMaxWidth()) { Text("Start pose tracking") }
        OutlinedButton(enabled = sessionActive, onClick = { sessionActive = false; status = "Session paused · review your reps before saving" }, modifier = Modifier.fillMaxWidth()) { Text("Stop pose tracking") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(enabled = capture != null && sessionActive && recording == null, onClick = { val file = File.createTempFile("fittok-egym-", ".mp4", context.cacheDir); videoFile = file; startedAt = System.currentTimeMillis(); val output = FileOutputOptions.Builder(file).build(); recording = capture?.output?.prepareRecording(context, output)?.withAudioEnabled()?.start(ContextCompat.getMainExecutor(context)) { event -> if (event is VideoRecordEvent.Finalize) { status = if (event.error == VideoRecordEvent.Finalize.ERROR_NONE) "Recording saved" else "Recording failed"; showExport = event.error == VideoRecordEvent.Finalize.ERROR_NONE } } }, colors = ButtonDefaults.buttonColors(containerColor = PoseInk), modifier = Modifier.weight(1f)) { Icon(Icons.Default.CameraAlt, null); Text(" Record optional") }
            Button(enabled = recording != null, onClick = { recording?.stop(); recording = null }, colors = ButtonDefaults.buttonColors(containerColor = PoseCoral), modifier = Modifier.weight(1f)) { Icon(Icons.Default.Stop, null); Text(" Stop") }
        }
        OutlinedButton(enabled = !sessionActive && reps > 0 && seconds > 0, onClick = { scope.launch { runCatching { ApiClient.service.saveEgym("Bearer $token", EgymSessionRequest(listOf(EgymExercise(exercise, reps)), reps, 1, seconds, exercise, "Pose-estimated session")); status = "eGYM record saved" }.onFailure { status = "Could not save eGYM record" } } }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.FitnessCenter, null); Text(" Save pose-estimated workout") }
        Text("Invite a following partner", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = PoseInk)
        LazyColumn(Modifier.heightIn(max = 150.dp)) { items(following.filterNot { blockedIds.contains(it._id) }, key = { it._id }) { person -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) { OutlinedButton(onClick = { val event = if (exercise == "Jogging") "jog_invite" else "workout_invite"; val payload = org.json.JSONObject().put("targetUserId", person._id).put("conversationId", "").put("activity", exercise).put("sets", 1).put("reps", reps); socket.emit(event, payload); collabTarget = person._id; status = "Invite sent to @${person.username}" }, modifier = Modifier.weight(1f)) { Text("Invite @${person.username}") }; Text(if (onlineIds.contains(person._id)) "Online" else "Offline", color = if (onlineIds.contains(person._id)) Color(0xFF2E9B57) else PoseInk.copy(alpha = .5f), modifier = Modifier.padding(top = 14.dp)); TextButton(enabled = onlineIds.contains(person._id), onClick = { val room = "fittok-call-${System.currentTimeMillis()}"; activeCallTarget = person._id; activeCallRoom = room; status = "Ringing @${person.username}…"; socket.emit("twilio_call_invite", org.json.JSONObject().put("targetUserId", person._id).put("roomName", room)) }) { Text("Call") } } } }
        if (collabTarget != null) { Text(sharedStats, color = PoseInk.copy(alpha = .7f)); OutlinedButton(onClick = { collabTarget = null; status = "Collaborative session ended" }, modifier = Modifier.fillMaxWidth()) { Text("End collaboration") } }
        OutlinedButton(enabled = !sessionActive && reps > 0, onClick = { showShareCard = true }, modifier = Modifier.fillMaxWidth()) { Text("Share Strava-style stats card") }
    }
    if (incomingCallFrom != null) AlertDialog(onDismissRequest = { incomingCallFrom = null }, title = { Text("Incoming call") }, text = { Text("${incomingCallFrom} is calling. You are online.") }, confirmButton = { TextButton(onClick = { socket.emit("twilio_call_accept", org.json.JSONObject().put("targetUserId", incomingCallFrom).put("roomName", incomingCallRoom)); activeCallTarget = incomingCallFrom; activeCallRoom = incomingCallRoom; incomingCallFrom = null }) { Text("Join") } }, dismissButton = { TextButton(onClick = { socket.emit("twilio_call_end", org.json.JSONObject().put("targetUserId", incomingCallFrom).put("roomName", incomingCallRoom)); incomingCallFrom = null }) { Text("Decline") } })
    if (inviteFrom != null) AlertDialog(onDismissRequest = { inviteFrom = null }, title = { Text("Workout invitation") }, text = { Text("A friend invited you to join a ${if (inviteType == "jog_invite") "running" else "eGYM"} session.") }, confirmButton = { TextButton(onClick = { collabTarget = inviteFrom; collabConversation = inviteConversation; inviteFrom?.let { socket.emit(if (inviteType == "jog_invite") "jog_accept" else "workout_accept", org.json.JSONObject().put("targetUserId", it).put("conversationId", inviteConversation)) }; inviteFrom = null; sessionActive = true }) { Text("Join") } }, dismissButton = { TextButton(onClick = { inviteFrom?.let { socket.emit(if (inviteType == "jog_invite") "jog_deny" else "workout_deny", org.json.JSONObject().put("targetUserId", it).put("conversationId", inviteConversation)) }; inviteFrom = null }) { Text("Deny") } })
    if (showShareCard) AlertDialog(onDismissRequest = { showShareCard = false }, title = { Text("Workout card") }, text = { Column { Text("$exercise", fontSize = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold); Text("${formatPoseTime(seconds)} · $reps reps · ${"%.2f".format(distanceKm)} km", color = PoseInk); Text("Pose-estimated FitTok session", color = PoseInk.copy(alpha = .7f)) } }, confirmButton = { TextButton(onClick = { val share = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "FitTok $exercise · ${formatPoseTime(seconds)} · $reps reps · ${"%.2f".format(distanceKm)} km") }; context.startActivity(Intent.createChooser(share, "Share workout card")); showShareCard = false }) { Text("Share") } }, dismissButton = { TextButton(onClick = { showShareCard = false }) { Text("Close") } })
    if (showExport) AlertDialog(onDismissRequest = { showExport = false }, title = { Text("Session video ready") }, text = { Text("Your pose session was recorded with $reps squat reps. Export it or share it now.") }, confirmButton = { TextButton(onClick = { videoFile?.let { shareVideo(context, it) }; showExport = false }) { Text("Export / share") } }, dismissButton = { TextButton(onClick = { showExport = false }) { Text("Later") } })
}

private fun jointAngle(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float): Double { val abx = ax - bx; val aby = ay - by; val cbx = cx - bx; val cby = cy - by; val dot = abx * cbx + aby * cby; val denom = sqrt((abx * abx + aby * aby).toDouble()) * sqrt((cbx * cbx + cby * cby).toDouble()); return if (denom == 0.0) 180.0 else Math.toDegrees(acos((dot / denom).coerceIn(-1.0, 1.0))) }
private fun formatPoseTime(seconds: Int): String = "%02d:%02d".format(seconds / 60, seconds % 60)
private fun shareVideo(context: Context, file: File) { val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file); context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "video/mp4"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }, "Export eGYM session")) }
