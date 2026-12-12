package com.bootscreen.quotameter.feature.dashboard

import com.bootscreen.quotameter.core.data.local.ApiUsageEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ApiUsageAggregationTest {
    @Test
    fun aggregatesProviderReportedCostWhenEveryRowHasIt() {
        val result = aggregateApiUsage(
            listOf(row("a", costMicrosUsd = 125_000), row("b", costMicrosUsd = 375_000))
        )

        assertEquals(500_000L, result?.providerReportedCostMicrosUsd)
        assertEquals(300L, result?.totalTokens)
        assertEquals(5L, result?.requests)
    }

    @Test
    fun leavesCostUnavailableWhenAnyRowDoesNotReportIt() {
        val result = aggregateApiUsage(
            listOf(row("a", costMicrosUsd = 125_000), row("b", costMicrosUsd = null))
        )

        assertNull(result?.providerReportedCostMicrosUsd)
    }

    @Test
    fun returnsNullForNoUsageRows() {
        assertNull(aggregateApiUsage(emptyList()))
    }

    private fun row(id: String, costMicrosUsd: Long?) = ApiUsageEntity(
        id = id,
        accountId = "test-account",
        periodStartEpochSeconds = if (id == "a") 100L else 200L,
        periodEndEpochSeconds = if (id == "a") 150L else 250L,
        inputTokens = 100L,
        outputTokens = 50L,
        cachedInputTokens = 10L,
        requests = 2L,
        costMicrosUsd = costMicrosUsd,
        model = null,
        fetchedAtEpochMillis = 1_000L
    )
}
