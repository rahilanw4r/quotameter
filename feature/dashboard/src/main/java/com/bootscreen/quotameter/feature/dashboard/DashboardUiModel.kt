package com.bootscreen.quotameter.feature.dashboard

import com.bootscreen.quotameter.core.data.local.AccountEntity
import com.bootscreen.quotameter.core.data.local.ApiUsageEntity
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
    val periodEndEpochSeconds: Long,
    val providerReportedCostMicrosUsd: Long?
) {
    val totalTokens: Long get() = inputTokens + outputTokens
}

/**
 * Combines provider-reported API usage without inventing missing cost values.
 * Cost is available only when every included row contains a provider-reported amount.
 */
fun aggregateApiUsage(rows: List<ApiUsageEntity>): DashboardTokenUsage? {
    if (rows.isEmpty()) return null
    val costValues = rows.map { it.costMicrosUsd }
    val reportedCost = if (costValues.all { it != null }) {
        costValues.filterNotNull().sum()
    } else {
        null
    }
    return DashboardTokenUsage(
        inputTokens = rows.sumOf { it.inputTokens },
        outputTokens = rows.sumOf { it.outputTokens },
        cachedInputTokens = rows.sumOf { it.cachedInputTokens },
        requests = rows.sumOf { it.requests },
        periodStartEpochSeconds = rows.minOf { it.periodStartEpochSeconds },
        periodEndEpochSeconds = rows.maxOf { it.periodEndEpochSeconds },
        providerReportedCostMicrosUsd = reportedCost
    )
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
