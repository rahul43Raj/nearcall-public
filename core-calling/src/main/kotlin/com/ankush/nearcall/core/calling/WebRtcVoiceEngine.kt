package com.ankush.nearcall.core.calling

import android.content.Context
import com.ankush.nearcall.core.network.IceServerDto
import com.ankush.nearcall.core.network.SignalingEnvelope
import com.ankush.nearcall.core.network.SignalingWebSocketClient
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.audio.JavaAudioDeviceModule

class WebRtcVoiceEngine(
    private val context: Context,
    private val signalingClient: SignalingWebSocketClient,
    private val onConnectionStateChanged: (PeerConnection.IceConnectionState) -> Unit,
    private val onError: (String) -> Unit
) {
    private var factory: PeerConnectionFactory? = null
    private var audioDeviceModule: JavaAudioDeviceModule? = null
    private var peerConnection: PeerConnection? = null
    private var localAudioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null

    private var activeCallId: String = ""
    private var localUid: String = ""
    private var peerUid: String = ""

    fun initializeFactoryIfNeeded() {
        if (factory != null) return
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(context.applicationContext)
                .setEnableInternalTracer(false)
                .createInitializationOptions()
        )
        val adm = JavaAudioDeviceModule.builder(context.applicationContext)
            .setUseHardwareAcousticEchoCanceler(true)
            .setUseHardwareNoiseSuppressor(true)
            .createAudioDeviceModule()
        audioDeviceModule = adm
        factory = PeerConnectionFactory.builder()
            .setAudioDeviceModule(adm)
            .createPeerConnectionFactory()
    }

    fun startSession(
        callId: String,
        selfUid: String,
        remoteUid: String,
        iceServers: List<IceServerDto>,
        isCaller: Boolean
    ) {
        initializeFactoryIfNeeded()
        activeCallId = callId
        localUid = selfUid
        peerUid = remoteUid

        val rtcIce = if (iceServers.isEmpty()) {
            listOf(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer())
        } else {
            iceServers.map { dto ->
                val builder = PeerConnection.IceServer.builder(dto.urls)
                if (!dto.username.isNullOrBlank()) builder.setUsername(dto.username)
                if (!dto.credential.isNullOrBlank()) builder.setPassword(dto.credential)
                builder.createIceServer()
            }
        }

        val rtcConfig = PeerConnection.RTCConfiguration(rtcIce).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        val pc = factory?.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onSignalingChange(state: PeerConnection.SignalingState?) {}
            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                state?.let(onConnectionStateChanged)
            }
            override fun onIceConnectionReceivingChange(receiving: Boolean) {}
            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {}
            override fun onIceCandidate(candidate: IceCandidate?) {
                candidate?.let {
                    signalingClient.send(
                        SignalingEnvelope(
                            type = "ICE_CANDIDATE",
                            callId = activeCallId,
                            fromUid = localUid,
                            toUid = peerUid,
                            candidate = it.sdp,
                            sdpMid = it.sdpMid,
                            sdpMLineIndex = it.sdpMLineIndex
                        )
                    )
                }
            }
            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}
            override fun onAddStream(stream: MediaStream?) {}
            override fun onRemoveStream(stream: MediaStream?) {}
            override fun onDataChannel(channel: DataChannel?) {}
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {}
        })

        if (pc == null) {
            onError("Failed to initialize audio PeerConnection.")
            return
        }
        peerConnection = pc

        val audioConstraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
        }
        val source = factory?.createAudioSource(audioConstraints)
        val track = source?.let { factory?.createAudioTrack("NEARCALL_AUDIO", it) }
        localAudioSource = source
        localAudioTrack = track
        track?.setEnabled(true)
        if (track != null) {
            pc.addTrack(track, listOf("NEARCALL_STREAM"))
        }

        if (isCaller) {
            createAndSendOffer()
        }
    }

    private fun createAndSendOffer() {
        val pc = peerConnection ?: return
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
        }
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                if (sdp == null) return
                pc.setLocalDescription(SimpleSdpObserver(), sdp)
                signalingClient.send(
                    SignalingEnvelope(
                        type = "OFFER",
                        callId = activeCallId,
                        fromUid = localUid,
                        toUid = peerUid,
                        sdp = sdp.description
                    )
                )
            }
            override fun onCreateFailure(error: String?) {
                onError(error ?: "Failed to create audio offer")
            }
        }, constraints)
    }

    fun handleRemoteOffer(sdpText: String) {
        val pc = peerConnection ?: return
        val offer = SessionDescription(SessionDescription.Type.OFFER, sdpText)
        pc.setRemoteDescription(object : SimpleSdpObserver() {
            override fun onSetSuccess() {
                val constraints = MediaConstraints().apply {
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                    mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
                }
                pc.createAnswer(object : SimpleSdpObserver() {
                    override fun onCreateSuccess(answer: SessionDescription?) {
                        if (answer == null) return
                        pc.setLocalDescription(SimpleSdpObserver(), answer)
                        signalingClient.send(
                            SignalingEnvelope(
                                type = "ANSWER",
                                callId = activeCallId,
                                fromUid = localUid,
                                toUid = peerUid,
                                sdp = answer.description
                            )
                        )
                    }
                    override fun onCreateFailure(error: String?) {
                        onError(error ?: "Failed to create audio answer")
                    }
                }, constraints)
            }
            override fun onSetFailure(error: String?) {
                onError(error ?: "Invalid remote SDP offer")
            }
        }, offer)
    }

    fun handleRemoteAnswer(sdpText: String) {
        val pc = peerConnection ?: return
        pc.setRemoteDescription(SimpleSdpObserver(), SessionDescription(SessionDescription.Type.ANSWER, sdpText))
    }

    fun handleRemoteIceCandidate(candidate: String, sdpMid: String?, sdpMLineIndex: Int) {
        peerConnection?.addIceCandidate(IceCandidate(sdpMid, sdpMLineIndex, candidate))
    }

    fun setMuted(muted: Boolean) {
        localAudioTrack?.setEnabled(!muted)
    }

    fun closeSession() {
        runCatching {
            peerConnection?.close()
            peerConnection?.dispose()
            localAudioTrack?.dispose()
            localAudioSource?.dispose()
        }
        peerConnection = null
        localAudioTrack = null
        localAudioSource = null
        activeCallId = ""
    }

    fun release() {
        closeSession()
        runCatching {
            audioDeviceModule?.release()
            factory?.dispose()
        }
        audioDeviceModule = null
        factory = null
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(sdp: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {}
        override fun onSetFailure(error: String?) {}
    }
}
