package com.ankush.nearcall.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class SubscriptionTier {
    FREE,
    MONTHLY,
    YEARLY
}

@Serializable
enum class AuthMethod {
    PHONE_OTP,
    EMAIL,
    GOOGLE
}

@Serializable
data class SubscriptionPlan(
    val id: String,
    val tier: SubscriptionTier,
    val title: String,
    val priceInr: Int,
    val billingCycleLabel: String,
    val playProductId: String,
    val benefits: List<String>
)

object NearCallPlans {
    val monthly = SubscriptionPlan(
        id = "monthly_49",
        tier = SubscriptionTier.MONTHLY,
        title = "Monthly Premium",
        priceInr = 49,
        billingCycleLabel = "₹49 / month",
        playProductId = "nearcall_premium_monthly",
        benefits = listOf(
            "Unlimited internet voice calling",
            "Ad-free experience",
            "Priority phone & ticket support"
        )
    )

    val yearly = SubscriptionPlan(
        id = "yearly_399",
        tier = SubscriptionTier.YEARLY,
        title = "Yearly Premium",
        priceInr = 399,
        billingCycleLabel = "₹399 / year",
        playProductId = "nearcall_premium_yearly",
        benefits = listOf(
            "Unlimited internet voice calling",
            "Save over 32% vs monthly",
            "Ad-free experience & priority support"
        )
    )

    val all = listOf(monthly, yearly)
}

@Serializable
data class UserProfile(
    val uid: String,
    val displayName: String,
    val phoneNumberE164: String? = null,
    val email: String? = null,
    val linkedMethods: List<AuthMethod> = emptyList(),
    val subscriptionTier: SubscriptionTier = SubscriptionTier.FREE,
    val subscriptionExpiryEpochMs: Long? = null,
    val dailyUsedSeconds: Int = 0,
    val dailyBucketDate: String = "",
    val isBlocked: Boolean = false,
    val blockReason: String? = null,
    val allowDiscoveryByPhone: Boolean = true,
    val createdAtEpochMs: Long = 0L
)

@Serializable
data class QuotaStatus(
    val freeDailyMinutesLimit: Int = NearCallBrand.DEFAULT_FREE_DAILY_MINUTES,
    val usedSecondsToday: Int = 0,
    val remainingSecondsToday: Int = NearCallBrand.DEFAULT_FREE_DAILY_MINUTES * 60,
    val bucketDateIst: String = "",
    val resetTimezone: String = NearCallBrand.DAILY_RESET_TIMEZONE,
    val isUnlimited: Boolean = false,
    val subscriptionTier: SubscriptionTier = SubscriptionTier.FREE,
    val subscriptionExpiryEpochMs: Long? = null,
    val serverTimestampEpochMs: Long = 0L
) {
    val canStartCall: Boolean
        get() = isUnlimited || remainingSecondsToday > 0
}

@Serializable
data class ContactEntry(
    val id: String,
    val displayName: String,
    val phoneNumberE164: String? = null,
    val phoneHashSha256: String? = null,
    val nearCallUid: String? = null,
    val isNearCallUser: Boolean = false,
    val isAvailableOnline: Boolean = false,
    val isBlocked: Boolean = false
)

@Serializable
enum class AudioRoute {
    EARPIECE,
    SPEAKER,
    BLUETOOTH
}

@Serializable
data class BluetoothAudioDevice(
    val id: String,
    val name: String,
    val addressMasked: String,
    val isConnected: Boolean,
    val isActiveRoute: Boolean,
    val deviceCategory: String = "Audio Accessory"
)

@Serializable
enum class CallDirection {
    OUTGOING,
    INCOMING,
    MISSED
}

@Serializable
enum class CallLifecycleState {
    IDLE,
    CHECKING_QUOTA,
    DIALING,
    RINGING_INCOMING,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    ENDED,
    REJECTED,
    FAILED
}

@Serializable
data class CallRecord(
    val callId: String,
    val peerUid: String,
    val peerName: String,
    val direction: CallDirection,
    val durationSeconds: Int,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long,
    val audioRouteUsed: AudioRoute = AudioRoute.EARPIECE,
    val endReason: String = "completed"
)

@Serializable
data class ActiveCallUiState(
    val callId: String = "",
    val peerUid: String = "",
    val peerName: String = "",
    val lifecycle: CallLifecycleState = CallLifecycleState.IDLE,
    val durationSeconds: Int = 0,
    val isMuted: Boolean = false,
    val audioRoute: AudioRoute = AudioRoute.EARPIECE,
    val connectedBluetoothName: String? = null,
    val networkStatusLabel: String = "Network-adaptive internet voice",
    val remainingFreeSeconds: Int? = null,
    val errorMessage: String? = null
)

@Serializable
data class SupportTicketRequest(
    val subject: String,
    val message: String,
    val contactPhoneOrEmail: String
)

@Serializable
data class SupportTicketItem(
    val ticketId: String,
    val uid: String,
    val userDisplayName: String,
    val contactInfo: String,
    val subject: String,
    val message: String,
    val status: String,
    val createdAtEpochMs: Long
)

@Serializable
data class TransactionRecord(
    val transactionId: String,
    val planId: String,
    val tier: SubscriptionTier,
    val amountInr: Int,
    val provider: String,
    val providerReference: String,
    val status: String,
    val createdAtEpochMs: Long,
    val expiresAtEpochMs: Long? = null
)
