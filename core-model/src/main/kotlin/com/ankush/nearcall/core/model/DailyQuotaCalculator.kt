package com.ankush.nearcall.core.model

import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object DailyQuotaCalculator {
    private val dateFmt: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun bucketDateForEpoch(
        epochMs: Long,
        timezoneId: String = NearCallBrand.DAILY_RESET_TIMEZONE
    ): String {
        val zone = runCatching { ZoneId.of(timezoneId) }
            .getOrElse { ZoneId.of(NearCallBrand.DAILY_RESET_TIMEZONE) }
        return Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate().format(dateFmt)
    }

    fun computeQuotaStatus(
        user: UserProfile,
        serverNowEpochMs: Long,
        freeDailyMinutes: Int = NearCallBrand.DEFAULT_FREE_DAILY_MINUTES,
        timezoneId: String = NearCallBrand.DAILY_RESET_TIMEZONE
    ): QuotaStatus {
        val safeMinutes = freeDailyMinutes.coerceAtLeast(0)
        val totalFreeSeconds = safeMinutes * 60
        val currentBucket = bucketDateForEpoch(serverNowEpochMs, timezoneId)

        val isPremiumActive = user.subscriptionTier != SubscriptionTier.FREE &&
            (user.subscriptionExpiryEpochMs == null || user.subscriptionExpiryEpochMs > serverNowEpochMs)

        val usedToday = if (user.dailyBucketDate == currentBucket) {
            user.dailyUsedSeconds.coerceAtLeast(0)
        } else {
            0
        }

        val remaining = if (isPremiumActive) {
            Int.MAX_VALUE
        } else {
            (totalFreeSeconds - usedToday).coerceAtLeast(0)
        }

        return QuotaStatus(
            freeDailyMinutesLimit = safeMinutes,
            usedSecondsToday = usedToday,
            remainingSecondsToday = remaining,
            bucketDateIst = currentBucket,
            resetTimezone = timezoneId,
            isUnlimited = isPremiumActive,
            subscriptionTier = if (isPremiumActive) user.subscriptionTier else SubscriptionTier.FREE,
            subscriptionExpiryEpochMs = if (isPremiumActive) user.subscriptionExpiryEpochMs else null,
            serverTimestampEpochMs = serverNowEpochMs
        )
    }
}

object ContactPrivacyHasher {
    fun normalizePhoneToE164(raw: String, defaultCountryCode: String = "+91"): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val hasPlus = trimmed.startsWith("+")
        val digits = trimmed.filter { it.isDigit() }
        if (digits.length < 10 || digits.length > 15) return null
        return when {
            hasPlus -> "+$digits"
            digits.length == 10 -> "$defaultCountryCode$digits"
            digits.length == 11 && digits.startsWith("0") -> "$defaultCountryCode${digits.drop(1)}"
            else -> "+$digits"
        }
    }

    fun sha256Hex(normalizedE164: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(normalizedE164.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
