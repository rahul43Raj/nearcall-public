package com.ankush.nearcall.core.network

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class FirestoreOperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

@Serializable
data class FirestoreAuthProviderSummary(
    val providerId: String? = null,
    val email: String? = null
)

@Serializable
data class FirestoreAuthSnapshot(
    val userId: String? = null,
    val email: String? = null,
    val emailVerified: Boolean? = null,
    val isAnonymous: Boolean? = null,
    val tenantId: String? = null,
    val providerInfo: List<FirestoreAuthProviderSummary> = emptyList()
)

@Serializable
data class FirestoreErrorInfo(
    val error: String,
    val operationType: String,
    val path: String? = null,
    val authInfo: FirestoreAuthSnapshot
)

object FirebaseEnvironment {
    private val firestoreErrorJson = Json { encodeDefaults = true }

    fun isConfigured(context: Context): Boolean {
        return FirebaseApp.getApps(context).isNotEmpty() ||
            runCatching { FirebaseApp.initializeApp(context) != null }.getOrDefault(false)
    }

    fun authOrNull(context: Context): FirebaseAuth? {
        return if (isConfigured(context)) runCatching { FirebaseAuth.getInstance() }.getOrNull() else null
    }

    fun firestoreOrNull(context: Context, databaseId: String = "nearcall-db"): FirebaseFirestore? {
        if (!isConfigured(context)) return null
        return runCatching {
            val app = FirebaseApp.getInstance()
            FirebaseFirestore.getInstance(app, databaseId)
        }.getOrNull()
    }

    fun buildFirestoreErrorInfoJson(
        auth: FirebaseAuth?,
        error: Throwable,
        operationType: FirestoreOperationType,
        path: String?
    ): String {
        val u = auth?.currentUser
        val info = FirestoreErrorInfo(
            error = error.message ?: error.toString(),
            operationType = operationType.name.lowercase(),
            path = path,
            authInfo = FirestoreAuthSnapshot(
                userId = u?.uid,
                email = u?.email,
                emailVerified = u?.isEmailVerified,
                isAnonymous = u?.isAnonymous,
                tenantId = u?.tenantId,
                providerInfo = u?.providerData
                    ?.filter { it.providerId != "firebase" }
                    ?.map { FirestoreAuthProviderSummary(providerId = it.providerId, email = it.email) }
                    .orEmpty()
            )
        )
        return firestoreErrorJson.encodeToString(info)
    }
}

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Error(val message: String, val code: Int? = null) : ApiResult<Nothing>()
}
