package app.fittok.mobile

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.SystemClock
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.socket.client.Socket
import io.socket.emitter.Emitter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Polyline
import java.util.Locale

internal data class SessionInvite(val id: String, val kind: String, val peer: String,
                                 val name: String, val room: String) {
    val running get() = kind == "jog"
    val title get() = if (running) "Shared run" else "Shared eGYM"
}

internal data class SessionMetrics(val duration: Int = 0, val distance: Double = 0.0,
                                   val steps: Int = 0, val reps: Int = 0) {
    fun json() = JSONObject().put("durationSeconds", duration).put("distanceKm", distance)
        .put("steps", steps).put("reps", reps)

    companion object {
        fun read(data: JSONObject?) = SessionMetrics(
            data?.optInt("durationSeconds")?.coerceIn(0, 28800) ?: 0,
            data?.optDouble("distanceKm", 0.0)?.takeIf { it.isFinite() }?.coerceIn(0.0, 300.0) ?: 0.0,
            data?.optInt("steps")?.coerceIn(0, 200000) ?: 0,
            data?.optInt("reps")?.coerceIn(0, 10000) ?: 0
        )
    }
}

internal class SharedTrainingViewModel : ViewModel() {
    private var boundToken: String? = null
    var state by mutableStateOf<SharedTrainingState?>(null)
        private set

    fun bind(token: String?) {
        if (token == boundToken) return
        state?.close()
        boundToken = token
        state = token?.let { SharedTrainingState(SocketManager.connect(it), viewModelScope) }
    }

    fun stateFor(token: String?): SharedTrainingState? = state.takeIf { token == boundToken }

    override fun onCleared() {
        state?.close()
    }
}

internal class TrainingMeasurements {
    val started = SystemClock.elapsedRealtime()
    val track = mutableStateListOf<AndroidRouteSample>()
    var metres by mutableDoubleStateOf(0.0)
    var elapsed by mutableIntStateOf(0)
    var steps by mutableIntStateOf(0)
    var exercise by mutableStateOf("Squats")
    var reps by mutableStateOf(mapOf<String, Int>())
    var saved by mutableStateOf(false)
    var saving by mutableStateOf(false)
    var notice by mutableStateOf("")
}

internal class SharedTrainingState(private val socket: Socket, private val scope: CoroutineScope) {
    private var invitationTimeout: Job? = null
    private var finishTimeout: Job? = null
    private var saveJob: Job? = null
    private var finalMetrics: SessionMetrics? = null
    var measurements by mutableStateOf<TrainingMeasurements?>(null)
        private set
    var finishing by mutableStateOf(false)
        private set
    var finalStatsUnavailable by mutableStateOf(false)
        private set
    var incoming by mutableStateOf<SessionInvite?>(null)
        private set
    var active by mutableStateOf<SessionInvite?>(null)
        private set
    var waiting by mutableStateOf<SessionInvite?>(null)
        private set
    var peerMetrics by mutableStateOf(SessionMetrics())
        private set
    var partnerFinishing by mutableStateOf(false)
        private set
    var finished by mutableStateOf(false)
        private set
    var status by mutableStateOf("")
        private set
    var requesting by mutableStateOf(false)
        private set
    var connected by mutableStateOf(socket.connected())

    private val listeners = listOf("training_waiting", "training_incoming", "training_started",
        "training_stats", "training_finishing", "training_ended", "training_error").associateWith { event ->
        Emitter.Listener { args ->
            val payload = args.firstOrNull() as? JSONObject ?: return@Listener
            scope.launch { receive(event, payload) }
        }.also { socket.on(event, it) }
    }
    private val connect = Emitter.Listener { scope.launch { onConnect() } }
    private val disconnect = Emitter.Listener { scope.launch { onDisconnect() } }

    init {
        socket.on(Socket.EVENT_CONNECT, connect)
        socket.on(Socket.EVENT_DISCONNECT, disconnect)
        connected = socket.connected()
    }

    fun close() {
        listeners.forEach { (event, listener) -> socket.off(event, listener) }
        socket.off(Socket.EVENT_CONNECT, connect)
        socket.off(Socket.EVENT_DISCONNECT, disconnect)
        invitationTimeout?.cancel()
        finishTimeout?.cancel()
        saveJob?.cancel()
    }

    fun invite(kind: String, friend: String) {
        if (!connected || requesting || waiting != null || incoming != null || active != null) return
        requesting = true
        status = "Sending invitation…"
        socket.emit("training_invite", JSONObject().put("kind", kind).put("targetUserId", friend))
        invitationTimeout = scope.launch {
            delay(8_000)
            endInvitationRequest()
            status = "No reply from the training server. Try again."
        }
    }

    private fun endInvitationRequest() {
        invitationTimeout?.cancel()
        invitationTimeout = null
        requesting = false
    }

    private fun emit(event: String, id: String, metrics: SessionMetrics? = null) {
        val body = JSONObject().put("sessionId", id)
        metrics?.let { body.put("stats", it.json()) }
        socket.emit(event, body)
    }

    fun accept(invite: SessionInvite) { if (connected && incoming?.id == invite.id) emit("training_accept", invite.id) }
    fun cancel(invite: SessionInvite) {
        emit("training_finish", invite.id)
        incoming = null
        waiting = null
        endInvitationRequest()
        status = "Invitation cancelled."
    }
    fun metrics(metrics: SessionMetrics) {
        active?.let { if (connected && !finishing && !finished) emit("training_stats", it.id, metrics) }
    }

    fun finish(metrics: SessionMetrics) {
        val invite = active ?: return
        if (finishing || finished) return
        finalMetrics = metrics
        finishing = true
        if (connected) emit("training_finish", invite.id, metrics)
        finishTimeout = scope.launch {
            delay(8_000)
            finishing = false
            finalStatsUnavailable = true
            finished = true
        }
    }

    fun saveWorkout(save: suspend () -> Unit) {
        saveJob = scope.launch { save() }
    }

    fun done() {
        if (!finished) return
        finishTimeout?.cancel()
        active = null
        measurements = null
        finalMetrics = null
        finished = false
    }

    private fun onConnect() {
        connected = true
        val invite = active ?: return
        val pending = finalMetrics
        if (pending != null) emit("training_finish", invite.id, pending)
        else if (!finished) emit("training_resume", invite.id)
    }

    private fun onDisconnect() {
        connected = false
        if (requesting) {
            endInvitationRequest()
            status = "Connection lost while sending the invitation. Try again when reconnected."
        }
    }

    fun receive(event: String, body: JSONObject) {
        if (event == "training_error") {
            status = body.optString("message", "Training is unavailable.")
            endInvitationRequest()
            return
        }
        val id = body.optString("sessionId").takeIf { it.isNotBlank() } ?: return
        when (event) {
            "training_waiting", "training_incoming", "training_started" -> {
                val kind = body.optString("kind")
                if (kind !in setOf("jog", "workout")) return
                val invite = SessionInvite(id, kind, body.optString("peerId"), body.optString("partnerName"), body.optString("roomName"))
                when (event) {
                    "training_waiting" -> if (active == null) {
                        waiting = invite
                        endInvitationRequest()
                        status = "Waiting for your partner…"
                    }
                    "training_incoming" -> if (active == null) incoming = invite
                    "training_started" -> if (invite.room == "training-$id" && (incoming?.id == id || waiting?.id == id)) {
                        measurements = TrainingMeasurements()
                        active = invite
                        endInvitationRequest()
                        incoming = null
                        waiting = null
                        peerMetrics = SessionMetrics()
                        finished = false
                        finishing = false
                        finalStatsUnavailable = false
                        partnerFinishing = false
                        status = ""
                    }
                }
            }
            "training_stats" -> if (active?.id == id) peerMetrics = SessionMetrics.read(body.optJSONObject("stats"))
            "training_finishing" -> if (active?.id == id) partnerFinishing = true
            "training_ended" -> {
                if (active?.id == id) {
                    val stats = body.optJSONObject("peerStats")
                    if (stats != null) peerMetrics = SessionMetrics.read(stats)
                    finishTimeout?.cancel()
                    finalMetrics = null
                    finishing = false
                    finalStatsUnavailable = stats == null
                    finished = true
                }
                if (incoming?.id == id || waiting?.id == id) {
                    incoming = null
                    waiting = null
                    endInvitationRequest()
                    status = if (body.optString("reason") == "expired") "Invitation expired." else "Invitation ended."
                }
            }
        }
    }
}

@Composable
internal fun PartnerPicker(token: String, kind: String, state: SharedTrainingState, close: () -> Unit) {
    var friends by remember(token) { mutableStateOf<List<ApiUser>>(emptyList()) }
    var error by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(token) {
        try {
            val profile = ApiClient.service.me("Bearer $token").user
            if (profile != null) friends = ApiClient.service.connections(profile._id).following
        } catch (_: Exception) { error = "Couldn’t load people you follow." }
        finally { loading = false }
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (kind == "jog") "Run together" else "Train together") },
        text = {
            Column(Modifier.heightIn(max = 330.dp).verticalScroll(rememberScrollState())) {
                if (loading) CircularProgressIndicator()
                if (error.isNotBlank()) Text(error)
                if (!loading && error.isBlank() && friends.isEmpty()) Text("Follow someone first to invite them.")
                if (state.status.isNotBlank()) Text(state.status)
                friends.forEach { friend ->
                    TextButton(onClick = { state.invite(kind, friend._id) },
                        enabled = state.connected && !state.requesting && state.waiting == null && state.incoming == null) {
                        Text(friend.displayName.ifBlank { friend.username })
                    }
                }
                state.waiting?.let { invitation ->
                    TextButton(onClick = { state.cancel(invitation) }) { Text("Cancel invitation") }
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text("Done") } }
    )
}

@Composable
internal fun SharedTrainingDialogs(token: String, state: SharedTrainingState) {
    state.incoming?.let { invite ->
        AlertDialog(
            onDismissRequest = { state.cancel(invite) },
            title = { Text(invite.title + " invitation") },
            text = { Text(if (invite.name.isBlank()) "A FitTok member invited you." else "@${invite.name} invited you.") },
            confirmButton = { Button(onClick = { state.accept(invite) }, enabled = state.connected) { Text("Accept") } },
            dismissButton = { TextButton(onClick = { state.cancel(invite) }) { Text("Decline") } }
        )
    }
    state.active?.let { invite ->
        Dialog(onDismissRequest = {}, properties = DialogProperties(
            dismissOnBackPress = false, dismissOnClickOutside = false, usePlatformDefaultWidth = false
        )) {
            state.measurements?.let { ActiveTraining(token, invite, state, it) }
        }
    }
}

@Composable
private fun ActiveTraining(token: String, invite: SessionInvite, state: SharedTrainingState, workout: TrainingMeasurements) {
    val context = LocalContext.current
    val application = context.applicationContext
    var confirmFinish by remember { mutableStateOf(false) }
    val tracking = !state.finishing && !state.finished
    var permitted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context,
        Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permitted = it[Manifest.permission.ACCESS_FINE_LOCATION] == true
    }
    val metrics = SessionMetrics(workout.elapsed, workout.metres / 1000, steps = workout.steps, reps = workout.reps.values.sum())
    val latestMetrics by rememberUpdatedState(metrics)

    LaunchedEffect(invite.id) {
        if (invite.running && !permitted) permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
    LaunchedEffect(state.partnerFinishing) {
        if (state.partnerFinishing) state.finish(latestMetrics)
    }
    val priorSteps = remember(workout) { workout.steps }
    TrainingStepCounter(invite.running && tracking) { workout.steps = priorSteps + it }
    LaunchedEffect(workout, tracking) {
        if (!tracking) return@LaunchedEffect
        while (true) {
            workout.elapsed = ((SystemClock.elapsedRealtime() - workout.started) / 1000).toInt()
            if (workout.elapsed % 6 == 0) state.metrics(latestMetrics.copy(duration = workout.elapsed))
            delay(1000)
        }
    }
    ObserveTrainingRoute(invite.running && permitted && tracking, onSample = { point, delta, newSegment ->
        workout.metres += delta
        workout.track.add(AndroidRouteSample(point.latitude, point.longitude, workout.metres, workout.elapsed.toDouble(), newSegment))
    }, onError = { workout.notice = it })

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (state.finished) "Session summary" else invite.title, style = MaterialTheme.typography.headlineSmall)
            if (tracking) {
                TrainingVideoPanel(token, invite.room, Modifier.fillMaxWidth().height(205.dp))
            }
            if (invite.running) {
                TrainingRouteMap(workout.track, Modifier.fillMaxWidth().height(205.dp))
                if (!permitted) Text("Location access is required to record the route.")
            } else if (tracking) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Squats", "Lunges", "Press", "Push-ups").forEach { item ->
                        TextButton(onClick = { workout.exercise = item }) { Text(item) }
                    }
                }
                Row {
                    TextButton(onClick = { workout.reps = workout.reps + (workout.exercise to ((workout.reps[workout.exercise] ?: 0) - 1).coerceAtLeast(0)) }) { Text("−") }
                    Text("${workout.exercise}: ${workout.reps[workout.exercise] ?: 0} reps", modifier = Modifier.padding(12.dp))
                    TextButton(onClick = { workout.reps = workout.reps + (workout.exercise to ((workout.reps[workout.exercise] ?: 0) + 1).coerceAtMost(1000)) }) { Text("+") }
                }
            }
            TrainingMetricCard("You", metrics, invite.running)
            TrainingMetricCard("Partner", state.peerMetrics, invite.running)
            if (workout.notice.isNotBlank()) Text(workout.notice)
            if (tracking) {
                OutlinedButton(onClick = { confirmFinish = true }) { Text("Finish session") }
            } else if (state.finishing) {
                Text("Waiting for your partner’s final stats…")
            } else {
                if (state.finalStatsUnavailable) Text("Final partner stats unavailable. Showing the latest received totals.")
                Button(enabled = !workout.saving && !workout.saved, onClick = {
                    workout.saving = true
                    state.saveWorkout {
                        try {
                            if (invite.running) {
                                val summary = ApiClient.service.saveJogSession("Bearer $token", JogSessionRequest(
                                    metrics.steps, metrics.distance, metrics.distance * 60, metrics.duration, invite.id))
                                val owner = ApiClient.service.me("Bearer $token").user?._id
                                if (owner != null && summary._id != null) {
                                    LocalTrainingStore(application, owner).saveRoute(summary._id, workout.track.toList())
                                }
                            } else {
                                val sets = workout.reps.filterValues { it > 0 }.map { EgymExercise(it.key, it.value) }
                                if (sets.isEmpty()) { workout.notice = "Log at least one rep before saving."; return@saveWorkout }
                                ApiClient.service.saveEgym("Bearer $token", EgymSessionRequest(sets, metrics.reps, sets.size, metrics.duration))
                            }
                            workout.saved = true
                            workout.notice = "Workout saved."
                        } catch (_: Exception) { workout.notice = "Couldn’t save the workout. Try again." }
                        finally { workout.saving = false }
                    }
                }) { Text(if (workout.saving) "Saving…" else if (workout.saved) "Saved" else "Save workout") }
                TextButton(onClick = state::done, enabled = !workout.saving) { Text("Done") }
            }
        }
    }
    if (confirmFinish) {
        AlertDialog(onDismissRequest = { confirmFinish = false }, title = { Text("Finish for both participants?") },
            confirmButton = { Button(onClick = { confirmFinish = false; state.finish(metrics) }) { Text("Finish") } },
            dismissButton = { TextButton(onClick = { confirmFinish = false }) { Text("Keep training") } })
    }
}

@Composable
private fun TrainingMetricCard(title: String, metrics: SessionMetrics, running: Boolean) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(String.format(Locale.getDefault(), "%d:%02d", metrics.duration / 60, metrics.duration % 60))
            if (running) {
                Text(String.format(Locale.getDefault(), "%.2f km", metrics.distance))
                Text("${metrics.steps} steps")
                if (metrics.distance >= .10) {
                    val pace = (metrics.duration / metrics.distance).toInt()
                    Text(String.format(Locale.getDefault(), "%d:%02d / km", pace / 60, pace % 60))
                }
            } else Text("${metrics.reps} reps")
        }
    }
}

@Composable
internal fun TrainingRouteMap(points: List<AndroidRouteSample>, modifier: Modifier = Modifier) {
    var map by remember { mutableStateOf<MapView?>(null) }
    var centred by remember { mutableStateOf(false) }
    val segments = buildList {
        points.forEach { point ->
            if (isEmpty() || point.newSegment) add(mutableListOf<GeoPoint>())
            last().add(GeoPoint(point.latitude, point.longitude))
        }
    }
    Column(modifier) {
        AndroidView(
            factory = { context ->
                Configuration.getInstance().userAgentValue = context.packageName
                MapView(context).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    controller.setZoom(16.0)
                    map = this
                }
            },
            update = { view ->
                view.overlays.clear()
                if (points.isNotEmpty()) {
                    segments.filter { it.size > 1 }.forEach { segment ->
                        view.overlays.add(Polyline().apply { setPoints(segment) })
                    }
                    if (!centred) {
                        view.controller.setCenter(segments.first().first())
                        centred = true
                    }
                }
                view.invalidate()
            },
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
        Text(if (points.isEmpty()) "Waiting for GPS · © OpenStreetMap contributors" else "© OpenStreetMap contributors",
            style = MaterialTheme.typography.labelSmall)
    }
    DisposableEffect(map) {
        val view = map
        view?.onResume()
        onDispose { view?.onPause(); view?.onDetach() }
    }
}

@Composable
internal fun TrainingStepCounter(tracking: Boolean, onSteps: (Int) -> Unit) {
    val context = LocalContext.current
    val callback by rememberUpdatedState(onSteps)
    val permission = Manifest.permission.ACTIVITY_RECOGNITION
    var allowed by remember { mutableStateOf(android.os.Build.VERSION.SDK_INT < 29 ||
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    LaunchedEffect(tracking) { if (tracking && !allowed && android.os.Build.VERSION.SDK_INT >= 29) request.launch(permission) }
    DisposableEffect(tracking, allowed) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        var baseline: Float? = null
        val listener = object : SensorEventListener {
            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
            override fun onSensorChanged(event: SensorEvent) {
                val reading = event.values.firstOrNull()?.takeIf { it.isFinite() } ?: return
                val first = baseline ?: reading.also { baseline = it }
                callback((reading - first).toInt().coerceAtLeast(0))
            }
        }
        if (tracking && allowed) manager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)?.let {
            runCatching { manager.registerListener(listener, it, SensorManager.SENSOR_DELAY_NORMAL) }
        }
        onDispose { manager.unregisterListener(listener) }
    }
}

@Composable
internal fun ObserveTrainingRoute(active: Boolean, onSample: (Location, Double, Boolean) -> Unit,
                                  onError: (String) -> Unit, maximumSpeed: Double = 12.0) {
    val context = LocalContext.current
    val callback by rememberUpdatedState(onSample)
    val errors by rememberUpdatedState(onError)
    DisposableEffect(active, maximumSpeed) {
        var stop: (() -> Unit)? = null
        if (active) {
            val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            var last: Location? = null
            val listener = LocationListener { point ->
                if (!point.hasAccuracy() || !point.accuracy.isFinite() || point.accuracy > 35) return@LocationListener
                val previous = last
                var delta = 0.0
                var newSegment = previous == null
                if (previous != null) {
                    val distance = previous.distanceTo(point).toDouble()
                    val seconds = (point.elapsedRealtimeNanos - previous.elapsedRealtimeNanos) / 1e9
                    if (!distance.isFinite() || seconds <= 0 || distance < 4) return@LocationListener
                    if (seconds > 30 || distance > maxOf(30.0, maximumSpeed * seconds)) newSegment = true
                    else delta = distance
                }
                last = point
                callback(point, delta, newSegment)
            }
            try {
                manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 5f, listener)
                stop = { manager.removeUpdates(listener) }
            } catch (_: SecurityException) { errors("Location permission is unavailable.") }
            catch (_: IllegalArgumentException) { errors("GPS is unavailable.") }
        }
        onDispose { stop?.invoke() }
    }
}
