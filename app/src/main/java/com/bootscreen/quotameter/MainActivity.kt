package com.bootscreen.quotameter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.bootscreen.quotameter.core.data.local.AccountEntity
import com.bootscreen.quotameter.core.data.local.QuotaMeterDao
import com.bootscreen.quotameter.core.data.local.UsageSnapshotEntity
import com.bootscreen.quotameter.core.data.local.UsageWindowEntity
import com.bootscreen.quotameter.core.data.model.ConnectionStatus
import com.bootscreen.quotameter.core.data.model.DataState
import com.bootscreen.quotameter.core.data.model.Platform
import com.bootscreen.quotameter.core.data.model.WindowKind
import com.bootscreen.quotameter.core.designsystem.QuotaMeterTheme
import com.bootscreen.quotameter.feature.dashboard.DashboardCardModel
import com.bootscreen.quotameter.feature.dashboard.DashboardHistoryItem
import com.bootscreen.quotameter.feature.dashboard.DashboardQuota
import com.bootscreen.quotameter.feature.dashboard.DashboardScreen
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var quotaMeterDao: QuotaMeterDao

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            QuotaMeterTheme {
                QuotaMeterApp(dao = quotaMeterDao)
            }
        }
    }
}

@Composable
private fun QuotaMeterApp(dao: QuotaMeterDao) {
    val accounts by dao.observeAccounts().collectAsState(initial = emptyList())
    val windows by dao.observeAllWindows().collectAsState(initial = emptyList())
    val snapshots by dao.observeAllSnapshots().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    val accountById = remember(accounts) { accounts.associateBy { it.id } }
    val snapshotById = remember(snapshots) { snapshots.associateBy { it.id } }
    val cards = remember(accounts, windows, snapshots) {
        accounts.map { account ->
            val latestByKind = windows
                .filter { it.accountId == account.id }
                .groupBy { it.kind }
                .mapNotNull { (_, candidates) ->
                    candidates.maxByOrNull { snapshotById[it.snapshotId]?.takenAtEpochMillis ?: 0L }
                }
                .sortedBy { it.kind.ordinal }
            val primary = latestByKind.firstOrNull()
            val toQuota: (UsageWindowEntity) -> DashboardQuota = { window ->
                DashboardQuota(
                    kind = window.kind,
                    usedPercent = window.usedPercent,
                    resetAtEpochSeconds = window.resetAtEpochSeconds,
                    dataState = window.dataState
                )
            }
            DashboardCardModel(
                account = account,
                quota = primary?.let(toQuota) ?: DashboardQuota(
                    kind = WindowKind.SESSION_5H,
                    usedPercent = null,
                    resetAtEpochSeconds = null,
                    dataState = DataState.UNAVAILABLE
                ),
                additionalQuotas = latestByKind.drop(1).map(toQuota)
            )
        }
    }
    val history = remember(accounts, windows, snapshots) {
        windows.mapNotNull { window ->
            val snapshot = snapshotById[window.snapshotId]
            val account = accountById[window.accountId]
            if (snapshot == null || account == null) null else DashboardHistoryItem(
                account = account,
                kind = window.kind,
                usedPercent = window.usedPercent,
                dataState = window.dataState,
                takenAtEpochMillis = snapshot.takenAtEpochMillis
            )
        }.sortedByDescending { it.takenAtEpochMillis }
    }

    DashboardScreen(
        cards = cards,
        history = history,
        onAddAccount = { platform, label, plan ->
            scope.launch {
                dao.upsertAccount(
                    AccountEntity(
                        id = UUID.randomUUID().toString(),
                        platform = platform,
                        label = label,
                        plan = plan,
                        status = ConnectionStatus.STALE,
                        lastSyncAtEpochMillis = null
                    )
                )
            }
        },
        onUpdateAccount = { account, label, plan ->
            scope.launch {
                dao.upsertAccount(account.copy(label = label, plan = plan, status = ConnectionStatus.STALE, lastSyncAtEpochMillis = null))
            }
        },
        onSaveManualUsage = { accountId, usedPercent, resetAt, kind ->
            val account = accountById[accountId]
            if (account != null) {
                scope.launch {
                    val now = System.currentTimeMillis()
                    val snapshotId = UUID.randomUUID().toString()
                    val snapshot = UsageSnapshotEntity(
                        id = snapshotId,
                        accountId = accountId,
                        takenAtEpochMillis = now
                    )
                    val window = UsageWindowEntity(
                        id = UUID.randomUUID().toString(),
                        accountId = accountId,
                        snapshotId = snapshotId,
                        kind = kind,
                        modelGroup = null,
                        usedPercent = usedPercent,
                        resetAtEpochSeconds = resetAt,
                        dataState = DataState.ESTIMATED
                    )
                    dao.saveUsageSnapshot(snapshot, listOf(window))
                    dao.upsertAccount(account.copy(status = ConnectionStatus.STALE, lastSyncAtEpochMillis = null))
                }
            }
        },
        onRemoveAccount = { accountId ->
            scope.launch { dao.deleteAccount(accountId) }
        }
    )
}
