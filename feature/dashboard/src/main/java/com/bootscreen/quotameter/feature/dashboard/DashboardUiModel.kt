package com.bootscreen.quotameter.feature.dashboard

import com.bootscreen.quotameter.core.data.local.AccountEntity
import com.bootscreen.quotameter.core.data.model.DataState
import com.bootscreen.quotameter.core.data.model.WindowKind

data class DashboardQuota(
    val kind: WindowKind,
    val usedPercent: Int?,
    val resetAtEpochSeconds: Long?,
    val dataState: DataState
)

data class DashboardTokenUsage(
    val inputTokens: Long,
    val outputTokens: Long,
    val cachedInputTokens: Long,
    val requests: Long,
    val periodStartEpochSeconds: Long,
    val periodEndEpochSeconds: Long
) {
    val totalTokens: Long get() = inputTokens + outputTokens
}

data class DashboardCardModel(
    val account: AccountEntity,
    val quota: DashboardQuota,
    val additionalQuotas: List<DashboardQuota> = emptyList(),
    val apiUsage: DashboardTokenUsage? = null
)

data class DashboardHistoryItem(
    val account: AccountEntity,
    val kind: WindowKind,
    val usedPercent: Int?,
    val dataState: DataState,
    val takenAtEpochMillis: Long
)
