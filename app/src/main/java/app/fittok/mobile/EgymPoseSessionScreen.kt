package app.fittok.mobile

import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
    var capture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var videoFile by remember { mutableStateOf<File?>(null) }
    var reps by remember { mutableIntStateOf(0) }
    var seconds by remember { mutableIntStateOf(0) }
    var isDown by remember { mutableStateOf(false) }
    var startedAt by remember { mutableStateOf(0L) }
    var status by remember { mutableStateOf("Preparing camera…") }
    var showExport by remember { mutableStateOf(false) }

    LaunchedEffect(recording) { while (recording != null) { kotlinx.coroutines.delay(1000); seconds++ } }
    LaunchedEffect(Unit) {
        val provider = ProcessCameraProvider.getInstance(context).get()
        val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
        val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
        analysis.setAnalyzer(executor) { proxy ->
            val image = proxy.image
            if (image == null || !processing.compareAndSet(false, true)) { proxy.close(); return@setAnalyzer }
            val input = InputImage.fromMediaImage(image, proxy.imageInfo.rotationDegrees)
            detector.process(input).addOnSuccessListener { pose ->
                val left = pose.getPoseLandmark(PoseLandmark.LEFT_HIP) ?: pose.getPoseLandmark(PoseLandmark.RIGHT_HIP)
                val knee = pose.getPoseLandmark(PoseLandmark.LEFT_KNEE) ?: pose.getPoseLandmark(PoseLandmark.RIGHT_KNEE)
                val ankle = pose.getPoseLandmark(PoseLandmark.LEFT_ANKLE) ?: pose.getPoseLandmark(PoseLandmark.RIGHT_ANKLE)
                if (left != null && knee != null && ankle != null) {
                    val angle = jointAngle(left.position.x, left.position.y, knee.position.x, knee.position.y, ankle.position.x, ankle.position.y)
                    main.post { if (angle < 105) isDown = true else if (angle > 160 && isDown) { reps++; isDown = false } }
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

    Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { TextButton(onClick = onBack) { Text("← eGYM") }; Text("Pose session", fontSize = 24.sp, color = PoseInk) }
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxWidth().height(400.dp))
        Card(colors = CardDefaults.cardColors(containerColor = if (recording == null) PoseMint else PoseLime), modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) { Column { Text("Squat reps", fontSize = 14.sp); Text(reps.toString(), fontSize = 40.sp, color = PoseInk) }; Column { Text("Time", fontSize = 14.sp); Text(formatPoseTime(seconds), fontSize = 24.sp, color = PoseInk) } } }
        Text(status, color = PoseInk.copy(alpha = .7f), fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(enabled = capture != null && recording == null, onClick = { val file = File.createTempFile("fittok-egym-", ".mp4", context.cacheDir); videoFile = file; reps = 0; seconds = 0; startedAt = System.currentTimeMillis(); val output = FileOutputOptions.Builder(file).build(); recording = capture?.output?.prepareRecording(context, output)?.withAudioEnabled()?.start(ContextCompat.getMainExecutor(context)) { event -> if (event is VideoRecordEvent.Finalize) { status = if (event.error == VideoRecordEvent.Finalize.ERROR_NONE) "Recording saved" else "Recording failed"; showExport = event.error == VideoRecordEvent.Finalize.ERROR_NONE } } }, colors = ButtonDefaults.buttonColors(containerColor = PoseInk), modifier = Modifier.weight(1f)) { Icon(Icons.Default.CameraAlt, null); Text(" Record") }
            Button(enabled = recording != null, onClick = { recording?.stop(); recording = null }, colors = ButtonDefaults.buttonColors(containerColor = PoseCoral), modifier = Modifier.weight(1f)) { Icon(Icons.Default.Stop, null); Text(" Stop") }
        }
        OutlinedButton(onClick = { scope.launch { runCatching { ApiClient.service.saveEgym("Bearer $token", EgymSessionRequest(listOf(EgymExercise("Squats", reps)), reps, 1, seconds, "Squats", "Pose-estimated session")); status = "eGYM record saved" }.onFailure { status = "Could not save eGYM record" } } }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.FitnessCenter, null); Text(" Save workout record") }
    }
    if (showExport) AlertDialog(onDismissRequest = { showExport = false }, title = { Text("Session video ready") }, text = { Text("Your pose session was recorded with $reps squat reps. Export it or share it now.") }, confirmButton = { TextButton(onClick = { videoFile?.let { shareVideo(context, it) }; showExport = false }) { Text("Export / share") } }, dismissButton = { TextButton(onClick = { showExport = false }) { Text("Later") } })
}

private fun jointAngle(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float): Double { val abx = ax - bx; val aby = ay - by; val cbx = cx - bx; val cby = cy - by; val dot = abx * cbx + aby * cby; val denom = sqrt((abx * abx + aby * aby).toDouble()) * sqrt((cbx * cbx + cby * cby).toDouble()); return if (denom == 0.0) 180.0 else Math.toDegrees(acos((dot / denom).coerceIn(-1.0, 1.0))) }
private fun formatPoseTime(seconds: Int): String = "%02d:%02d".format(seconds / 60, seconds % 60)
private fun shareVideo(context: Context, file: File) { val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file); context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "video/mp4"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }, "Export eGYM session")) }
