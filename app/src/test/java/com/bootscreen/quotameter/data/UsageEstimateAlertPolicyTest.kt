package com.bootscreen.quotameter.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageEstimateAlertPolicyTest {
    @Test
    fun notifiesWhenFirstEstimateIsAlreadyAtThreshold() {
        assertTrue(shouldNotifyUsageEstimate(null, 80))
        assertTrue(shouldNotifyUsageEstimate(null, 100))
    }

    @Test
    fun notifiesOnlyWhenCrossingThreshold() {
        assertTrue(shouldNotifyUsageEstimate(79, 80))
        assertTrue(shouldNotifyUsageEstimate(65, 95))
        assertFalse(shouldNotifyUsageEstimate(80, 85))
        assertFalse(shouldNotifyUsageEstimate(95, 100))
    }

    @Test
    fun doesNotNotifyBelowThreshold() {
        assertFalse(shouldNotifyUsageEstimate(null, 79))
        assertFalse(shouldNotifyUsageEstimate(40, 79))
    }

    @Test
    fun canNotifyAgainAfterUsageDropsBelowThreshold() {
        assertTrue(shouldNotifyUsageEstimate(75, 80))
    }
}
