package com.bootscreen.quotameter.provider.chatgpt

import com.bootscreen.quotameter.core.data.local.AccountEntity
import com.bootscreen.quotameter.core.data.model.ConnectionStatus
import com.bootscreen.quotameter.core.data.model.DataState
import com.bootscreen.quotameter.core.data.model.Platform
import com.bootscreen.quotameter.core.data.model.WindowKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ManualUsageSnapshotFactoryTest {
    private val now = 1_800_000_000L
    private val account = AccountEntity(
        id = "test-account",
        platform = Platform.CHATGPT,
        label = "Personal",
        plan = "Plus",
        status = ConnectionStatus.STALE,
        lastSyncAtEpochMillis = null
    )

    @Test fun validEntryIsAlwaysEstimated() {
        val result = ManualUsageSnapshotFactory.create(
            account,
            ManualUsageEntry(usedPercent = 65, resetAtEpochSeconds = now + 3600),
            now
        )
        assertTrue(result is ManualEntryResult.Valid)
        val snapshot = (result as ManualEntryResult.Valid).snapshot
        assertEquals(DataState.ESTIMATED, snapshot.windows.single().dataState)
        assertEquals(65, snapshot.windows.single().usedPercent)
        assertEquals(ConnectionStatus.STALE, snapshot.account.status)
    }

    @Test fun rejectsPercentBelowZero() {
        val result = ManualUsageSnapshotFactory.create(
            account, ManualUsageEntry(-1, now + 3600), now
        )
        assertTrue(result is ManualEntryResult.Invalid)
    }

    @Test fun rejectsPercentAboveOneHundred() {
        val result = ManualUsageSnapshotFactory.create(
            account, ManualUsageEntry(101, now + 3600), now
        )
        assertTrue(result is ManualEntryResult.Invalid)
    }

    @Test fun rejectsPastResetTime() {
        val result = ManualUsageSnapshotFactory.create(
            account, ManualUsageEntry(50, now), now
        )
        assertTrue(result is ManualEntryResult.Invalid)
    }

    @Test fun rejectsOtherPlatforms() {
        val antigravity = account.copy(platform = Platform.ANTIGRAVITY)
        val result = ManualUsageSnapshotFactory.create(
            antigravity, ManualUsageEntry(50, now + 3600), now
        )
        assertTrue(result is ManualEntryResult.Invalid)
    }

    @Test fun preservesWindowKind() {
        val result = ManualUsageSnapshotFactory.create(
            account,
            ManualUsageEntry(usedPercent = 80, resetAtEpochSeconds = now + 3600, windowKind = WindowKind.WEEKLY),
            now
        ) as ManualEntryResult.Valid
        assertEquals(WindowKind.WEEKLY, result.snapshot.windows.single().kind)
    }
}
