package com.bootscreen.quotameter.data

import com.bootscreen.quotameter.core.data.local.ApiUsageEntity
import com.bootscreen.quotameter.core.data.model.Platform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URLEncoder
import java.time.Instant
import java.time.temporal.ChronoUnit

data class AccountConnectionResult(val usageRows: List<ApiUsageEntity>, val message: String, val usageAnalyticsAvailable: Boolean)
class ProviderApiException(val statusCode: Int, message: String) : IllegalStateException("HTTP $statusCode: $message")

/** Uses documented API credentials only. Consumer subscription sessions are not supported. */
class ApiUsageClient {
    suspend fun connect(accountId: String, platform: Platform, secret: String, days: Int = 30): AccountConnectionResult =
        withContext(Dispatchers.IO) {
            require(secret.isNotBlank()) { "API key is empty." }
            require(days in 1..31) { "Choose between 1 and 31 days." }
            when (platform) {
                Platform.CLAUDE -> connectAnthropic(accountId, secret, days)
                Platform.CHATGPT -> connectOpenAi(accountId, secret, days, "OpenAI API")
                Platform.CODEX -> {
                    validateOpenAi(secret)
                    AccountConnectionResult(
                        emptyList(),
                        "OpenAI API key verified. Codex subscription quota is not available; API-key mode uses separate pay-as-you-go API billing.",
                        false
                    )
                }
                Platform.ANTIGRAVITY -> {
                    validateGemini(secret)
                    AccountConnectionResult(emptyList(), "Google Gemini API key verified. Antigravity subscription quota is not exposed by this API.", false)
                }
            }
        }

    private fun connectAnthropic(accountId: String, key: String, days: Int): AccountConnectionResult =
        try {
            val rows = fetchClaudeUsage(accountId, key, days)
            AccountConnectionResult(rows, "Anthropic organization analytics synced (${rows.size} daily records).", true)
        } catch (error: ProviderApiException) {
            if (error.statusCode !in setOf(400, 401, 403, 404)) throw error
            validateAnthropic(key)
            AccountConnectionResult(emptyList(), "Anthropic API key verified. Organization analytics is unavailable for this credential or organization.", false)
        }

    private fun connectOpenAi(accountId: String, key: String, days: Int, label: String): AccountConnectionResult =
        try {
            val rows = fetchOpenAiUsage(accountId, key, days)
            AccountConnectionResult(rows, "OpenAI organization analytics synced (${rows.size} daily records).", true)
        } catch (error: ProviderApiException) {
            if (error.statusCode !in setOf(400, 401, 403, 404)) throw error
            validateOpenAi(key)
            AccountConnectionResult(emptyList(), "$label key verified. Organization usage analytics requires an eligible Admin API key.", false)
        }

    private fun validateAnthropic(key: String) {
        request("https://api.anthropic.com/v1/models?limit=1", mapOf("x-api-key" to key, "anthropic-version" to "2023-06-01"))
    }

    private fun validateOpenAi(key: String) {
        request("https://api.openai.com/v1/models?limit=1", mapOf("Authorization" to "Bearer $key"))
    }

    private fun validateGemini(key: String) {
        request("https://generativelanguage.googleapis.com/v1beta/models?pageSize=1", mapOf("x-goog-api-key" to key))
    }

    private data class OpenAiTotals(
        val start: Long, val end: Long,
        var input: Long = 0, var output: Long = 0, var cached: Long = 0, var requests: Long = 0
    )

    private fun fetchOpenAiUsage(accountId: String, key: String, days: Int): List<ApiUsageEntity> {
        val now = Instant.now()
        val end = now.epochSecond
        val start = now.minus(days.toLong(), ChronoUnit.DAYS).epochSecond
        val base = "https://api.openai.com/v1/organization/usage/completions?start_time=$start&end_time=$end&bucket_width=1d&limit=31"
        val headers = mapOf("Authorization" to "Bearer $key", "Content-Type" to "application/json")
        val buckets = linkedMapOf<Long, OpenAiTotals>()
        var page: String? = null
        var pageCount = 0
        do {
            val json = request(base + (page?.let { "&page=${encode(it)}" } ?: ""), headers)
            val data = json.optJSONArray("data")
            if (data != null) for (i in 0 until data.length()) {
                val bucket = data.optJSONObject(i) ?: continue
                val bucketStart = bucket.optLong("start_time")
                if (bucketStart <= 0L) continue
                val totals = buckets.getOrPut(bucketStart) { OpenAiTotals(bucketStart, bucket.optLong("end_time")) }
                val results = bucket.optJSONArray("results") ?: continue
                for (j in 0 until results.length()) {
                    val row = results.optJSONObject(j) ?: continue
                    totals.input += row.optLong("input_tokens")
                    totals.output += row.optLong("output_tokens")
                    totals.cached += row.optLong("input_cached_tokens")
                    totals.requests += row.optLong("num_model_requests")
                }
            }
            page = json.optString("next_page").takeIf { json.optBoolean("has_more") && it.isNotBlank() && it != "null" }
            pageCount++
        } while (page != null && pageCount < MAX_PAGES)

        val costsByStart = fetchOpenAiCosts(key, start, end)
        val fetchedAt = System.currentTimeMillis()
        return buckets.values.sortedBy { it.start }.map { bucket ->
            ApiUsageEntity(
                id = "$accountId:openai:${bucket.start}", accountId = accountId,
                periodStartEpochSeconds = bucket.start, periodEndEpochSeconds = bucket.end,
                inputTokens = bucket.input, outputTokens = bucket.output, cachedInputTokens = bucket.cached,
                requests = bucket.requests, costMicrosUsd = costsByStart[bucket.start], model = null,
                fetchedAtEpochMillis = fetchedAt
            )
        }
    }

    /**
     * Reads the official organization costs endpoint. Values are accepted only when
     * every result in a bucket is denominated in USD; no price estimates are used.
     * Missing permissions or an unavailable endpoint leave cost explicitly unavailable.
     */
    private fun fetchOpenAiCosts(key: String, start: Long, end: Long): Map<Long, Long> {
        val base = "https://api.openai.com/v1/organization/costs?start_time=$start&end_time=$end&bucket_width=1d&limit=31"
        val headers = mapOf("Authorization" to "Bearer $key", "Content-Type" to "application/json")
        val costs = linkedMapOf<Long, Long>()
        var page: String? = null
        var pageCount = 0
        try {
            do {
                val json = request(base + (page?.let { "&page=${encode(it)}" } ?: ""), headers)
                val data = json.optJSONArray("data")
                if (data != null) for (i in 0 until data.length()) {
                    val bucket = data.optJSONObject(i) ?: continue
                    val bucketStart = bucket.optLong("start_time")
                    if (bucketStart <= 0L) continue
                    val results = bucket.optJSONArray("results") ?: continue
                    var total = BigDecimal.ZERO
                    var completeUsdBucket = true
                    for (j in 0 until results.length()) {
                        val amount = results.optJSONObject(j)?.optJSONObject("amount")
                        val currency = amount?.optString("currency")
                        val value = amount?.optString("value")
                        if (!currency.equals("usd", ignoreCase = true) || value.isNullOrBlank() || value == "null") {
                            completeUsdBucket = false
                            break
                        }
                        val parsed = runCatching { BigDecimal(value) }.getOrNull()
                        if (parsed == null || parsed.signum() < 0) {
                            completeUsdBucket = false
                            break
                        }
                        total = total.add(parsed)
                    }
                    if (completeUsdBucket) {
                        val micros = runCatching {
                            total.multiply(BigDecimal("1000000"))
                                .setScale(0, RoundingMode.HALF_UP)
                                .longValueExact()
                        }.getOrNull()
                        if (micros != null) costs[bucketStart] = micros
                    }
                }
                page = json.optString("next_page").takeIf {
                    json.optBoolean("has_more") && it.isNotBlank() && it != "null"
                }
                pageCount++
            } while (page != null && pageCount < MAX_PAGES)
        } catch (error: ProviderApiException) {
            if (error.statusCode !in setOf(400, 403, 404)) throw error
            return emptyMap()
        }
        return costs
    }

    private fun fetchClaudeUsage(accountId: String, key: String, days: Int): List<ApiUsageEntity> {
        val now = Instant.now()
        val start = now.minus(days.toLong(), ChronoUnit.DAYS).toString()
        val end = now.toString()
        val base = "https://api.anthropic.com/v1/organizations/analytics/usage?starting_at=${encode(start)}&ending_at=${encode(end)}&time_bucket_width=1d&limit=1000"
        val headers = mapOf(
            "x-api-key" to key,
            "anthropic-version" to "2026-10-21",
            "anthropic-beta" to "analytics-usage-cost-2026-08-24"
        )
        val output = mutableListOf<ApiUsageEntity>()
        val fetchedAt = System.currentTimeMillis()
        var page: String? = null
        var pageCount = 0
        do {
            val json = request(base + (page?.let { "&page=${encode(it)}" } ?: ""), headers)
            val data = json.optJSONArray("data")
            if (data != null) for (i in 0 until data.length()) {
                val row = data.optJSONObject(i) ?: continue
                val usage = row.optJSONObject("usage") ?: continue
                val creation = usage.optJSONObject("cache_creation")
                val cacheRead = usage.optLong("cache_read_input_tokens")
                val cacheWrite = (creation?.optLong("ephemeral_5m_input_tokens") ?: 0L) +
                    (creation?.optLong("ephemeral_1h_input_tokens") ?: 0L)
                val rowStart = parseEpoch(row.optString("starting_at"))
                val rowEnd = parseEpoch(row.optString("ending_at"))
                if (rowStart <= 0L || rowEnd <= rowStart) continue
                output += ApiUsageEntity(
                    id = "$accountId:claude:$rowStart", accountId = accountId,
                    periodStartEpochSeconds = rowStart, periodEndEpochSeconds = rowEnd,
                    inputTokens = usage.optLong("uncached_input_tokens") + cacheRead + cacheWrite,
                    outputTokens = usage.optLong("output_tokens"), cachedInputTokens = cacheRead + cacheWrite,
                    requests = usage.optLong("requests"), costMicrosUsd = null,
                    model = row.optJSONObject("group")?.optString("model")?.takeIf { it.isNotBlank() && it != "null" },
                    fetchedAtEpochMillis = fetchedAt
                )
            }
            page = json.optString("next_page").takeIf { json.optBoolean("has_more") && it.isNotBlank() && it != "null" }
            pageCount++
        } while (page != null && pageCount < MAX_PAGES)
        return output
    }

    private fun request(url: String, headers: Map<String, String>): JSONObject {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 15_000
        connection.readTimeout = 20_000
        headers.forEach { (name, value) -> connection.setRequestProperty(name, value) }
        return try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val message = runCatching {
                    val error = JSONObject(body)
                    error.optJSONObject("error")?.optString("message") ?: error.optString("message")
                }.getOrNull()
                throw ProviderApiException(status, message?.takeIf { it.isNotBlank() && it != "null" } ?: "Provider rejected the credential.")
            }
            JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }

    private fun encode(value: String) = URLEncoder.encode(value, Charsets.UTF_8.name())
    private fun parseEpoch(value: String): Long = runCatching { Instant.parse(value).epochSecond }.getOrDefault(0L)

    private companion object {
        const val MAX_PAGES = 10
    }
}
