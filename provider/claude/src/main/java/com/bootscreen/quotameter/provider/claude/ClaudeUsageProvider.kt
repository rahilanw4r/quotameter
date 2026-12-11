package com.bootscreen.quotameter.provider.claude

import com.bootscreen.quotameter.core.data.local.AccountEntity
import com.bootscreen.quotameter.core.data.model.ConnectionStatus
import com.bootscreen.quotameter.core.data.model.Platform
import com.bootscreen.quotameter.core.data.provider.AuthResult
import com.bootscreen.quotameter.core.data.provider.ProviderResult
import com.bootscreen.quotameter.core.data.provider.ProviderSnapshot
import com.bootscreen.quotameter.core.data.provider.UnavailableReason
import com.bootscreen.quotameter.core.data.provider.UsageProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

fun interface ClaudeAccessTokenSource {
    suspend fun accessToken(): String?
}

/** Read-only adapter for Claude's undocumented subscription usage endpoint. */
class ClaudeUsageProvider(
    private val tokenSource: ClaudeAccessTokenSource
) : UsageProvider {
    override val platform: Platform = Platform.CLAUDE

    override suspend fun authenticate(): AuthResult =
        if (tokenSource.accessToken().isNullOrBlank()) {
            AuthResult.Failed("Claude account is not connected. A supported sign-in flow is not configured.")
        } else {
            AuthResult.Failed("Credential detected, but account identity verification is not implemented.")
        }

    override suspend fun fetchUsage(account: AccountEntity): ProviderResult {
        if (account.platform != Platform.CLAUDE) return ProviderResult.Unavailable(UnavailableReason.NOT_SUPPORTED)
        val token = tokenSource.accessToken()?.takeIf { it.isNotBlank() }
            ?: return ProviderResult.Unavailable(UnavailableReason.NEEDS_REAUTH)

        return withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val http = (URL(USAGE_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("anthropic-beta", OAUTH_BETA_HEADER)
                    setRequestProperty("Accept", "application/json")
                }
                connection = http
                when (http.responseCode) {
                    200 -> {
                        val body = http.inputStream.bufferedReader().use { it.readText() }
                        val now = System.currentTimeMillis()
                        val snapshotId = UUID.randomUUID().toString()
                        val windows = ClaudeUsageParser.parse(account.id, snapshotId, body)
                        if (windows.isEmpty()) ProviderResult.Unavailable(UnavailableReason.ENDPOINT_CHANGED)
                        else ProviderResult.Live(
                            ProviderSnapshot(
                                account = account.copy(status = ConnectionStatus.CONNECTED, lastSyncAtEpochMillis = now),
                                windows = windows,
                                takenAtEpochMillis = now
                            )
                        )
                    }
                    401, 403 -> ProviderResult.Unavailable(UnavailableReason.NEEDS_REAUTH)
                    429 -> ProviderResult.Unavailable(UnavailableReason.RATE_LIMITED)
                    else -> ProviderResult.Unavailable(UnavailableReason.NETWORK_ERROR)
                }
            } catch (_: Exception) {
                ProviderResult.Unavailable(UnavailableReason.NETWORK_ERROR)
            } finally {
                connection?.disconnect()
            }
        }
    }

    private companion object {
        const val USAGE_URL = "https://api.anthropic.com/api/oauth/usage"
        const val OAUTH_BETA_HEADER = "oauth-2025-04-20"
    }
}
