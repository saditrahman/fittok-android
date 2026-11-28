package app.fittok.mobile

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File

private val FeatureInk = Color(0xFF17231F)
private val FeatureMuted = Color(0xFF718079)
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
fun FeedScreen(padding: PaddingValues, token: String) {
    var posts by remember { mutableStateOf(emptyList<VideoPost>()) }; var message by remember { mutableStateOf("Loading your community…") }; val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { try { posts = ApiClient.service.feed("Bearer $token"); message = "" } catch (e: Exception) { message = "Could not load feed" } }
    LazyColumn(contentPadding = PaddingValues(16.dp, padding.calculateTopPadding() + 12.dp, 16.dp, padding.calculateBottomPadding() + 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) { item { Text("Community feed", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = FeatureInk); Text("Move, share and grow together.", color = FeatureMuted) }; if (message.isNotBlank()) item { Text(message, color = FeatureMuted) }; items(posts) { post -> var liked by remember(post._id) { mutableStateOf(false) }; var likes by remember(post._id) { mutableIntStateOf(post.likes.size) }; var showComments by remember(post._id) { mutableStateOf(false) }; val context = LocalContext.current; Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) { Column { if (post.thumbnail.isNotBlank()) SubcomposeAsyncImage(model = post.thumbnail, contentDescription = post.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(220.dp)) else Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) { Text("▶", fontSize = 48.sp, color = FeatureInk) }; Column(Modifier.padding(14.dp)) { Text(post.title.ifBlank { "FitTok workout" }, fontWeight = FontWeight.Bold); Text("@${post.author?.username ?: "community"} · ${post.views} views", color = FeatureMuted, fontSize = 12.sp); if (post.description.isNotBlank()) Text(post.description, color = FeatureMuted, modifier = Modifier.padding(top = 6.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { TextButton(onClick = { scope.launch { runCatching { ApiClient.service.likeVideo("Bearer $token", post._id) }; liked = !liked; likes += if (liked) 1 else -1 } }) { Text("${if (liked) "♥" else "♡"} $likes") }; TextButton(onClick = { showComments = true }) { Text("Comments") }; if (post.videoUrl.isNotBlank()) TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(post.videoUrl))) }) { Text("Watch") } } } } }; if (showComments) CommentsDialog(token, post, onDismiss = { showComments = false }) } }
}

@Composable private fun CommentsDialog(token: String, post: VideoPost, onDismiss: () -> Unit) { val scope = rememberCoroutineScope(); var comments by remember { mutableStateOf(emptyList<CommentApi>()) }; var text by remember { mutableStateOf("") }; LaunchedEffect(post._id) { comments = runCatching { ApiClient.service.comments("Bearer $token", post._id) }.getOrDefault(emptyList()) }; AlertDialog(onDismissRequest = onDismiss, title = { Text("Comments") }, text = { Column { LazyColumn(Modifier.heightIn(max = 240.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { items(comments) { comment -> Text("${comment.author?.displayName ?: comment.author?.username}: ${comment.text}", fontSize = 13.sp) } }; OutlinedTextField(text, { text = it }, label = { Text("Add a comment") }, modifier = Modifier.fillMaxWidth()) } }, confirmButton = { TextButton(enabled = text.isNotBlank(), onClick = { val body = text.trim(); scope.launch { runCatching { ApiClient.service.addComment("Bearer $token", post._id, mapOf("text" to body)) }.onSuccess { comments = comments + it; text = "" } } }) { Text("Post") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }) }

@Composable
fun MessagesScreen(padding: PaddingValues, token: String, username: String) {
    var conversations by remember { mutableStateOf(emptyList<ConversationApi>()) }; var selected by remember { mutableStateOf<ConversationApi?>(null) }; var userId by remember { mutableStateOf("") }; var status by remember { mutableStateOf("") }; val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { conversations = runCatching { ApiClient.service.conversations("Bearer $token") }.getOrDefault(emptyList()) }
    if (selected != null) { ChatScreen(padding, token, username, selected!!, onBack = { selected = null }) ; return }
    LazyColumn(contentPadding = PaddingValues(16.dp, padding.calculateTopPadding() + 12.dp, 16.dp, padding.calculateBottomPadding() + 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { item { Text("Messages", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = FeatureInk); Row(verticalAlignment = Alignment.CenterVertically) { OutlinedTextField(userId, { userId = it }, label = { Text("Partner user ID") }, modifier = Modifier.weight(1f), singleLine = true); Button(enabled = userId.isNotBlank(), onClick = { scope.launch { runCatching { ApiClient.service.createConversation("Bearer $token", mapOf("userId" to userId.trim())) }.onSuccess { convo -> conversations = (conversations + convo).distinctBy { item -> item._id }; selected = convo }.onFailure { status = "Could not start chat" } } }) { Text("Start") } }; if (status.isNotBlank()) Text(status, color = FeatureMuted, fontSize = 12.sp) }; if (conversations.isEmpty()) item { Text("No conversations yet. Add a partner user ID above.", color = FeatureMuted) }; items(conversations) { convo -> val other = convo.participants.firstOrNull { it.username != username }; Card(onClick = { selected = convo }, colors = CardDefaults.cardColors(containerColor = FeatureMint), modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Text((other?.displayName ?: other?.username ?: "?").take(1).uppercase(), fontSize = 24.sp, fontWeight = FontWeight.Bold); Column(Modifier.padding(start = 12.dp).weight(1f)) { Text(other?.displayName ?: other?.username ?: "Conversation", fontWeight = FontWeight.Bold); Text(convo.lastMessage?.text ?: "Start a conversation", color = FeatureMuted, maxLines = 1) }; if (convo.unread > 0) Text(convo.unread.toString(), color = FeatureInk, fontWeight = FontWeight.Bold) } } } }
}

@Composable private fun ChatScreen(padding: PaddingValues, token: String, username: String, convo: ConversationApi, onBack: () -> Unit) {
    val scope = rememberCoroutineScope(); val other = convo.participants.firstOrNull { it.username != username }; var messages by remember { mutableStateOf(emptyList<MessageApi>()) }; var text by remember { mutableStateOf("") }; var status by remember { mutableStateOf("") }
    LaunchedEffect(convo._id) { messages = runCatching { ApiClient.service.messages("Bearer $token", convo._id) }.getOrDefault(emptyList()) }
    Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) { Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 10.dp)) { TextButton(onClick = onBack) { Text("Back") }; Text(other?.displayName ?: other?.username ?: "Chat", fontSize = 20.sp, fontWeight = FontWeight.Bold) }; LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) { items(messages) { msg -> Card(colors = CardDefaults.cardColors(containerColor = if (msg.sender?.username == username) FeatureLime else FeatureMint), modifier = Modifier.fillMaxWidth()) { Text(msg.text, Modifier.padding(12.dp)) } } }; Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { OutlinedTextField(text, { text = it }, label = { Text("Message") }, modifier = Modifier.weight(1f)); Button(enabled = text.isNotBlank(), onClick = { val body = text.trim(); scope.launch { try { val sent = ApiClient.service.sendMessage("Bearer $token", convo._id, mapOf("text" to body)); messages = messages + sent; text = "" } catch (e: Exception) { status = "Could not send" } } }) { Text("Send") } }; Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { OutlinedButton(onClick = { SocketManager.emit("jog_invite", JSONObject().put("targetUserId", other?._id).put("conversationId", convo._id)); status = "Jog invite sent" }) { Text("Invite jog") }; OutlinedButton(onClick = { SocketManager.emit("workout_invite", JSONObject().put("targetUserId", other?._id).put("conversationId", convo._id).put("activity", "strength").put("sets", 3).put("reps", 10)); status = "Workout invite sent" }) { Text("Invite workout") } }; if (status.isNotBlank()) Text(status, color = FeatureMuted, fontSize = 12.sp) }
}

@Composable
fun EgymScreen(padding: PaddingValues, token: String) {
    val scope = rememberCoroutineScope(); var exercise by remember { mutableStateOf("Squats") }; var reps by remember { mutableStateOf("10") }; var rows by remember { mutableStateOf(listOf<EgymExercise>()) }; var status by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(padding).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Text("eGYM", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = FeatureInk); Text("Build a rep-based strength session.", color = FeatureMuted); OutlinedTextField(exercise, { exercise = it }, label = { Text("Exercise") }, modifier = Modifier.fillMaxWidth()); OutlinedTextField(reps, { reps = it.filter(Char::isDigit) }, label = { Text("Reps") }, modifier = Modifier.fillMaxWidth()); Button(onClick = { if (exercise.isNotBlank()) rows = rows + EgymExercise(exercise.trim(), reps.toIntOrNull() ?: 0) }, colors = ButtonDefaults.buttonColors(containerColor = FeatureInk), modifier = Modifier.fillMaxWidth()) { Text("Add exercise") }; rows.forEach { row -> Card(colors = CardDefaults.cardColors(containerColor = FeatureMint), modifier = Modifier.fillMaxWidth()) { Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(row.exercise); Text("${row.reps} reps", fontWeight = FontWeight.Bold) } } }; Button(enabled = rows.isNotEmpty(), onClick = { scope.launch { try { ApiClient.service.saveEgym("Bearer $token", EgymSessionRequest(rows, rows.sumOf { it.reps }, rows.size, 0)); status = "eGYM session saved"; rows = emptyList() } catch (e: Exception) { status = "Could not save session" } } }, colors = ButtonDefaults.buttonColors(containerColor = FeatureInk), modifier = Modifier.fillMaxWidth()) { Text("Save eGYM session") }; if (status.isNotBlank()) Text(status, color = FeatureMuted) }
}

@Composable
fun ProfileDetailsScreen(padding: PaddingValues, token: String, username: String, onUpdated: (ApiUser) -> Unit, onLogout: () -> Unit) {
    val context = LocalContext.current; val scope = rememberCoroutineScope(); var name by remember { mutableStateOf(username) }; var bio by remember { mutableStateOf("") }; var avatar by remember { mutableStateOf("") }; var cover by remember { mutableStateOf("") }; var userId by remember { mutableStateOf("") }; var followers by remember { mutableIntStateOf(0) }; var following by remember { mutableIntStateOf(0) }; var showSettings by remember { mutableStateOf(false) }; var status by remember { mutableStateOf("") }
    fun upload(uri: Uri, type: String) { scope.launch { try { val file = copyUri(context, uri); val part = MultipartBody.Part.createFormData(type, file.name, file.asRequestBody("image/*".toMediaType())); val result = if (type == "avatar") ApiClient.service.uploadAvatar("Bearer $token", part) else ApiClient.service.uploadCover("Bearer $token", part); result["user"]?.let { onUpdated(it); if (type == "avatar") avatar = it.avatar else cover = it.coverPhoto }; status = "Profile updated" } catch (e: Exception) { status = "Upload failed" } } }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { it?.let { uri -> upload(uri, "avatar") } }; val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { it?.let { uri -> upload(uri, "cover") } }
    LaunchedEffect(Unit) { runCatching { ApiClient.service.me("Bearer $token") }.onSuccess { response -> response.user?.let { name = it.displayName; bio = it.bio; avatar = it.avatar; cover = it.coverPhoto; userId = it._id; scope.launch { runCatching { ApiClient.service.connections(it._id) }.onSuccess { links -> followers = links.followers.size; following = links.following.size } } } } }
    LazyColumn(contentPadding = PaddingValues(16.dp, padding.calculateTopPadding() + 12.dp, 16.dp, padding.calculateBottomPadding() + 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { item { Text("Profile", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = FeatureInk); Text("$followers followers · $following following", color = FeatureMuted); if (cover.isNotBlank()) SubcomposeAsyncImage(model = cover, contentDescription = "Cover photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(150.dp)); OutlinedButton(onClick = { coverPicker.launch("image/*") }) { Text("Choose cover photo") } }; item { if (avatar.isNotBlank()) SubcomposeAsyncImage(model = avatar, contentDescription = "Profile photo", modifier = Modifier.size(90.dp)); OutlinedButton(onClick = { avatarPicker.launch("image/*") }) { Text("Choose profile photo") } }; item { OutlinedTextField(name, { name = it }, label = { Text("Display name") }, modifier = Modifier.fillMaxWidth()); OutlinedTextField(bio, { bio = it }, label = { Text("Bio") }, minLines = 3, modifier = Modifier.fillMaxWidth()); Button(onClick = { scope.launch { try { val user = ApiClient.service.updateProfile("Bearer $token", ProfileUpdateRequest(name, bio))["user"]; if (user != null) onUpdated(user); status = "Profile saved" } catch (e: Exception) { status = "Could not save profile" } } }, colors = ButtonDefaults.buttonColors(containerColor = FeatureInk), modifier = Modifier.fillMaxWidth()) { Text("Save profile") }; OutlinedButton(onClick = { showSettings = true }, modifier = Modifier.fillMaxWidth()) { Text("Account settings") }; TextButton(onClick = onLogout) { Text("Sign out", color = Color(0xFFFF765E)) }; if (status.isNotBlank()) Text(status, color = FeatureMuted) } }
    if (showSettings) AccountSettingsDialog(token, name, onDismiss = { showSettings = false }, onUpdated = { updated -> onUpdated(updated); name = updated.username })
}

@Composable private fun AccountSettingsDialog(token: String, currentName: String, onDismiss: () -> Unit, onUpdated: (ApiUser) -> Unit) { val scope = rememberCoroutineScope(); var username by remember { mutableStateOf(currentName) }; var currentPassword by remember { mutableStateOf("") }; var newPassword by remember { mutableStateOf("") }; var email by remember { mutableStateOf("") }; var code by remember { mutableStateOf("") }; var emailSent by remember { mutableStateOf(false) }; var status by remember { mutableStateOf("") }; AlertDialog(onDismissRequest = onDismiss, title = { Text("Account settings") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedTextField(username, { username = it }, label = { Text("Username") }, singleLine = true); OutlinedTextField(currentPassword, { currentPassword = it }, label = { Text("Current password") }, singleLine = true); Button(enabled = username != currentName && currentPassword.isNotBlank(), onClick = { scope.launch { runCatching { ApiClient.service.changeUsername("Bearer $token", ChangeUsernameRequest(username, currentPassword)) }.onSuccess { status = "Username updated" }.onFailure { status = "Username change failed" } } }) { Text("Change username") }; OutlinedTextField(newPassword, { newPassword = it }, label = { Text("New password") }, singleLine = true); Button(enabled = currentPassword.isNotBlank() && newPassword.length >= 6, onClick = { scope.launch { runCatching { ApiClient.service.changePassword("Bearer $token", ChangePasswordRequest(currentPassword, newPassword)) }.onSuccess { status = "Password changed" }.onFailure { status = "Password change failed" } } }) { Text("Change password") }; OutlinedTextField(email, { email = it }, label = { Text("New email") }, singleLine = true); if (emailSent) OutlinedTextField(code, { code = it }, label = { Text("Email code") }, singleLine = true); Button(onClick = { scope.launch { if (!emailSent) runCatching { ApiClient.service.requestEmailChange("Bearer $token", mapOf("newEmail" to email)) }.onSuccess { emailSent = true; status = "Check your new email" }.onFailure { status = "Could not send code" } else runCatching { ApiClient.service.confirmEmailChange("Bearer $token", mapOf("code" to code)) }.onSuccess { status = "Email updated" }.onFailure { status = "Email confirmation failed" } } }) { Text(if (emailSent) "Confirm email" else "Change email") }; if (status.isNotBlank()) Text(status, color = FeatureMuted, fontSize = 12.sp) } }, confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }) }

internal fun copyUri(context: Context, uri: Uri): File { val file = File.createTempFile("fittok-upload-", ".jpg", context.cacheDir); context.contentResolver.openInputStream(uri)!!.use { input -> file.outputStream().use { output -> input.copyTo(output) } }; return file }

@Composable
fun CreatePostScreen(padding: PaddingValues, token: String, onVideoExported: (File, VideoEditState, String) -> Unit) {
    var slideshow by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(padding)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { TextButton(onClick = { slideshow = false }) { Text("Video", color = if (!slideshow) FeatureInk else FeatureMuted) }; TextButton(onClick = { slideshow = true }) { Text("Photo slideshow", color = if (slideshow) FeatureInk else FeatureMuted) } }
        if (slideshow) SlideshowPostScreen(token) else VideoEditorScreen(PaddingValues(0.dp), onVideoExported)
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
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Search food databases") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedTextField(query, { query = it }, label = { Text("Food name") }, singleLine = true, modifier = Modifier.fillMaxWidth()); Button(enabled = query.length >= 2, onClick = { scope.launch { runCatching { foods = ApiClient.service.searchFood("Bearer $token", query).foods }.onFailure { message = "Search failed" } } }) { Text("Search") }; if (message.isNotBlank()) Text(message, color = FeatureMuted); LazyColumn(Modifier.heightIn(max = 260.dp)) { items(foods) { food -> TextButton(onClick = { onChoose(meal, FoodRequest(name = food.name, brand = food.brand, imageUrl = food.imageUrl, source = "search", calories = food.calories, protein = food.protein, carbs = food.carbs, fat = food.fat, fiber = food.fiber, sugar = food.sugar, sodium = food.sodium, servingSize = food.servingSize, servingUnit = food.servingUnit)) }, modifier = Modifier.fillMaxWidth()) { Column(Modifier.fillMaxWidth()) { Text(food.name, fontWeight = FontWeight.Bold); Text("${food.calories.toInt()} kcal · ${food.brand}", color = FeatureMuted, fontSize = 12.sp) } } } } } }, confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } })
}
