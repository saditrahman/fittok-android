package app.fittok.mobile

import android.content.Context
import android.content.Intent
import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import coil.compose.SubcomposeAsyncImage
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.HttpException
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter

private val FeatureInk = Color(0xFF17231F)
private val FeatureMuted = Color(0xFF718079)

private fun readableApiFailure(prefix: String, error: Throwable): String {
    val http = error as? HttpException
    val body = http?.response()?.errorBody()?.string().orEmpty()
    val serverMessage = Regex("\\\"message\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"").find(body)?.groupValues?.getOrNull(1)
    return "$prefix: ${serverMessage ?: http?.code()?.let { "HTTP $it" } ?: (error.message ?: "check your connection")}" 
}

@Composable
fun PreferencesOnboarding(token: String, onComplete: () -> Unit) {
    val context = LocalContext.current; val scope = rememberCoroutineScope(); var diet by remember { mutableStateOf("none") }; var goal by remember { mutableStateOf("maintain") }; var calories by remember { mutableStateOf("2000") }; var organic by remember { mutableStateOf(false) }; var processed by remember { mutableStateOf(true) }; var breakfast by remember { mutableStateOf(true) }; var lunch by remember { mutableStateOf(true) }; var dinner by remember { mutableStateOf(true) }; var status by remember { mutableStateOf("") }; val cuisines = remember { mutableStateListOf<String>() }
    val cuisineChoices = listOf("south_asian" to ("🍛" to "South Asian"), "mediterranean" to ("🥗" to "Mediterranean"), "east_asian" to ("🍜" to "East Asian"), "middle_eastern" to ("🧆" to "Middle Eastern"), "italian" to ("🍝" to "Italian"), "mexican" to ("🌮" to "Mexican"), "american" to ("🍔" to "American"))
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Make FitTok yours", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = FeatureInk); Text("Set your preferences so your feed, recipes, calories, and reminders are more useful.", color = FeatureMuted)
        Text("Food preference", fontWeight = FontWeight.Bold); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("none" to "🍽️", "halal" to "☪️", "kosher" to "✡️", "vegan" to "🌱").forEach { (value, icon) -> PreferenceChoice(icon, value.replaceFirstChar { it.uppercase() }, diet == value) { diet = value } } }
        Text("Favorite cuisines", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp)); Text("Choose up to three so your recipe feed feels personal.", color = FeatureMuted, fontSize = 12.sp)
        cuisineChoices.chunked(2).forEach { row -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { (value, content) -> PreferenceChoice(content.first, content.second, value in cuisines, Modifier.weight(1f)) { if (value in cuisines) cuisines.remove(value) else if (cuisines.size < 3) cuisines.add(value) } } } }
        Text("Fitness goal", fontWeight = FontWeight.Bold); Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { listOf("loss", "maintain", "gain").forEach { value -> FilterChip(selected = goal == value, onClick = { goal = value }, label = { Text(value.replaceFirstChar { it.uppercase() }) }) } }
        OutlinedTextField(calories, { calories = it.filter(Char::isDigit) }, label = { Text("Daily calorie preference") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(organic, { organic = it }); Text("Prefer organic foods") }; Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(processed, { processed = it }); Text("Include processed foods") }
        Text("Meal reminders", fontWeight = FontWeight.Bold); Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { FilterChip(breakfast, { breakfast = !breakfast }, label = { Text("Breakfast") }); FilterChip(lunch, { lunch = !lunch }, label = { Text("Lunch") }); FilterChip(dinner, { dinner = !dinner }, label = { Text("Dinner") }) }
        Text("You can change these later from Settings.", color = FeatureMuted, fontSize = 12.sp)
        Button(enabled = calories.toIntOrNull() != null && calories.toInt() in 800..10000, onClick = { scope.launch { runCatching { ApiClient.service.savePreferences("Bearer $token", UserPreferences(completed = true, diet = diet, cuisines = cuisines.toList(), goal = goal, caloriePreference = calories.toInt(), organic = organic, processed = processed, mealRoutine = MealRoutine(breakfast, lunch, dinner))) }.onSuccess { ReminderScheduler.schedule(context); onComplete() }.onFailure { status = "Could not save preferences: ${it.message ?: "try again"}" } } }, colors = ButtonDefaults.buttonColors(containerColor = FeatureInk), modifier = Modifier.fillMaxWidth()) { Text("Save preferences") }
        if (status.isNotBlank()) Text(status, color = Color(0xFFFF765E), fontSize = 12.sp)
    }
}

@Composable
private fun PreferenceChoice(icon: String, label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier, colors = CardDefaults.cardColors(containerColor = if (selected) FeatureLime else Color.White), border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) FeatureLime else Color(0xFFDDE7DF)), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(icon, fontSize = 23.sp); Text(label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = FeatureInk) }
    }
}
private val FeatureMint = Color(0xFFE2F4E9)
private val FeatureLime = Color(0xFFD5F45B)

@Composable
fun AuthRootScreen(loading: Boolean, error: String, onLogin: (String, String) -> Unit, onRegistered: (AuthResponse) -> Unit) {
    var mode by remember { mutableStateOf("login") }
    when (mode) {
        "register" -> RegisterScreen(loading, error, onRegistered, onBack = { mode = "login" })
        "forgot" -> ForgotPasswordScreen(error, onBack = { mode = "login" })
        else -> LoginExpandedScreen(loading, error, onLogin, onRegister = { mode = "register" }, onForgot = { mode = "forgot" })
    }
}

@Composable
private fun LoginExpandedScreen(loading: Boolean, error: String, onLogin: (String, String) -> Unit, onRegister: () -> Unit, onForgot: () -> Unit) {
    var email by remember { mutableStateOf("") }; var password by remember { mutableStateOf("") }
    AuthShell("Welcome back") {
        OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(password, { password = it }, label = { Text("Password") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (error.isNotBlank()) Text(error, color = Color(0xFFFF765E), fontSize = 12.sp)
        Button(enabled = !loading && email.isNotBlank() && password.isNotBlank(), onClick = { onLogin(email, password) }, colors = ButtonDefaults.buttonColors(containerColor = FeatureInk), modifier = Modifier.fillMaxWidth()) { Text(if (loading) "Signing in…" else "Sign in") }
        TextButton(onClick = onForgot) { Text("Forgot password?", color = FeatureInk) }
        TextButton(onClick = onRegister) { Text("Create an account", color = FeatureInk, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun RegisterScreen(loading: Boolean, error: String, onRegistered: (AuthResponse) -> Unit, onBack: () -> Unit) {
    val scope = rememberCoroutineScope(); var username by remember { mutableStateOf("") }; var name by remember { mutableStateOf("") }; var email by remember { mutableStateOf("") }; var password by remember { mutableStateOf("") }; var code by remember { mutableStateOf("") }; var pendingId by remember { mutableStateOf<String?>(null) }; var message by remember { mutableStateOf("") }
    AuthShell("Create your FitTok account") {
        OutlinedTextField(username, { username = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(name, { name = it }, label = { Text("Display name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (pendingId == null) OutlinedTextField(password, { password = it }, label = { Text("Password (6+ characters)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) else OutlinedTextField(code, { code = it }, label = { Text("Email verification code") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (message.isNotBlank() || error.isNotBlank()) Text(message.ifBlank { error }, color = Color(0xFFFF765E), fontSize = 12.sp)
        Button(enabled = !loading && if (pendingId == null) username.isNotBlank() && email.isNotBlank() && password.length >= 6 else code.isNotBlank(), onClick = { scope.launch { try { if (pendingId == null) { val auth = ApiClient.service.register(RegisterRequest(username.trim(), email.trim(), password, name.trim())); if (auth.token.isNotBlank()) onRegistered(auth) else { pendingId = auth.pendingId; message = "Check your email for the verification code." } } else onRegistered(ApiClient.service.verifyEmail(mapOf("pendingId" to pendingId!!, "code" to code.trim()))) } catch (e: Exception) { message = e.message ?: "Registration failed" } } }, colors = ButtonDefaults.buttonColors(containerColor = FeatureInk), modifier = Modifier.fillMaxWidth()) { Text(if (pendingId == null) "Create account" else "Verify email") }
        TextButton(onClick = onBack) { Text("Back to sign in", color = FeatureInk) }
    }
}

@Composable
private fun ForgotPasswordScreen(error: String, onBack: () -> Unit) {
    val scope = rememberCoroutineScope(); var email by remember { mutableStateOf("") }; var code by remember { mutableStateOf("") }; var password by remember { mutableStateOf("") }; var sent by remember { mutableStateOf(false) }; var message by remember { mutableStateOf("") }
    AuthShell("Reset your password") {
        OutlinedTextField(email, { email = it }, label = { Text("Account email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (sent) { OutlinedTextField(code, { code = it }, label = { Text("Reset code") }, singleLine = true, modifier = Modifier.fillMaxWidth()); OutlinedTextField(password, { password = it }, label = { Text("New password") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
        if (message.isNotBlank() || error.isNotBlank()) Text(message.ifBlank { error }, color = FeatureMuted, fontSize = 12.sp)
        Button(enabled = email.isNotBlank(), onClick = { scope.launch { try { if (!sent) { ApiClient.service.forgotPassword(ForgotPasswordRequest(email.trim())); sent = true; message = "Check your email for the reset code." } else { ApiClient.service.resetPassword(ResetPasswordRequest(email.trim(), code.trim(), password)); message = "Password reset. You can sign in now." } } catch (e: Exception) { message = e.message ?: "Request failed" } } }, colors = ButtonDefaults.buttonColors(containerColor = FeatureInk), modifier = Modifier.fillMaxWidth()) { Text(if (sent) "Reset password" else "Send reset code") }
        TextButton(onClick = onBack) { Text("Back to sign in", color = FeatureInk) }
    }
}

@Composable private fun AuthShell(title: String, content: @Composable ColumnScope.() -> Unit) { Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) { Text("Fit", color = Color(0xFFA7D322), fontSize = 38.sp, fontWeight = FontWeight.Bold); Text("Tok", color = FeatureInk, fontSize = 38.sp, fontWeight = FontWeight.Bold); Text(title, color = FeatureMuted, modifier = Modifier.padding(bottom = 22.dp)); Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = content) } }

@Composable
fun FeedScreen(padding: PaddingValues, token: String, username: String) {
    var posts by remember { mutableStateOf(emptyList<VideoPost>()) }
    var message by remember { mutableStateOf("Loading your community…") }
    var query by remember { mutableStateOf("") }
    var deletePost by remember { mutableStateOf<VideoPost?>(null) }
    val scope = rememberCoroutineScope()
    fun loadFeed() { scope.launch { message = "Loading…"; runCatching { if (query.trim().isBlank()) ApiClient.service.feed("Bearer $token") else ApiClient.service.searchVideos(query.trim()) }.onSuccess { posts = it; message = if (it.isEmpty()) "No videos matched your search" else "" }.onFailure { message = "Could not load feed" } } }
    LaunchedEffect(Unit) { loadFeed() }
    LazyColumn(contentPadding = PaddingValues(16.dp, padding.calculateTopPadding() + 12.dp, 16.dp, padding.calculateBottomPadding() + 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Text("Community feed", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = FeatureInk); Text("Move, share and grow together.", color = FeatureMuted); Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) { OutlinedTextField(query, { query = it }, label = { Text("Search videos, workouts, people") }, singleLine = true, modifier = Modifier.weight(1f)); Button(enabled = query.trim().length >= 2, onClick = { loadFeed() }, modifier = Modifier.padding(start = 8.dp)) { Text("Search") } }; if (query.isNotBlank()) TextButton(onClick = { query = ""; loadFeed() }) { Text("Clear search") } }
        if (message.isNotBlank()) item { Text(message, color = FeatureMuted) }
        items(posts, key = { it._id }) { post -> var liked by remember(post._id) { mutableStateOf(false) }; var likes by remember(post._id) { mutableIntStateOf(post.likes.size) }; var showComments by remember(post._id) { mutableStateOf(false) }; val context = LocalContext.current; Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) { Column { if (post.videoUrl.isNotBlank()) VideoPlayer(post.videoUrl) else if (post.thumbnail.isNotBlank()) SubcomposeAsyncImage(model = post.thumbnail, contentDescription = post.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(220.dp)) else Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) { Text("▶", fontSize = 48.sp, color = FeatureInk) }; Column(Modifier.padding(14.dp)) { Text(post.title.ifBlank { "FitTok workout" }, fontWeight = FontWeight.Bold); Text("@${post.author?.username ?: "community"} · ${post.views} views", color = FeatureMuted, fontSize = 12.sp); if (post.description.isNotBlank()) Text(post.description, color = FeatureMuted, modifier = Modifier.padding(top = 6.dp)); Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { TextButton(onClick = { scope.launch { runCatching { ApiClient.service.likeVideo("Bearer $token", post._id) }; liked = !liked; likes += if (liked) 1 else -1 } }) { Text("${if (liked) "♥" else "♡"} $likes") }; TextButton(onClick = { showComments = true }) { Text("Comments") }; TextButton(onClick = {
            val link = BuildConfig.API_BASE_URL.trimEnd('/') + "/videos/${post._id}/share"
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link)
            context.startActivity(Intent.createChooser(send, "Share FitTok post"))
        }) { Text("Share") }; TextButton(onClick = { scope.launch { runCatching { ApiClient.service.reportVideo("Bearer $token", post._id, mapOf("reason" to "Inappropriate video")) }; message = "Video report submitted" } }) { Text("Report", color = Color(0xFFFF765E)) }; if (post.author?.username == username) TextButton(onClick = { deletePost = post }) { Text("Delete", color = Color(0xFFFF765E)) } } } } }; if (showComments) CommentsDialog(token, post, onDismiss = { showComments = false }) }
    }
    deletePost?.let { post -> AlertDialog(onDismissRequest = { deletePost = null }, title = { Text("Delete video?") }, text = { Text("This will permanently remove your video from FitTok.") }, confirmButton = { TextButton(onClick = { scope.launch { runCatching { ApiClient.service.deleteVideo("Bearer $token", post._id) }.onSuccess { posts = posts.filterNot { it._id == post._id }; message = "Video deleted" }.onFailure { message = "Could not delete video" }; deletePost = null } }) { Text("Delete", color = Color(0xFFFF765E)) } }, dismissButton = { TextButton(onClick = { deletePost = null }) { Text("Cancel") } }) }
}

@Composable private fun VideoPlayer(url: String) { val context = LocalContext.current; val player = remember(url) { ExoPlayer.Builder(context).build().apply { setMediaItem(MediaItem.fromUri(url)); prepare() } }; DisposableEffect(player) { onDispose { player.release() } }; AndroidView(factory = { PlayerView(it).apply { this.player = player; useController = true } }, modifier = Modifier.fillMaxWidth().height(360.dp)) }

@Composable private fun CommentsDialog(token: String, post: VideoPost, onDismiss: () -> Unit) { val scope = rememberCoroutineScope(); var comments by remember { mutableStateOf(emptyList<CommentApi>()) }; var text by remember { mutableStateOf("") }; LaunchedEffect(post._id) { comments = runCatching { ApiClient.service.comments("Bearer $token", post._id) }.getOrDefault(emptyList()) }; AlertDialog(onDismissRequest = onDismiss, title = { Text("Comments") }, text = { Column { LazyColumn(Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { items(comments, key = { it._id }) { comment -> var liked by remember(comment._id) { mutableStateOf(false) }; Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("${comment.author?.displayName ?: comment.author?.username}: ${comment.text}", fontSize = 13.sp, modifier = Modifier.weight(1f)); TextButton(onClick = { scope.launch { runCatching { ApiClient.service.likeComment("Bearer $token", comment._id) }.onSuccess { liked = it["liked"] as? Boolean ?: !liked } } }) { Text(if (liked) "♥" else "♡") }; TextButton(onClick = { scope.launch { runCatching { ApiClient.service.deleteComment("Bearer $token", comment._id) }.onSuccess { comments = comments.filterNot { it._id == comment._id } } } }) { Text("×") } } } }; OutlinedTextField(text, { text = it }, label = { Text("Add a comment") }, modifier = Modifier.fillMaxWidth()) } }, confirmButton = { TextButton(enabled = text.isNotBlank(), onClick = { val body = text.trim(); scope.launch { runCatching { ApiClient.service.addComment("Bearer $token", post._id, mapOf("text" to body)) }.onSuccess { comments = comments + it; text = "" } } }) { Text("Post") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }) }

@Composable
fun MessagesScreen(padding: PaddingValues, token: String, username: String, notificationConversation: String?, consumeNotification: () -> Unit) {
    var conversations by remember { mutableStateOf(emptyList<ConversationApi>()) }; var selected by remember { mutableStateOf<ConversationApi?>(null) }; var searchQuery by remember { mutableStateOf("") }; var searchResults by remember { mutableStateOf(emptyList<ApiUser>()) }; var status by remember { mutableStateOf("") }; val scope = rememberCoroutineScope(); val socket = remember(token) { SocketManager.connect(token) }
    LaunchedEffect(notificationConversation, token) {
        conversations = runCatching { ApiClient.service.conversations("Bearer $token") }.getOrDefault(conversations)
        if (notificationConversation != null) {
            selected = conversations.firstOrNull { it._id == notificationConversation }
            consumeNotification()
        }
    }
    DisposableEffect(socket) { val listener = io.socket.emitter.Emitter.Listener { scope.launch { conversations = runCatching { ApiClient.service.conversations("Bearer $token") }.getOrDefault(conversations) } }; socket.on("new_message", listener); onDispose { socket.off("new_message", listener) } }
    if (selected != null) { ChatScreen(padding, token, username, selected!!, onBack = { selected = null }) ; return }
    LazyColumn(contentPadding = PaddingValues(16.dp, padding.calculateTopPadding() + 12.dp, 16.dp, padding.calculateBottomPadding() + 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { item { Text("Messages${conversations.sumOf { it.unread }.takeIf { it > 0 }?.let { " ($it unread)" } ?: ""}", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = FeatureInk); Text("Send messages, GIFs, emojis, and voice notes", color = FeatureMuted); Row(verticalAlignment = Alignment.CenterVertically) { OutlinedTextField(searchQuery, { searchQuery = it }, label = { Text("Search people") }, modifier = Modifier.weight(1f), singleLine = true); Button(enabled = searchQuery.trim().length >= 2, onClick = { scope.launch { searchResults = runCatching { ApiClient.service.searchUsers(searchQuery.trim()) }.getOrDefault(emptyList()) } }) { Text("Search") } }; if (searchResults.isNotEmpty()) { Text("People", fontWeight = FontWeight.Bold, color = FeatureInk); searchResults.forEach { person -> OutlinedButton(onClick = { scope.launch { runCatching { ApiClient.service.createConversation("Bearer $token", mapOf("userId" to person._id)) }.onSuccess { convo -> conversations = (conversations + convo).distinctBy { item -> item._id }; selected = convo }.onFailure { error -> status = readableApiFailure("Could not start chat", error) } } }, modifier = Modifier.fillMaxWidth()) { Text(person.displayName.ifBlank { "@${person.username}" }) } } }; if (status.isNotBlank()) Text(status, color = FeatureMuted, fontSize = 12.sp) }; if (conversations.isEmpty()) item { Text("No conversations yet. Search for a person above to start chatting.", color = FeatureMuted) }; items(conversations) { convo -> val other = convo.participants.firstOrNull { it.username != username }; Card(onClick = { selected = convo }, colors = CardDefaults.cardColors(containerColor = FeatureMint), modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Text((other?.displayName ?: other?.username ?: "?").take(1).uppercase(), fontSize = 24.sp, fontWeight = FontWeight.Bold); Column(Modifier.padding(start = 12.dp).weight(1f)) { Text(other?.displayName ?: other?.username ?: "Conversation", fontWeight = FontWeight.Bold); Text(convo.lastMessage?.text ?: "Start a conversation", color = FeatureMuted, maxLines = 1) }; if (convo.unread > 0) Text(convo.unread.toString(), color = FeatureInk, fontWeight = FontWeight.Bold) } } } }
}

@Composable private fun ChatScreen(padding: PaddingValues, token: String, username: String, convo: ConversationApi, onBack: () -> Unit) {
    val context = LocalContext.current; val scope = rememberCoroutineScope(); val other = convo.participants.firstOrNull { it.username != username }; val socket = remember(token) { SocketManager.connect(token) }; var messages by remember { mutableStateOf(emptyList<MessageApi>()) }; var text by remember { mutableStateOf("") }; var sendingText by remember { mutableStateOf(false) }; var lastAttempt by remember { mutableStateOf<Pair<String, String>?>(null) }; var showGifs by remember { mutableStateOf(false) }; var recorder by remember { mutableStateOf<MediaRecorder?>(null) }; var recordingFile by remember { mutableStateOf<File?>(null) }; var status by remember { mutableStateOf("") }; var deleteMessage by remember { mutableStateOf<MessageApi?>(null) }
    fun startRecording() { val file = File.createTempFile("fittok-voice-", ".m4a", context.cacheDir); recordingFile = file; recorder = MediaRecorder(context).apply { setAudioSource(MediaRecorder.AudioSource.MIC); setOutputFormat(MediaRecorder.OutputFormat.MPEG_4); setAudioEncoder(MediaRecorder.AudioEncoder.AAC); setOutputFile(file.absolutePath); prepare(); start() } }
    val audioPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) startRecording() }
    LaunchedEffect(convo._id) { socket.emit("join_conversation", JSONObject().put("conversationId", convo._id)); messages = runCatching { ApiClient.service.messages("Bearer $token", convo._id) }.getOrDefault(emptyList()) }
    DisposableEffect(socket, convo._id) { val incoming = io.socket.emitter.Emitter.Listener { scope.launch { messages = runCatching { ApiClient.service.messages("Bearer $token", convo._id) }.getOrDefault(messages) } }; socket.on("new_message", incoming); onDispose { socket.off("new_message", incoming) } }
    DisposableEffect(socket, convo._id) { val deleted = io.socket.emitter.Emitter.Listener { args -> val data = args.firstOrNull() as? JSONObject; if (data?.optString("conversationId") == convo._id) messages = messages.filterNot { it._id == data.optString("messageId") } }; socket.on("message_deleted", deleted); onDispose { socket.off("message_deleted", deleted) } }
    Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) { Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 10.dp)) { TextButton(onClick = onBack) { Text("Back") }; Text(other?.displayName ?: other?.username ?: "Chat", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)) }; LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) { items(messages, key = { it._id.ifBlank { "local-${it.createdAt}-${it.text}" } }) { msg -> val mine = msg.sender?.username == username || msg.sender?.displayName == username; Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) { Card(colors = CardDefaults.cardColors(containerColor = if (mine) FeatureLime else FeatureMint), modifier = Modifier.widthIn(max = 300.dp)) { if (msg.type == "gif" && msg.mediaUrl.isNotBlank()) SubcomposeAsyncImage(model = msg.mediaUrl, contentDescription = "GIF", modifier = Modifier.fillMaxWidth().height(160.dp)) else if (msg.type == "voice" && msg.mediaUrl.isNotBlank()) TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(msg.mediaUrl))) }) { Text("🎤 Play voice message") } else Text(msg.text, Modifier.padding(12.dp)); if (mine && msg._id.isNotBlank()) TextButton(onClick = { deleteMessage = msg }) { Text("Delete", color = Color(0xFFFF765E), fontSize = 11.sp) } } } } }; Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { OutlinedTextField(text, { text = it }, label = { Text("Message") }, modifier = Modifier.weight(1f)); TextButton(onClick = { showGifs = true }) { Text("GIF") }; TextButton(onClick = { if (recorder == null) { if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startRecording() else audioPermission.launch(Manifest.permission.RECORD_AUDIO) } else { val active = recorder; recorder = null; runCatching { active?.stop(); active?.release() }; val file = recordingFile; if (file != null) scope.launch { runCatching { val audio = MultipartBody.Part.createFormData("audio", file.name, file.asRequestBody("audio/mp4".toMediaType())); val url = ApiClient.service.uploadMessageAudio("Bearer $token", audio)["url"] ?: ""; SocketManager.emit("send_message", JSONObject().put("conversationId", convo._id).put("type", "voice").put("mediaUrl", url)); messages = messages + MessageApi(type = "voice", mediaUrl = url, sender = ApiUser(username = username)) }.onFailure { status = "Voice message failed" } } } }) { Text(if (recorder == null) "Voice" else "Stop") }; Button(enabled = !sendingText && text.isNotBlank() && text.trim().length <= 1000, onClick = {
        val draft = text
        val body = draft.trim()
        val id = lastAttempt?.takeIf { it.first == body }?.second ?: java.util.UUID.randomUUID().toString()
        lastAttempt = body to id
        sendingText = true
        scope.launch {
            try {
                val sent = ApiClient.service.sendMessage("Bearer $token", convo._id,
                    mapOf("text" to body, "clientMessageId" to id))
                messages = (messages + sent).distinctBy { it._id }
                if (text == draft) text = ""
                lastAttempt = null
                status = ""
            } catch (_: Exception) { status = "Could not send. Tap Send to retry." }
            finally { sendingText = false }
        }
    }) { Text("Send") } }; if (status.isNotBlank()) Text(status, color = FeatureMuted, fontSize = 12.sp) }
    if (deleteMessage != null) { val msg = deleteMessage!!; AlertDialog(onDismissRequest = { deleteMessage = null }, title = { Text("Delete message?") }, text = { Text("This removes the message for everyone in this conversation.") }, confirmButton = { TextButton(onClick = { scope.launch { runCatching { ApiClient.service.deleteMessage("Bearer $token", convo._id, msg._id) }.onSuccess { messages = messages.filterNot { it._id == msg._id }; status = "Message deleted" }.onFailure { status = "Could not delete message" }; deleteMessage = null } }) { Text("Delete", color = Color(0xFFFF765E)) } }, dismissButton = { TextButton(onClick = { deleteMessage = null }) { Text("Cancel") } }) }
    if (showGifs) GifDialog(token, onDismiss = { showGifs = false }, onPick = { url -> SocketManager.emit("send_message", JSONObject().put("conversationId", convo._id).put("type", "gif").put("mediaUrl", url)); messages = messages + MessageApi(type = "gif", mediaUrl = url, sender = ApiUser(username = username)); showGifs = false })
}

    @Composable private fun GifDialog(token: String, onDismiss: () -> Unit, onPick: (String) -> Unit) { val scope = rememberCoroutineScope(); var query by remember { mutableStateOf("fitness") }; var gifs by remember { mutableStateOf(emptyList<GifApi>()) }; LaunchedEffect(Unit) { gifs = runCatching { ApiClient.service.gifs("Bearer $token").gifs }.getOrDefault(emptyList()) }; AlertDialog(onDismissRequest = onDismiss, title = { Text("Send a GIF") }, text = { Column { Row(verticalAlignment = Alignment.CenterVertically) { OutlinedTextField(query, { query = it }, label = { Text("Search") }, modifier = Modifier.weight(1f)); TextButton(onClick = { scope.launch { gifs = runCatching { ApiClient.service.gifs("Bearer $token", query).gifs }.getOrDefault(emptyList()) } }) { Text("Go") } }; LazyColumn(Modifier.heightIn(max = 300.dp)) { items(gifs) { gif -> TextButton(onClick = { onPick(gif.url) }, modifier = Modifier.fillMaxWidth()) { SubcomposeAsyncImage(model = gif.url, contentDescription = gif.title, modifier = Modifier.fillMaxWidth().height(100.dp)) } } } } }, confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }) }

@Composable
fun EgymScreen(padding: PaddingValues, token: String) {
    var showCardio by remember { mutableStateOf(false) }
    if (showCardio) {
        CardioScreen(padding, token) { showCardio = false }
        return
    }
    var showPose by remember { mutableStateOf(false) }; if (showPose) { EgymPoseSessionScreen(padding, token, onBack = { showPose = false }); return }
    Column(Modifier.fillMaxSize().padding(padding).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) { Text("eGYM", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = FeatureInk); Text("Stand in front of your camera and let FitTok track your exercise with pose estimation. Recording a video is optional.", color = FeatureMuted); Card(colors = CardDefaults.cardColors(containerColor = FeatureMint), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text("Camera-first training", fontWeight = FontWeight.Bold, fontSize = 20.sp); Text("Choose an exercise, start the session, and save only after pose tracking has detected reps.", color = FeatureMuted); Button(onClick = { showPose = true }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD5F45B)), modifier = Modifier.fillMaxWidth()) { Text("🎥 Start eGYM camera session", color = FeatureInk) } } }; OutlinedButton(onClick = { showCardio = true }) { Text("Cardio") }; Text("Available pose exercises", fontWeight = FontWeight.Bold, color = FeatureInk); listOf("Squats", "Lunges", "Shoulder press").forEach { exercise -> Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.FitnessCenter, null, tint = FeatureInk); Text(exercise, Modifier.padding(start = 10.dp), fontWeight = FontWeight.Bold) } } } }
}

@Composable
fun ProfileDetailsScreen(padding: PaddingValues, token: String, username: String, onUpdated: (ApiUser) -> Unit, onLogout: () -> Unit) {
    val context = LocalContext.current; val scope = rememberCoroutineScope(); var name by remember { mutableStateOf(username) }; var handle by remember { mutableStateOf("") }; var bio by remember { mutableStateOf("") }; var avatar by remember { mutableStateOf("") }; var cover by remember { mutableStateOf("") }; var userId by remember { mutableStateOf("") }; var followers by remember { mutableIntStateOf(0) }; var following by remember { mutableIntStateOf(0) }; var showSettings by remember { mutableStateOf(false) }; var showQr by remember { mutableStateOf(false) }; var showConnections by remember { mutableStateOf(false) }; var selectedConnection by remember { mutableStateOf<ApiUser?>(null) }; var showDelete by remember { mutableStateOf(false) }; var status by remember { mutableStateOf("") }
    fun upload(uri: Uri, type: String) { scope.launch { try { val file = copyUri(context, uri); val part = MultipartBody.Part.createFormData(type, file.name, file.asRequestBody("image/*".toMediaType())); val result = if (type == "avatar") ApiClient.service.uploadAvatar("Bearer $token", part) else ApiClient.service.uploadCover("Bearer $token", part); result["user"]?.let { onUpdated(it); if (type == "avatar") avatar = it.avatar else cover = it.coverPhoto }; status = "Profile updated" } catch (e: Exception) { status = "Upload failed" } } }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { it?.let { uri -> upload(uri, "avatar") } }; val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { it?.let { uri -> upload(uri, "cover") } }
    LaunchedEffect(Unit) { runCatching { ApiClient.service.me("Bearer $token") }.onSuccess { response -> response.user?.let { name = it.displayName; handle = it.username; bio = it.bio; avatar = it.avatar; cover = it.coverPhoto; userId = it._id; scope.launch { runCatching { ApiClient.service.connections(it._id) }.onSuccess { links -> followers = links.followers.size; following = links.following.size } } } } }
    LazyColumn(contentPadding = PaddingValues(16.dp, padding.calculateTopPadding() + 12.dp, 16.dp, padding.calculateBottomPadding() + 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { item { Text("Profile", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = FeatureInk); TextButton(onClick = { showConnections = true }) { Text("$followers followers · $following following") }; if (cover.isNotBlank()) SubcomposeAsyncImage(model = cover, contentDescription = "Cover photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(150.dp)); OutlinedButton(onClick = { coverPicker.launch("image/*") }) { Text("Choose cover photo") } }; item { if (avatar.isNotBlank()) SubcomposeAsyncImage(model = avatar, contentDescription = "Profile photo", modifier = Modifier.size(90.dp)); OutlinedButton(onClick = { avatarPicker.launch("image/*") }) { Text("Choose profile photo") } }; item { OutlinedTextField(name, { name = it }, label = { Text("Display name") }, modifier = Modifier.fillMaxWidth()); OutlinedTextField(bio, { bio = it }, label = { Text("Bio") }, minLines = 3, modifier = Modifier.fillMaxWidth()); Button(onClick = { scope.launch { try { val user = ApiClient.service.updateProfile("Bearer $token", ProfileUpdateRequest(name, bio))["user"]; if (user != null) onUpdated(user); status = "Profile saved" } catch (e: Exception) { status = "Could not save profile" } } }, colors = ButtonDefaults.buttonColors(containerColor = FeatureInk), modifier = Modifier.fillMaxWidth()) { Text("Save profile") }; OutlinedButton(onClick = { showSettings = true }, modifier = Modifier.fillMaxWidth()) { Text("Account settings") }; OutlinedButton(onClick = { showQr = true }, modifier = Modifier.fillMaxWidth()) { Text("Show profile QR") }; TextButton(onClick = onLogout) { Text("Sign out", color = Color(0xFFFF765E)) }; TextButton(onClick = { showDelete = true }) { Text("Delete account", color = Color(0xFFFF765E)) }; if (status.isNotBlank()) Text(status, color = FeatureMuted) } }
    if (showSettings) AccountSettingsDialog(token, handle, onDismiss = { showSettings = false }, onUpdated = { updated -> onUpdated(updated); handle = updated.username; name = updated.displayName.ifBlank { updated.username } })
    if (showQr) ProfileQrDialog(username, onDismiss = { showQr = false })
    if (showConnections && userId.isNotBlank()) ConnectionsDialog(userId, onDismiss = { showConnections = false }, onPersonClick = { showConnections = false; selectedConnection = it })
    selectedConnection?.let { person -> PublicProfileDialog(token, person, onDismiss = { selectedConnection = null }, onReport = { scope.launch { runCatching { ApiClient.service.reportUser("Bearer $token", person._id, mapOf("reason" to "Inappropriate profile")) }; selectedConnection = null; status = "Profile report submitted" } }) }
    if (showDelete) AlertDialog(onDismissRequest = { showDelete = false }, title = { Text("Delete account?") }, text = { Text("This permanently removes your FitTok account and cannot be undone.") }, confirmButton = { TextButton(onClick = { scope.launch { runCatching { ApiClient.service.deleteAccount("Bearer $token") }.onSuccess { showDelete = false; onLogout() }.onFailure { status = "Could not delete account" } } }) { Text("Delete", color = Color(0xFFFF765E)) } }, dismissButton = { TextButton(onClick = { showDelete = false }) { Text("Cancel") } })
}

@Composable private fun ConnectionsDialog(userId: String, onDismiss: () -> Unit, onPersonClick: (ApiUser) -> Unit) { var connections by remember(userId) { mutableStateOf<ConnectionsResponse?>(null) }; var tab by remember { mutableStateOf("followers") }; LaunchedEffect(userId) { connections = runCatching { ApiClient.service.connections(userId) }.getOrNull() }; val people = if (tab == "followers") connections?.followers.orEmpty() else connections?.following.orEmpty(); AlertDialog(onDismissRequest = onDismiss, title = { Text("Connections") }, text = { Column { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { TextButton(onClick = { tab = "followers" }) { Text("Followers") }; TextButton(onClick = { tab = "following" }) { Text("Following") } }; LazyColumn(Modifier.heightIn(max = 320.dp)) { items(people) { person -> TextButton(onClick = { onPersonClick(person) }, modifier = Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Column(horizontalAlignment = Alignment.Start) { Text(person.displayName.ifBlank { person.username }, fontWeight = FontWeight.Bold); Text("@${person.username}", color = FeatureMuted, fontSize = 12.sp) }; Text("View profile", color = FeatureInk) } } } } } }, confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }) }

@Composable private fun ProfileQrDialog(username: String, onDismiss: () -> Unit) { val context = LocalContext.current; val value = "FitTok profile @$username"; val bitmap = remember(value) { val matrix = MultiFormatWriter().encode(value, BarcodeFormat.QR_CODE, 600, 600); Bitmap.createBitmap(600, 600, Bitmap.Config.RGB_565).also { image -> for (x in 0 until 600) for (y in 0 until 600) image.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE) } }; AlertDialog(onDismissRequest = onDismiss, title = { Text("FitTok profile QR") }, text = { Column(horizontalAlignment = Alignment.CenterHorizontally) { Image(bitmap.asImageBitmap(), contentDescription = "Profile QR", modifier = Modifier.size(240.dp)); Text("@$username", fontWeight = FontWeight.Bold) } }, confirmButton = { TextButton(onClick = { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "FitTok profile @$username") }, "Share profile")); onDismiss() }) { Text("Share") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }) }

@Composable private fun AccountSettingsDialog(token: String, currentName: String, onDismiss: () -> Unit, onUpdated: (ApiUser) -> Unit) { val scope = rememberCoroutineScope(); var username by remember { mutableStateOf(currentName) }; var currentPassword by remember { mutableStateOf("") }; var newPassword by remember { mutableStateOf("") }; var email by remember { mutableStateOf("") }; var code by remember { mutableStateOf("") }; var emailSent by remember { mutableStateOf(false) }; var status by remember { mutableStateOf("") }; AlertDialog(onDismissRequest = onDismiss, title = { Text("Account settings") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedTextField(username, { username = it }, label = { Text("Username") }, singleLine = true); OutlinedTextField(currentPassword, { currentPassword = it }, label = { Text("Current password") }, singleLine = true); Button(enabled = username != currentName && currentPassword.isNotBlank(), onClick = { scope.launch { runCatching { ApiClient.service.changeUsername("Bearer $token", ChangeUsernameRequest(username, currentPassword)) }.onSuccess { response -> response.user?.let(onUpdated); status = response.message.ifBlank { "Username updated" } }.onFailure { status = "Username change failed" } } }) { Text("Change username") }; OutlinedTextField(newPassword, { newPassword = it }, label = { Text("New password") }, singleLine = true); Button(enabled = currentPassword.isNotBlank() && newPassword.length >= 6, onClick = { scope.launch { runCatching { ApiClient.service.changePassword("Bearer $token", ChangePasswordRequest(currentPassword, newPassword)) }.onSuccess { status = "Password changed" }.onFailure { status = "Password change failed" } } }) { Text("Change password") }; OutlinedTextField(email, { email = it }, label = { Text("New email") }, singleLine = true); if (emailSent) OutlinedTextField(code, { code = it }, label = { Text("Email code") }, singleLine = true); Button(onClick = { scope.launch { if (!emailSent) runCatching { ApiClient.service.requestEmailChange("Bearer $token", mapOf("newEmail" to email)) }.onSuccess { emailSent = true; status = "Check your new email" }.onFailure { status = "Could not send code" } else runCatching { ApiClient.service.confirmEmailChange("Bearer $token", mapOf("code" to code)) }.onSuccess { status = "Email updated" }.onFailure { status = "Email confirmation failed" } } }) { Text(if (emailSent) "Confirm email" else "Change email") }; if (status.isNotBlank()) Text(status, color = FeatureMuted, fontSize = 12.sp) } }, confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }) }

internal fun copyUri(context: Context, uri: Uri): File { val file = File.createTempFile("fittok-upload-", ".jpg", context.cacheDir); context.contentResolver.openInputStream(uri)!!.use { input -> file.outputStream().use { output -> input.copyTo(output) } }; return file }

@Composable
fun CreatePostScreen(padding: PaddingValues, token: String, username: String) {
    var slideshow by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(padding)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { TextButton(onClick = { slideshow = false }) { Text("Video", color = if (!slideshow) FeatureInk else FeatureMuted) }; TextButton(onClick = { slideshow = true }) { Text("Photo slideshow", color = if (slideshow) FeatureInk else FeatureMuted) } }
        if (slideshow) SlideshowPostScreen(token) else VideoEditorScreen(PaddingValues(0.dp), token, username)
    }
}

@Composable private fun SlideshowPostScreen(token: String) {
    val context = LocalContext.current; val scope = rememberCoroutineScope(); var photos by remember { mutableStateOf(emptyList<Uri>()) }; var title by remember { mutableStateOf("") }; var status by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { photos = it.take(10) }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Text("Create a slideshow", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = FeatureInk); Text("Choose 2–10 photos.", color = FeatureMuted); Button(onClick = { picker.launch("image/*") }, colors = ButtonDefaults.buttonColors(containerColor = FeatureInk), modifier = Modifier.fillMaxWidth()) { Text("Choose photos (${photos.size})") }; OutlinedTextField(title, { title = it }, label = { Text("Post title") }, modifier = Modifier.fillMaxWidth()); Button(enabled = photos.size >= 2 && title.isNotBlank(), onClick = { scope.launch { try { val parts = photos.mapIndexed { index, uri -> val file = copyUri(context, uri); MultipartBody.Part.createFormData("photos", "photo-$index.jpg", file.asRequestBody("image/jpeg".toMediaType())) }; val fields = mapOf("title" to title.toRequestBody("text/plain".toMediaType()), "category" to "General".toRequestBody("text/plain".toMediaType()), "visibility" to "public".toRequestBody("text/plain".toMediaType())); ApiClient.service.uploadSlideshow("Bearer $token", fields, parts); status = "Slideshow uploaded" } catch (e: Exception) { status = "Upload failed" } } }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF765E)), modifier = Modifier.fillMaxWidth()) { Text("Upload slideshow") }; if (status.isNotBlank()) Text(status, color = FeatureMuted) }
}

@Composable
fun FoodSearchDialog(token: String, onDismiss: () -> Unit, onChoose: (String, FoodRequest) -> Unit) {
    val scope = rememberCoroutineScope(); var query by remember { mutableStateOf("") }; var foods by remember { mutableStateOf(emptyList<ApiFoodEntry>()) }; var meal by remember { mutableStateOf("snacks") }; var message by remember { mutableStateOf("") }
    var catalogue by remember { mutableStateOf("all") }
    var searching by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Search food databases") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("all" to "All", "restaurant" to "AU menus", "retail" to "AU retail").forEach { (kind, label) ->
            FilterChip(selected = catalogue == kind, enabled = !searching, onClick = {
                catalogue = kind; foods = emptyList(); message = ""
            }, label = { Text(label) })
        }
    }
    OutlinedTextField(query, { query = it }, label = { Text("Food name") }, singleLine = true, modifier = Modifier.fillMaxWidth()); Button(enabled = !searching && query.trim().length >= 2, onClick = {
        searching = true; message = ""
        scope.launch {
            try {
                val api = ApiClient.service
                val result = if (catalogue == "all") api.searchFood("Bearer $token", query.trim())
                    else api.searchAustralianFood("Bearer $token", query.trim(), catalogue)
                foods = result.foods
                if (foods.isEmpty()) message = "No matching foods."
            } catch (_: Exception) { message = "Search failed. Try again." }
            finally { searching = false }
        }
    }) { Text("Search") }; if (message.isNotBlank()) Text(message, color = FeatureMuted); LazyColumn(Modifier.heightIn(max = 260.dp)) { items(foods) { food -> TextButton(onClick = { onChoose(meal, FoodRequest(name = food.name, brand = food.brand, imageUrl = food.imageUrl, source = "search", calories = food.calories, protein = food.protein, carbs = food.carbs, fat = food.fat, fiber = food.fiber, sugar = food.sugar, sodium = food.sodium, servingSize = food.servingSize, servingUnit = food.servingUnit)) }, modifier = Modifier.fillMaxWidth()) { if (food.imageUrl.isNotBlank()) SubcomposeAsyncImage(
        model = food.imageUrl, contentDescription = null, contentScale = ContentScale.Crop,
        modifier = Modifier.padding(end = 8.dp).size(44.dp))
        Column(Modifier.weight(1f)) { Text(food.name, fontWeight = FontWeight.Bold); Text("${food.calories.toInt()} kcal · ${food.brand}", color = FeatureMuted, fontSize = 12.sp) } } } } } }, confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } })
}
