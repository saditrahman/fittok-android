package app.fittok.mobile

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import androidx.lifecycle.compose.LifecycleResumeEffect
import coil.compose.AsyncImage
import com.google.gson.Gson
import io.socket.client.Socket
import io.socket.emitter.Emitter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

internal enum class ChatTheme(
    val title: String, val background: Color, val surface: Color, val text: Color,
    val muted: Color, val outgoing: Color, val onOutgoing: Color
) {
    FitTok("FitTok", Color(0xFFF4F7F3), Color.White, Color(0xFF15241D),
        Color(0xFF50645A), Color(0xFFD3F663), Color(0xFF18270A)),
    CyberPunk("Cyber Punk", Color(0xFF100B21), Color(0xFF2D1B45), Color(0xFFFCF4FF),
        Color(0xFFFF9FEC), Color(0xFF41F3E7), Color(0xFF041F24)),
    Aesthetic("Aesthetic", Color(0xFFFFF4F5), Color.White, Color(0xFF412940),
        Color(0xFF805272), Color(0xFF72528F), Color.White),
    Dark("Dark", Color(0xFF0F1216), Color(0xFF242931), Color(0xFFF5F7FC),
        Color(0xFFB2BDCE), Color(0xFFC2D8FF), Color(0xFF162C4A))
}

private val ApiUser?.chatName: String
    get() = this?.displayName?.takeIf { it.isNotBlank() }
        ?: this?.username?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: "FitTok member"

@Composable
private fun Avatar(person: ApiUser?) {
    Box(Modifier.size(44.dp).clip(CircleShape).background(Color(0xFFE0F2D6)), contentAlignment = Alignment.Center) {
        Text(person.chatName.removePrefix("@").take(1).uppercase(), fontWeight = FontWeight.Bold, color = Color(0xFF23371C))
        if (!person?.avatar.isNullOrBlank()) {
            AsyncImage(person?.avatar, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
fun MessagesScreen(
    padding: PaddingValues, token: String, session: Session,
    notificationConversation: String?, consumeNotification: () -> Unit
) {
    val auth = "Bearer $token"
    val socket = remember(token) { SocketManager.connect(token) }
    var owner by remember(token) { mutableStateOf(session.userId) }
    var threads by remember(token) { mutableStateOf(emptyList<ConversationApi>()) }
    var selected by remember(token) { mutableStateOf<ConversationApi?>(null) }
    var removing by remember { mutableStateOf<ConversationApi?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LifecycleResumeEffect(socket) {
        reload++
        val invalidate = Emitter.Listener { scope.launch { if (selected == null) reload++ } }
        val events = listOf("new_message", "message_deleted", "conversation_cleared", Socket.EVENT_CONNECT)
        events.forEach { socket.on(it, invalidate) }
        onPauseOrDispose { events.forEach { socket.off(it, invalidate) } }
    }
    LaunchedEffect(token, reload, notificationConversation) {
        try {
            if (owner.isBlank()) {
                val user = requireNotNull(ApiClient.service.me(auth).user)
                check(user._id.isNotBlank() && session.token == token)
                session.updateUser(user)
                owner = user._id
            }
            threads = ApiClient.service.conversations(auth)
            error = ""
            if (notificationConversation != null) {
                selected = threads.find { it._id == notificationConversation }
                if (selected == null) error = "This conversation is no longer available."
                consumeNotification()
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { error = "Couldn’t load conversations. Check your connection." }
    }

    selected?.let { thread ->
        key(owner, thread._id) {
            ThreadScreen(padding, auth, owner, thread, socket,
                onBack = { selected = null; reload++ }, onRemove = { removing = thread })
        }
    } ?: Inbox(padding, owner, threads, error, { reload++ }, { selected = it }, { removing = it }) { person ->
        scope.launch {
            try {
                selected = ApiClient.service.createConversation(auth, mapOf("userId" to person._id))
            } catch (_: Exception) { error = "Couldn’t open this conversation." }
        }
    }

    removing?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!busy) removing = null },
            title = { Text("Remove chat for me?") },
            text = { Text("This clears your history with ${target.participants.find { it._id != owner }.chatName}. They keep their copy. New messages will reopen the chat.") },
            dismissButton = { TextButton(enabled = !busy, onClick = { removing = null }) { Text("Cancel") } },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    busy = true
                    scope.launch {
                        try {
                            ApiClient.service.clearConversation(auth, target._id)
                            threads = threads.filterNot { it._id == target._id }
                            if (selected?._id == target._id) selected = null
                            reload++
                        } catch (_: Exception) {
                            selected = null
                            error = "Couldn’t remove this chat. Please try again."
                        } finally { busy = false; removing = null }
                    }
                }) { Text(if (busy) "Removing…" else "Remove", color = MaterialTheme.colorScheme.error) }
            }
        )
    }
}

@Composable
private fun Inbox(
    padding: PaddingValues, owner: String, threads: List<ConversationApi>, problem: String,
    retry: () -> Unit, open: (ConversationApi) -> Unit, remove: (ConversationApi) -> Unit,
    start: (ApiUser) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var people by remember { mutableStateOf(emptyList<ApiUser>()) }
    var hint by remember { mutableStateOf("") }
    LaunchedEffect(query, owner) {
        people = emptyList()
        hint = ""
        if (query.trim().length >= 2 && owner.isNotBlank()) {
            hint = "Searching…"
            delay(350)
            try {
                people = ApiClient.service.searchUsers(query.trim()).filterNot { it._id == owner }
                hint = if (people.isEmpty()) "No matching people" else ""
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { hint = "Couldn’t search. Check your connection." }
        }
    }
    LazyColumn(Modifier.fillMaxSize().padding(padding).imePadding(),
        contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Messages", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("Find a training partner") }, leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "Clear search") } })
        }
        if (problem.isNotEmpty()) item { Text(problem); TextButton(onClick = retry) { Text("Retry") } }
        if (hint.isNotEmpty()) item { Text(hint, color = ChatTheme.FitTok.muted) }
        items(people, key = { "person-${it._id}" }) { person ->
            Row(Modifier.fillMaxWidth().clickable { start(person) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(person)
                Text(person.chatName, Modifier.padding(start = 12.dp), fontWeight = FontWeight.Medium)
            }
        }
        if (threads.isEmpty() && query.isBlank() && problem.isBlank()) item {
            Text("Search for someone above to start a conversation.", color = ChatTheme.FitTok.muted)
        }
        items(threads, key = { it._id }) { thread ->
            val other = thread.participants.find { it._id != owner }
            val last = thread.lastMessage
            val preview = when (last?.type) {
                "voice" -> "Voice note"
                "gif" -> "GIF"
                else -> last?.text.orEmpty().ifBlank { "Start a conversation" }
            }
            Surface(onClick = { open(thread) }, shape = RoundedCornerShape(20.dp), color = Color.White) {
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(other)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(other.chatName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                        Text(preview, maxLines = 1, overflow = TextOverflow.Ellipsis, color = ChatTheme.FitTok.muted)
                    }
                    if (thread.unread > 0) Badge { Text(thread.unread.toString()) }
                    IconButton(onClick = { remove(thread) }) { Icon(Icons.Default.DeleteOutline, "Remove chat for me") }
                }
            }
        }
    }
}

private val chatJson = Gson()

@Composable
private fun ThreadScreen(
    padding: PaddingValues, auth: String, owner: String, thread: ConversationApi,
    socket: Socket, onBack: () -> Unit, onRemove: () -> Unit
) {
    val id = thread._id
    val partner = thread.participants.find { it._id != owner }
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("chat_themes", Context.MODE_PRIVATE) }
    val themeKey = "$owner/$id"
    var theme by remember { mutableStateOf(ChatTheme.entries.find { it.name == prefs.getString(themeKey, "") } ?: ChatTheme.FitTok) }
    var menu by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var typing by remember { mutableStateOf(false) }
    var typingTick by remember { mutableIntStateOf(0) }
    var active by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var page by remember { mutableIntStateOf(1) }
    var hasOlder by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf(emptyList<MessageApi>()) }
    var actions by remember { mutableStateOf<MessageApi?>(null) }
    var confirmDelete by remember { mutableStateOf<MessageApi?>(null) }
    val scope = rememberCoroutineScope()
    fun payload() = JSONObject().put("conversationId", id)
    fun receive(msg: MessageApi) { items = items.upsert(msg) }
    fun drop(messageId: String) {
        items = items.filterNot { it._id == messageId }
        if (actions?._id == messageId) actions = null
    }

    BackHandler(onBack = onBack)
    LifecycleResumeEffect(socket, id) {
        active = true
        val listeners = mutableMapOf<String, Emitter.Listener>()
        fun listen(event: String, process: (JSONObject) -> Unit) {
            val listener = Emitter.Listener { args ->
                val data = args.firstOrNull() as? JSONObject ?: return@Listener
                scope.launch { if (active) process(data) }
            }
            socket.on(event, listener)
            listeners[event] = listener
        }
        fun join() {
            if (socket.connected()) socket.emit("join_conversation", payload())
            reload++
        }
        val reconnect = Emitter.Listener { scope.launch { if (active) join() } }
        socket.on(Socket.EVENT_CONNECT, reconnect)
        listOf("new_message", "message_updated").forEach { event ->
            listen(event) { data ->
                if (data.optString("conversation") != id) return@listen
                val msg = runCatching { chatJson.fromJson(data.toString(), MessageApi::class.java) }.getOrNull()
                if (msg == null || msg._id.isBlank()) { reload++; return@listen }
                if (event == "new_message") {
                    receive(msg)
                    if (msg.sender?._id != owner) {
                        typing = false
                        socket.emit("message_seen", payload().put("messageId", msg._id))
                    }
                } else if (items.any { it._id == msg._id }) receive(msg)
            }
        }
        listen("message_deleted") { if (it.optString("conversationId") == id) drop(it.optString("messageId")) }
        listen("conversation_cleared") { if (it.optString("conversationId") == id) onBack() }
        listOf("user_typing", "user_stopped_typing").forEach { event ->
            listen(event) {
                if (it.optString("conversationId") == id && it.optString("userId") == partner?._id) {
                    typing = event == "user_typing"
                    typingTick++
                }
            }
        }
        join()
        onPauseOrDispose {
            active = false
            typing = false
            socket.off(Socket.EVENT_CONNECT, reconnect)
            listeners.forEach { (event, listener) -> socket.off(event, listener) }
            if (socket.connected()) socket.emit("leave_conversation", payload())
        }
    }
    LaunchedEffect(typingTick) { if (typing) { delay(5000); typing = false } }
    LaunchedEffect(active, reload, page) {
        if (!active) return@LaunchedEffect
        loading = true
        val before = items
        try {
            val history = ApiClient.service.messages(auth, id, page)
            // Retain updates received while fetching history and avoid resurrecting local deletions.
            items = mergeHistory(before, items, history, page == 1)
            hasOlder = history.size == 40
            status = ""
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { status = "Couldn’t fetch messages. Tap to retry." }
        finally { loading = false }
    }
    LaunchedEffect(reload) { page = 1 }

    Column(Modifier.fillMaxSize().padding(padding).background(theme.background).imePadding()) {
        Row(Modifier.fillMaxWidth().background(theme.surface).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = theme.text) }
            Avatar(partner)
            Column(Modifier.padding(horizontal = 12.dp).weight(1f)) {
                Text(partner.chatName, color = theme.text, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (typing) "Typing…" else "@${partner?.username.orEmpty()}", color = theme.muted, fontSize = 13.sp)
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Chat settings", tint = theme.text) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    Text("Chat theme", Modifier.padding(horizontal = 16.dp, vertical = 6.dp), fontWeight = FontWeight.Bold)
                    ChatTheme.entries.forEach { choice ->
                        DropdownMenuItem(
                            text = { Text(choice.title) },
                            leadingIcon = { Box(Modifier.size(22.dp).background(choice.surface, CircleShape).padding(4.dp).background(choice.outgoing, CircleShape)) },
                            trailingIcon = { if (theme == choice) Icon(Icons.Default.Check, "Selected") },
                            onClick = { theme = choice; prefs.edit().putString(themeKey, choice.name).apply(); menu = false }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text("Remove chat for me", color = MaterialTheme.colorScheme.error) },
                        onClick = { menu = false; onRemove() })
                }
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), reverseLayout = true, contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom)) {
            items(items.asReversed(), key = { it._id }) { msg ->
                MessageBubble(msg, msg.sender?._id == owner, theme) { actions = msg }
            }
            if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = theme.muted) }
            else if (hasOlder) item { TextButton(onClick = { page++ }) { Text("Earlier messages", color = theme.muted) } }
            else if (items.isEmpty()) item { Text("Start the conversation", color = theme.muted) }
        }
        if (status.isNotEmpty()) Text(status, Modifier.clickable { reload++ }.padding(horizontal = 16.dp, vertical = 6.dp), color = theme.muted)
        Composer(auth, id, socket, active, theme, ::receive) { status = it }
    }
    actions?.let { msg ->
        ReactionPicker(msg, owner, { actions = null }, { emoji ->
            actions = null
            scope.launch {
                try {
                    val updated = ApiClient.service.react(auth, id, msg._id, mapOf("emoji" to emoji))
                    if (items.any { it._id == updated._id }) receive(updated)
                } catch (_: Exception) { status = "Couldn’t update reaction. Try again." }
            }
        }) { actions = null; confirmDelete = msg }
    }
    confirmDelete?.let { msg ->
        AlertDialog(onDismissRequest = { confirmDelete = null }, title = { Text("Delete message for everyone?") },
            confirmButton = { TextButton(onClick = {
                confirmDelete = null
                scope.launch {
                    try { ApiClient.service.deleteMessage(auth, id, msg._id); drop(msg._id) }
                    catch (_: Exception) { status = "Couldn’t delete message." }
                }
            }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } })
    }
}
