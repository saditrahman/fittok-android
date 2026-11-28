package app.fittok.mobile

import io.socket.client.IO
import io.socket.client.Socket
import org.json.JSONObject

/** Authenticated Socket.IO connection shared by collaboration and call features. */
object SocketManager {
    private var socket: Socket? = null

    fun connect(token: String): Socket {
        socket?.let { if (it.connected()) return it; it.disconnect() }
        val options = IO.Options().apply {
            forceNew = true
            reconnection = true
            transports = arrayOf("websocket")
            auth = mapOf("token" to token)
        }
        return IO.socket(BuildConfig.SOCKET_BASE_URL, options).also { socket = it; it.connect() }
    }

    fun current(): Socket? = socket
    fun emit(event: String, payload: JSONObject) { socket?.emit(event, payload) }
    fun disconnect() { socket?.disconnect(); socket = null }
}
