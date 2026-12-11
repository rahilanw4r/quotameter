package com.bootscreen.quotameter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import com.bootscreen.quotameter.core.data.local.AccountEntity
import com.bootscreen.quotameter.core.data.model.*
import com.bootscreen.quotameter.core.data.provider.ProviderResult
import com.bootscreen.quotameter.core.designsystem.QuotaMeterTheme
import com.bootscreen.quotameter.feature.dashboard.DashboardCardModel
import com.bootscreen.quotameter.feature.dashboard.DashboardQuota
import com.bootscreen.quotameter.feature.dashboard.DashboardScreen
import com.bootscreen.quotameter.provider.fake.FakeUsageProvider
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.UUID

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { QuotaMeterTheme { QuotaMeterApp() } }
    }
}

@Composable
private fun QuotaMeterApp() {
    val scope = rememberCoroutineScope()
    val initialAccounts = remember { FakeUsageProvider.sampleAccounts() }
    val demoAccountIds = remember { initialAccounts.map { it.id }.toSet() }
    val manuallyEditedIds = remember { mutableStateSetOf<String>() }
    val accounts = remember { mutableStateListOf<AccountEntity>().apply { addAll(initialAccounts) } }
    val cards = remember { mutableStateListOf<DashboardCardModel>() }
    var isRefreshing by remember { mutableStateOf(false) }

    suspend fun refreshDemoAccounts() {
        isRefreshing = true
        try {
            val updated = coroutineScope {
                accounts.filter { it.id in demoAccountIds }.map { account ->
                    async {
                        val result = FakeUsageProvider(account.platform).fetchUsage(account)
                        if (result is ProviderResult.Live) {
                            val window = result.snapshot.windows.firstOrNull()
                            DashboardCardModel(result.snapshot.account, DashboardQuota(
                                kind = window?.kind ?: WindowKind.SESSION_5H,
                                usedPercent = window?.usedPercent,
                                resetAtEpochSeconds = window?.resetAtEpochSeconds,
                                dataState = window?.dataState ?: DataState.UNAVAILABLE
                            ))
                        } else DashboardCardModel(account, DashboardQuota(WindowKind.SESSION_5H, null, null, DataState.UNAVAILABLE))
                    }
                }.awaitAll()
            }
            val manualOverrides = cards.filter { it.account.id in manuallyEditedIds && it.account.id in demoAccountIds }.associateBy { it.account.id }
            val customAccounts = cards.filter { it.account.id !in demoAccountIds }
            cards.clear()
            cards.addAll(updated.map { manualOverrides[it.account.id] ?: it })
            cards.addAll(customAccounts)
        } finally { isRefreshing = false }
    }

    LaunchedEffect(Unit) { refreshDemoAccounts() }

    DashboardScreen(
        cards = cards.toList(),
        isRefreshing = isRefreshing,
        onRefresh = { scope.launch { refreshDemoAccounts() } },
        onAddAccount = { platform, label, plan ->
            val account = AccountEntity(UUID.randomUUID().toString(), platform, label, plan, ConnectionStatus.STALE, null)
            accounts.add(account)
            cards.add(DashboardCardModel(account, DashboardQuota(WindowKind.SESSION_5H, null, null, DataState.UNAVAILABLE)))
        },
        onSaveManualUsage = { accountId, usedPercent, resetAt, kind ->
            val index = cards.indexOfFirst { it.account.id == accountId }
            if (index >= 0) {
                manuallyEditedIds.add(accountId)
                val current = cards[index]
                cards[index] = current.copy(quota = DashboardQuota(kind, usedPercent, resetAt, DataState.ESTIMATED))
            }
        }
    )
}
