package app.fittok.mobile

import android.content.Context
import android.view.ViewGroup
import org.json.JSONObject
import org.webrtc.*

/** Small one-to-one WebRTC controller matching the server's call_* events. */
class WebRtcCallController(private val context: Context, private val socket: io.socket.client.Socket) {
    val eglBase: EglBase = EglBase.create()
    private val factory: PeerConnectionFactory
    private var peer: PeerConnection? = null
    private var capturer: CameraVideoCapturer? = null
    private var localVideo: VideoTrack? = null
    private var targetUserId = ""
    private var conversationId = ""
    var remoteRenderer: SurfaceViewRenderer? = null
    var localRenderer: SurfaceViewRenderer? = null

    init {
        PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(context).createInitializationOptions())
        factory = PeerConnectionFactory.builder().setVideoEncoderFactory(DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)).setVideoDecoderFactory(DefaultVideoDecoderFactory(eglBase.eglBaseContext)).createPeerConnectionFactory()
    }

    fun prepare(local: SurfaceViewRenderer, remote: SurfaceViewRenderer) {
        localRenderer = local; remoteRenderer = remote
        local.init(eglBase.eglBaseContext, null); remote.init(eglBase.eglBaseContext, null)
        local.setMirror(true)
        val audio = factory.createAudioTrack("audio", factory.createAudioSource(MediaConstraints()))
        val stream = factory.createLocalMediaStream("fittok")
        stream.addTrack(audio)
        val enumerator = Camera2Enumerator(context)
        val name = enumerator.deviceNames.firstOrNull { enumerator.isFrontFacing(it) } ?: enumerator.deviceNames.firstOrNull()
        if (name != null) {
            capturer = enumerator.createCapturer(name, null)
            val helper = SurfaceTextureHelper.create("FitTokCapture", eglBase.eglBaseContext)
            val source = factory.createVideoSource(false)
            capturer?.initialize(helper, context, source.capturerObserver)
            capturer?.startCapture(1280, 720, 30)
            localVideo = factory.createVideoTrack("video", source); localVideo?.addSink(local); stream.addTrack(localVideo)
        }
        createPeer(stream)
    }

    fun dial(target: String, conversation: String) {
        targetUserId = target; conversationId = conversation
        peer?.createOffer(observer { desc -> sendLocal(desc); socket.emit("call_invite", JSONObject().put("targetUserId", target).put("conversationId", conversation).put("offer", sdpJson(desc)).put("audioOnly", false)) }, MediaConstraints())
    }

    fun accept(from: String, conversation: String, offer: JSONObject) {
        targetUserId = from; conversationId = conversation
        val desc = SessionDescription(SessionDescription.Type.fromCanonicalForm(offer.optString("type")), offer.optString("sdp"))
        peer?.setRemoteDescription(observer {}, desc)
        peer?.createAnswer(observer { answer -> sendLocal(answer); socket.emit("call_answer", JSONObject().put("targetUserId", from).put("conversationId", conversation).put("answer", sdpJson(answer))) }, MediaConstraints())
    }

    fun listen() {
        socket.on("call_answered") { args -> val data = args.firstOrNull() as? JSONObject; val answer = data?.optJSONObject("answer") ?: return@on; peer?.setRemoteDescription(observer {}, SessionDescription(SessionDescription.Type.fromCanonicalForm(answer.optString("type")), answer.optString("sdp"))) }
        socket.on("ice_candidate") { args -> val c = (args.firstOrNull() as? JSONObject)?.optJSONObject("candidate") ?: return@on; peer?.addIceCandidate(IceCandidate(c.optString("sdpMid"), c.optInt("sdpMLineIndex"), c.optString("candidate"))) }
    }

    fun end() { socket.emit("call_end", JSONObject().put("targetUserId", targetUserId).put("conversationId", conversationId)); close() }
    fun close() { capturer?.dispose(); peer?.dispose(); localRenderer?.release(); remoteRenderer?.release(); eglBase.release() }

    private fun createPeer(stream: MediaStream) {
        val config = PeerConnection.RTCConfiguration(listOf(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(), PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer()))
        peer = factory.createPeerConnection(config, object : PeerConnection.Observer {
            override fun onIceCandidate(candidate: IceCandidate) { socket.emit("ice_candidate", JSONObject().put("targetUserId", targetUserId).put("candidate", JSONObject().put("sdpMid", candidate.sdpMid).put("sdpMLineIndex", candidate.sdpMLineIndex).put("candidate", candidate.sdp))) }
            override fun onAddStream(stream: MediaStream) { stream.videoTracks.firstOrNull()?.addSink(remoteRenderer) }
            override fun onSignalingChange(p0: PeerConnection.SignalingState?) {}
            override fun onIceConnectionChange(p0: PeerConnection.IceConnectionState?) {}
            override fun onIceConnectionReceivingChange(p0: Boolean) {}
            override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) {}
            override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) {}
            override fun onRemoveStream(p0: MediaStream?) {}
            override fun onDataChannel(p0: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(p0: RtpReceiver?, p1: Array<out MediaStream>?) {}
            override fun onConnectionChange(p0: PeerConnection.PeerConnectionState?) {}
            override fun onStandardizedIceConnectionChange(p0: PeerConnection.IceConnectionState?) {}
            override fun onSelectedCandidatePairChanged(p0: CandidatePairChangeEvent?) {}
            override fun onTrack(p0: RtpTransceiver?) {}
        })
        peer?.addStream(stream)
    }

    private fun sendLocal(desc: SessionDescription) { peer?.setLocalDescription(observer {}, desc) }
    private fun sdpJson(desc: SessionDescription) = JSONObject().put("type", desc.type.canonicalForm()).put("sdp", desc.description)
    private fun observer(onCreate: (SessionDescription) -> Unit) = object : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription) = onCreate(desc)
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {}
        override fun onSetFailure(error: String?) {}
    }
}
