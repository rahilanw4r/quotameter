package com.bootscreen.quotameter.provider.chatgpt

import com.bootscreen.quotameter.core.data.local.AccountEntity
import com.bootscreen.quotameter.core.data.local.UsageWindowEntity
import com.bootscreen.quotameter.core.data.model.ConnectionStatus
import com.bootscreen.quotameter.core.data.model.DataState
import com.bootscreen.quotameter.core.data.model.Platform
import com.bootscreen.quotameter.core.data.model.WindowKind
import com.bootscreen.quotameter.core.data.provider.ProviderSnapshot
import java.util.UUID

data class ManualUsageEntry(
    val usedPercent: Int,
    val resetAtEpochSeconds: Long,
    val windowKind: WindowKind = WindowKind.SESSION_5H,
    val modelGroup: String? = null
)

sealed interface ManualEntryResult {
    data class Valid(val snapshot: ProviderSnapshot) : ManualEntryResult
    data class Invalid(val reason: String) : ManualEntryResult
}

/**
 * Converts explicit user input to an Estimated snapshot. It never marks manual
 * values Live and rejects invalid percentages or reset timestamps.
 */
object ManualUsageSnapshotFactory {
    fun create(
        account: AccountEntity,
        entry: ManualUsageEntry,
        nowEpochSeconds: Long = System.currentTimeMillis() / 1000
    ): ManualEntryResult {
        if (account.platform != Platform.CHATGPT && account.platform != Platform.CODEX) {
            return ManualEntryResult.Invalid("Choose a ChatGPT or Codex account.")
        }
        if (entry.usedPercent !in 0..100) {
            return ManualEntryResult.Invalid("Usage must be between 0 and 100 percent.")
        }
        if (entry.resetAtEpochSeconds <= nowEpochSeconds) {
            return ManualEntryResult.Invalid("Reset time must be in the future.")
        }
        if (entry.modelGroup?.isBlank() == true) {
            return ManualEntryResult.Invalid("Model group cannot be blank.")
        }

        val snapshotId = UUID.randomUUID().toString()
        val nowMillis = nowEpochSeconds * 1000
        val window = UsageWindowEntity(
            id = UUID.randomUUID().toString(),
            accountId = account.id,
            snapshotId = snapshotId,
            kind = entry.windowKind,
            modelGroup = entry.modelGroup?.trim(),
            usedPercent = entry.usedPercent,
            resetAtEpochSeconds = entry.resetAtEpochSeconds,
            dataState = DataState.ESTIMATED
        )
        return ManualEntryResult.Valid(
            ProviderSnapshot(
                account = account.copy(
                    status = ConnectionStatus.STALE,
                    lastSyncAtEpochMillis = null
                ),
                windows = listOf(window),
                takenAtEpochMillis = nowMillis
            )
        )
    }
}
