package com.ankush.nearcall

import android.app.Activity
import android.app.Application
import android.content.Context
import android.provider.ContactsContract
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ankush.nearcall.core.calling.BluetoothAudioRouter
import com.ankush.nearcall.core.calling.CallForegroundService
import com.ankush.nearcall.core.calling.CallNotificationHelper
import com.ankush.nearcall.core.calling.WebRtcVoiceEngine
import com.ankush.nearcall.core.model.*
import com.ankush.nearcall.core.network.*
import com.google.firebase.FirebaseException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.webrtc.PeerConnection
import java.util.concurrent.TimeUnit

private val Context.nearCallPrefs by preferencesDataStore("nearcall_public_prefs")

enum class PublicRoute {
    SPLASH,
    ONBOARDING,
    AUTH,
    HOME,
    CONTACTS,
    RECENT_CALLS,
    BLUETOOTH_AUDIO,
    INCOMING_CALL,
    ACTIVE_CALL,
    PREMIUM,
    CHECKOUT,
    PROFILE,
    SETTINGS,
    SUPPORT_ABOUT
}

data class PublicUiState(
    val route: PublicRoute = PublicRoute.SPLASH,
    val firebaseConfigured: Boolean = false,
    val backendUrl: String = BuildConfig.DEFAULT_BACKEND_URL,
    val backendHealthy: Boolean? = null,
    val isSignedIn: Boolean = false,
    val userProfile: UserProfile? = null,
    val quotaStatus: QuotaStatus = QuotaStatus(),
    val contactsPermissionGranted: Boolean = false,
    val bluetoothPermissionGranted: Boolean = false,
    val micPermissionGranted: Boolean = false,
    val contacts: List<ContactEntry> = emptyList(),
    val recentCalls: List<CallRecord> = emptyList(),
    val transactions: List<TransactionRecord> = emptyList(),
    val pairedBluetoothDevices: List<BluetoothAudioDevice> = emptyList(),
    val activeAudioRoute: AudioRoute = AudioRoute.EARPIECE,
    val activeCall: ActiveCallUiState = ActiveCallUiState(),
    val incomingCallId: String = "",
    val incomingCallerUid: String = "",
    val incomingCallerName: String = "",
    val selectedPlan: SubscriptionPlan = NearCallPlans.monthly,
    val billingEvent: BillingUiEvent = BillingUiEvent.Idle,
    val otpVerificationId: String? = null,
    val statusBanner: String? = null,
    val errorBanner: String? = null,
    val isLoading: Boolean = false
)

class PublicViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val backendUrlKey = stringPreferencesKey("backend_url")

    private val _uiState = MutableStateFlow(
        PublicUiState(
            firebaseConfigured = FirebaseEnvironment.isConfigured(appContext)
        )
    )
    val uiState: StateFlow<PublicUiState> = _uiState.asStateFlow()

    val audioRouter = BluetoothAudioRouter(appContext)
    val playBilling = PlayBillingManager(appContext)
    private val signalingClient = SignalingWebSocketClient()

    private val apiClient = NearCallApiClient(
        baseUrlProvider = { _uiState.value.backendUrl },
        tokenProvider = {
            val auth = FirebaseEnvironment.authOrNull(appContext) ?: return@NearCallApiClient null
            runCatching { auth.currentUser?.getIdToken(false)?.await()?.token }.getOrNull()
        }
    )

    private val voiceEngine = WebRtcVoiceEngine(
        context = appContext,
        signalingClient = signalingClient,
        onConnectionStateChanged = { iceState ->
            val mapped = when (iceState) {
                PeerConnection.IceConnectionState.CONNECTED,
                PeerConnection.IceConnectionState.COMPLETED -> CallLifecycleState.CONNECTED
                PeerConnection.IceConnectionState.DISCONNECTED -> CallLifecycleState.RECONNECTING
                PeerConnection.IceConnectionState.FAILED -> CallLifecycleState.FAILED
                PeerConnection.IceConnectionState.CLOSED -> CallLifecycleState.ENDED
                else -> _uiState.value.activeCall.lifecycle
            }
            _uiState.update {
                it.copy(
                    activeCall = it.activeCall.copy(
                        lifecycle = mapped,
                        networkStatusLabel = when (mapped) {
                            CallLifecycleState.CONNECTED -> "Connected · Network-adaptive voice"
                            CallLifecycleState.RECONNECTING -> "Reconnecting audio..."
                            CallLifecycleState.FAILED -> "Call connection lost"
                            else -> it.activeCall.networkStatusLabel
                        }
                    )
                )
            }
            if (mapped == CallLifecycleState.CONNECTED) {
                startCallTimers()
            }
        },
        onError = { err ->
            _uiState.update {
                it.copy(activeCall = it.activeCall.copy(lifecycle = CallLifecycleState.FAILED, errorMessage = err))
            }
        }
    )

    private var timerJob: Job? = null
    private var heartbeatJob: Job? = null
    private var resendToken: PhoneAuthProvider.ForceResendingToken? = null
    private var userDocListener: ListenerRegistration? = null

    init {
        viewModelScope.launch {
            appContext.nearCallPrefs.data.firstOrNull()?.get(backendUrlKey)?.let { savedUrl ->
                if (savedUrl.isNotBlank()) {
                    _uiState.update { it.copy(backendUrl = savedUrl) }
                }
            }
            observeSignaling()
            observeBilling()
            observeBluetooth()
            delay(900)
            refreshSessionOnStartup()
        }
    }

    private fun observeBluetooth() {
        viewModelScope.launch {
            audioRouter.pairedDevices.collect { devices ->
                val activeBt = devices.firstOrNull { it.isActiveRoute }?.name
                _uiState.update {
                    it.copy(
                        pairedBluetoothDevices = devices,
                        activeCall = it.activeCall.copy(connectedBluetoothName = activeBt)
                    )
                }
            }
        }
        viewModelScope.launch {
            audioRouter.activeRoute.collect { route ->
                _uiState.update {
                    it.copy(
                        activeAudioRoute = route,
                        activeCall = it.activeCall.copy(audioRoute = route)
                    )
                }
            }
        }
    }

    private fun observeBilling() {
        viewModelScope.launch {
            playBilling.state.collect { event ->
                _uiState.update { it.copy(billingEvent = event) }
                if (event is BillingUiEvent.PurchasePendingServerVerification) {
                    verifyPurchaseWithServer(event.productId, event.purchaseToken, event.orderId)
                }
            }
        }
    }

    private fun observeSignaling() {
        viewModelScope.launch {
            signalingClient.events.collect { env ->
                when (env.type) {
                    "INCOMING_CALL" -> {
                        _uiState.update {
                            it.copy(
                                route = PublicRoute.INCOMING_CALL,
                                incomingCallId = env.callId,
                                incomingCallerUid = env.fromUid,
                                incomingCallerName = env.reason ?: "NearCall Member"
                            )
                        }
                    }
                    "OFFER" -> env.sdp?.let { voiceEngine.handleRemoteOffer(it) }
                    "ANSWER" -> env.sdp?.let { voiceEngine.handleRemoteAnswer(it) }
                    "ICE_CANDIDATE" -> {
                        val cand = env.candidate
                        val idx = env.sdpMLineIndex
                        if (cand != null && idx != null) {
                            voiceEngine.handleRemoteIceCandidate(cand, env.sdpMid, idx)
                        }
                    }
                    "QUOTA_EXCEEDED" -> {
                        endActiveCall("daily_limit_reached")
                        _uiState.update {
                            it.copy(errorBanner = "Daily 60-minute free calling allowance reached.")
                        }
                    }
                    "CALL_END", "CALL_REJECT" -> {
                        cleanupLocalCallSession(CallLifecycleState.ENDED)
                    }
                }
            }
        }
    }

    fun refreshSessionOnStartup() {
        val auth = FirebaseEnvironment.authOrNull(appContext)
        val currentUser = auth?.currentUser
        _uiState.update {
            it.copy(
                firebaseConfigured = FirebaseEnvironment.isConfigured(appContext),
                isSignedIn = currentUser != null,
                route = if (currentUser != null) PublicRoute.HOME else PublicRoute.ONBOARDING
            )
        }
        if (currentUser != null) {
            startFirestoreObservers(currentUser.uid)
            syncBackendState()
        }
        checkBackendHealth()
    }

    fun navigate(route: PublicRoute) {
        _uiState.update { it.copy(route = route, errorBanner = null) }
    }

    fun clearBanners() {
        _uiState.update { it.copy(statusBanner = null, errorBanner = null) }
    }

    fun updatePermissionFlags(contacts: Boolean, bluetooth: Boolean, mic: Boolean) {
        _uiState.update {
            it.copy(
                contactsPermissionGranted = contacts,
                bluetoothPermissionGranted = bluetooth,
                micPermissionGranted = mic
            )
        }
        if (bluetooth) audioRouter.refreshAudioDevices()
    }

    fun updateBackendUrl(newUrl: String) {
        viewModelScope.launch {
            val cleaned = newUrl.trim()
            appContext.nearCallPrefs.edit { it[backendUrlKey] = cleaned }
            _uiState.update { it.copy(backendUrl = cleaned, statusBanner = "Backend URL updated.") }
            checkBackendHealth()
        }
    }

    fun checkBackendHealth() {
        viewModelScope.launch {
            if (!apiClient.isBackendConfigured()) {
                _uiState.update { it.copy(backendHealthy = false) }
                return@launch
            }
            when (val res = apiClient.getHealth()) {
                is ApiResult.Success -> _uiState.update { it.copy(backendHealthy = true) }
                is ApiResult.Error -> _uiState.update { it.copy(backendHealthy = false) }
            }
        }
    }

    fun sendPhoneOtp(activity: Activity, rawPhone: String) {
        val auth = FirebaseEnvironment.authOrNull(appContext)
        if (auth == null) {
            _uiState.update {
                it.copy(errorBanner = "Firebase is not configured in this build yet. Add google-services.json and rebuild.")
            }
            return
        }
        val e164 = ContactPrivacyHasher.normalizePhoneToE164(rawPhone)
        if (e164 == null) {
            _uiState.update { it.copy(errorBanner = "Enter a valid 10-digit or E.164 phone number.") }
            return
        }
        _uiState.update { it.copy(isLoading = true, errorBanner = null) }
        val options = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(e164)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                    signInOrLinkPhoneCredential(credential)
                }

                override fun onVerificationFailed(e: FirebaseException) {
                    _uiState.update { it.copy(isLoading = false, errorBanner = mapAuthError(e.message, "OTP send failed")) }
                }

                override fun onCodeSent(verificationId: String, token: PhoneAuthProvider.ForceResendingToken) {
                    resendToken = token
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            otpVerificationId = verificationId,
                            statusBanner = "OTP sent to $e164"
                        )
                    }
                }
            })
            .build()
        PhoneAuthProvider.verifyPhoneNumber(options)
    }

    fun verifyPhoneOtp(code: String) {
        val verId = _uiState.value.otpVerificationId
        if (verId.isNullOrBlank() || code.trim().length < 6) {
            _uiState.update { it.copy(errorBanner = "Enter the 6-digit OTP code.") }
            return
        }
        val credential = PhoneAuthProvider.getCredential(verId, code.trim())
        signInOrLinkPhoneCredential(credential)
    }

    private fun signInOrLinkPhoneCredential(credential: PhoneAuthCredential) {
        val auth = FirebaseEnvironment.authOrNull(appContext) ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            runCatching {
                val existing = auth.currentUser
                if (existing != null) {
                    existing.linkWithCredential(credential).await()
                } else {
                    auth.signInWithCredential(credential).await()
                }
            }.onSuccess {
                onAuthenticated()
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorBanner = mapAuthError(err.message, "Phone sign-in failed")) }
            }
        }
    }

    fun signInWithEmail(email: String, password: String, createAccount: Boolean, displayName: String) {
        val auth = FirebaseEnvironment.authOrNull(appContext)
        if (auth == null) {
            _uiState.update {
                it.copy(errorBanner = "Firebase is not configured in this build yet. Add google-services.json and rebuild.")
            }
            return
        }
        val cleanEmail = email.trim()
        if (!cleanEmail.contains("@") || password.length < 6) {
            _uiState.update { it.copy(errorBanner = "Enter a valid email and password (min 6 characters).") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            runCatching {
                val current = auth.currentUser
                if (current != null && createAccount) {
                    current.linkWithCredential(EmailAuthProvider.getCredential(cleanEmail, password)).await()
                } else if (createAccount) {
                    auth.createUserWithEmailAndPassword(cleanEmail, password).await()
                } else {
                    auth.signInWithEmailAndPassword(cleanEmail, password).await()
                }
            }.onSuccess {
                onAuthenticated(preferredName = displayName.trim().ifBlank { null })
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorBanner = mapAuthError(err.message, "Email login failed")) }
            }
        }
    }

    private fun mapAuthError(raw: String?, fallback: String): String {
        val msg = raw.orEmpty()
        return when {
            msg.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ||
                msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ->
                "This sign-in method is not turned on yet in Firebase Console -> Authentication -> Sign-in method (Google Sign-In is active; toggle Email/Password and Phone ON to use them)."
            else -> msg.ifBlank { fallback }
        }
    }

    fun signInWithGoogle(activity: Activity) {
        val auth = FirebaseEnvironment.authOrNull(appContext)
        if (auth == null) {
            _uiState.update {
                it.copy(errorBanner = "Firebase is not configured in this build yet. Add google-services.json and rebuild.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            runCatching {
                val pending = auth.pendingAuthResult?.await()
                if (pending != null) {
                    pending
                } else {
                    val provider = OAuthProvider.newBuilder("google.com")
                        .addCustomParameter("prompt", "select_account")
                        .build()
                    val current = auth.currentUser
                    if (current != null) {
                        current.startActivityForLinkWithProvider(activity, provider).await()
                    } else {
                        auth.startActivityForSignInWithProvider(activity, provider).await()
                    }
                }
            }.onSuccess { res ->
                val name = res.user?.displayName?.trim()?.ifBlank { null }
                onAuthenticated(preferredName = name)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isLoading = false, errorBanner = mapAuthError(err.message, "Google Sign-In failed"))
                }
            }
        }
    }

    fun sendPasswordReset(email: String) {
        val auth = FirebaseEnvironment.authOrNull(appContext)
        if (auth == null) {
            _uiState.update { it.copy(errorBanner = "Firebase is not configured yet.") }
            return
        }
        val clean = email.trim()
        if (!clean.contains("@")) {
            _uiState.update { it.copy(errorBanner = "Enter your registered email address to reset password.") }
            return
        }
        viewModelScope.launch {
            runCatching { auth.sendPasswordResetEmail(clean).await() }
                .onSuccess { _uiState.update { it.copy(statusBanner = "Password reset link sent to $clean.") } }
                .onFailure { e -> _uiState.update { it.copy(errorBanner = mapAuthError(e.message, "Reset failed")) } }
        }
    }

    private fun onAuthenticated(preferredName: String? = null) {
        val auth = FirebaseEnvironment.authOrNull(appContext) ?: return
        val user = auth.currentUser ?: return
        viewModelScope.launch {
            val methods = mutableListOf<AuthMethod>()
            if (!user.phoneNumber.isNullOrBlank()) methods.add(AuthMethod.PHONE_OTP)
            if (!user.email.isNullOrBlank()) methods.add(AuthMethod.EMAIL)
            if (user.providerData.any { it.providerId == "google.com" } && !methods.contains(AuthMethod.GOOGLE)) {
                methods.add(AuthMethod.GOOGLE)
            }

            if (apiClient.isBackendConfigured()) {
                val res = apiClient.linkProfile(
                    LinkProfileRequest(
                        displayName = preferredName ?: user.displayName ?: "NearCall User",
                        phoneNumberE164 = user.phoneNumber,
                        email = user.email
                    )
                )
                if (res is ApiResult.Success) {
                    _uiState.update { it.copy(userProfile = res.data) }
                }
                runCatching { FirebaseMessaging.getInstance().token.await() }
                    .getOrNull()
                    ?.let { apiClient.registerFcmToken(it) }
            }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    isSignedIn = true,
                    otpVerificationId = null,
                    route = PublicRoute.HOME,
                    userProfile = it.userProfile ?: UserProfile(
                        uid = user.uid,
                        displayName = preferredName ?: user.displayName ?: "NearCall Member",
                        phoneNumberE164 = user.phoneNumber,
                        email = user.email,
                        linkedMethods = methods
                    )
                )
            }
            startFirestoreObservers(user.uid)
            syncBackendState()
        }
    }

    private fun startFirestoreObservers(uid: String) {
        stopFirestoreObservers()
        val auth = FirebaseEnvironment.authOrNull(appContext)
        val db = FirebaseEnvironment.firestoreOrNull(appContext, "nearcall-db") ?: return

        userDocListener = db.collection("users_private")
            .document(uid)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    val isPermDenied = err.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                        err.message.orEmpty().contains("Missing or insufficient permissions", ignoreCase = true)
                    if (isPermDenied) {
                        val jsonErr = FirebaseEnvironment.buildFirestoreErrorInfoJson(
                            auth = auth,
                            error = err,
                            operationType = FirestoreOperationType.GET,
                            path = "users_private/$uid"
                        )
                        android.util.Log.e("NearCallFirestore", "Firestore Error: $jsonErr")
                        _uiState.update { it.copy(errorBanner = jsonErr) }
                    }
                    return@addSnapshotListener
                }
                if (snap == null || !snap.exists()) return@addSnapshotListener
                val tierName = snap.getString("subscriptionTier")
                val tier = SubscriptionTier.entries.firstOrNull { it.name == tierName } ?: SubscriptionTier.FREE
                val expiry = snap.getLong("subscriptionExpiryEpochMs")
                val dailyUsed = (snap.getLong("dailyUsedSeconds") ?: 0L).toInt()
                val bucket = snap.getString("dailyBucketDate").orEmpty()
                val blocked = snap.getBoolean("isBlocked") ?: false
                val blockReason = snap.getString("blockReason")
                val name = snap.getString("displayName")
                val email = snap.getString("email")
                val phone = snap.getString("phoneNumberE164")
                val current = _uiState.value.userProfile
                val updatedProfile = UserProfile(
                    uid = uid,
                    displayName = name ?: current?.displayName ?: "NearCall Member",
                    phoneNumberE164 = phone ?: current?.phoneNumberE164,
                    email = email ?: current?.email,
                    linkedMethods = current?.linkedMethods ?: emptyList(),
                    subscriptionTier = tier,
                    subscriptionExpiryEpochMs = expiry,
                    dailyUsedSeconds = dailyUsed,
                    dailyBucketDate = bucket,
                    isBlocked = blocked,
                    blockReason = blockReason,
                    allowDiscoveryByPhone = snap.getBoolean("allowDiscoveryByPhone") ?: true,
                    createdAtEpochMs = snap.getLong("createdAtEpochMs") ?: current?.createdAtEpochMs ?: 0L
                )
                val quota = DailyQuotaCalculator.computeQuotaStatus(
                    user = updatedProfile,
                    serverNowEpochMs = System.currentTimeMillis()
                )
                _uiState.update {
                    it.copy(
                        userProfile = updatedProfile,
                        quotaStatus = quota
                    )
                }
            }

        db.collection("app_config")
            .document("global")
            .get()
            .addOnSuccessListener { snap ->
                val banner = snap.getString("announcementBanner").orEmpty().trim()
                if (banner.isNotBlank() && _uiState.value.statusBanner == null) {
                    _uiState.update { it.copy(statusBanner = banner) }
                }
            }
            .addOnFailureListener { err ->
                val isPermDenied = (err is FirebaseFirestoreException && err.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) ||
                    err.message.orEmpty().contains("Missing or insufficient permissions", ignoreCase = true)
                if (isPermDenied) {
                    val jsonErr = FirebaseEnvironment.buildFirestoreErrorInfoJson(
                        auth = auth,
                        error = err,
                        operationType = FirestoreOperationType.GET,
                        path = "app_config/global"
                    )
                    android.util.Log.e("NearCallFirestore", "Firestore Error: $jsonErr")
                    _uiState.update { it.copy(errorBanner = jsonErr) }
                }
            }
    }

    private fun stopFirestoreObservers() {
        userDocListener?.remove()
        userDocListener = null
    }

    fun syncBackendState() {
        viewModelScope.launch {
            if (!apiClient.isBackendConfigured()) return@launch
            when (val q = apiClient.getMyQuota()) {
                is ApiResult.Success -> _uiState.update { it.copy(quotaStatus = q.data) }
                is ApiResult.Error -> _uiState.update { it.copy(errorBanner = q.message) }
            }
            when (val h = apiClient.getCallHistory()) {
                is ApiResult.Success -> _uiState.update { it.copy(recentCalls = h.data.calls) }
                is ApiResult.Error -> {}
            }
            when (val tx = apiClient.getTransactions()) {
                is ApiResult.Success -> _uiState.update { it.copy(transactions = tx.data.transactions) }
                is ApiResult.Error -> {}
            }
        }
    }

    fun loadPhoneContactsAndMatch() {
        if (!_uiState.value.contactsPermissionGranted) {
            _uiState.update { it.copy(errorBanner = "Contacts permission is needed to read your phone book.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val local = readPhoneContactsFromDevice()
            val hashes = local.mapNotNull { it.phoneHashSha256 }.distinct().take(250)
            val matchedByHash = if (hashes.isNotEmpty() && apiClient.isBackendConfigured()) {
                when (val res = apiClient.matchContacts(hashes)) {
                    is ApiResult.Success -> res.data.matches.associateBy { it.phoneHashSha256 }
                    is ApiResult.Error -> emptyMap()
                }
            } else {
                emptyMap()
            }
            val merged = local.map { item ->
                val match = item.phoneHashSha256?.let { matchedByHash[it] }
                if (match != null) {
                    item.copy(
                        nearCallUid = match.uid,
                        isNearCallUser = true,
                        isAvailableOnline = match.availableOnline
                    )
                } else item
            }
            _uiState.update { it.copy(isLoading = false, contacts = merged) }
        }
    }

    private suspend fun readPhoneContactsFromDevice(): List<ContactEntry> = withContext(Dispatchers.IO) {
        val list = mutableListOf<ContactEntry>()
        val seen = mutableSetOf<String>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        runCatching {
            appContext.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameCol = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numCol = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val id = cursor.getString(idCol) ?: continue
                    val name = cursor.getString(nameCol) ?: "Unknown"
                    val raw = cursor.getString(numCol) ?: continue
                    val e164 = ContactPrivacyHasher.normalizePhoneToE164(raw) ?: continue
                    if (seen.add(e164)) {
                        list.add(
                            ContactEntry(
                                id = id,
                                displayName = name,
                                phoneNumberE164 = e164,
                                phoneHashSha256 = ContactPrivacyHasher.sha256Hex(e164)
                            )
                        )
                    }
                }
            }
        }
        list
    }

    fun selectAudioRoute(route: AudioRoute) {
        val ok = audioRouter.selectRoute(route)
        if (!ok && route == AudioRoute.BLUETOOTH) {
            _uiState.update { it.copy(errorBanner = "No paired Bluetooth headset or car audio connected.") }
        }
    }

    fun startVoiceCall(peerUid: String, peerName: String) {
        if (!_uiState.value.micPermissionGranted) {
            _uiState.update { it.copy(errorBanner = "Microphone permission is required for voice calls.") }
            return
        }
        if (!apiClient.isBackendConfigured()) {
            _uiState.update {
                it.copy(errorBanner = "Cannot place call: NearCall backend is not configured yet.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    route = PublicRoute.ACTIVE_CALL,
                    activeCall = ActiveCallUiState(
                        peerUid = peerUid,
                        peerName = peerName,
                        lifecycle = CallLifecycleState.CHECKING_QUOTA,
                        audioRoute = _uiState.value.activeAudioRoute
                    )
                )
            }
            when (val startRes = apiClient.startCall(StartCallRequest(peerUid, _uiState.value.activeAudioRoute))) {
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            route = PublicRoute.HOME,
                            errorBanner = startRes.message,
                            activeCall = ActiveCallUiState()
                        )
                    }
                }
                is ApiResult.Success -> {
                    val data = startRes.data
                    val token = FirebaseEnvironment.authOrNull(appContext)
                        ?.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
                    val selfUid = _uiState.value.userProfile?.uid.orEmpty()

                    CallForegroundService.start(appContext, peerName)
                    audioRouter.selectRoute(_uiState.value.activeAudioRoute)
                    signalingClient.connect(data.signalingWsUrl, token)
                    voiceEngine.startSession(
                        callId = data.callId,
                        selfUid = selfUid,
                        remoteUid = peerUid,
                        iceServers = data.iceServers,
                        isCaller = true
                    )
                    _uiState.update {
                        it.copy(
                            quotaStatus = data.quota,
                            activeCall = it.activeCall.copy(
                                callId = data.callId,
                                lifecycle = CallLifecycleState.DIALING,
                                remainingFreeSeconds = if (data.quota.isUnlimited) null else data.quota.remainingSecondsToday
                            )
                        )
                    }
                }
            }
        }
    }

    fun handleIncomingPushIntent(callId: String, callerUid: String, callerName: String) {
        _uiState.update {
            it.copy(
                route = PublicRoute.INCOMING_CALL,
                incomingCallId = callId,
                incomingCallerUid = callerUid,
                incomingCallerName = callerName
            )
        }
    }

    fun answerIncomingCall() {
        val state = _uiState.value
        CallNotificationHelper.dismissIncomingCallNotification(appContext)
        if (!state.micPermissionGranted) {
            _uiState.update { it.copy(errorBanner = "Grant Microphone permission to answer.") }
            return
        }
        viewModelScope.launch {
            val token = FirebaseEnvironment.authOrNull(appContext)
                ?.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
            val wsUrl = "${state.backendUrl.trimEnd('/')}/ws/signaling"
            CallForegroundService.start(appContext, state.incomingCallerName)
            audioRouter.selectRoute(state.activeAudioRoute)
            signalingClient.connect(wsUrl, token)
            voiceEngine.startSession(
                callId = state.incomingCallId,
                selfUid = state.userProfile?.uid.orEmpty(),
                remoteUid = state.incomingCallerUid,
                iceServers = emptyList(),
                isCaller = false
            )
            signalingClient.send(
                SignalingEnvelope(
                    type = "CALL_ACCEPT",
                    callId = state.incomingCallId,
                    fromUid = state.userProfile?.uid.orEmpty(),
                    toUid = state.incomingCallerUid
                )
            )
            _uiState.update {
                it.copy(
                    route = PublicRoute.ACTIVE_CALL,
                    activeCall = ActiveCallUiState(
                        callId = state.incomingCallId,
                        peerUid = state.incomingCallerUid,
                        peerName = state.incomingCallerName,
                        lifecycle = CallLifecycleState.CONNECTING,
                        audioRoute = state.activeAudioRoute
                    )
                )
            }
        }
    }

    fun declineIncomingCall() {
        val state = _uiState.value
        CallNotificationHelper.dismissIncomingCallNotification(appContext)
        signalingClient.send(
            SignalingEnvelope(
                type = "CALL_REJECT",
                callId = state.incomingCallId,
                fromUid = state.userProfile?.uid.orEmpty(),
                toUid = state.incomingCallerUid
            )
        )
        _uiState.update { it.copy(route = PublicRoute.HOME, incomingCallId = "") }
    }

    fun toggleMute() {
        val next = !_uiState.value.activeCall.isMuted
        voiceEngine.setMuted(next)
        _uiState.update { it.copy(activeCall = it.activeCall.copy(isMuted = next)) }
    }

    fun endActiveCall(reason: String = "completed") {
        val active = _uiState.value.activeCall
        if (active.callId.isNotBlank()) {
            signalingClient.send(
                SignalingEnvelope(
                    type = "CALL_END",
                    callId = active.callId,
                    fromUid = _uiState.value.userProfile?.uid.orEmpty(),
                    toUid = active.peerUid,
                    reason = reason
                )
            )
            viewModelScope.launch {
                apiClient.endCall(CallEndRequest(active.callId, reason, active.audioRoute))
                syncBackendState()
            }
        }
        cleanupLocalCallSession(CallLifecycleState.ENDED)
    }

    private fun startCallTimers() {
        timerJob?.cancel()
        heartbeatJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                _uiState.update {
                    val rem = it.activeCall.remainingFreeSeconds?.let { r -> (r - 1).coerceAtLeast(0) }
                    it.copy(
                        activeCall = it.activeCall.copy(
                            durationSeconds = it.activeCall.durationSeconds + 1,
                            remainingFreeSeconds = rem
                        )
                    )
                }
            }
        }
        heartbeatJob = viewModelScope.launch {
            while (true) {
                delay(15_000)
                val callId = _uiState.value.activeCall.callId
                if (callId.isBlank()) break
                when (val res = apiClient.sendCallHeartbeat(callId)) {
                    is ApiResult.Success -> {
                        _uiState.update { it.copy(quotaStatus = res.data) }
                        if (!res.data.canStartCall) {
                            endActiveCall("daily_limit_reached")
                            _uiState.update {
                                it.copy(errorBanner = "Daily 60-minute free allowance exhausted.")
                            }
                            break
                        }
                    }
                    is ApiResult.Error -> {
                        if (res.code == 403 || res.code == 402) {
                            endActiveCall("quota_enforced")
                            break
                        }
                    }
                }
            }
        }
    }

    private fun cleanupLocalCallSession(finalState: CallLifecycleState) {
        timerJob?.cancel()
        heartbeatJob?.cancel()
        voiceEngine.closeSession()
        signalingClient.disconnect()
        audioRouter.resetAfterCall()
        CallForegroundService.stop(appContext)
        _uiState.update {
            it.copy(
                route = PublicRoute.HOME,
                activeCall = ActiveCallUiState(lifecycle = finalState)
            )
        }
    }

    fun selectPlanAndOpenCheckout(plan: SubscriptionPlan) {
        _uiState.update { it.copy(selectedPlan = plan, route = PublicRoute.CHECKOUT) }
        playBilling.connectAndQueryProducts()
    }

    fun launchPlayBillingPurchase(activity: Activity) {
        val ready = _uiState.value.billingEvent as? BillingUiEvent.Ready
        val targetId = _uiState.value.selectedPlan.playProductId
        val details = ready?.products?.firstOrNull { it.productId == targetId }
        if (details == null) {
            _uiState.update {
                it.copy(errorBanner = "Google Play product '$targetId' is not live on Play Console yet.")
            }
            return
        }
        playBilling.launchSubscriptionFlow(activity, details)
    }

    private fun verifyPurchaseWithServer(productId: String, purchaseToken: String, orderId: String?) {
        viewModelScope.launch {
            when (val res = apiClient.verifyPlayPurchase(PlayVerifyRequest(productId, purchaseToken, orderId))) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            statusBanner = res.data.message,
                            route = PublicRoute.PREMIUM
                        )
                    }
                    syncBackendState()
                }
                is ApiResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun submitSupportTicket(subject: String, message: String, contact: String) {
        if (subject.trim().length < 3 || message.trim().length < 10) {
            _uiState.update { it.copy(errorBanner = "Enter a clear subject and issue description.") }
            return
        }
        viewModelScope.launch {
            when (val res = apiClient.submitSupportTicket(SupportTicketRequest(subject.trim(), message.trim(), contact.trim()))) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(statusBanner = "Support ticket #${res.data.ticketId.take(8)} submitted.")
                }
                is ApiResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun toggleBlockUser(targetUid: String, blocked: Boolean) {
        viewModelScope.launch {
            when (val res = apiClient.setBlockStatus(targetUid, blocked)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(statusBanner = if (blocked) "User blocked." else "User unblocked.")
                }
                is ApiResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun reportAbuse(targetUid: String, callId: String?, reason: String) {
        viewModelScope.launch {
            when (val res = apiClient.reportUser(targetUid, callId, reason)) {
                is ApiResult.Success -> _uiState.update { it.copy(statusBanner = "Report submitted for review.") }
                is ApiResult.Error -> _uiState.update { it.copy(errorBanner = res.message) }
            }
        }
    }

    fun deleteAccount() {
        viewModelScope.launch {
            val auth = FirebaseEnvironment.authOrNull(appContext)
            if (apiClient.isBackendConfigured()) {
                when (val res = apiClient.deleteMyAccount()) {
                    is ApiResult.Error -> {
                        _uiState.update { it.copy(errorBanner = res.message) }
                        return@launch
                    }
                    is ApiResult.Success -> {}
                }
            }
            stopFirestoreObservers()
            runCatching { auth?.currentUser?.delete()?.await() }
            auth?.signOut()
            _uiState.update {
                PublicUiState(
                    route = PublicRoute.AUTH,
                    firebaseConfigured = it.firebaseConfigured,
                    backendUrl = it.backendUrl,
                    statusBanner = "Account deleted."
                )
            }
        }
    }

    fun signOut() {
        stopFirestoreObservers()
        cleanupLocalCallSession(CallLifecycleState.IDLE)
        FirebaseEnvironment.authOrNull(appContext)?.signOut()
        _uiState.update {
            it.copy(
                isSignedIn = false,
                userProfile = null,
                route = PublicRoute.AUTH
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopFirestoreObservers()
        playBilling.destroy()
        voiceEngine.release()
    }
}
