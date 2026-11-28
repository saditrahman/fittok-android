package app.fittok.mobile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import io.socket.client.Socket
import io.socket.emitter.Emitter
import org.json.JSONObject

private val CollabInk = Color(0xFF17231F)
private val CollabMuted = Color(0xFF718079)
private val CollabLime = Color(0xFFD5F45B)

@Composable
fun CollaborateScreen(padding: PaddingValues, token: String, username: String) {
    val scope = rememberCoroutineScope()
    var search by remember { mutableStateOf("") }
    var results by remember { mutableStateOf(emptyList<ApiUser>()) }
    var partner by remember { mutableStateOf<ApiUser?>(null) }
    var target by remember { mutableStateOf("") }
    var conversation by remember { mutableStateOf("") }
    var activity by remember { mutableStateOf("jog") }
    var status by remember { mutableStateOf("Connecting…") }
    var peerStats by remember { mutableStateOf("No live stats yet") }
    var calling by remember { mutableStateOf(false) }
    var incomingFrom by remember { mutableStateOf<String?>(null) }
    var incomingOffer by remember { mutableStateOf<JSONObject?>(null) }
    var running by remember { mutableStateOf(false) }
    var elapsed by remember { mutableIntStateOf(0) }
    val socket = remember(token) { SocketManager.connect(token) }
    LaunchedEffect(running, partner?._id) { while (running) { delay(1000); elapsed++; partner?.let { socket.emit("jog_stats", JSONObject().put("targetUserId", it._id).put("conversationId", conversation).put("stats", JSONObject().put("elapsed", elapsed).put("distance", "0.00"))) } } }

    DisposableEffect(socket) {
        val connected = Emitter.Listener { status = "Live collaboration connected" }
        val disconnected = Emitter.Listener { status = "Reconnecting…" }
        val stats = Emitter.Listener { args ->
            val json = args.firstOrNull() as? JSONObject
            peerStats = "Partner: ${json?.optJSONObject("stats")?.optString("distance", "—")} km · ${json?.optJSONObject("stats")?.optString("elapsed", "—")}"
        }
        val accepted = Emitter.Listener { status = "Partner joined your jog" }
        val denied = Emitter.Listener { status = "Invite declined or user is offline" }
        val incoming = Emitter.Listener { args ->
            val data = args.firstOrNull() as? JSONObject
            incomingFrom = data?.optString("fromUserId")
            conversation = data?.optString("conversationId", "") ?: ""
            incomingOffer = data?.optJSONObject("offer")
            calling = true
        }
        socket.on(Socket.EVENT_CONNECT, connected)
        socket.on(Socket.EVENT_DISCONNECT, disconnected)
        socket.on("jog_stats", stats)
        socket.on("jog_accepted", accepted)
        socket.on("jog_denied", denied)
        socket.on("incoming_call", incoming)
        onDispose { socket.off(Socket.EVENT_CONNECT, connected); socket.off(Socket.EVENT_DISCONNECT, disconnected); socket.off("jog_stats", stats); socket.off("jog_accepted", accepted); socket.off("jog_denied", denied); socket.off("incoming_call", incoming) }
    }

    if (calling) {
        VideoCallScreen(socket, incomingFrom ?: target, conversation, incomingOffer, onClose = { calling = false; incomingOffer = null })
        return
    }
    Column(Modifier.fillMaxSize().padding(padding).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Collaborate", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = CollabInk)
        Text("Train together and keep each other accountable.", color = CollabMuted)
        Card(colors = CardDefaults.cardColors(containerColor = CollabLime)) { Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) { Text("Live connection", fontWeight = FontWeight.Bold); Text(status, color = CollabInk.copy(alpha = .7f)); Text(peerStats, color = CollabInk.copy(alpha = .7f)) } }
        OutlinedTextField(search, { search = it }, label = { Text("Search users by name or username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(enabled = search.trim().length >= 2, onClick = { scope.launch { results = runCatching { ApiClient.service.searchUsers(search.trim()) }.getOrDefault(emptyList()) } }, colors = ButtonDefaults.buttonColors(containerColor = CollabInk), modifier = Modifier.fillMaxWidth()) { Text("Search people") }
        if (results.isNotEmpty()) Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) { LazyColumn(Modifier.heightIn(max = 180.dp)) { items(results, key = { it._id }) { person -> TextButton(onClick = { scope.launch { runCatching { ApiClient.service.createConversation("Bearer $token", mapOf("userId" to person._id)) }.onSuccess { convo -> partner = person; target = person._id; conversation = convo._id; results = emptyList(); status = "Connected with @${person.username}" }.onFailure { status = "Could not connect to this user" } } }, modifier = Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) { Column { Text(person.displayName.ifBlank { person.username }, fontWeight = FontWeight.Bold); Text("@${person.username}", color = CollabMuted, fontSize = 12.sp) }; Text("Select", color = CollabInk) } } } } }
        partner?.let { person -> Card(colors = CardDefaults.cardColors(containerColor = CollabLime), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text("Partner: ${person.displayName.ifBlank { person.username }}", fontWeight = FontWeight.Bold); Text("Conversation ready · ${if (running) "shared run active" else "ready to train"}", color = CollabInk.copy(alpha = .7f)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Button(onClick = { val event = if (activity == "jog") "jog_invite" else "workout_invite"; val payload = JSONObject().put("targetUserId", person._id).put("conversationId", conversation); if (activity == "workout") payload.put("activity", "strength").put("sets", 3).put("reps", 10); socket.emit(event, payload); status = "Invite sent to @${person.username}" }, colors = ButtonDefaults.buttonColors(containerColor = CollabInk)) { Text("Invite") }; Button(onClick = { calling = true }, colors = ButtonDefaults.buttonColors(containerColor = CollabInk)) { Icon(Icons.Default.Call, null); Text(" Call") } } } } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("jog", "workout").forEach { value -> FilterChip(selected = activity == value, onClick = { activity = value }, label = { Text(value.replaceFirstChar { it.uppercase() }) }) } }
        Button(enabled = partner != null && activity == "jog", onClick = { running = !running; if (running) status = "Shared run started" else { elapsed = 0; status = "Shared run stopped" } }, colors = ButtonDefaults.buttonColors(containerColor = if (running) Color(0xFFFF765E) else CollabInk), modifier = Modifier.fillMaxWidth()) { Text(if (running) "Stop shared run · ${elapsed}s" else "Start shared run") }
        Text("Video calls use the same authenticated signaling connection. Keep this screen open while starting a call; Android background call delivery requires push credentials on the server.", color = CollabMuted, fontSize = 12.sp)
    }
}

@Composable
private fun VideoCallScreen(socket: Socket, target: String, conversation: String, incomingOffer: JSONObject?, onClose: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var ready by remember { mutableStateOf(false) }
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { ready = true }
    val engine = remember(socket) { WebRtcCallController(context, socket) }
    LaunchedEffect(Unit) { permissions.launch(arrayOf(android.Manifest.permission.CAMERA, android.Manifest.permission.RECORD_AUDIO)) }
    DisposableEffect(Unit) {
        onDispose { engine.close() }
    }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Video call", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = CollabInk)
        AndroidView(factory = { android.widget.FrameLayout(it).apply { setBackgroundColor(android.graphics.Color.BLACK); val remote = org.webrtc.SurfaceViewRenderer(it); val local = org.webrtc.SurfaceViewRenderer(it); addView(remote, android.widget.FrameLayout.LayoutParams(-1, -1)); addView(local, android.widget.FrameLayout.LayoutParams(320, 420, android.view.Gravity.TOP or android.view.Gravity.END)); engine.prepare(local, remote); engine.listen() } }, modifier = Modifier.fillMaxWidth().weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(enabled = ready, onClick = { if (incomingOffer != null) engine.accept(target, conversation, incomingOffer) else engine.dial(target, conversation) }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = CollabInk)) { Text(if (incomingOffer != null) "Accept" else "Call") }
            Button(onClick = { engine.end(); onClose() }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF765E))) { Text("End") }
        }
    }
}
