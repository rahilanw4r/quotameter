package com.bootscreen.quotameter.data

import com.bootscreen.quotameter.core.data.local.AccountEntity
import com.bootscreen.quotameter.core.data.local.ApiUsageEntity
import com.bootscreen.quotameter.core.data.model.ConnectionStatus
import com.bootscreen.quotameter.core.data.model.DataState
import com.bootscreen.quotameter.core.data.model.Platform
import com.bootscreen.quotameter.core.data.model.WindowKind
import com.bootscreen.quotameter.feature.dashboard.DashboardHistoryItem
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageCsvExporterTest {
    @Test
    fun exportsQuotaAndApiUsageWithCsvEscaping() {
        val account = AccountEntity(
            id = "account-1",
            platform = Platform.CHATGPT,
            label = "Research, \"Lab\"",
            plan = "API",
            status = ConnectionStatus.CONNECTED,
            lastSyncAtEpochMillis = null
        )
        val history = listOf(
            DashboardHistoryItem(account, WindowKind.WEEKLY, 75, DataState.ESTIMATED, 1_700_000_000_000)
        )
        val apiRows = listOf(
            ApiUsageEntity(
                id = "usage-1",
                accountId = account.id,
                periodStartEpochSeconds = 1_700_000_000,
                periodEndEpochSeconds = 1_700_086_400,
                inputTokens = 100,
                outputTokens = 50,
                cachedInputTokens = 10,
                requests = 3,
                costMicrosUsd = 125_000,
                model = null,
                fetchedAtEpochMillis = 1_700_086_400_000
            )
        )

        val csv = UsageCsvExporter.export(history, apiRows, mapOf(account.id to account))

        assertTrue(csv.contains("\"Research, \"\"Lab\"\"\""))
        assertTrue(csv.contains("\"quota\""))
        assertTrue(csv.contains("\"api_usage\""))
        assertTrue(csv.contains("\"0.125\""))
        assertTrue(csv.startsWith("\"record_type\","))
    }

    @Test
    fun leavesUnreportedCostBlank() {
        val row = ApiUsageEntity(
            id = "usage-2", accountId = "unknown", periodStartEpochSeconds = 1,
            periodEndEpochSeconds = 2, inputTokens = 1, outputTokens = 2,
            cachedInputTokens = 0, requests = 1, costMicrosUsd = null,
            model = null, fetchedAtEpochMillis = 1_000
        )

        val csv = UsageCsvExporter.export(emptyList(), listOf(row), emptyMap())

        assertTrue(csv.contains("\"1\",\"2\",\"0\",\"1\",\"\""))
    }
}
