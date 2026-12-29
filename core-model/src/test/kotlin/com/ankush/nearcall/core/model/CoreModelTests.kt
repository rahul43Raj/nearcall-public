package com.ankush.nearcall.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class CoreModelTests {

    @Test
    fun `daily quota enforces 60 minutes per day in IST and resets after midnight`() {
        val dec28NightIst = Instant.parse("2026-12-28T18:29:00Z").toEpochMilli()
        val dec29MidnightIst = Instant.parse("2026-12-28T18:31:00Z").toEpochMilli()

        val user = UserProfile(
            uid = "u1",
            displayName = "Rahul",
            dailyUsedSeconds = 3600,
            dailyBucketDate = DailyQuotaCalculator.bucketDateForEpoch(dec28NightIst)
        )

        val beforeMidnight = DailyQuotaCalculator.computeQuotaStatus(user, dec28NightIst)
        assertEquals(0, beforeMidnight.remainingSecondsToday)
        assertFalse(beforeMidnight.canStartCall)

        val afterMidnight = DailyQuotaCalculator.computeQuotaStatus(user, dec29MidnightIst)
        assertEquals(3600, afterMidnight.remainingSecondsToday)
        assertEquals(0, afterMidnight.usedSecondsToday)
        assertTrue(afterMidnight.canStartCall)
    }

    @Test
    fun `expired premium reverts user to free 60 minute quota`() {
        val now = 1_700_000_000_000L
        val user = UserProfile(
            uid = "u2",
            displayName = "Priya",
            subscriptionTier = SubscriptionTier.MONTHLY,
            subscriptionExpiryEpochMs = now - 1000L,
            dailyUsedSeconds = 1200,
            dailyBucketDate = DailyQuotaCalculator.bucketDateForEpoch(now)
        )
        val status = DailyQuotaCalculator.computeQuotaStatus(user, now)
        assertFalse(status.isUnlimited)
        assertEquals(SubscriptionTier.FREE, status.subscriptionTier)
        assertEquals(2400, status.remainingSecondsToday)
    }

    @Test
    fun `active premium grants unlimited calling`() {
        val now = 1_700_000_000_000L
        val user = UserProfile(
            uid = "u3",
            displayName = "Member",
            subscriptionTier = SubscriptionTier.YEARLY,
            subscriptionExpiryEpochMs = now + 86_400_000L
        )
        val status = DailyQuotaCalculator.computeQuotaStatus(user, now)
        assertTrue(status.isUnlimited)
        assertTrue(status.canStartCall)
    }

    @Test
    fun `contact phone normalization and sha256 hash are deterministic`() {
        val e1 = ContactPrivacyHasher.normalizePhoneToE164("9876543210")
        val e2 = ContactPrivacyHasher.normalizePhoneToE164("+91 98765-43210")
        val e3 = ContactPrivacyHasher.normalizePhoneToE164("09876543210")
        assertEquals("+919876543210", e1)
        assertEquals(e1, e2)
        assertEquals(e1, e3)
        assertEquals(64, ContactPrivacyHasher.sha256Hex(e1!!).length)
    }
}
