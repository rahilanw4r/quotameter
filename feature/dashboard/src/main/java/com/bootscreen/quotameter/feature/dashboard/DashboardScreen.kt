package com.bootscreen.quotameter.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PullToRefreshBox
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bootscreen.quotameter.core.data.model.DataState
import com.bootscreen.quotameter.core.data.model.Platform
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    cards: List<DashboardCardModel>,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val selectedAccounts = remember { mutableStateMapOf<Platform, String>() }
    LaunchedEffect(cards) {
        cards.groupBy { it.account.platform }.forEach { (platform, accounts) ->
            if (selectedAccounts[platform] == null) selectedAccounts[platform] = accounts.first().account.id
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1_000)
        }
    }

    val displayedCards = cards.groupBy { it.account.platform }.mapNotNull { (platform, accounts) ->
        accounts.firstOrNull { it.account.id == selectedAccounts[platform] } ?: accounts.firstOrNull()
    }
    val connected = displayedCards.count { it.account.status.name == "CONNECTED" }
    val needsAttention = displayedCards.count {
        val used = it.quota.usedPercent
        used != null && used >= 80
    }

    Scaffold(modifier = modifier.fillMaxSize()) { insets ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize().padding(insets)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("QuotaMeter", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "AI usage, in one place.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SummaryPill(label = "${displayedCards.size} platforms")
                            SummaryPill(label = "$connected connected")
                            SummaryPill(label = "$needsAttention near limit")
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Your accounts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        TextButton(onClick = onRefresh) { Text("Refresh") }
                    }
                }
                items(displayedCards, key = { it.account.platform.name }) { card ->
                    val platformAccounts = cards.filter { it.account.platform == card.account.platform }
                    QuotaCard(
                        card = card,
                        availableAccounts = platformAccounts,
                        nowMillis = nowMillis,
                        onAccountSelected = { selectedAccounts[card.account.platform] = it }
                    )
                }
                item {
                    Text(
                        "Demo values are estimates, not readings from provider accounts.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryPill(label: String) {
    Badge(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp))
    }
}

@Composable
private fun QuotaCard(
    card: DashboardCardModel,
    availableAccounts: List<DashboardCardModel>,
    nowMillis: Long,
    onAccountSelected: (String) -> Unit
) {
    var accountMenuExpanded by remember { mutableStateOf(false) }
    val used = card.quota.usedPercent
    val remaining = used?.let { (100 - it).coerceIn(0, 100) }
    val resetSeconds = card.quota.resetAtEpochSeconds?.minus(nowMillis / 1000)
    val resetLabel = resetSeconds?.let(::formatCountdown) ?: "Reset time unavailable"
    val platformName = card.account.platform.name.lowercase().replaceFirstChar { it.uppercase() }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(platformName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(
                        card.account.plan ?: "Plan unavailable",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    DataStateBadge(card.quota.dataState)
                    if (availableAccounts.size > 1) {
                        TextButton(onClick = { accountMenuExpanded = true }) {
                            Text(card.account.label)
                        }
                        DropdownMenu(
                            expanded = accountMenuExpanded,
                            onDismissRequest = { accountMenuExpanded = false }
                        ) {
                            availableAccounts.forEach { account ->
                                DropdownMenuItem(
                                    text = { Text(account.account.label) },
                                    onClick = {
                                        onAccountSelected(account.account.id)
                                        accountMenuExpanded = false
                                    }
                                )
                            }
                        }
                    } else {
                        Text(card.account.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        remaining?.let { "$it%" } ?: "—",
                        style = MaterialTheme.typography.headlineLarge.merge(TextStyle(fontFeatureSettings = "tnum")),
                        fontWeight = FontWeight.Medium
                    )
                    Text("remaining", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(resetLabel, style = MaterialTheme.typography.titleSmall.merge(TextStyle(fontFeatureSettings = "tnum")))
                    Text("next reset", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            LinearProgressIndicator(
                progress = { (used ?: 0).coerceIn(0, 100) / 100f },
                modifier = Modifier.fillMaxWidth(),
                color = when {
                    used == null -> MaterialTheme.colorScheme.outline
                    used >= 90 -> MaterialTheme.colorScheme.error
                    used >= 80 -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.primary
                },
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    used?.let { "$it% used" } ?: "Usage unavailable",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Last synced: not yet",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DataStateBadge(state: DataState) {
    val label = when (state) {
        DataState.LIVE -> "Live"
        DataState.ESTIMATED -> "Estimated"
        DataState.UNAVAILABLE -> "Unavailable"
    }
    Badge(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
        Text(label, color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(horizontal = 5.dp, vertical = 3.dp))
    }
}

private fun formatCountdown(totalSeconds: Long): String {
    if (totalSeconds <= 0) return "Reset due"
    val hours = TimeUnit.SECONDS.toHours(totalSeconds)
    val minutes = TimeUnit.SECONDS.toMinutes(totalSeconds) % 60
    val seconds = totalSeconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%02d:%02d".format(minutes, seconds)
}
