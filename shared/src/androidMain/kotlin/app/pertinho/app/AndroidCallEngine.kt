package app.pertinho.app

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import org.webrtc.*

class AndroidCallEngine(private val context: Context) : CallEngine {
    private val egl = EglBase.create()
    private val audio = context.getSystemService(AudioManager::class.java)
    private val factory: PeerConnectionFactory

    private var listener: CallListener? = null
    private var connection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var audioTrack: AudioTrack? = null
    private var videoSource: VideoSource? = null
    private var localVideo: VideoTrack? = null
    private var capturer: CameraVideoCapturer? = null
    private var cameraTexture: SurfaceTextureHelper? = null

    // O vídeo do outro lado chega em uma thread do WebRTC, antes ou depois de a tela existir.
    private val lock = Any()
    private var remoteVideo: VideoTrack? = null
    private var remoteView: SurfaceViewRenderer? = null

    init {
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(context).createInitializationOptions(),
        )
        factory = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(egl.eglBaseContext, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl.eglBaseContext))
            .createPeerConnectionFactory()
    }

    override fun start(video: Boolean, urls: List<String>, username: String, credential: String, listener: CallListener) {
        this.listener = listener
        audio.mode = AudioManager.MODE_IN_COMMUNICATION

        val server = PeerConnection.IceServer.builder(urls).setUsername(username).setPassword(credential).createIceServer()
        val config = PeerConnection.RTCConfiguration(listOf(server)).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            iceTransportsType = PeerConnection.IceTransportsType.RELAY
        }
        val pc = factory.createPeerConnection(config, observer) ?: return listener.onFailed()
        connection = pc

        audioSource = factory.createAudioSource(MediaConstraints())
        audioTrack = factory.createAudioTrack("audio", audioSource).also { pc.addTrack(it, listOf("call")) }
        if (video) startCamera(pc)
    }

    private fun startCamera(pc: PeerConnection) {
        val cameras = Camera2Enumerator(context)
        val name = cameras.deviceNames.firstOrNull(cameras::isFrontFacing) ?: cameras.deviceNames.firstOrNull()
        val source = factory.createVideoSource(false)
        videoSource = source
        localVideo = factory.createVideoTrack("video", source).also { pc.addTrack(it, listOf("call")) }
        if (name == null) return // Sem câmera, ainda recebe o vídeo do outro lado.
        cameraTexture = SurfaceTextureHelper.create("camera", egl.eglBaseContext)
        capturer = cameras.createCapturer(name, null).apply {
            initialize(cameraTexture, context, source.capturerObserver)
            startCapture(1280, 720, 30)
        }
    }

    override fun createOffer() {
        connection?.createOffer(describe, MediaConstraints())
    }

    override fun receiveOffer(sdp: String) {
        connection?.setRemoteDescription(
            object : SdpAdapter() {
                override fun onSetSuccess() {
                    connection?.createAnswer(describe, MediaConstraints())
                }
            },
            SessionDescription(SessionDescription.Type.OFFER, sdp),
        )
    }

    override fun receiveAnswer(sdp: String) {
        connection?.setRemoteDescription(SdpAdapter(), SessionDescription(SessionDescription.Type.ANSWER, sdp))
    }

    override fun addCandidate(sdp: String, sdpMid: String?, sdpMLineIndex: Int) {
        connection?.addIceCandidate(IceCandidate(sdpMid, sdpMLineIndex, sdp))
    }

    override fun setMicrophone(on: Boolean) {
        audioTrack?.setEnabled(on)
    }

    override fun setCamera(on: Boolean) {
        localVideo?.setEnabled(on)
        if (on) capturer?.startCapture(1280, 720, 30) else runCatching { capturer?.stopCapture() }
    }

    override fun flipCamera() {
        capturer?.switchCamera(null)
    }

    @Suppress("DEPRECATION")
    override fun setSpeaker(on: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val speaker = audio.availableCommunicationDevices.find { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            if (on && speaker != null) audio.setCommunicationDevice(speaker) else audio.clearCommunicationDevice()
        } else {
            audio.isSpeakerphoneOn = on
        }
    }

    fun attach(view: SurfaceViewRenderer, local: Boolean) {
        view.init(egl.eglBaseContext, null)
        view.setMirror(local)
        if (local) {
            localVideo?.addSink(view)
        } else synchronized(lock) {
            remoteView = view
            remoteVideo?.addSink(view)
        }
    }

    fun detach(view: SurfaceViewRenderer, local: Boolean) {
        // Depois de close() as faixas já não existem, e mexer nelas lança exceção.
        runCatching {
            if (local) {
                localVideo?.removeSink(view)
            } else synchronized(lock) {
                remoteView = null
                remoteVideo?.removeSink(view)
            }
        }
        view.release()
    }

    @Suppress("DEPRECATION")
    override fun close() {
        listener = null
        runCatching { capturer?.stopCapture() }
        capturer?.dispose()
        cameraTexture?.dispose()
        synchronized(lock) { remoteVideo = null }
        connection?.dispose()
        connection = null
        localVideo?.dispose()
        localVideo = null
        audioTrack?.dispose()
        audioTrack = null
        videoSource?.dispose()
        audioSource?.dispose()
        factory.dispose()
        egl.release()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) audio.clearCommunicationDevice() else audio.isSpeakerphoneOn = false
        audio.mode = AudioManager.MODE_NORMAL
    }

    private val describe = object : SdpAdapter() {
        override fun onCreateSuccess(description: SessionDescription) {
            connection?.setLocalDescription(
                object : SdpAdapter() {
                    override fun onSetSuccess() {
                        listener?.onLocalDescription(description.description)
                    }
                },
                description,
            )
        }
    }

    private open inner class SdpAdapter : SdpObserver {
        override fun onCreateSuccess(description: SessionDescription) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(error: String?) {
            listener?.onFailed()
        }
        override fun onSetFailure(error: String?) {
            listener?.onFailed()
        }
    }

    private val observer = object : PeerConnection.Observer {
        override fun onIceCandidate(candidate: IceCandidate) {
            listener?.onCandidate(candidate.sdp, candidate.sdpMid, candidate.sdpMLineIndex)
        }

        override fun onConnectionChange(state: PeerConnection.PeerConnectionState) {
            when (state) {
                PeerConnection.PeerConnectionState.CONNECTED -> listener?.onConnected()
                PeerConnection.PeerConnectionState.FAILED -> listener?.onFailed()
                else -> Unit
            }
        }

        override fun onTrack(transceiver: RtpTransceiver) {
            val track = transceiver.receiver.track() as? VideoTrack ?: return
            synchronized(lock) {
                remoteVideo = track
                remoteView?.let(track::addSink)
            }
        }

        override fun onSignalingChange(state: PeerConnection.SignalingState?) = Unit
        override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) = Unit
        override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
        override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) = Unit
        override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
        override fun onAddStream(stream: MediaStream?) = Unit
        override fun onRemoveStream(stream: MediaStream?) = Unit
        override fun onDataChannel(channel: DataChannel?) = Unit
        override fun onRenegotiationNeeded() = Unit
    }
}
