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
 * No public subscription-quota API is currently configured. This adapter intentionally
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
        AuthResult.Failed("OpenAI does not provide an approved subscription-quota authorization flow for QuotaMeter.")

    override suspend fun fetchUsage(account: AccountEntity): ProviderResult =
        if (account.platform == platform) {
            ProviderResult.Unavailable(UnavailableReason.NOT_SUPPORTED)
        } else {
            ProviderResult.Unavailable(UnavailableReason.NOT_SUPPORTED)
        }
}
