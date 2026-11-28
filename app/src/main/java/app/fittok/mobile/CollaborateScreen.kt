package app.fittok.mobile

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.socket.client.Socket
import io.socket.emitter.Emitter
import org.json.JSONObject

private val CollabInk = Color(0xFF17231F)
private val CollabMuted = Color(0xFF718079)
private val CollabLime = Color(0xFFD5F45B)

@Composable
fun CollaborateScreen(padding: PaddingValues, token: String, username: String) {
    var target by remember { mutableStateOf("") }
    var conversation by remember { mutableStateOf("") }
    var activity by remember { mutableStateOf("jog") }
    var status by remember { mutableStateOf("Connecting…") }
    var peerStats by remember { mutableStateOf("No live stats yet") }
    val socket = remember(token) { SocketManager.connect(token) }

    DisposableEffect(socket) {
        val connected = Emitter.Listener { status = "Live collaboration connected" }
        val disconnected = Emitter.Listener { status = "Reconnecting…" }
        val stats = Emitter.Listener { args ->
            val json = args.firstOrNull() as? JSONObject
            peerStats = "Partner: ${json?.optJSONObject("stats")?.optString("distance", "—")} km · ${json?.optJSONObject("stats")?.optString("elapsed", "—")}"
        }
        val accepted = Emitter.Listener { status = "Partner joined your jog" }
        val denied = Emitter.Listener { status = "Invite declined or user is offline" }
        socket.on(Socket.EVENT_CONNECT, connected)
        socket.on(Socket.EVENT_DISCONNECT, disconnected)
        socket.on("jog_stats", stats)
        socket.on("jog_accepted", accepted)
        socket.on("jog_denied", denied)
        onDispose { socket.off(Socket.EVENT_CONNECT, connected); socket.off(Socket.EVENT_DISCONNECT, disconnected); socket.off("jog_stats", stats); socket.off("jog_accepted", accepted); socket.off("jog_denied", denied) }
    }

    Column(Modifier.fillMaxSize().padding(padding).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Collaborate", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = CollabInk)
        Text("Train together and keep each other accountable.", color = CollabMuted)
        Card(colors = CardDefaults.cardColors(containerColor = CollabLime)) { Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) { Text("Live connection", fontWeight = FontWeight.Bold); Text(status, color = CollabInk.copy(alpha = .7f)); Text(peerStats, color = CollabInk.copy(alpha = .7f)) } }
        OutlinedTextField(target, { target = it }, label = { Text("Partner user ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(conversation, { conversation = it }, label = { Text("Conversation ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("jog", "workout").forEach { value -> FilterChip(selected = activity == value, onClick = { activity = value }, label = { Text(value.replaceFirstChar { it.uppercase() }) }) } }
        Button(enabled = target.isNotBlank(), onClick = {
            val event = if (activity == "jog") "jog_invite" else "workout_invite"
            val payload = JSONObject().put("targetUserId", target.trim()).put("conversationId", conversation.trim())
            if (activity == "workout") payload.put("activity", "strength").put("sets", 3).put("reps", 10)
            socket.emit(event, payload); status = "Invite sent"
        }, colors = ButtonDefaults.buttonColors(containerColor = CollabInk), modifier = Modifier.fillMaxWidth()) { Text("Invite partner") }
        Button(enabled = target.isNotBlank(), onClick = {
            val event = if (activity == "jog") "jog_stats" else "workout_stats"
            socket.emit(event, JSONObject().put("targetUserId", target.trim()).put("stats", JSONObject().put("elapsed", "live").put("distance", "0.00"))); status = "Live stats sent"
        }, colors = ButtonDefaults.buttonColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) { Text("Send live update", color = CollabInk) }
        Text("Video calls use the same authenticated signaling connection. Keep this screen open while starting a call; Android background call delivery requires push credentials on the server.", color = CollabMuted, fontSize = 12.sp)
    }
}
