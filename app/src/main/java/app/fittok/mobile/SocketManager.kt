package app.fittok.mobile

import io.socket.client.IO
import io.socket.client.Socket
import org.json.JSONObject

/** Authenticated Socket.IO connection shared by collaboration and call features. */
object SocketManager {
    private var socket: Socket? = null
    private var connectedToken: String? = null
    private val onlineUserIds = mutableSetOf<String>()

    fun connect(token: String): Socket {
        socket?.let {
            if (connectedToken == token) return it
            it.disconnect()
        }
        connectedToken = token
        val options = IO.Options().apply {
            forceNew = true
            reconnection = true
            transports = arrayOf("websocket")
            auth = mapOf("token" to token)
        }
        return IO.socket(BuildConfig.SOCKET_BASE_URL, options).also {
            socket = it
            it.on("online_users_list") { args -> val ids = (args.firstOrNull() as? JSONObject)?.optJSONArray("userIds"); synchronized(onlineUserIds) { onlineUserIds.clear(); for (i in 0 until (ids?.length() ?: 0)) ids?.optString(i)?.let(onlineUserIds::add) } }
            it.on("user_online") { args -> (args.firstOrNull() as? JSONObject)?.optString("userId")?.let { id -> synchronized(onlineUserIds) { onlineUserIds.add(id) } } }
            it.on("user_offline") { args -> (args.firstOrNull() as? JSONObject)?.optString("userId")?.let { id -> synchronized(onlineUserIds) { onlineUserIds.remove(id) } } }
            // Acknowledge delivery as soon as this device receives a message, even on another tab.
            val connection = it
            connection.on("new_message") { args ->
                val data = args.firstOrNull() as? JSONObject ?: return@on
                val thread = data.optString("conversation")
                val message = data.optString("_id")
                if (thread.isNotBlank() && message.isNotBlank() && connection.connected()) {
                    connection.emit("message_delivered", JSONObject()
                        .put("conversationId", thread).put("messageId", message))
                }
            }
            it.connect()
        }
    }

    fun current(): Socket? = socket
    fun onlineUsers(): Set<String> = synchronized(onlineUserIds) { onlineUserIds.toSet() }
    fun emit(event: String, payload: JSONObject) { socket?.emit(event, payload) }
    fun disconnect() { socket?.disconnect(); socket = null; connectedToken = null; synchronized(onlineUserIds) { onlineUserIds.clear() } }
}
