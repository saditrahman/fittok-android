package app.fittok.mobile

import android.os.Bundle
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.viewModels
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch
import io.socket.emitter.Emitter
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

private val Ink = Color(0xFF17231F)
private val Muted = Color(0xFF718079)
private val Cream = Color(0xFFF7F8F2)
private val Lime = Color(0xFFD5F45B)
private val Mint = Color(0xFFE2F4E9)
private val Coral = Color(0xFFFF765E)
private val FitTokColors = lightColorScheme(primary = Ink, onPrimary = Color.White, primaryContainer = Lime, onPrimaryContainer = Ink, secondary = Lime, onSecondary = Ink, secondaryContainer = Mint, onSecondaryContainer = Ink, background = Cream, onBackground = Ink, surface = Color.White, onSurface = Ink, surfaceVariant = Mint, onSurfaceVariant = Muted, outline = Color(0xFFDDE7DF))

data class FoodEntry(val id: String, val meal: String, val mealKey: String, val name: String, val calories: Int, val protein: Int, val imageUrl: String)

class MainActivity : ComponentActivity() {
    private val training by viewModels<SharedTrainingViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseBootstrap.initialize(this)
        if (savedInstanceState == null && android.os.Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 42)
        }
        setContent { FitTokApp(training) }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun FitTokApp(training: SharedTrainingViewModel) {
    val context = LocalContext.current
    val session = remember { Session(context) }
    val entries = remember { mutableStateListOf<FoodEntry>() }
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf(session.token) }
    var username by remember { mutableStateOf(session.username) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var calorieGoal by remember { mutableIntStateOf(2000) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var showPreferences by remember { mutableStateOf(false) }
    var checkingPreferences by remember { mutableStateOf(false) }
    val date = selectedDate.format(DateTimeFormatter.ISO_DATE)
    LaunchedEffect(token) { training.bind(token) }

    fun applyLog(log: CalorieLogResponse) {
        entries.clear(); calorieGoal = log.calorieGoal
        fun add(list: List<ApiFoodEntry>, label: String, key: String) { list.forEachIndexed { index, food -> entries.add(FoodEntry(food._id ?: "local-$key-$index", label, key, food.name, (food.calories * food.servings).toInt(), (food.protein * food.servings).toInt(), food.imageUrl)) } }
        add(log.breakfast, "Breakfast", "breakfast"); add(log.lunch, "Lunch", "lunch"); add(log.dinner, "Dinner", "dinner"); add(log.snacks, "Snacks", "snacks")
    }

    fun refreshCalories(currentToken: String) {
        scope.launch { loading = true; try { applyLog(ApiClient.service.calories("Bearer $currentToken", date)); message = "Synced with FitTok" } catch (error: Exception) { message = "Could not sync calories: ${error.message ?: "check your connection"}" } finally { loading = false } }
    }

        LaunchedEffect(token, date) { token?.let { refreshCalories(it); ReminderScheduler.schedule(context); PushRegistration.register(context, it) } }

    MaterialTheme(colorScheme = FitTokColors) {
        if (token == null) {
            AuthRootScreen(loading = loading, error = message, onLogin = { email, password ->
                scope.launch { loading = true; message = ""; try { val auth = ApiClient.service.login(LoginRequest(email.trim(), password)); session.save(auth); token = auth.token; username = session.username } catch (error: Exception) { message = "Login failed: ${error.message ?: "check your details"}" } finally { loading = false } }
            }, onRegistered = { auth -> session.save(auth); token = auth.token; username = session.username })
            return@MaterialTheme
        }
        val sharedTraining = training.stateFor(token) ?: return@MaterialTheme
        var partnerPicker by remember(token) { mutableStateOf<String?>(null) }
        var trainingHub by remember(token) { mutableStateOf(false) }
        SharedTrainingDialogs(token!!, sharedTraining)
        LaunchedEffect(sharedTraining.active) { if (sharedTraining.active != null) partnerPicker = null }
        val preferenceToken = token!!
        LaunchedEffect(preferenceToken) {
            checkingPreferences = true
            showPreferences = runCatching { !ApiClient.service.preferences("Bearer $preferenceToken").completed }.getOrDefault(false)
            checkingPreferences = false
        }
        if (sharedTraining.active != null) return@MaterialTheme
        if (checkingPreferences) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }; return@MaterialTheme }
        if (showPreferences) { PreferencesOnboarding(token!!, onComplete = { showPreferences = false }); return@MaterialTheme }
        partnerPicker?.let { kind -> PartnerPicker(token!!, kind, sharedTraining) { partnerPicker = null } }
        Scaffold(containerColor = Cream, topBar = { TopAppBar(title = { Text("FitTok", fontWeight = FontWeight.Bold, fontSize = 22.sp) },
            actions = {
                if (selectedTab == 5 || selectedTab == 6) {
                    TextButton(onClick = { partnerPicker = if (selectedTab == 5) "jog" else "workout" }) { Text("Train together") }
                }
                if (selectedTab == 0 || selectedTab == 7) TextButton(onClick = { trainingHub = !trainingHub }) {
                    Text(if (trainingHub) "Back" else "Progress")
                }
            }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Cream)) }, bottomBar = { NavigationBar(containerColor = Color.White) { NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Feed") }); NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Default.Restaurant, null) }, label = { Text("Calories") }); NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 }, icon = { Icon(Icons.Default.Groups, null) }, label = { Text("Chat") }); NavigationBarItem(selected = selectedTab == 3, onClick = { selectedTab = 3 }, icon = { Icon(Icons.Default.PersonOutline, null) }, label = { Text("Profile") }); NavigationBarItem(selected = selectedTab == 4, onClick = { selectedTab = 4 }, icon = { Icon(Icons.Default.CloudUpload, null) }, label = { Text("Create") }); NavigationBarItem(selected = selectedTab == 5, onClick = { selectedTab = 5 }, icon = { Icon(Icons.Default.DirectionsRun, null) }, label = { Text("Run") }); NavigationBarItem(selected = selectedTab == 6, onClick = { selectedTab = 6 }, icon = { Icon(Icons.Default.LocalFireDepartment, null) }, label = { Text("eGYM") }); NavigationBarItem(selected = selectedTab == 7, onClick = { selectedTab = 7 }, icon = { Icon(Icons.Default.MoreHoriz, null) }, label = { Text("More") }) } }) { padding ->
            if (trainingHub && (selectedTab == 0 || selectedTab == 7)) {
                AndroidTrainingHub(token!!, Modifier.padding(padding))
            } else when (selectedTab) {
                0 -> FeedScreen(padding, token!!, username)
                1 -> CaloriesScreen(padding, entries, loading, message, token!!, date, calorieGoal, onDateChange = { selectedDate = LocalDate.parse(it) }, onGoal = { goal -> scope.launch { runCatching { applyLog(ApiClient.service.updateGoal("Bearer ${token!!}", date, mapOf("calorieGoal" to goal))) }.onFailure { message = "Could not update goal" } } }, onExport = { scope.launch { runCatching { ApiClient.service.exportCalories("Bearer ${token!!}", date, date).string() }.onSuccess { csv -> context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/csv"; putExtra(Intent.EXTRA_TEXT, csv) }, "Share calorie CSV")) }.onFailure { message = "Could not export calories" } } }, onAdd = { meal, food -> token?.let { current -> scope.launch { loading = true; try { applyLog(ApiClient.service.addFood("Bearer $current", date, meal, food)); message = "Food saved to your account" } catch (error: Exception) { message = "Could not save food: ${error.message ?: "check your connection"}" } finally { loading = false } } } }, onDelete = { entry -> token?.let { current -> scope.launch { loading = true; try { if (entry.id.startsWith("local-")) entries.remove(entry) else applyLog(ApiClient.service.deleteFood("Bearer $current", date, entry.mealKey, entry.id)); message = "Food removed" } catch (error: Exception) { message = "Could not remove food: ${error.message ?: "check your connection"}" } finally { loading = false } } } })
                2 -> MessagesScreen(padding, token!!, username)
                3 -> ProfileDetailsScreen(padding, token!!, username, onUpdated = { updated -> username = updated.displayName.ifBlank { updated.username }; session.updateUser(updated) }, onLogout = { training.bind(null); SocketManager.disconnect(); session.clear(); token = null; entries.clear() })
                4 -> CreatePostScreen(padding, token!!, onVideoExported = { file, edit, title ->
                    token?.let { current -> scope.launch { loading = true; message = "Uploading edited video…"; try { val fields = mapOf("title" to title.toRequestBody("text/plain".toMediaType()), "category" to "General".toRequestBody("text/plain".toMediaType()), "visibility" to "public".toRequestBody("text/plain".toMediaType()), "trimStart" to edit.trimStartSeconds.toString().toRequestBody("text/plain".toMediaType()), "trimEnd" to edit.trimEndSeconds.toString().toRequestBody("text/plain".toMediaType()), "muted" to edit.muted.toString().toRequestBody("text/plain".toMediaType()), "playbackRate" to edit.playbackRate.toString().toRequestBody("text/plain".toMediaType()), "overlayText" to edit.overlayText.toRequestBody("text/plain".toMediaType()), "sticker" to edit.sticker.toRequestBody("text/plain".toMediaType()), "filter" to edit.filter.toRequestBody("text/plain".toMediaType()), "textPosition" to edit.textPosition.toRequestBody("text/plain".toMediaType()), "soundId" to edit.soundId.toRequestBody("text/plain".toMediaType()), "soundTitle" to edit.soundTitle.toRequestBody("text/plain".toMediaType())); val part = MultipartBody.Part.createFormData("video", file.name, file.asRequestBody("video/mp4".toMediaType())); ApiClient.service.uploadVideo("Bearer $current", part, fields); message = "Video uploaded successfully" } catch (error: Exception) { message = "Upload failed: ${error.message ?: "check your connection"}" } finally { loading = false; file.delete() } } }
                });
                5 -> WorkoutScreen(padding, token!!, username)
                6 -> EgymScreen(padding, token!!)
                else -> MoreScreen(padding, token!!, username)
            }
        }
    }
}

@Composable
private fun LoginScreen(loading: Boolean, error: String, onLogin: (String, String) -> Unit) {
    var email by remember { mutableStateOf("") }; var password by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(Cream).padding(28.dp), verticalArrangement = Arrangement.Center) {
        Text("Fit", color = Color(0xFFA7D322), fontSize = 38.sp, fontWeight = FontWeight.Bold); Text("Tok", color = Ink, fontSize = 38.sp, fontWeight = FontWeight.Bold); Text("Your everyday fitness companion", color = Muted, modifier = Modifier.padding(top = 8.dp, bottom = 28.dp))
        OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth()); Spacer(Modifier.height(12.dp)); OutlinedTextField(password, { password = it }, label = { Text("Password") }, singleLine = true, modifier = Modifier.fillMaxWidth()); if (error.isNotBlank()) Text(error, color = Coral, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp)); Spacer(Modifier.height(18.dp)); Button(enabled = !loading && email.isNotBlank() && password.isNotBlank(), onClick = { onLogin(email, password) }, colors = ButtonDefaults.buttonColors(containerColor = Ink), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) { Text(if (loading) "Connecting…" else "Sign in") }; Text("Use the same account as FitTok web.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 18.dp))
    }
}

@Composable
private fun HomeScreen(padding: PaddingValues, username: String, onCalories: () -> Unit) { LazyColumn(contentPadding = PaddingValues(20.dp, padding.calculateTopPadding() + 16.dp, 20.dp, padding.calculateBottomPadding() + 24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) { item { Text("Good morning, $username", color = Muted, fontSize = 14.sp); Text("Ready to feel good?", color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold) }; item { Card(colors = CardDefaults.cardColors(containerColor = Lime), shape = RoundedCornerShape(22.dp)) { Column(Modifier.padding(20.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.LocalFireDepartment, null, tint = Coral); Spacer(Modifier.width(8.dp)); Text("7 day streak", fontWeight = FontWeight.Bold) }; Spacer(Modifier.height(12.dp)); Text("Keep your momentum going.", fontSize = 20.sp, fontWeight = FontWeight.Bold); Text("A little movement counts today.", color = Ink.copy(alpha = .65f), modifier = Modifier.padding(top = 4.dp)) } } }; item { Text("Your focus today", fontSize = 18.sp, fontWeight = FontWeight.Bold) }; item { Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) { Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(52.dp).clip(CircleShape).background(Mint), contentAlignment = Alignment.Center) { Text("⚡", fontSize = 24.sp) }; Column(Modifier.weight(1f).padding(horizontal = 12.dp)) { Text("10 min full body", fontWeight = FontWeight.Bold); Text("Quick workout · Beginner", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)) }; Text("Start", color = Ink, fontWeight = FontWeight.Bold) } } }; item { Button(onClick = onCalories, colors = ButtonDefaults.buttonColors(containerColor = Ink), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Restaurant, null); Spacer(Modifier.width(8.dp)); Text("Log today’s food") } } } }

@Composable
private fun CaloriesScreen(padding: PaddingValues, entries: List<FoodEntry>, loading: Boolean, message: String, token: String = "", date: String = "", goal: Int = 2000, onDateChange: (String) -> Unit = {}, onGoal: (Int) -> Unit = {}, onExport: () -> Unit = {}, onAdd: (String, FoodRequest) -> Unit, onDelete: (FoodEntry) -> Unit) {
    var showAdd by remember { mutableStateOf(false) }; var showSearch by remember { mutableStateOf(false) }; var showGoal by remember { mutableStateOf(false) }; val total = entries.sumOf { it.calories }
    LazyColumn(contentPadding = PaddingValues(20.dp, padding.calculateTopPadding() + 12.dp, 20.dp, padding.calculateBottomPadding() + 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) { TextButton(onClick = { onDateChange(LocalDate.parse(date).minusDays(1).toString()) }) { Text("‹") }; Column(Modifier.weight(1f)) { Text("Nutrition", color = Muted, fontSize = 14.sp); Text(if (date == LocalDate.now().toString()) "Today" else "Food log", color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold) }; TextButton(onClick = { if (LocalDate.parse(date).isBefore(LocalDate.now())) onDateChange(LocalDate.parse(date).plusDays(1).toString()) }) { Text("›") }; Text(LocalDate.parse(date).format(DateTimeFormatter.ofPattern("d MMM")), color = Muted, fontSize = 13.sp) } }; item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { CalorieSummary(total, goal); TextButton(onClick = { showGoal = true }) { Text("Edit goal") } } }; item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) { Button(enabled = !loading, onClick = { showAdd = true }, colors = ButtonDefaults.buttonColors(containerColor = Ink), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Add food") }; OutlinedButton(onClick = { showSearch = true }, modifier = Modifier.weight(1f)) { Text("Search foods") } } }; item { TextButton(onClick = onExport) { Text("Export selected day as CSV") } }; if (message.isNotBlank()) item { Text(message, color = Muted, fontSize = 12.sp) }; listOf("Breakfast" to "breakfast", "Lunch" to "lunch", "Dinner" to "dinner", "Snacks" to "snacks").forEach { (label, key) -> val mealEntries = entries.filter { it.mealKey == key }; if (mealEntries.isNotEmpty()) item { MealSection(label, mealEntries, onDelete) } } }
    if (showAdd) AddFoodDialog(onDismiss = { showAdd = false }, onSave = { meal, request -> showAdd = false; onAdd(meal, request) })
    if (showSearch) FoodSearchDialog(token, onDismiss = { showSearch = false }, onChoose = { meal, food -> showSearch = false; onAdd(meal, food) })
    if (showGoal) GoalDialog(goal, onDismiss = { showGoal = false }, onSave = { showGoal = false; onGoal(it) })
}

@Composable private fun GoalDialog(current: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) { var value by remember { mutableStateOf(current.toString()) }; AlertDialog(onDismissRequest = onDismiss, title = { Text("Daily calorie goal") }, text = { OutlinedTextField(value, { value = it.filter(Char::isDigit) }, label = { Text("Calories") }, singleLine = true) }, confirmButton = { TextButton(enabled = value.toIntOrNull() != null, onClick = { onSave(value.toInt()) }) { Text("Save") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }) }

@Composable
private fun CalorieSummary(total: Int, goal: Int) { val progress = (total.toFloat() / goal).coerceIn(0f, 1f); Card(colors = CardDefaults.cardColors(containerColor = Mint), shape = RoundedCornerShape(22.dp)) { Column(Modifier.padding(20.dp)) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Column { Text("Calories eaten", color = Muted, fontSize = 13.sp); Text("$total", fontSize = 38.sp, fontWeight = FontWeight.Bold); Text("of $goal kcal goal", color = Muted, fontSize = 12.sp) }; Box(Modifier.size(86.dp).clip(CircleShape).background(Cream), contentAlignment = Alignment.Center) { Text("${(progress * 100).toInt()}%", fontWeight = FontWeight.Bold, fontSize = 20.sp) } }; Spacer(Modifier.height(18.dp)); Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Color.White)) { Box(Modifier.fillMaxWidth(progress).height(10.dp).clip(CircleShape).background(Lime)) }; Text("${goal - total} kcal remaining", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) } } }

@Composable
private fun MealSection(title: String, entries: List<FoodEntry>, onDelete: (FoodEntry) -> Unit) { Column { Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) { Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp); Text("${entries.sumOf { it.calories }} kcal", color = Muted, fontSize = 13.sp) }; entries.forEach { FoodCard(it, onDelete) } } }

@Composable
private fun FoodCard(entry: FoodEntry, onDelete: (FoodEntry) -> Unit) { Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp), modifier = Modifier.padding(bottom = 9.dp)) { Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) { SubcomposeAsyncImage(model = entry.imageUrl, contentDescription = entry.name, contentScale = ContentScale.Crop, loading = { FoodImageFallback() }, error = { FoodImageFallback() }, modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp))); Column(Modifier.weight(1f).padding(horizontal = 12.dp)) { Text(entry.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis); Text("${entry.calories} kcal · ${entry.protein}g protein", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp)) }; IconButton(onClick = { onDelete(entry) }) { Icon(Icons.Default.DeleteOutline, contentDescription = "Remove ${entry.name}", tint = Muted) } } } }

@Composable
private fun FoodImageFallback() { Box(Modifier.fillMaxSize().background(Mint), contentAlignment = Alignment.Center) { Text("🥗", fontSize = 23.sp) } }

@Composable
private fun AddFoodDialog(onDismiss: () -> Unit, onSave: (String, FoodRequest) -> Unit) { var name by remember { mutableStateOf("") }; var calories by remember { mutableStateOf("") }; var imageUrl by remember { mutableStateOf("") }; var barcode by remember { mutableStateOf("") }; var showScanner by remember { mutableStateOf(false) }; var meal by remember { mutableStateOf("snacks") }; AlertDialog(onDismissRequest = onDismiss, title = { Text("Add food") }, text = { Column(verticalArrangement = Arrangement.spacedBy(9.dp)) { OutlinedTextField(name, { name = it }, label = { Text("Food name") }, singleLine = true); OutlinedTextField(calories, { calories = it.filter(Char::isDigit) }, label = { Text("Calories") }, singleLine = true); OutlinedTextField(imageUrl, { imageUrl = it }, label = { Text("Food image URL (optional)") }, singleLine = true); OutlinedTextField(barcode, { barcode = it.filter(Char::isDigit) }, label = { Text("Barcode (optional)") }, singleLine = true); OutlinedButton(onClick = { showScanner = true }, modifier = Modifier.fillMaxWidth()) { Text("Scan barcode") }; Text("Meal", color = Muted, fontSize = 12.sp); Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { listOf("breakfast", "lunch", "dinner", "snacks").forEach { option -> TextButton(onClick = { meal = option }) { Text(option.replaceFirstChar { it.uppercase() }, color = if (meal == option) Ink else Muted, fontWeight = if (meal == option) FontWeight.Bold else FontWeight.Normal) } } } } }, confirmButton = { TextButton(enabled = name.isNotBlank() && calories.toIntOrNull() != null, onClick = { onSave(meal, FoodRequest(name = name.trim(), imageUrl = imageUrl.trim(), barcode = barcode, calories = calories.toDouble())) }) { Text("Save") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }); if (showScanner) BarcodeScannerDialog(onResult = { barcode = it; showScanner = false }, onDismiss = { showScanner = false }) }

@Composable
private fun ProfileScreen(padding: PaddingValues, username: String, onLogout: () -> Unit) { Column(Modifier.fillMaxSize().padding(padding).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { Box(Modifier.size(86.dp).clip(CircleShape).background(Coral), contentAlignment = Alignment.Center) { Text(username.firstOrNull()?.uppercase() ?: "S", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color.White) }; Text(username, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp)); Text("Connected to your FitTok account", color = Muted, modifier = Modifier.padding(top = 8.dp)); TextButton(onClick = onLogout, modifier = Modifier.padding(top = 20.dp)) { Text("Sign out", color = Coral) } } }
