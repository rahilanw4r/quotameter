package com.bootscreen.quotameter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.bootscreen.quotameter.core.data.model.DataState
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

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            QuotaMeterTheme {
                val accounts = remember { FakeUsageProvider.sampleAccounts() }
                var cards by remember { mutableStateOf(emptyList<DashboardCardModel>()) }
                var isRefreshing by remember { mutableStateOf(false) }

                suspend fun loadSampleData() {
                    isRefreshing = true
                    cards = coroutineScope {
                        accounts.map { account ->
                            async {
                                val result = FakeUsageProvider(account.platform).fetchUsage(account)
                                if (result is ProviderResult.Live) {
                                    val window = result.snapshot.windows.firstOrNull()
                                    DashboardCardModel(
                                        account = result.snapshot.account,
                                        quota = DashboardQuota(
                                            kind = window?.kind ?: com.bootscreen.quotameter.core.data.model.WindowKind.SESSION_5H,
                                            usedPercent = window?.usedPercent,
                                            resetAtEpochSeconds = window?.resetAtEpochSeconds,
                                            dataState = window?.dataState ?: DataState.UNAVAILABLE
                                        )
                                    )
                                } else {
                                    DashboardCardModel(
                                        account = account,
                                        quota = DashboardQuota(
                                            kind = com.bootscreen.quotameter.core.data.model.WindowKind.SESSION_5H,
                                            usedPercent = null,
                                            resetAtEpochSeconds = null,
                                            dataState = DataState.UNAVAILABLE
                                        )
                                    )
                                }
                            }
                        }.awaitAll()
                    }
                    isRefreshing = false
                }

                LaunchedEffect(Unit) { loadSampleData() }
                DashboardScreen(
                    cards = cards,
                    isRefreshing = isRefreshing,
                    onRefresh = { /* Demo provider refresh is triggered on next launch. */ }
                )
            }
        }
    }
}
