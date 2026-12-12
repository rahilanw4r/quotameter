package com.bootscreen.quotameter.data

internal fun shouldNotifyUsageEstimate(previousUsage: Int?, currentUsage: Int): Boolean =
    currentUsage >= 80 && (previousUsage == null || previousUsage < 80)
