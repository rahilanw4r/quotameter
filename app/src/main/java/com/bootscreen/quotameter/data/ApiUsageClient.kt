package com.bootscreen.quotameter.data

import com.bootscreen.quotameter.core.data.local.ApiUsageEntity
import com.bootscreen.quotameter.core.data.model.Platform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.temporal.ChronoUnit

data class AccountConnectionResult(val usageRows: List<ApiUsageEntity>, val message: String, val usageAnalyticsAvailable: Boolean)

/** Uses documented provider APIs only. Consumer subscription quota endpoints are not exposed here. */
class ApiUsageClient {
    suspend fun connect(accountId: String, platform: Platform, secret: String, days: Int = 30): AccountConnectionResult =
        withContext(Dispatchers.IO) {
            require(secret.isNotBlank()) { "API key is empty." }
            require(days in 1..31) { "Choose between 1 and 31 days." }
            when (platform) {
                Platform.CLAUDE -> connectAnthropic(accountId, secret, days)
                Platform.CHATGPT -> connectOpenAi(accountId, secret, days, "OpenAI API")
                Platform.CODEX -> connectOpenAi(accountId, secret, days, "Codex API-key access")
                Platform.ANTIGRAVITY -> {
                    validateGemini(secret)
                    AccountConnectionResult(emptyList(), "Google Gemini API key verified. Antigravity subscription quota is not exposed by this API.", false)
                }
            }
        }

    private fun connectAnthropic(accountId: String, key: String, days: Int): AccountConnectionResult {
        if (!key.startsWith("sk-ant-admin")) {
            validateAnthropic(key)
            return AccountConnectionResult(emptyList(), "Anthropic API key verified. Daily organization analytics requires an Admin/Analytics key.", false)
        }
        val rows = fetchClaudeUsage(accountId, key, days)
        return AccountConnectionResult(rows, "Anthropic organization analytics synced (\${rows.size} daily records).", true)
    }

    private fun connectOpenAi(accountId: String, key: String, days: Int, label: String): AccountConnectionResult {
        if (!key.startsWith("sk-admin")) {
            validateOpenAi(key)
            return AccountConnectionResult(emptyList(), "$label key verified. Organization usage analytics requires an OpenAI Admin API key.", false)
        }
        val rows = fetchOpenAiUsage(accountId, key, days)
        return AccountConnectionResult(rows, "OpenAI organization analytics synced (\${rows.size} daily records).", true)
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

    private fun fetchOpenAiUsage(accountId: String, key: String, days: Int): List<ApiUsageEntity> {
        val end = Instant.now().epochSecond
        val start = Instant.now().minus(days.toLong(), ChronoUnit.DAYS).epochSecond
        val url = "https://api.openai.com/v1/organization/usage/completions?start_time=$start&end_time=$end&bucket_width=1d&limit=31"
        val json = request(url, mapOf("Authorization" to "Bearer $key", "Content-Type" to "application/json"))
        val buckets = json.optJSONArray("data") ?: return emptyList()
        val fetchedAt = System.currentTimeMillis()
        return buildList {
            for (i in 0 until buckets.length()) {
                val bucket = buckets.optJSONObject(i) ?: continue
                val results = bucket.optJSONArray("results") ?: continue
                var input = 0L
                var output = 0L
                var cached = 0L
                var requests = 0L
                for (j in 0 until results.length()) {
                    val row = results.optJSONObject(j) ?: continue
                    input += row.optLong("input_tokens")
                    output += row.optLong("output_tokens")
                    cached += row.optLong("input_cached_tokens")
                    requests += row.optLong("num_model_requests")
                }
                add(ApiUsageEntity(
                    id = "$accountId:openai:\${bucket.optLong("start_time")}",
                    accountId = accountId,
                    periodStartEpochSeconds = bucket.optLong("start_time"),
                    periodEndEpochSeconds = bucket.optLong("end_time"),
                    inputTokens = input,
                    outputTokens = output,
                    cachedInputTokens = cached,
                    requests = requests,
                    costMicrosUsd = null,
                    model = null,
                    fetchedAtEpochMillis = fetchedAt
                ))
            }
        }
    }

    private fun fetchClaudeUsage(accountId: String, key: String, days: Int): List<ApiUsageEntity> {
        val now = Instant.now()
        val start = now.minus(days.toLong(), ChronoUnit.DAYS).toString()
        val end = now.toString()
        val query = "starting_at=\${encode(start)}&ending_at=\${encode(end)}&time_bucket_width=1d&limit=31"
        val json = request("https://api.anthropic.com/v1/organizations/analytics/usage?$query", mapOf(
            "x-api-key" to key,
            "anthropic-version" to "2026-10-21",
            "anthropic-beta" to "analytics-usage-cost-2026-08-24"
        ))
        val rows = json.optJSONArray("data") ?: return emptyList()
        val fetchedAt = System.currentTimeMillis()
        return buildList {
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val usage = row.optJSONObject("usage") ?: continue
                val cacheCreation = usage.optJSONObject("cache_creation")
                val cacheRead = usage.optLong("cache_read_input_tokens")
                val cacheWrite = (cacheCreation?.optLong("ephemeral_5m_input_tokens") ?: 0L) +
                    (cacheCreation?.optLong("ephemeral_1h_input_tokens") ?: 0L)
                val startEpoch = parseEpoch(row.optString("starting_at"))
                val endEpoch = parseEpoch(row.optString("ending_at"))
                if (startEpoch <= 0L || endEpoch <= startEpoch) continue
                add(ApiUsageEntity(
                    id = "$accountId:claude:$startEpoch",
                    accountId = accountId,
                    periodStartEpochSeconds = startEpoch,
                    periodEndEpochSeconds = endEpoch,
                    inputTokens = usage.optLong("uncached_input_tokens") + cacheRead + cacheWrite,
                    outputTokens = usage.optLong("output_tokens"),
                    cachedInputTokens = cacheRead,
                    requests = usage.optLong("requests"),
                    costMicrosUsd = null,
                    model = row.optJSONObject("group")?.optString("model")?.takeIf { it.isNotBlank() && it != "null" },
                    fetchedAtEpochMillis = fetchedAt
                ))
            }
        }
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
                val message = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull()
                throw IllegalStateException(message?.takeIf { it.isNotBlank() && it != "null" } ?: "Provider rejected the credential (HTTP $status).")
            }
            JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }

    private fun encode(value: String) = URLEncoder.encode(value, Charsets.UTF_8.name())
    private fun parseEpoch(value: String): Long = runCatching { Instant.parse(value).epochSecond }.getOrDefault(0L)
}
