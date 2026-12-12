package com.bootscreen.quotameter.data

import com.bootscreen.quotameter.core.data.local.ApiUsageEntity
import com.bootscreen.quotameter.core.data.local.AccountEntity
import com.bootscreen.quotameter.feature.dashboard.DashboardHistoryItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Creates a spreadsheet-friendly export of locally stored quota history and API usage. */
internal object UsageCsvExporter {
    private val timestampFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = java.util.TimeZone.getTimeZone("UTC")
    }

    fun export(history: List<DashboardHistoryItem>, apiRows: List<ApiUsageEntity>, accounts: Map<String, AccountEntity>): String {
        val header = listOf(
            "record_type", "account_label", "provider", "window", "data_state",
            "recorded_at_utc", "period_start_utc", "period_end_utc", "used_percent",
            "input_tokens", "output_tokens", "cached_input_tokens", "requests", "cost_usd"
        )
        val lines = mutableListOf(header.joinToString(","))
        history.forEach { item ->
            lines += listOf(
                "quota", item.account.label, item.account.platform.name, item.kind.name,
                item.dataState.name, timestampFormat.format(Date(item.takenAtEpochMillis)),
                "", "", item.usedPercent?.toString().orEmpty(), "", "", "", "", ""
            ).csvRow()
        }
        apiRows.forEach { row ->
            lines += listOf(
                "api_usage", accounts[row.accountId]?.label ?: row.accountId, accounts[row.accountId]?.platform?.name.orEmpty(), "daily", "PROVIDER_REPORTED",
                timestampFormat.format(Date(row.fetchedAtEpochMillis)),
                timestampFormat.format(Date(row.periodStartEpochSeconds * 1000)),
                timestampFormat.format(Date(row.periodEndEpochSeconds * 1000)),
                "", row.inputTokens.toString(), row.outputTokens.toString(),
                row.cachedInputTokens.toString(), row.requests.toString(),
                row.costMicrosUsd?.let {
                    java.math.BigDecimal.valueOf(it, 6).stripTrailingZeros().toPlainString()
                }.orEmpty()
            ).csvRow()
        }
        return lines.joinToString("\n", postfix = "\n")
    }

    private fun List<String>.csvRow(): String = joinToString(",") { value ->
        "\"" + value.replace("\"", "\"\"") + "\""
    }
}
