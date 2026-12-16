package app.fittok.mobile

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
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
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

internal enum class CardioMode(val code: String, val label: String) {
    TREADMILL("treadmill", "Treadmill"),
    INDOOR_BIKE("indoorBike", "Indoor bike"),
    OUTDOOR_RIDE("outdoorRide", "Outdoor ride")
}

@Composable
internal fun CardioScreen(padding: PaddingValues, token: String, onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(CardioMode.TREADMILL) }
    var started by remember { mutableStateOf<Long?>(null) }
    var seconds by remember { mutableIntStateOf(0) }
    var metres by remember { mutableDoubleStateOf(0.0) }
    val route = remember { mutableStateListOf<AndroidRouteSample>() }
    var enteredDistance by remember { mutableStateOf("") }
    var sessionId by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var saving by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var gpsAllowed by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
            == PackageManager.PERMISSION_GRANTED)
    }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        gpsAllowed = it[Manifest.permission.ACCESS_FINE_LOCATION] == true
    }
    val tracking = started != null
    val distance = if (mode == CardioMode.OUTDOOR_RIDE) (metres / 1000).takeIf { it > 0 }
        else enteredDistance.trim().replace(',', '.').toDoubleOrNull()
    val validDistance = mode == CardioMode.OUTDOOR_RIDE || enteredDistance.isBlank() ||
        (distance != null && distance.isFinite() && distance in 0.0..1000.0)

    LaunchedEffect(started) {
        val start = started ?: return@LaunchedEffect
        while (true) {
            seconds = ((SystemClock.elapsedRealtime() - start) / 1000).toInt()
            delay(250)
        }
    }
    ObserveTrainingRoute(tracking && gpsAllowed && mode == CardioMode.OUTDOOR_RIDE,
        onSample = { point, delta, newSegment ->
            metres += delta
            route.add(AndroidRouteSample(point.latitude, point.longitude, metres, seconds.toDouble(), newSegment))
        }, onError = { status = it }, maximumSpeed = 30.0)

    Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack, enabled = !tracking && !saving) { Text("Back to eGYM") }
        Text("Cardio", style = MaterialTheme.typography.headlineMedium)
        CardioMode.entries.forEach { activity ->
            FilterChip(selected = mode == activity, enabled = !tracking && seconds == 0,
                onClick = { mode = activity }, label = { Text(activity.label) })
        }
        Text("%d:%02d".format(seconds / 60, seconds % 60), style = MaterialTheme.typography.headlineLarge)
        if (mode == CardioMode.OUTDOOR_RIDE) {
            Text("%.2f km · GPS".format(metres / 1000))
            if (!gpsAllowed) TextButton(onClick = {
                permissions.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
            }) { Text("Enable GPS tracking") }
            if (route.isNotEmpty()) TrainingRouteMap(route, Modifier.fillMaxWidth().height(210.dp))
        } else if (seconds > 0 && !tracking) {
            OutlinedTextField(enteredDistance, { enteredDistance = it }, enabled = !saving && !saved,
                label = { Text("Machine distance in km (optional)") }, singleLine = true)
        }
        if (tracking) {
            Button(onClick = {
                val start = started ?: return@Button
                seconds = ((SystemClock.elapsedRealtime() - start) / 1000).toInt().coerceAtLeast(1)
                started = null
            }) { Text("Finish workout") }
        } else if (seconds > 0) {
            Button(enabled = validDistance && !saving && !saved, onClick = {
                saving = true
                scope.launch {
                    try {
                        val auth = "Bearer $token"
                        val workout = ApiClient.service.saveCardio(auth, CardioSessionRequest(mode.code, seconds, distance, sessionId))
                        saved = true
                        status = "Workout saved."
                        if (route.isNotEmpty() && workout._id != null) {
                            val user = ApiClient.service.me(auth).user
                            if (user != null) LocalTrainingStore(context, user._id).saveRoute(workout._id, route.toList())
                        }
                    } catch (_: Exception) {
                        status = if (saved) "Workout saved. The route could not be stored." else "Couldn’t save the workout. Try again."
                    } finally { saving = false }
                }
            }) { Text(if (saved) "Saved" else if (saving) "Saving…" else "Save workout") }
            TextButton(enabled = !saving, onClick = {
                seconds = 0
                metres = 0.0
                route.clear()
                enteredDistance = ""
                sessionId = UUID.randomUUID().toString()
                saved = false
                status = ""
            }) { Text(if (saved) "New workout" else "Reset") }
        } else {
            Button(onClick = { started = SystemClock.elapsedRealtime() }) { Text("Start workout") }
        }
        if (status.isNotBlank()) Text(status)
    }
}
