package com.ankush.nearcall.core.network

import com.ankush.nearcall.core.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

@Serializable
data class LinkProfileRequest(
    val displayName: String,
    val phoneNumberE164: String? = null,
    val email: String? = null,
    val allowDiscoveryByPhone: Boolean = true
)

@Serializable
data class ContactMatchRequest(
    val phoneHashesSha256: List<String>
)

@Serializable
data class ContactMatchResult(
    val phoneHashSha256: String,
    val uid: String,
    val displayName: String,
    val availableOnline: Boolean
)

@Serializable
data class ContactMatchResponse(
    val matches: List<ContactMatchResult> = emptyList()
)

@Serializable
data class StartCallRequest(
    val calleeUid: String,
    val audioRoute: AudioRoute = AudioRoute.EARPIECE
)

@Serializable
data class IceServerDto(
    val urls: List<String>,
    val username: String? = null,
    val credential: String? = null
)

@Serializable
data class StartCallResponse(
    val callId: String,
    val quota: QuotaStatus,
    val iceServers: List<IceServerDto> = emptyList(),
    val signalingWsUrl: String
)

@Serializable
data class CallHeartbeatRequest(
    val callId: String
)

@Serializable
data class CallEndRequest(
    val callId: String,
    val endReason: String = "completed",
    val audioRouteUsed: AudioRoute = AudioRoute.EARPIECE
)

@Serializable
data class BlockUserRequest(
    val targetUid: String,
    val blocked: Boolean
)

@Serializable
data class ReportUserRequest(
    val targetUid: String,
    val callId: String? = null,
    val reason: String
)

@Serializable
data class PlayVerifyRequest(
    val productId: String,
    val purchaseToken: String,
    val orderId: String? = null
)

@Serializable
data class PlayVerifyResponse(
    val activated: Boolean,
    val tier: SubscriptionTier,
    val expiryEpochMs: Long? = null,
    val message: String
)

@Serializable
data class FcmTokenRequest(
    val fcmToken: String,
    val platform: String = "android"
)

@Serializable
data class ErrorPayload(
    val error: String? = null,
    val message: String? = null
)

@Serializable
data class CallHistoryResponse(
    val calls: List<CallRecord> = emptyList()
)

@Serializable
data class TransactionsResponse(
    val transactions: List<TransactionRecord> = emptyList()
)

class NearCallApiClient(
    val baseUrlProvider: () -> String,
    val tokenProvider: suspend () -> String?,
    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    fun isBackendConfigured(): Boolean {
        val url = baseUrlProvider().trim()
        return url.startsWith("https://") ||
            url.startsWith("http://localhost") ||
            url.startsWith("http://10.0.2.2") ||
            url.startsWith("http://127.0.0.1")
    }

    suspend inline fun <reified T> executeRequest(
        method: String,
        path: String,
        bodyObj: Any? = null,
        noinline bodySerializer: ((Any) -> String)? = null,
        requiresAuth: Boolean = true
    ): ApiResult<T> = withContext(Dispatchers.IO) {
        val base = baseUrlProvider().trim().trimEnd('/')
        if (base.isEmpty() || !isBackendConfigured()) {
            return@withContext ApiResult.Error("Backend URL is not configured yet. Set NEARCALL_BACKEND_URL in settings or build config.")
        }

        val token = if (requiresAuth) tokenProvider() else null
        if (requiresAuth && token.isNullOrBlank()) {
            return@withContext ApiResult.Error("Sign in required before contacting the NearCall backend.", 401)
        }

        val requestBuilder = Request.Builder().url("$base$path")
        if (!token.isNullOrBlank()) {
            requestBuilder.header("Authorization", "Bearer $token")
        }

        val reqBody = if (bodyObj != null && bodySerializer != null) {
            bodySerializer(bodyObj).toRequestBody("application/json; charset=utf-8".toMediaType())
        } else if (method == "POST" || method == "PUT" || method == "PATCH") {
            "{}".toRequestBody("application/json; charset=utf-8".toMediaType())
        } else {
            null
        }

        when (method) {
            "GET" -> requestBuilder.get()
            "DELETE" -> if (reqBody != null) requestBuilder.delete(reqBody) else requestBuilder.delete()
            "POST" -> requestBuilder.post(reqBody!!)
            "PUT" -> requestBuilder.put(reqBody!!)
            "PATCH" -> requestBuilder.patch(reqBody!!)
        }

        runCatching {
            httpClient.newCall(requestBuilder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val parsedErr = runCatching { json.decodeFromString<ErrorPayload>(raw) }.getOrNull()
                    val msg = parsedErr?.error ?: parsedErr?.message ?: "Request failed (${resp.code})"
                    ApiResult.Error(msg, resp.code)
                } else {
                    val decoded = if (T::class == Unit::class) {
                        @Suppress("UNCHECKED_CAST")
                        Unit as T
                    } else {
                        json.decodeFromString<T>(raw)
                    }
                    ApiResult.Success(decoded)
                }
            }
        }.getOrElse { ex ->
            ApiResult.Error(ex.message ?: "Network error")
        }
    }

    suspend fun getHealth(): ApiResult<Map<String, String>> =
        executeRequest("GET", "/health", requiresAuth = false)

    suspend fun linkProfile(req: LinkProfileRequest): ApiResult<UserProfile> =
        executeRequest("POST", "/api/v1/auth/link-profile", req, { json.encodeToString(req) })

    suspend fun getMyQuota(): ApiResult<QuotaStatus> =
        executeRequest("GET", "/api/v1/quota/me")

    suspend fun matchContacts(hashes: List<String>): ApiResult<ContactMatchResponse> {
        val req = ContactMatchRequest(hashes)
        return executeRequest("POST", "/api/v1/contacts/match", req, { json.encodeToString(req) })
    }

    suspend fun registerFcmToken(token: String): ApiResult<Unit> {
        val req = FcmTokenRequest(token)
        return executeRequest("POST", "/api/v1/users/fcm-token", req, { json.encodeToString(req) })
    }

    suspend fun startCall(req: StartCallRequest): ApiResult<StartCallResponse> =
        executeRequest("POST", "/api/v1/calls/start", req, { json.encodeToString(req) })

    suspend fun sendCallHeartbeat(callId: String): ApiResult<QuotaStatus> {
        val req = CallHeartbeatRequest(callId)
        return executeRequest("POST", "/api/v1/calls/heartbeat", req, { json.encodeToString(req) })
    }

    suspend fun endCall(req: CallEndRequest): ApiResult<CallRecord> =
        executeRequest("POST", "/api/v1/calls/end", req, { json.encodeToString(req) })

    suspend fun getCallHistory(): ApiResult<CallHistoryResponse> =
        executeRequest("GET", "/api/v1/calls/history")

    suspend fun setBlockStatus(targetUid: String, blocked: Boolean): ApiResult<Unit> {
        val req = BlockUserRequest(targetUid, blocked)
        return executeRequest("POST", "/api/v1/users/block", req, { json.encodeToString(req) })
    }

    suspend fun reportUser(targetUid: String, callId: String?, reason: String): ApiResult<Unit> {
        val req = ReportUserRequest(targetUid, callId, reason)
        return executeRequest("POST", "/api/v1/users/report", req, { json.encodeToString(req) })
    }

    suspend fun deleteMyAccount(): ApiResult<Unit> =
        executeRequest("DELETE", "/api/v1/users/me")

    suspend fun submitSupportTicket(req: SupportTicketRequest): ApiResult<SupportTicketItem> =
        executeRequest("POST", "/api/v1/support/tickets", req, { json.encodeToString(req) })

    suspend fun verifyPlayPurchase(req: PlayVerifyRequest): ApiResult<PlayVerifyResponse> =
        executeRequest("POST", "/api/v1/billing/play/verify", req, { json.encodeToString(req) })

    suspend fun getTransactions(): ApiResult<TransactionsResponse> =
        executeRequest("GET", "/api/v1/billing/transactions")
}
