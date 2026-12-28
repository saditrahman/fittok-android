package app.fittok.mobile

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.UUID

internal class LocalTrainingStore(context: Context, account: String) {
    private val prefs = context.getSharedPreferences("fit_training_${account.filter { it.isLetterOrDigit() }}", Context.MODE_PRIVATE)
    fun goals(): List<Int> = listOf(prefs.getInt("km", 15), prefs.getInt("sessions", 4), prefs.getInt("minutes", 120))
    fun saveGoals(km: Int, sessions: Int, minutes: Int) {
        prefs.edit().putInt("km", km).putInt("sessions", sessions).putInt("minutes", minutes).apply()
    }
    fun plans(): List<TrainingPlan> = runCatching {
        val values = JSONArray(prefs.getString("plans", "[]"))
        List(values.length()) { index ->
            val row = values.getJSONObject(index)
            TrainingPlan(row.getString("id"), row.getString("title"), row.getString("date"), row.getBoolean("done"),
                row.optString("sport", "Run"), row.optInt("minutes", 30))
        }
    }.getOrDefault(emptyList())

    fun savePlans(plans: List<TrainingPlan>) {
        val values = JSONArray()
        plans.forEach { plan -> values.put(JSONObject().put("id", plan.id).put("title", plan.title)
            .put("date", plan.date).put("done", plan.done).put("sport", plan.sport).put("minutes", plan.minutes)) }
        prefs.edit().putString("plans", values.toString()).apply()
    }

    fun saveRoute(workout: String, route: List<AndroidRouteSample>) {
        if (route.isEmpty()) return
        val values = JSONArray()
        route.forEach { values.put(JSONArray().put(it.latitude).put(it.longitude).put(it.metres).put(it.seconds).put(it.newSegment)) }
        prefs.edit().putString("route_$workout", values.toString()).apply()
    }

    fun route(workout: String): List<AndroidRouteSample> = runCatching {
        val values = JSONArray(prefs.getString("route_$workout", "[]"))
        List(values.length()) { index ->
            val pair = values.getJSONArray(index)
            AndroidRouteSample(pair.getDouble(0), pair.getDouble(1), pair.optDouble(2, 0.0), pair.optDouble(3, 0.0), pair.optBoolean(4, false))
        }
    }.getOrDefault(emptyList())
}

internal data class AndroidRouteSample(val latitude: Double, val longitude: Double,
                                       val metres: Double, val seconds: Double, val newSegment: Boolean)
private data class AndroidSplit(val kilometre: Int, val seconds: Double, val interrupted: Boolean)
private fun List<AndroidRouteSample>.splits(): List<AndroidSplit> {
    var kilometre = 1
    var last = 0.0
    var interrupted = false
    return buildList {
        for ((start, end) in this@splits.zipWithNext()) {
            if (end.newSegment) interrupted = true
            if (end.metres <= start.metres || end.seconds < start.seconds) continue
            while (end.metres >= kilometre * 1000.0) {
                val ratio = (kilometre * 1000.0 - start.metres) / (end.metres - start.metres)
                val time = start.seconds + (end.seconds - start.seconds) * ratio
                if (ratio >= 0 && time > last) add(AndroidSplit(kilometre, time - last, interrupted))
                last = time
                interrupted = false
                kilometre++
            }
        }
    }
}

internal data class TrainingPlan(val id: String = UUID.randomUUID().toString(), val title: String = "",
                                 val date: String = LocalDate.now().toString(), val done: Boolean = false,
                                 val sport: String = "Run", val minutes: Int = 30)

private fun WorkoutSessionApi.activityDay(): LocalDate? = runCatching {
    Instant.parse(recordedAt ?: createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
}.getOrNull()

@Composable
internal fun AndroidTrainingHub(token: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var store by remember(token) { mutableStateOf<LocalTrainingStore?>(null) }
    var history by remember(token) { mutableStateOf<List<WorkoutSessionApi>>(emptyList()) }
    var goals by remember(token) { mutableStateOf(listOf(15, 4, 120)) }
    var plans by remember(token) { mutableStateOf<List<TrainingPlan>>(emptyList()) }
    var selected by remember { mutableStateOf<WorkoutSessionApi?>(null) }
    var editingPlan by remember { mutableStateOf<TrainingPlan?>(null) }
    var editingGoals by remember { mutableStateOf(false) }
    var offset by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    suspend fun load() {
        if (loading) return
        loading = true
        error = ""
        try {
            val account = ApiClient.service.me("Bearer $token").user?._id ?: error("Profile unavailable")
            val local = LocalTrainingStore(context, account)
            store = local
            goals = local.goals()
            plans = local.plans()
            val entries = mutableListOf<WorkoutSessionApi>()
            var page = 1
            do {
                val result = ApiClient.service.workoutSessions("Bearer $token", page++, 50)
                entries += result.sessions
            } while (result.sessions.isNotEmpty() && entries.size < result.total)
            history = entries.distinctBy { it._id }
        } catch (_: Exception) { error = "Couldn’t load workout history." }
        finally { loading = false }
    }

    LaunchedEffect(token) { load() }
    val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(offset.toLong())
    val week = history.filter { it.activityDay()?.let { day -> day >= monday && day < monday.plusWeeks(1) } == true }
    val distance = week.sumOf { it.distanceKm }
    val minutes = week.sumOf { it.durationSeconds } / 60
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Training", style = MaterialTheme.typography.headlineMedium)
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (error.isNotBlank()) {
                Text(error)
                TextButton(onClick = { scope.launch { load() } }) { Text("Retry") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { offset-- }) { Text("Earlier") }
                Text(monday.toString(), modifier = Modifier.padding(top = 12.dp))
                TextButton(onClick = { offset++ }, enabled = offset < 0) { Text("Later") }
            }
            Text("${week.size} sessions · $minutes min · %.2f km".format(distance))
            for (i in 0..6) {
                val day = monday.plusDays(i.toLong())
                val time = week.filter { it.activityDay() == day }.sumOf { it.durationSeconds }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(day.dayOfWeek.name.take(3), modifier = Modifier.width(36.dp))
                    Box(Modifier.padding(top = 5.dp).fillMaxWidth((time / 3600f).coerceIn(.02f, 1f))
                        .height(8.dp).background(if (time > 0) MaterialTheme.colorScheme.primary else Color.LightGray))
                }
            }
        }
        items(week, key = { it._id ?: it.createdAt ?: it.hashCode().toString() }) { workout ->
            OutlinedButton(onClick = { selected = workout }, modifier = Modifier.fillMaxWidth()) {
                val title = when (workout.type) {
                    "jog" -> "%.2f km run".format(workout.distanceKm)
                    "cardio" -> CardioMode.entries.firstOrNull { it.code == workout.cardioMode }?.label ?: "Cardio"
                    else -> "${workout.totalReps} reps"
                }
                Text("$title · ${workout.durationSeconds / 60} min")
            }
        }
        item {
            Text("Personal records", style = MaterialTheme.typography.titleMedium)
            val longest = history.filter { it.type == "jog" }.maxOfOrNull { it.distanceKm }
            val reps = history.maxOfOrNull { it.totalReps } ?: 0
            val longestTime = history.maxOfOrNull { it.durationSeconds } ?: 0
            Text(longest?.let { "Longest run · %.2f km".format(it) } ?: "No running record yet.")
            if (reps > 0) Text("Most reps · $reps")
            if (longestTime > 0) Text("Longest session · ${longestTime / 60} min")
            val fastest = remember(history, store) {
                history.asSequence().filter { it.type == "jog" }.mapNotNull { it._id }.flatMap { id -> store?.route(id).orEmpty().splits().asSequence() }
                    .filterNot { it.interrupted }.minOfOrNull { it.seconds }
            }
            fastest?.let { Text("Fastest kilometre · %d:%02d".format(it.toInt() / 60, it.toInt() % 60)) }
            Text("Weekly goals", style = MaterialTheme.typography.titleMedium)
            Text("%.2f / %d km · %d / %d sessions · %d / %d min".format(distance, goals[0], week.size, goals[1], minutes, goals[2]))
            TextButton(onClick = { editingGoals = true }, enabled = store != null) { Text("Edit goals") }
            Text("Training planner", style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { editingPlan = TrainingPlan() }, enabled = store != null) { Text("Plan a workout") }
        }
        items(plans.sortedBy { it.date }, key = { it.id }) { plan ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { editingPlan = plan }) {
                    Text("${if (plan.done) "✓ " else ""}${plan.title} · ${plan.date} · ${plan.sport} · ${plan.minutes} min")
                }
                TextButton(onClick = { plans = plans.filterNot { it.id == plan.id }; store?.savePlans(plans) }) { Text("Delete") }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    if (editingGoals) {
        var km by remember { mutableStateOf(goals[0].toString()) }
        var sessions by remember { mutableStateOf(goals[1].toString()) }
        var min by remember { mutableStateOf(goals[2].toString()) }
        val valid = (km.toIntOrNull() ?: 0) in 1..200 && (sessions.toIntOrNull() ?: 0) in 1..30 && (min.toIntOrNull() ?: 0) in 5..1800
        AlertDialog(onDismissRequest = { editingGoals = false }, title = { Text("Weekly goals") }, text = {
            Column {
                OutlinedTextField(km, { km = it }, label = { Text("Distance in km (1–200)") })
                OutlinedTextField(sessions, { sessions = it }, label = { Text("Sessions (1–30)") })
                OutlinedTextField(min, { min = it }, label = { Text("Minutes (5–1800)") })
            }
        }, confirmButton = {
            Button(enabled = valid, onClick = {
                goals = listOf(km.toInt(), sessions.toInt(), min.toInt())
                store?.saveGoals(goals[0], goals[1], goals[2]); editingGoals = false
            }) { Text("Save") }
        }, dismissButton = { TextButton(onClick = { editingGoals = false }) { Text("Cancel") } })
    }
    editingPlan?.let { initial ->
        var plan by remember(initial.id) { mutableStateOf(initial) }
        var minutesText by remember(initial.id) { mutableStateOf(initial.minutes.toString()) }
        val duration = minutesText.toIntOrNull()?.takeIf { it in 5..600 }
        val validDate = runCatching { LocalDate.parse(plan.date) }.isSuccess
        AlertDialog(onDismissRequest = { editingPlan = null }, title = { Text("Plan a workout") }, text = {
            Column {
                OutlinedTextField(plan.title, { plan = plan.copy(title = it) }, label = { Text("Name") })
                OutlinedTextField(plan.date, { plan = plan.copy(date = it) }, label = { Text("Date (YYYY-MM-DD)") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Run", "Strength").forEach { sport ->
                        FilterChip(selected = sport == plan.sport, onClick = { plan = plan.copy(sport = sport) },
                            label = { Text(sport) })
                    }
                }
                OutlinedTextField(minutesText, { minutesText = it }, label = { Text("Minutes (5–600)") })
                Row { Checkbox(plan.done, { plan = plan.copy(done = it) }); Text("Complete", Modifier.padding(top = 14.dp)) }
            }
        }, confirmButton = {
            Button(enabled = plan.title.isNotBlank() && plan.title.length <= 80 && validDate && duration != null, onClick = {
                plans = plans.filterNot { it.id == plan.id } + plan.copy(title = plan.title.trim(), minutes = duration ?: plan.minutes)
                store?.savePlans(plans); editingPlan = null
            }) { Text("Save") }
        }, dismissButton = { TextButton(onClick = { editingPlan = null }) { Text("Cancel") } })
    }
    selected?.let { workout ->
        val points = remember(workout._id, store) { workout._id?.let { store?.route(it) }.orEmpty() }
        AlertDialog(onDismissRequest = { selected = null }, title = { Text("Workout details") }, text = {
            Column {
                Text("${workout.durationSeconds / 60} min · %.2f km · ${workout.totalReps} reps".format(workout.distanceKm))
                if (points.size >= 2) {
                    TrainingRouteMap(points, Modifier.fillMaxWidth().height(170.dp))
                    points.splits().take(8).forEach {
                        Text("Km ${it.kilometre} · %d:%02d".format(it.seconds.toInt() / 60, it.seconds.toInt() % 60) +
                            if (it.interrupted) " · GPS gap" else "")
                    }
                }
                else if (workout.type == "jog") Text("No GPS route saved on this device.")
            }
        }, confirmButton = {
            Button(onClick = {
                runCatching { shareTrainingCard(context, workout) }.onFailure { error = "Couldn’t create the share card." }
            }) { Text("Share card") }
        }, dismissButton = { TextButton(onClick = { selected = null }) { Text("Close") } })
    }
}

private fun shareTrainingCard(context: Context, workout: WorkoutSessionApi) {
    val bitmap = Bitmap.createBitmap(1080, 640, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    canvas.drawColor(android.graphics.Color.rgb(19, 43, 30))
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = android.graphics.Color.rgb(207, 242, 99)
    paint.textSize = 84f
    canvas.drawText("FitTok", 76f, 148f, paint)
    paint.color = android.graphics.Color.WHITE
    paint.textSize = 62f
    val title = when (workout.type) {
                    "jog" -> "%.2f km run".format(workout.distanceKm)
                    "cardio" -> CardioMode.entries.firstOrNull { it.code == workout.cardioMode }?.label ?: "Cardio"
                    else -> "${workout.totalReps} reps"
                }
    canvas.drawText(title, 76f, 325f, paint)
    paint.textSize = 42f
    canvas.drawText("${workout.durationSeconds / 60} minutes", 76f, 415f, paint)
    val file = File.createTempFile("FitTok-activity-", ".png", context.cacheDir)
    file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    bitmap.recycle()
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val share = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(share, "Share FitTok activity"))
}
