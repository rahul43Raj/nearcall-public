package com.ankush.nearcall.core.network

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

@Serializable
data class SignalingEnvelope(
    val type: String,
    val callId: String,
    val fromUid: String = "",
    val toUid: String = "",
    val sdp: String? = null,
    val candidate: String? = null,
    val sdpMid: String? = null,
    val sdpMLineIndex: Int? = null,
    val reason: String? = null
)

class SignalingWebSocketClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private var webSocket: WebSocket? = null

    private val _events = MutableSharedFlow<SignalingEnvelope>(extraBufferCapacity = 64)
    val events: SharedFlow<SignalingEnvelope> = _events.asSharedFlow()

    private val _connectionOpen = MutableSharedFlow<Boolean>(replay = 1)
    val connectionOpen: SharedFlow<Boolean> = _connectionOpen.asSharedFlow()

    fun connect(wsUrl: String, firebaseIdToken: String) {
        disconnect()
        val normalized = wsUrl
            .replaceFirst("https://", "wss://")
            .replaceFirst("http://", "ws://")
        val request = Request.Builder()
            .url(normalized)
            .header("Authorization", "Bearer $firebaseIdToken")
            .build()

        webSocket = httpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _connectionOpen.tryEmit(true)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching { json.decodeFromString<SignalingEnvelope>(text) }
                    .getOrNull()
                    ?.let { _events.tryEmit(it) }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _connectionOpen.tryEmit(false)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _connectionOpen.tryEmit(false)
                _events.tryEmit(
                    SignalingEnvelope(
                        type = "TRANSPORT_ERROR",
                        callId = "",
                        reason = t.message ?: "Signaling connection failed"
                    )
                )
            }
        })
    }

    fun send(envelope: SignalingEnvelope): Boolean {
        val raw = json.encodeToString(envelope)
        return webSocket?.send(raw) == true
    }

    fun disconnect() {
        webSocket?.close(1000, "Client closed")
        webSocket = null
        _connectionOpen.tryEmit(false)
    }
}
