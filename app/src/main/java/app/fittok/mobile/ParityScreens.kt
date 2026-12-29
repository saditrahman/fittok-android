package app.fittok.mobile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import coil.compose.SubcomposeAsyncImage
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.launch
import java.time.LocalDate

private val ParityInk = Color(0xFF17231F)
private val ParityMuted = Color(0xFF718079)
private val ParityMint = Color(0xFFE2F4E9)

@Composable
fun MoreScreen(padding: PaddingValues, token: String, username: String) {
    var page by remember { mutableStateOf("menu") }
    when (page) {
        "recipes" -> RecipeFeedScreen(padding, token, username, onBack = { page = "menu" })
        "search" -> SearchScreen(padding, token, onBack = { page = "menu" })
        "notifications" -> NotificationsScreen(padding, token, onBack = { page = "menu" })
        "history" -> WorkoutHistoryScreen(padding, token, onBack = { page = "menu" })
        "sounds" -> SoundsScreen(padding, token, onBack = { page = "menu" })
        "shared" -> SharedAchievementScreen(padding, onBack = { page = "menu" })
        "privacy" -> LegalScreen(padding, "Privacy policy", onBack = { page = "menu" })
        "terms" -> LegalScreen(padding, "Terms and conditions", onBack = { page = "menu" })
        "support" -> SupportScreen(padding, onBack = { page = "menu" })
        else -> MoreMenu(padding, onSelect = { page = it })
    }
}

@Composable private fun MoreMenu(padding: PaddingValues, onSelect: (String) -> Unit) { Column(Modifier.fillMaxSize().padding(padding).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Text("More FitTok", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = ParityInk); Text("Explore the rest of the FitTok community.", color = ParityMuted); listOf("recipes" to "Recipes", "search" to "Search people and videos", "notifications" to "Notifications", "history" to "Workout history & stats", "sounds" to "Sounds", "support" to "Support inbox", "shared" to "Open shared achievement", "privacy" to "Privacy policy", "terms" to "Terms and conditions").forEach { (key, label) -> Button(onClick = { onSelect(key) }, colors = ButtonDefaults.buttonColors(containerColor = ParityInk), modifier = Modifier.fillMaxWidth()) { Text(label) } } } }

@Composable private fun SupportScreen(padding: PaddingValues, onBack: () -> Unit) { val context = LocalContext.current; Column(Modifier.fillMaxSize().padding(padding).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { TextButton(onClick = onBack) { Text("← More") }; Text("Support inbox", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = ParityInk); Text("Use this inbox to report a safety issue, video, recipe, account problem, or notification issue. Include the profile or post URL where possible.", color = ParityMuted); Card(colors = CardDefaults.cardColors(containerColor = ParityMint), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text("Support is ready to help", fontWeight = FontWeight.Bold); Text("Reports are reviewed by the FitTok team. Never include your password.", color = ParityMuted); Button(onClick = { val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:support@fittok.app?subject=FitTok%20support%20request")); context.startActivity(intent) }, colors = ButtonDefaults.buttonColors(containerColor = ParityInk), modifier = Modifier.fillMaxWidth()) { Text("Open support inbox") } } } } }

@Composable private fun LegalScreen(padding: PaddingValues, title: String, onBack: () -> Unit) { val privacy = title.startsWith("Privacy"); Column(Modifier.fillMaxSize().padding(padding).padding(20.dp)) { TextButton(onClick = onBack) { Text("← More") }; Text(title, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = ParityInk); Text(if (privacy) "FitTok stores account, nutrition, workout, media, and messaging data to provide the services you request. You control your profile, can delete content, and can delete your account from Profile → Account settings. Notifications and media permissions are used only for the related features." else "Use FitTok responsibly and only upload content you have the right to share. Keep your account credentials private, respect other members, and do not use the service for emergency or medical advice. FitTok may remove content that violates these rules.", color = ParityMuted, modifier = Modifier.padding(top = 16.dp)) } }

@Composable private fun SharedAchievementScreen(padding: PaddingValues, onBack: () -> Unit) { var slug by remember { mutableStateOf("") }; var data by remember { mutableStateOf<Map<String, Any>?>(null) }; var status by remember { mutableStateOf("") }; val scope = rememberCoroutineScope(); Column(Modifier.fillMaxSize().padding(padding).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { TextButton(onClick = onBack) { Text("← More") }; Text("Shared achievement", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = ParityInk); Text("Paste the final part of a FitTok share link.", color = ParityMuted); OutlinedTextField(slug, { slug = it.substringAfterLast("/").trim() }, label = { Text("Share slug") }, modifier = Modifier.fillMaxWidth(), singleLine = true); Button(enabled = slug.isNotBlank(), onClick = { scope.launch { runCatching { ApiClient.service.getShare(slug) }.onSuccess { data = it; status = "" }.onFailure { status = "Achievement not found" } } }, colors = ButtonDefaults.buttonColors(containerColor = ParityInk), modifier = Modifier.fillMaxWidth()) { Text("Open") }; data?.let { share -> Card(colors = CardDefaults.cardColors(containerColor = ParityMint), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(share["title"]?.toString() ?: "FitTok achievement", fontWeight = FontWeight.Bold, fontSize = 20.sp); Text(share["value"]?.toString().orEmpty(), fontSize = 32.sp, fontWeight = FontWeight.Bold); Text(share["subtitle"]?.toString().orEmpty(), color = ParityMuted); Text("Shared by FitTok community", color = ParityMuted, fontSize = 12.sp) } } }; if (status.isNotBlank()) Text(status, color = Color(0xFFFF765E)) } }

@Composable private fun RecipeFeedScreen(padding: PaddingValues, token: String, username: String, onBack: () -> Unit) {
    var recipes by remember { mutableStateOf(emptyList<RecipeApi>()) }
    var showCreate by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<RecipeApi?>(null) }
    var deleteRecipe by remember { mutableStateOf<RecipeApi?>(null) }
    val scope = rememberCoroutineScope()
    fun reload() { scope.launch { recipes = runCatching { ApiClient.service.recipes("Bearer $token").recipes }.getOrDefault(emptyList()) } }
    LaunchedEffect(Unit) { reload() }
    if (showCreate) RecipeComposerV2(token, null, onClose = { showCreate = false }, onSaved = { showCreate = false; reload() })
    else if (editing != null) RecipeComposerV2(token, editing, onClose = { editing = null }, onSaved = { editing = null; reload() })
    else Column(Modifier.fillMaxSize().padding(padding)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { TextButton(onClick = onBack) { Text("← More") }; Button(onClick = { showCreate = true }, colors = ButtonDefaults.buttonColors(containerColor = ParityInk)) { Text("Create recipe") } }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text("Recipes", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = ParityInk); Text("Save and share meals with the community.", color = ParityMuted) }
            items(recipes, key = { it._id }) { recipe ->
                var liked by remember(recipe._id) { mutableStateOf(false) }; var comment by remember(recipe._id) { mutableStateOf("") }; var status by remember(recipe._id) { mutableStateOf("") }
                Card(colors = CardDefaults.cardColors(containerColor = ParityMint), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(15.dp)) {
                    Text(recipe.title, fontWeight = FontWeight.Bold, fontSize = 18.sp); Text(recipe.description, color = ParityMuted); Text("${recipe.calories.toInt()} kcal · ${recipe.goal} · ${if (recipe.processed) "processed" else "minimally processed"}", color = ParityMuted, fontSize = 12.sp); if (recipe.dietTags.isNotEmpty()) Text(recipe.dietTags.joinToString(" · ").uppercase(), color = ParityInk, fontSize = 12.sp)
                    if (recipe.imageUrl.isNotBlank()) SubcomposeAsyncImage(model = recipe.imageUrl, contentDescription = "${recipe.title} image", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(180.dp))
                    if (recipe.ingredients.isNotEmpty()) Text("Ingredients: ${recipe.ingredients.joinToString { "${it.quantity} ${it.unit} ${it.name}" }}", color = ParityMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                    if (recipe.instructions.isNotEmpty()) Text("${recipe.instructions.size} preparation steps", color = ParityMuted, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) { TextButton(onClick = { scope.launch { runCatching { ApiClient.service.likeRecipe("Bearer $token", recipe._id) }; liked = !liked } }) { Text(if (liked) "♥ Liked" else "♡ Like") }; OutlinedTextField(comment, { comment = it }, label = { Text("Comment") }, modifier = Modifier.weight(1f), singleLine = true); TextButton(enabled = comment.isNotBlank(), onClick = { scope.launch { runCatching { ApiClient.service.commentRecipe("Bearer $token", recipe._id, mapOf("text" to comment)); comment = "" } } }) { Text("Post") } }
                    if (recipe.author != null) { Text("By @${recipe.author.username}", color = ParityMuted, fontSize = 12.sp); if (recipe.author.username == username || recipe.author.displayName == username) { Row { TextButton(onClick = { editing = recipe }) { Text("Edit recipe") }; TextButton(onClick = { deleteRecipe = recipe }) { Text("Delete", color = Color(0xFFFF765E)) } } } }
                    if (status.isNotBlank()) Text(status, color = ParityMuted, fontSize = 12.sp)
                } }
            }
        }
    }
    deleteRecipe?.let { recipe -> AlertDialog(onDismissRequest = { deleteRecipe = null }, title = { Text("Delete recipe?") }, text = { Text("This will permanently remove your recipe.") }, confirmButton = { TextButton(onClick = { scope.launch { runCatching { ApiClient.service.deleteRecipe("Bearer $token", recipe._id) }.onSuccess { reload() }.onFailure { }.also { deleteRecipe = null } } }) { Text("Delete", color = Color(0xFFFF765E)) } }, dismissButton = { TextButton(onClick = { deleteRecipe = null }) { Text("Cancel") } }) }
}

@Composable private fun RecipeComposer(token: String, initial: RecipeApi?, onClose: () -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope(); var title by remember(initial?._id) { mutableStateOf(initial?.title ?: "") }; var description by remember(initial?._id) { mutableStateOf(initial?.description ?: "") }; var ingredients by remember(initial?._id) { mutableStateOf(initial?.ingredients?.joinToString(", ") { it.name } ?: "") }; var image by remember(initial?._id) { mutableStateOf(initial?.imageUrl ?: "") }; var status by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TextButton(onClick = onClose) { Text("← Recipes") }; Text(if (initial == null) "Create recipe" else "Edit recipe", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = ParityInk)
        OutlinedTextField(title, { title = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(description, { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        OutlinedTextField(ingredients, { ingredients = it }, label = { Text("Ingredients, separated by commas") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
        OutlinedTextField(image, { image = it }, label = { Text("Food image URL (https://)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Text("The website recipe API requires an image URL and at least one ingredient.", color = ParityMuted, fontSize = 12.sp)
        Button(enabled = title.isNotBlank() && (initial != null || image.startsWith("http")) && ingredients.isNotBlank(), onClick = { scope.launch { try { val parsed = ingredients.split(",").map { it.trim() }.filter { it.isNotBlank() }.map { RecipeIngredient(it) }; if (initial == null) ApiClient.service.createRecipe("Bearer $token", RecipeCreateRequest(title.trim(), description.trim(), parsed, image.trim())) else ApiClient.service.updateRecipe("Bearer $token", initial._id, RecipeUpdateRequest(title.trim(), description.trim(), parsed)); onSaved() } catch (e: Exception) { status = "Could not save recipe: ${e.message ?: "server error"}" } } }, colors = ButtonDefaults.buttonColors(containerColor = ParityInk), modifier = Modifier.fillMaxWidth()) { Text(if (initial == null) "Publish recipe" else "Save changes") }
        if (status.isNotBlank()) Text(status, color = Color(0xFFFF765E), fontSize = 12.sp)
    }
}

@Composable private fun RecipeComposerV2(token: String, initial: RecipeApi?, onClose: () -> Unit, onSaved: () -> Unit) {
    val scope = rememberCoroutineScope(); var title by remember(initial?._id) { mutableStateOf(initial?.title ?: "") }; var description by remember(initial?._id) { mutableStateOf(initial?.description ?: "") }; var ingredients by remember(initial?._id) { mutableStateOf(initial?.ingredients?.joinToString(", ") { it.name } ?: "") }; var links by remember(initial?._id) { mutableStateOf(initial?.ingredientLinks?.joinToString(", ") ?: "") }; var image by remember(initial?._id) { mutableStateOf(initial?.imageUrl ?: "") }; var calories by remember(initial?._id) { mutableStateOf(if (initial?.calories == 0.0) "" else initial?.calories?.toInt().toString()) }; var diet by remember(initial?._id) { mutableStateOf(initial?.dietTags?.firstOrNull() ?: "none") }; var processed by remember(initial?._id) { mutableStateOf(initial?.processed ?: false) }; var goal by remember(initial?._id) { mutableStateOf(initial?.goal ?: "maintain") }; var status by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        TextButton(onClick = onClose) { Text("← Recipes") }; Text(if (initial == null) "Create recipe" else "Edit recipe", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = ParityInk)
        OutlinedTextField(title, { title = it }, label = { Text("Recipe title") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(description, { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        OutlinedTextField(ingredients, { ingredients = it }, label = { Text("Ingredients, comma separated") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        OutlinedTextField(links, { links = it }, label = { Text("Ingredient links, same order, comma separated") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
        OutlinedTextField(calories, { calories = it.filter { c -> c.isDigit() } }, label = { Text("Certified calories per serving") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Text("Diet certification", fontWeight = FontWeight.Bold); Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { listOf("none", "halal", "kosher", "vegan").forEach { value -> FilterChip(selected = diet == value, onClick = { diet = value }, label = { Text(value.replaceFirstChar { it.uppercase() }) }) } }
        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = processed, onCheckedChange = { processed = it }); Text("Contains processed ingredients") }
        Text("Goal", fontWeight = FontWeight.Bold); Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { listOf("loss", "maintain", "gain").forEach { value -> FilterChip(selected = goal == value, onClick = { goal = value }, label = { Text("${value.replaceFirstChar { it.uppercase() }} weight") }) } }
        Button(enabled = title.isNotBlank() && image.startsWith("http") && ingredients.isNotBlank() && calories.toDoubleOrNull() != null, onClick = { scope.launch { try { val names = ingredients.split(",").map { it.trim() }.filter { it.isNotBlank() }; val linkValues = links.split(",").map { it.trim() }.filter { it.isNotBlank() }; val parsed = names.mapIndexed { index, name -> RecipeIngredient(name = name, link = linkValues.getOrNull(index) ?: "", processed = processed) }; val tags = if (diet == "none") emptyList() else listOf(diet); if (initial == null) ApiClient.service.createRecipe("Bearer $token", RecipeCreateRequest(title.trim(), description.trim(), parsed, image.trim(), linkValues, tags, processed, goal, calories.toDouble())) else ApiClient.service.updateRecipe("Bearer $token", initial._id, RecipeUpdateRequest(title.trim(), description.trim(), parsed, linkValues, tags, processed, goal, calories.toDouble())); onSaved() } catch (e: Exception) { status = "Could not save recipe: ${e.message ?: "server error"}" } } }, colors = ButtonDefaults.buttonColors(containerColor = ParityInk), modifier = Modifier.fillMaxWidth()) { Text(if (initial == null) "Publish certified recipe" else "Save recipe") }
        Text("Image URL and calorie certification are required for a recipe card.", color = ParityMuted, fontSize = 12.sp); if (status.isNotBlank()) Text(status, color = Color(0xFFFF765E), fontSize = 12.sp)
    }
}

@Composable private fun SearchScreen(padding: PaddingValues, token: String, onBack: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var users by remember { mutableStateOf(emptyList<ApiUser>()) }
    var videos by remember { mutableStateOf(emptyList<VideoPost>()) }
    var recipes by remember { mutableStateOf(emptyList<RecipeApi>()) }
    var selectedUser by remember { mutableStateOf<ApiUser?>(null) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
        TextButton(onClick = onBack) { Text("← More") }
        OutlinedTextField(query, { query = it }, label = { Text("Search FitTok") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Button(enabled = query.isNotBlank(), onClick = { scope.launch { val term = query.trim(); users = runCatching { ApiClient.service.searchUsers(term) }.getOrDefault(emptyList()); videos = runCatching { ApiClient.service.searchVideos(term) }.getOrDefault(emptyList()); recipes = runCatching { ApiClient.service.recipes("Bearer $token", search = term).recipes }.getOrDefault(emptyList()) } }, colors = ButtonDefaults.buttonColors(containerColor = ParityInk), modifier = Modifier.fillMaxWidth()) { Text("Search") }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Text("People", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp)) }
            items(users, key = { it._id }) { person -> SearchPersonCard(token, person, onOpen = { selectedUser = person }) }
            item { Text("Videos", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp)) }
            items(videos) { video -> Card(colors = CardDefaults.cardColors(containerColor = ParityMint), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) { Text(video.title, fontWeight = FontWeight.Bold); Text("@${video.author?.username ?: "community"}", color = ParityMuted); TextButton(onClick = { scope.launch { runCatching { ApiClient.service.reportVideo("Bearer $token", video._id, mapOf("reason" to "Inappropriate video")) } } }) { Text("Report video", color = Color(0xFFFF765E)) } } } }
            item { Text("Recipes", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp)) }
            items(recipes, key = { it._id }) { recipe ->
                Card(colors = CardDefaults.cardColors(containerColor = ParityMint), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        if (recipe.imageUrl.isNotBlank()) SubcomposeAsyncImage(model = recipe.imageUrl, contentDescription = recipe.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(150.dp))
                        Text(recipe.title, fontWeight = FontWeight.Bold)
                        Text("${recipe.calories.toInt()} kcal", color = ParityMuted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
    selectedUser?.let { person -> PublicProfileDialog(token, person, onDismiss = { selectedUser = null }, onReport = { scope.launch { runCatching { ApiClient.service.reportUser("Bearer $token", person._id, mapOf("reason" to "Inappropriate profile")) }; selectedUser = null } }) }
}

@Composable
private fun SearchPersonCard(token: String, person: ApiUser, onOpen: () -> Unit) {
    var profile by remember(person._id) { mutableStateOf<PublicProfileResponse?>(null) }
    var following by remember(person._id) { mutableStateOf(false) }
    var blocked by remember(person._id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(person._id) { profile = runCatching { ApiClient.service.profile("Bearer $token", person.username) }.getOrNull() }
    val user = profile?.user ?: person
    Card(colors = CardDefaults.cardColors(containerColor = ParityMint), modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (user.coverPhoto.isNotBlank()) SubcomposeAsyncImage(model = user.coverPhoto, contentDescription = "Cover photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(82.dp))
            Row(verticalAlignment = Alignment.Top) {
                if (user.avatar.isNotBlank()) SubcomposeAsyncImage(model = user.avatar, contentDescription = "Profile photo", modifier = Modifier.size(52.dp))
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(user.displayName.ifBlank { user.username }, fontWeight = FontWeight.Bold)
                    Text("@${user.username}", color = ParityMuted, fontSize = 12.sp)
                    if (user.bio.isNotBlank()) Text(user.bio, color = ParityMuted, fontSize = 12.sp, maxLines = 2)
                }
                TextButton(onClick = onOpen) { Text("View profile") }
            }
            profile?.videos?.take(3)?.let { publicVideos ->
                if (publicVideos.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    publicVideos.forEach { video ->
                        if (video.thumbnail.isNotBlank()) SubcomposeAsyncImage(model = video.thumbnail, contentDescription = video.title, contentScale = ContentScale.Crop, modifier = Modifier.size(width = 78.dp, height = 54.dp))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { scope.launch { runCatching { ApiClient.service.followUser("Bearer $token", person._id) }.onSuccess { following = it["following"] ?: !following } } }, colors = ButtonDefaults.buttonColors(containerColor = ParityInk)) { Text(if (following) "Following" else "Follow") }
                TextButton(onClick = { scope.launch { runCatching { ApiClient.service.blockUser("Bearer $token", person._id) }.onSuccess { blocked = it["blocked"] as? Boolean ?: !blocked } } }) { Text(if (blocked) "Unblock" else "Block", color = Color(0xFFFF765E)) }
            }
        }
    }
}

@Composable fun PublicProfileDialog(token: String, person: ApiUser, onDismiss: () -> Unit, onReport: (() -> Unit)? = null) { var profile by remember(person.username) { mutableStateOf<PublicProfileResponse?>(null) }; var workouts by remember(person.username) { mutableStateOf(emptyList<WorkoutSessionApi>()) }; var isOwnProfile by remember(person.username) { mutableStateOf(false) }; LaunchedEffect(person.username) { val current = runCatching { ApiClient.service.me("Bearer $token").user }.getOrNull(); profile = runCatching { ApiClient.service.profile("Bearer $token", person.username) }.getOrNull(); val user = profile?.user ?: person; isOwnProfile = current?._id == user._id; workouts = if (isOwnProfile) runCatching { ApiClient.service.publicWorkouts(person.username).sessions }.getOrDefault(emptyList()) else emptyList() }; val user = profile?.user ?: person; AlertDialog(onDismissRequest = onDismiss, title = { Text("@${user.username}") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { if (user.coverPhoto.isNotBlank()) SubcomposeAsyncImage(model = user.coverPhoto, contentDescription = "Cover photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(120.dp)); if (user.avatar.isNotBlank()) SubcomposeAsyncImage(model = user.avatar, contentDescription = "Profile photo", modifier = Modifier.size(72.dp)); Text(user.displayName.ifBlank { user.username }, fontWeight = FontWeight.Bold, fontSize = 20.sp); if (user.bio.isNotBlank()) Text(user.bio, color = ParityMuted); Text("${user.followers.size} followers · ${user.following.size} following", color = ParityMuted); Text("${profile?.videos?.size ?: 0} public videos", color = ParityMuted); if (isOwnProfile) Text("${workouts.size} workouts", color = ParityMuted); profile?.videos?.take(3)?.forEach { video -> Text("• ${video.title}", color = ParityMuted, fontSize = 12.sp) } } }, confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }, dismissButton = { onReport?.let { report -> TextButton(onClick = report) { Text("Report", color = Color(0xFFFF765E)) } } }) }

@Composable private fun NotificationsScreen(padding: PaddingValues, token: String, onBack: () -> Unit) { var notifications by remember { mutableStateOf(emptyList<NotificationApi>()) }; val scope = rememberCoroutineScope(); LaunchedEffect(Unit) { notifications = runCatching { ApiClient.service.notifications("Bearer $token") }.getOrDefault(emptyList()); runCatching { ApiClient.service.markNotificationsRead("Bearer $token") } }; Column(Modifier.fillMaxSize().padding(padding)) { TextButton(onClick = onBack) { Text("← More") }; LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { item { Text("Notifications", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = ParityInk) }; if (notifications.isEmpty()) item { Text("You’re all caught up.", color = ParityMuted) }; items(notifications, key = { it._id }) { notification -> Card(colors = CardDefaults.cardColors(containerColor = if (notification.read) Color.White else ParityMint), modifier = Modifier.fillMaxWidth()) { Row(Modifier.padding(14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("${notification.sender?.displayName ?: "FitTok"} ${notification.message.ifBlank { notification.type }}", Modifier.weight(1f)); TextButton(onClick = { scope.launch { runCatching { ApiClient.service.markNotificationRead("Bearer $token", notification._id) }; notifications = notifications.map { if (it._id == notification._id) it.copy(read = true) else it } } }) { Text("Read") }; TextButton(onClick = { scope.launch { runCatching { ApiClient.service.deleteNotification("Bearer $token", notification._id) }; notifications = notifications.filterNot { it._id == notification._id } } }) { Text("×") } } } } } } }

@Composable private fun WorkoutHistoryScreen(padding: PaddingValues, token: String, onBack: () -> Unit) {
    var sessions by remember { mutableStateOf(emptyList<WorkoutSessionApi>()) }; var stats by remember { mutableStateOf<WorkoutStatsApi?>(null) }; val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { sessions = runCatching { ApiClient.service.workoutSessions("Bearer $token", limit = 50).sessions }.getOrDefault(emptyList()); stats = runCatching { ApiClient.service.workoutStats("Bearer $token") }.getOrNull() }
    val summary = stats?.summary.orEmpty(); val totalSessions = summary["totalSessions"]?.toInt() ?: sessions.size; val totalReps = summary["totalReps"]?.toInt() ?: 0; val totalKm = summary["totalKm"]?.toInt() ?: 0
    val activeDays = sessions.mapNotNull { it.createdAt?.take(10) }.distinct().mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.sortedDescending(); var streak = 0; var cursor = LocalDate.now(); for (day in activeDays) { if (day == cursor || day == cursor.minusDays(1)) { streak += 1; cursor = day.minusDays(1) } else if (day.isBefore(cursor)) break }
    Column(Modifier.fillMaxSize().padding(padding)) { TextButton(onClick = onBack) { Text("← More") }; LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Your progress", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = ParityInk); Text("Build consistency, celebrate small wins, and keep moving.", color = ParityMuted) }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { ProgressMetric("🔥", "$streak", "day streak", Modifier.weight(1f)); ProgressMetric("🏋️", "$totalSessions", "sessions", Modifier.weight(1f)); ProgressMetric("💪", "$totalReps", "reps", Modifier.weight(1f)) } }
        item { Card(colors = CardDefaults.cardColors(containerColor = ParityMint), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text("Challenges", fontWeight = FontWeight.Bold, fontSize = 18.sp); ProgressChallenge("Complete 3 sessions", totalSessions, 3); ProgressChallenge("Reach 100 total reps", totalReps, 100); ProgressChallenge("Run 5 kilometres", totalKm, 5) } } }
        item { Text("Workout history", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ParityInk, modifier = Modifier.padding(top = 8.dp)) }
        items(sessions, key = { it._id ?: it.createdAt ?: it.type }) { session -> Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) { Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Column { Text(session.type.uppercase(), fontWeight = FontWeight.Bold); Text("${session.distanceKm} km · ${session.caloriesBurned.toInt()} kcal · ${session.durationSeconds / 60} min", color = ParityMuted) }; TextButton(enabled = !session._id.isNullOrBlank(), onClick = { scope.launch { val id = session._id ?: return@launch; ApiClient.service.deleteWorkout("Bearer $token", id); sessions = sessions.filterNot { it._id == session._id } } }) { Text("Delete") } } } }
    } }
}

@Composable private fun ProgressMetric(icon: String, value: String, label: String, modifier: Modifier = Modifier) { Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = modifier) { Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(icon, fontSize = 22.sp); Text(value, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = ParityInk); Text(label, color = ParityMuted, fontSize = 11.sp) } } }
@Composable private fun ProgressChallenge(label: String, current: Int, target: Int) { val progress = (current.toFloat() / target).coerceIn(0f, 1f); Text("$label · $current/$target", color = ParityInk, fontSize = 13.sp); LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = ParityInk, trackColor = Color.White) }

@Composable private fun SoundsScreen(padding: PaddingValues, token: String, onBack: () -> Unit) { val context = LocalContext.current; var query by remember { mutableStateOf("") }; var sounds by remember { mutableStateOf(emptyList<SoundApi>()) }; var fileUri by remember { mutableStateOf<Uri?>(null) }; var title by remember { mutableStateOf("") }; var artist by remember { mutableStateOf("") }; var status by remember { mutableStateOf("") }; var selected by remember { mutableStateOf<SoundApi?>(null) }; val scope = rememberCoroutineScope(); val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { fileUri = it }; LaunchedEffect(Unit) { sounds = runCatching { ApiClient.service.sounds(query = "").sounds }.getOrDefault(emptyList()) }; Column(Modifier.fillMaxSize().padding(padding)) { TextButton(onClick = onBack) { Text("← More") }; OutlinedTextField(query, { query = it }, label = { Text("Search sounds") }, modifier = Modifier.fillMaxWidth()); Button(onClick = { scope.launch { sounds = runCatching { ApiClient.service.sounds(query = query).sounds }.getOrDefault(emptyList()) } }, colors = ButtonDefaults.buttonColors(containerColor = ParityInk), modifier = Modifier.fillMaxWidth()) { Text("Search") }; Card(colors = CardDefaults.cardColors(containerColor = ParityMint), modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) { Text("Upload original sound · 10 MB max", fontWeight = FontWeight.Bold); Button(onClick = { picker.launch("audio/*") }) { Text(if (fileUri == null) "Choose audio" else "Audio selected") }; OutlinedTextField(title, { title = it }, label = { Text("Title") }, modifier = Modifier.fillMaxWidth()); OutlinedTextField(artist, { artist = it }, label = { Text("Artist / credit") }, modifier = Modifier.fillMaxWidth()); Button(enabled = fileUri != null && title.isNotBlank(), onClick = { scope.launch { try { val uri = requireNotNull(fileUri)
        val fields = mapOf("title" to title.toRequestBody("text/plain".toMediaType()), "artist" to artist.toRequestBody("text/plain".toMediaType()))
        withUploadFiles(context, listOf(uri), "audio") { parts ->
            ApiClient.service.uploadSound("Bearer $token", parts.single(), fields)
        }
        status = "Sound uploaded"; sounds = ApiClient.service.sounds(query = "").sounds } catch (e: Exception) { status = uploadProblem(e) } } }) { Text("Upload sound") }; if (status.isNotBlank()) Text(status, color = ParityMuted, fontSize = 12.sp) } }; LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { item { Text("Sounds", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = ParityInk) }; items(sounds) { sound -> Card(colors = CardDefaults.cardColors(containerColor = ParityMint), modifier = Modifier.fillMaxWidth()) { Row(modifier = Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { TextButton(onClick = { selected = sound }) { Column { Text(sound.title, fontWeight = FontWeight.Bold); Text(sound.artist.ifBlank { "Original sound" }, color = ParityMuted) } }; Text("${sound.usageCount} posts", color = ParityMuted) } } } } }; selected?.let { sound -> SoundDetailDialog(sound, onDismiss = { selected = null }) } }

@Composable private fun SoundDetailDialog(sound: SoundApi, onDismiss: () -> Unit) { var detail by remember(sound._id) { mutableStateOf<SoundDetailResponse?>(null) }; LaunchedEffect(sound._id) { detail = runCatching { ApiClient.service.soundDetail(sound._id) }.getOrNull() }; AlertDialog(onDismissRequest = onDismiss, title = { Text(sound.title) }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(sound.artist.ifBlank { "Original sound" }, color = ParityMuted); Text("${sound.usageCount} posts", color = ParityMuted); detail?.posts?.take(8)?.forEach { post -> Text("• ${post.title}", fontSize = 13.sp) }; if (detail != null && detail!!.posts.isEmpty()) Text("No posts use this sound yet.", color = ParityMuted) } }, confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }) }
