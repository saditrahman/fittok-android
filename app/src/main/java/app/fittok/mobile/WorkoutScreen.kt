package app.fittok.mobile

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import java.time.Instant
import java.util.UUID
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val WorkoutInk = Color(0xFF17231F)
private val WorkoutMuted = Color(0xFF718079)
private val WorkoutMint = Color(0xFFE2F4E9)
private val WorkoutLime = Color(0xFFD5F45B)
private val WorkoutCoral = Color(0xFFFF765E)

@Composable
fun WorkoutScreen(padding: PaddingValues, token: String, username: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var permitted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context,
        Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) }
    var runId by remember { mutableStateOf(UUID.randomUUID().toString()) }
    var startedAt by remember { mutableStateOf(Instant.now().toString()) }
    val route = remember { mutableStateListOf<AndroidRouteSample>() }
    var metres by remember { mutableDoubleStateOf(0.0) }
    var saving by remember { mutableStateOf(false) }
    var savedRun by remember { mutableStateOf(false) }
    var owner by remember(token) { mutableStateOf<String?>(null) }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permitted = it[Manifest.permission.ACCESS_FINE_LOCATION] == true
    }
    var elapsed by remember { mutableIntStateOf(0) }
    var steps by remember { mutableIntStateOf(0) }
    var distance by remember { mutableStateOf("0.00") }
    var calories by remember { mutableStateOf("0") }
    var status by remember { mutableStateOf("") }
    var history by remember { mutableStateOf(emptyList<WorkoutSessionApi>()) }
    LaunchedEffect(running) { while (running) { delay(1000); elapsed++ } }
    LaunchedEffect(token) {
        try {
            owner = ApiClient.service.me("Bearer $token").user?._id
            history = ApiClient.service.workoutSessions("Bearer $token").sessions
        } catch (_: Exception) {}
    }
    ObserveTrainingRoute(running && permitted, onSample = { point, delta, newSegment ->
        metres += delta
        route.add(AndroidRouteSample(point.latitude, point.longitude, metres, elapsed.toDouble(), newSegment))
        distance = String.format(Locale.US, "%.3f", metres / 1000)
    }, onError = { status = it })
    val distanceValue = distance.toDoubleOrNull() ?: 0.0
    val pace = if (distanceValue > 0) elapsed / 60.0 / distanceValue else 0.0

    LazyColumn(
        contentPadding = PaddingValues(20.dp, padding.calculateTopPadding() + 12.dp, 20.dp, padding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Workout", fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("Track it. Share it. Build momentum.", color = WorkoutMuted)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = WorkoutLime), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.padding(20.dp)) {
                    Text("Outdoor session", color = WorkoutInk.copy(alpha = .7f), fontWeight = FontWeight.Bold)
                    Text(formatWorkoutTime(elapsed), fontSize = 48.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        WorkoutStat("Distance", "${distance} km")
                        WorkoutStat("Pace", if (pace > 0) String.format(Locale.US, "%.2f min/km", pace) else "—")
                        WorkoutStat("Calories", calories)
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(enabled = !savedRun && !saving, onClick = {
                    if (!running && elapsed == 0) startedAt = Instant.now().toString()
                    running = !running
                    if (running && !permitted) locationPermission.launch(arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }, colors = ButtonDefaults.buttonColors(containerColor = if (running) WorkoutCoral else WorkoutInk), modifier = Modifier.weight(1f)) { Text(if (running) "Pause" else "Start") }
                TextButton(enabled = elapsed > 0 && !saving, onClick = {
                    running = false
                    elapsed = 0
                    steps = 0
                    metres = 0.0
                    distance = "0.00"
                    calories = "0"
                    route.clear()
                    runId = UUID.randomUUID().toString()
                    savedRun = false
                    status = ""
                }) { Text("Reset", color = WorkoutMuted) }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Session details", fontWeight = FontWeight.Bold)
                    OutlinedTextField(distance, { distance = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Distance (km)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(steps.toString(), { steps = it.filter(Char::isDigit).toIntOrNull() ?: 0 }, label = { Text("Steps") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(calories, { calories = it.filter(Char::isDigit) }, label = { Text("Calories burned") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        if (route.isNotEmpty()) item {
            TrainingRouteMap(route, Modifier.fillMaxWidth().height(220.dp))
        }
        item {
            Button(enabled = !running && elapsed > 0 && !saving && !savedRun, onClick = {
                saving = true
                scope.launch {
                    status = "Saving session…"
                    try {
                        val saved = ApiClient.service.saveJogSession("Bearer $token", JogSessionRequest(steps, distanceValue, calories.toDoubleOrNull() ?: 0.0, elapsed, runId, startedAt))
                        history = listOf(saved) + history
                        savedRun = true
                        val account = owner
                        if (account != null && saved._id != null) LocalTrainingStore(context, account).saveRoute(saved._id, route.toList())
                        status = "Session saved. Reset to start a new run."
                    } catch (error: Exception) { status = "Could not save: ${error.message ?: "check your connection"}" }
                    finally { saving = false }
                }
            }, colors = ButtonDefaults.buttonColors(containerColor = WorkoutInk), modifier = Modifier.fillMaxWidth()) { Text("Save workout") }
        }
        if (status.isNotBlank()) item { Text(status, color = WorkoutMuted, fontSize = 12.sp) }
        item { Text("Recent activity", fontSize = 20.sp, fontWeight = FontWeight.Bold) }
        items(history.take(8)) { session -> ActivityCard(session, username, context, token) }
    }
}

@Composable
private fun WorkoutStat(label: String, value: String) {
    Column { Text(value, fontSize = 17.sp, fontWeight = FontWeight.Bold); Text(label, color = WorkoutInk.copy(alpha = .6f), fontSize = 11.sp) }
}

@Composable
private fun ActivityCard(session: WorkoutSessionApi, username: String, context: Context, token: String) {
    val scope = rememberCoroutineScope()
    Card(colors = CardDefaults.cardColors(containerColor = WorkoutMint), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column { Text("${username}'s jog", fontWeight = FontWeight.Bold); Text(session.createdAt?.take(10) ?: "Recent session", color = WorkoutMuted, fontSize = 12.sp) }
                Box(Modifier.size(42.dp).background(WorkoutCoral, CircleShape), contentAlignment = Alignment.Center) { Text("🏃", fontSize = 21.sp) }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                WorkoutStat("Distance", String.format(Locale.US, "%.2f km", session.distanceKm))
                WorkoutStat("Time", formatWorkoutTime(session.durationSeconds))
                WorkoutStat("Calories", "${session.caloriesBurned.toInt()} kcal")
            }
            TextButton(onClick = {
                val share = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "FitTok workout • ${String.format(Locale.US, "%.2f", session.distanceKm)} km • ${formatWorkoutTime(session.durationSeconds)} • ${session.caloriesBurned.toInt()} kcal") }
                context.startActivity(Intent.createChooser(share, "Share workout"))
            }, modifier = Modifier.align(Alignment.End)) { Text("Share card", color = WorkoutInk, fontWeight = FontWeight.Bold) }
            TextButton(onClick = { scope.launch { val shareUrl = runCatching { ApiClient.service.createShare("Bearer $token", ShareRequest("workout", "${username}'s workout", "${String.format(Locale.US, "%.2f", session.distanceKm)} km", "${formatWorkoutTime(session.durationSeconds)} · ${session.caloriesBurned.toInt()} kcal")).url }.getOrDefault(""); val share = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "FitTok workout achievement${if (shareUrl.isNotBlank()) "\n$shareUrl" else ""}") }; context.startActivity(Intent.createChooser(share, "Share achievement")) } }, modifier = Modifier.align(Alignment.End)) { Text("Create achievement link", color = WorkoutInk) }
        }
    }
}

private fun formatWorkoutTime(seconds: Int): String = String.format(Locale.US, "%02d:%02d:%02d", seconds / 3600, (seconds % 3600) / 60, seconds % 60)
