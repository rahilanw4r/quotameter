package com.bootscreen.quotameter.provider.fake

import com.bootscreen.quotameter.core.data.local.AccountEntity
import com.bootscreen.quotameter.core.data.local.UsageWindowEntity
import com.bootscreen.quotameter.core.data.model.ConnectionStatus
import com.bootscreen.quotameter.core.data.model.DataState
import com.bootscreen.quotameter.core.data.model.Platform
import com.bootscreen.quotameter.core.data.model.WindowKind
import com.bootscreen.quotameter.core.data.provider.AuthResult
import com.bootscreen.quotameter.core.data.provider.ProviderResult
import com.bootscreen.quotameter.core.data.provider.ProviderSnapshot
import com.bootscreen.quotameter.core.data.provider.UsageProvider
import java.util.concurrent.TimeUnit

/**
 * Deterministic preview/demo data only. It never contacts a provider and must not be
 * presented as a live account reading.
 */
class FakeUsageProvider(override val platform: Platform) : UsageProvider {
    override suspend fun authenticate(): AuthResult =
        AuthResult.Failed("Demo provider does not authenticate")

    override suspend fun fetchUsage(account: AccountEntity): ProviderResult {
        require(account.platform == platform) { "Fake provider platform does not match account" }
        val now = System.currentTimeMillis()
        val used = when (platform) {
            Platform.CLAUDE -> 72
            Platform.CHATGPT -> 38
            Platform.CODEX -> 84
            Platform.ANTIGRAVITY -> 56
        }
        val resetHours = when (platform) {
            Platform.CLAUDE -> 2L
            Platform.CHATGPT -> 5L
            Platform.CODEX -> 18L
            Platform.ANTIGRAVITY -> 3L
        }
        val window = UsageWindowEntity(
            id = "${account.id}-demo-session",
            accountId = account.id,
            snapshotId = "${account.id}-demo-snapshot",
            kind = WindowKind.SESSION_5H,
            modelGroup = null,
            usedPercent = used,
            resetAtEpochSeconds = (now / 1000) + TimeUnit.HOURS.toSeconds(resetHours),
            dataState = DataState.ESTIMATED
        )
        return ProviderResult.Live(
            ProviderSnapshot(
                account = account.copy(status = ConnectionStatus.STALE, lastSyncAtEpochMillis = null),
                windows = listOf(window),
                takenAtEpochMillis = now
            )
        )
    }

    companion object {
        fun sampleAccounts(): List<AccountEntity> = listOf(
            AccountEntity("demo-claude", Platform.CLAUDE, "Personal", "Pro", ConnectionStatus.STALE, null),
            AccountEntity("demo-chatgpt", Platform.CHATGPT, "Personal", "Plus", ConnectionStatus.STALE, null),
            AccountEntity("demo-codex", Platform.CODEX, "Personal", "Plus", ConnectionStatus.STALE, null),
            AccountEntity("demo-antigravity", Platform.ANTIGRAVITY, "Personal", null, ConnectionStatus.STALE, null)
        )
    }
}
