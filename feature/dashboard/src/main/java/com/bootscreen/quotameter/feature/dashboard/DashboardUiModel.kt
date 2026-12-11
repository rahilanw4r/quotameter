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

data class DashboardCardModel(
    val account: AccountEntity,
    val quota: DashboardQuota,
    val additionalQuotas: List<DashboardQuota> = emptyList()
)

data class DashboardHistoryItem(
    val account: AccountEntity,
    val kind: WindowKind,
    val usedPercent: Int?,
    val dataState: DataState,
    val takenAtEpochMillis: Long
)
