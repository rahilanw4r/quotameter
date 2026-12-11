package com.bootscreen.quotameter.provider.chatgpt

import com.bootscreen.quotameter.core.data.local.AccountEntity
import com.bootscreen.quotameter.core.data.model.Platform
import com.bootscreen.quotameter.core.data.provider.AuthResult
import com.bootscreen.quotameter.core.data.provider.ProviderResult
import com.bootscreen.quotameter.core.data.provider.UnavailableReason
import com.bootscreen.quotameter.core.data.provider.UsageProvider

/**
 * Safe provider boundary for ChatGPT and Codex.
 *
 * No public subscription-quota API is configured. This adapter intentionally
 * performs no network requests and never reads browser or CLI credentials.
 */
class ChatGptCodexUsageProvider(
    override val platform: Platform
) : UsageProvider {
    init {
        require(platform == Platform.CHATGPT || platform == Platform.CODEX) {
            "This provider supports ChatGPT or Codex only"
        }
    }

    override suspend fun authenticate(): AuthResult =
        AuthResult.Failed(
            "No approved subscription-quota authorization flow is configured for QuotaMeter."
        )

    override suspend fun fetchUsage(account: AccountEntity): ProviderResult =
        ProviderResult.Unavailable(UnavailableReason.NOT_SUPPORTED)
}
