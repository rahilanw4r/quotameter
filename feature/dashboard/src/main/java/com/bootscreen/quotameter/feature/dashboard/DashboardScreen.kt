package com.bootscreen.quotameter.feature.dashboard

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.bootscreen.quotameter.core.data.local.AccountEntity
import com.bootscreen.quotameter.core.data.model.*
import java.util.concurrent.TimeUnit
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.delay

private enum class HomeTab(val label: String, val glyph: String) {
    OVERVIEW("Overview", "⌂"), ACCOUNTS("Accounts", "▤"), HISTORY("History", "◷"), SETTINGS("Settings", "⚙")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    cards: List<DashboardCardModel>,
    history: List<DashboardHistoryItem>,
    onAddAccount: (Platform, String, String?, String?) -> Unit,
    onUpdateAccount: (AccountEntity, String, String?, String?) -> Unit,
    onSyncAccount: (String) -> Unit,
    onDisconnectAccount: (String) -> Unit,
    onSaveManualUsage: (String, Int, Long, WindowKind) -> Unit,
    onRemoveAccount: (String) -> Unit,
    onExportUsage: () -> Unit,
    notificationsEnabled: Boolean,
    onNotificationsEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var tab by remember { mutableStateOf(HomeTab.OVERVIEW) }
    var showAddAccount by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<AccountEntity?>(null) }
    var accountToRemove by remember { mutableStateOf<AccountEntity?>(null) }
    var manualTarget by remember { mutableStateOf<Pair<DashboardCardModel, DashboardQuota?>?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1_000) } }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                HomeTab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = { Text(item.glyph, style = MaterialTheme.typography.titleMedium) },
                        label = { Text(item.label) }
                    )
                }
            }
        },
        floatingActionButton = {
            if (tab == HomeTab.OVERVIEW || tab == HomeTab.ACCOUNTS) {
                ExtendedFloatingActionButton(
                    onClick = { showAddAccount = true },
                    icon = { Text("+", style = MaterialTheme.typography.titleLarge) },
                    text = { Text("Add account") }
                )
            }
        }
    ) { padding ->
        when (tab) {
            HomeTab.OVERVIEW -> OverviewContent(
                cards, now,
                onAddAccount = { showAddAccount = true },
                onAddUsage = { card, quota -> manualTarget = card to quota },
                modifier = Modifier.padding(padding)
            )
            HomeTab.ACCOUNTS -> AccountsContent(
                cards, now,
                onAddAccount = { showAddAccount = true },
                onAddUsage = { card, quota -> manualTarget = card to quota },
                onEditAccount = { editingAccount = it.account },
                onRemoveAccount = { accountToRemove = it },
                onSyncAccount = onSyncAccount,
                onDisconnectAccount = onDisconnectAccount,
                modifier = Modifier.padding(padding)
            )
            HomeTab.HISTORY -> HistoryContent(history, modifier = Modifier.padding(padding))
            HomeTab.SETTINGS -> SettingsContent(onExportUsage, notificationsEnabled, onNotificationsEnabledChange, modifier = Modifier.padding(padding))
        }
    }

    if (showAddAccount) {
        AddAccountDialog(
            onDismiss = { showAddAccount = false },
            onSave = { platform, label, plan, apiKey ->
                onAddAccount(platform, label, plan, apiKey)
                showAddAccount = false
            }
        )
    }
    editingAccount?.let { account ->
        AddAccountDialog(
            existingAccount = account,
            onDismiss = { editingAccount = null },
            onSave = { _, label, plan, apiKey ->
                onUpdateAccount(account, label, plan, apiKey)
                editingAccount = null
            }
        )
    }
    accountToRemove?.let { account ->
        AlertDialog(
            onDismissRequest = { accountToRemove = null },
            title = { Text("Remove account?") },
            text = { Text("This permanently removes ${account.label} and its locally stored usage history from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    onRemoveAccount(account.id)
                    accountToRemove = null
                }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { accountToRemove = null }) { Text("Cancel") } }
        )
    }
    manualTarget?.let { (target, quota) ->
        ManualUsageDialog(
            account = target.account,
            initialQuota = quota,
            onDismiss = { manualTarget = null },
            onSave = { percent, resetHours, kind ->
                onSaveManualUsage(target.account.id, percent, System.currentTimeMillis() / 1000 + resetHours * 3600, kind)
                manualTarget = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OverviewContent(
    cards: List<DashboardCardModel>,
    now: Long,
    onAddAccount: () -> Unit,
    onAddUsage: (DashboardCardModel, DashboardQuota?) -> Unit,
    modifier: Modifier
) {
    val allQuotas = cards.flatMap { listOf(it.quota) + it.additionalQuotas }
    val used = allQuotas.mapNotNull { it.usedPercent }
    val nearLimit = used.count { it >= 80 }
    val connectedCount = cards.count { it.account.status == ConnectionStatus.CONNECTED }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("QUOTAMETER", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text("Your AI usage.", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                        Text("Every limit. One clear view.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(48.dp)) {
                        Box(contentAlignment = Alignment.Center) { Text("Q", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold) }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard("ACCOUNTS", cards.size.toString(), Modifier.weight(1f))
                    MetricCard("NEAR LIMIT", nearLimit.toString(), Modifier.weight(1f))
                    MetricCard("CONNECTED", connectedCount.toString(), Modifier.weight(1f))
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Usage overview", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text("MANUAL + API USAGE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (cards.isEmpty()) {
                item {
                    EmptyState(
                        title = "Start with an account",
                        message = "Add a provider account to keep a manual estimate, or connect a supported API key for verification and eligible organization usage. Consumer subscription quotas are not currently available.",
                        actionLabel = "Add your first account",
                        onAction = onAddAccount
                    )
                }
            } else {
                items(cards, key = { it.account.id }) { card ->
                    UsageCard(card, now, onAddUsage = { quota -> onAddUsage(card, quota) })
                }
            }
            item {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Data transparency", fontWeight = FontWeight.SemiBold)
                        Text("Add a provider API key to verify a real API account. Anthropic/OpenAI Admin keys can also report organization token usage. Consumer plan quotas (Claude Pro, ChatGPT Plus/Pro, Codex and Antigravity) are not exposed through these API credentials.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
}

@Composable
private fun AccountsContent(
    cards: List<DashboardCardModel>,
    now: Long,
    onAddAccount: () -> Unit,
    onAddUsage: (DashboardCardModel, DashboardQuota?) -> Unit,
    onEditAccount: (DashboardCardModel) -> Unit,
    onRemoveAccount: (AccountEntity) -> Unit,
    onSyncAccount: (String) -> Unit,
    onDisconnectAccount: (String) -> Unit,
    modifier: Modifier
) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp, 24.dp, 20.dp, 100.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("ACCOUNTS", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text("Your providers", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text("Manage the accounts you want QuotaMeter to track.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            OutlinedButton(onClick = onAddAccount, modifier = Modifier.fillMaxWidth()) { Text("+  Add another account") }
        }
        if (cards.isEmpty()) item { EmptyState("Nothing here yet", "Add your first provider account.") }
        items(cards, key = { "account-${it.account.id}" }) { card ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                UsageCard(card, now, onAddUsage = { quota -> onAddUsage(card, quota) })
                Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { onSyncAccount(card.account.id) }) { Text("Verify / Sync") }
                    if (card.account.status != ConnectionStatus.STALE) {
                        TextButton(onClick = { onDisconnectAccount(card.account.id) }) { Text("Disconnect key") }
                    }
                    TextButton(onClick = { onEditAccount(card) }) { Text("Edit") }
                    TextButton(onClick = { onRemoveAccount(card.account) }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

@Composable
private fun HistoryContent(history: List<DashboardHistoryItem>, modifier: Modifier) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp, 24.dp, 20.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("ACTIVITY", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text("Usage history", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text("Your latest recorded quota values.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (history.isEmpty()) {
            item { EmptyState("No usage recorded", "Add a manual usage reading to start building your history.") }
        } else {
            item { HistoryTrendChart(history) }
            items(history, key = { "history-${it.takenAtEpochMillis}-${it.account.id}-${it.kind.name}" }) { item ->
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(providerName(item.account.platform), fontWeight = FontWeight.SemiBold)
                            Text("${item.account.label} · ${item.kind.label()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(item.takenAtEpochMillis)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(item.usedPercent?.let { "${it}% used" } ?: "—", fontWeight = FontWeight.Bold)
                            Text(stateLabel(item.dataState), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryTrendChart(history: List<DashboardHistoryItem>) {
    val series = history
        .filter { it.usedPercent != null }
        .groupBy { it.account.id to it.kind }
        .mapNotNull { (_, entries) ->
            val ordered = entries.sortedBy { it.takenAtEpochMillis }
            if (ordered.size < 2) null else ordered
        }
        .take(4)
    if (series.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Usage trends", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            "Recorded readings only. Estimates and provider readings retain their original labels.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        series.forEach { entries ->
            val first = entries.first()
            val latest = entries.last()
            val values = entries.mapNotNull { it.usedPercent }
            val lineColor = MaterialTheme.colorScheme.primary
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "${first.account.label} · ${first.kind.label()}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "${first.takenAtEpochMillis.let { java.text.DateFormat.getDateInstance(java.text.DateFormat.SHORT).format(java.util.Date(it)) }} – ${latest.takenAtEpochMillis.let { java.text.DateFormat.getDateInstance(java.text.DateFormat.SHORT).format(java.util.Date(it)) }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Canvas(Modifier.fillMaxWidth().height(76.dp)) {
                        val values = entries.mapNotNull { it.usedPercent }
                        if (values.isNotEmpty()) {
                            val xStep = if (values.size > 1) size.width / (values.size - 1) else 0f
                            val points = values.mapIndexed { index, value ->
                                androidx.compose.ui.geometry.Offset(
                                    x = index * xStep,
                                    y = size.height - (value.coerceIn(0, 100) / 100f * size.height)
                                )
                            }
                            for (index in 0 until points.lastIndex) {
                                drawLine(lineColor, points[index], points[index + 1], strokeWidth = 4f)
                            }
                            points.forEach { point -> drawCircle(lineColor, radius = 4f, center = point) }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("First: ${values.first()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Latest: ${values.last()}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        Text("${values.size} readings", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsContent(onExportUsage: () -> Unit, notificationsEnabled: Boolean, onNotificationsEnabledChange: (Boolean) -> Unit, modifier: Modifier) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp, 24.dp, 20.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text("PREFERENCES", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text("Settings", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text("Control how QuotaMeter behaves.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item { SettingRow("Appearance", "Follows your device theme") }
        item {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Usage estimate alerts", fontWeight = FontWeight.SemiBold)
                        Text("Notify once when a saved manual estimate first reaches 80%. These are estimates, not live provider alerts.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = notificationsEnabled, onCheckedChange = onNotificationsEnabledChange)
                }
            }
        }
        item {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Export usage data", fontWeight = FontWeight.SemiBold)
                    Text("Save quota history and provider-reported API usage as a CSV file. Missing costs remain blank; no estimates are added.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = onExportUsage, modifier = Modifier.fillMaxWidth()) { Text("Export CSV") }
                }
            }
        }
        item { SettingRow("Data & privacy", "Usage data stays on this device") }
        item { SettingRow("Provider connections", "API-key verification for Claude, OpenAI, Codex API access and Gemini API; subscription quota access is not publicly exposed") }
        item {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("QuotaMeter", fontWeight = FontWeight.SemiBold)
                    Text("Version 0.1.0 · Foundation build", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun UsageCard(card: DashboardCardModel, now: Long, onAddUsage: (DashboardQuota) -> Unit) {
    val percent = card.quota.usedPercent
    val remaining = percent?.let { 100 - it }
    val reset = card.quota.resetAtEpochSeconds?.minus(now / 1000)
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                    ProviderMark(card.account.platform)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(providerName(card.account.platform), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${card.account.label} · ${card.account.plan ?: "Plan not set"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(connectionLabel(card.account.status), style = MaterialTheme.typography.labelSmall, color = if (card.account.status == ConnectionStatus.CONNECTED) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        card.account.lastSyncAtEpochMillis?.let { "Last checked ${DateUtils.getRelativeTimeSpanString(it)}" } ?: "Not checked yet",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    }
                }
                StateChip(card.quota.dataState)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Column {
                    Text(remaining?.let { "$it%" } ?: "—", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text("remaining", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(reset?.let { countdown(it) } ?: "Not set", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("until reset", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            LinearProgressIndicator(
                progress = { (percent ?: 0).coerceIn(0, 100) / 100f },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = when { percent == null -> MaterialTheme.colorScheme.outline; percent >= 90 -> MaterialTheme.colorScheme.error; percent >= 80 -> MaterialTheme.colorScheme.tertiary; else -> MaterialTheme.colorScheme.primary },
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            card.additionalQuotas.forEach { quota ->
                QuotaWindowRow(quota, onEdit = { onAddUsage(quota) })
            }
            card.apiUsage?.let { usage ->
                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("API tokens · provider reported", fontWeight = FontWeight.SemiBold)
                        Text("${usage.totalTokens.formatted()} total · ${usage.requests.formatted()} requests", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Input ${usage.inputTokens.formatted()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Output ${usage.outputTokens.formatted()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (usage.cachedInputTokens > 0) Text("Cached input ${usage.cachedInputTokens.formatted()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            usage.providerReportedCostMicrosUsd?.let { "Provider-reported cost · ${formatUsd(it)}" }
                                ?: "Cost unavailable · provider did not report an amount",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text("Organization API usage, not subscription quota", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(percent?.let { "$it% used · ${card.quota.kind.label()}" } ?: "No usage entered", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { onAddUsage(card.quota) }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text(if (percent == null) "Add estimate" else "Edit estimate") }
            }
        }
    }
}

@Composable
private fun QuotaWindowRow(quota: DashboardQuota, onEdit: () -> Unit) {
    val percent = quota.usedPercent
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(quota.kind.label(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(percent?.let { "$it% used" } ?: "Unavailable", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Edit") }
            }
        }
        LinearProgressIndicator(
            progress = { (percent ?: 0).coerceIn(0, 100) / 100f },
            modifier = Modifier.fillMaxWidth().height(5.dp),
            color = when { percent == null -> MaterialTheme.colorScheme.outline; percent >= 90 -> MaterialTheme.colorScheme.error; percent >= 80 -> MaterialTheme.colorScheme.tertiary; else -> MaterialTheme.colorScheme.secondary },
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ProviderMark(platform: Platform) {
    val tint = when (platform) { Platform.CLAUDE -> MaterialTheme.colorScheme.tertiaryContainer; Platform.CHATGPT -> MaterialTheme.colorScheme.primaryContainer; Platform.CODEX -> MaterialTheme.colorScheme.secondaryContainer; Platform.ANTIGRAVITY -> MaterialTheme.colorScheme.surfaceVariant }
    Surface(shape = RoundedCornerShape(13.dp), color = tint, modifier = Modifier.size(42.dp)) {
        Box(contentAlignment = Alignment.Center) { Text(providerName(platform).take(1), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge) }
    }
}

@Composable
private fun StateChip(state: DataState) {
    val label = stateLabel(state)
    val color = when (state) { DataState.LIVE -> MaterialTheme.colorScheme.primaryContainer; DataState.ESTIMATED -> MaterialTheme.colorScheme.tertiaryContainer; DataState.UNAVAILABLE -> MaterialTheme.colorScheme.surfaceVariant }
    Surface(shape = CircleShape, color = color) { Text(label, Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun EmptyState(
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("＋", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (actionLabel != null && onAction != null) {
                Button(onClick = onAction, modifier = Modifier.fillMaxWidth()) { Text(actionLabel) }
            }
        }
    }
}

@Composable
private fun SettingRow(title: String, detail: String) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AddAccountDialog(existingAccount: AccountEntity? = null, onDismiss: () -> Unit, onSave: (Platform, String, String?, String?) -> Unit) {
    var platform by remember(existingAccount) { mutableStateOf(existingAccount?.platform ?: Platform.CHATGPT) }
    var label by remember(existingAccount) { mutableStateOf(existingAccount?.label ?: "Personal") }
    var plan by remember(existingAccount) { mutableStateOf(existingAccount?.plan.orEmpty()) }
    var apiKey by remember(existingAccount) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existingAccount == null) "Add an account" else "Edit account") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Provider", style = MaterialTheme.typography.labelMedium)
                Platform.entries.forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = platform == item, onClick = { platform = item }, enabled = existingAccount == null)
                        Text(providerName(item))
                    }
                }
                OutlinedTextField(label, { label = it }, label = { Text("Account label") }, singleLine = true)
                OutlinedTextField(plan, { plan = it }, label = { Text("Plan (optional)") }, singleLine = true)
                Text("Connect a real API account", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("Provider API key") },
                    placeholder = { Text("Paste API key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                Text(apiKeyHelp(platform), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("The key is encrypted on this device and sent directly to the provider over HTTPS. QuotaMeter never asks for your provider password. API access is not the same as a consumer subscription login.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
            }
        },
        confirmButton = { TextButton(onClick = { if (label.isNotBlank()) onSave(platform, label.trim(), plan.trim().ifBlank { null }, apiKey.trim().ifBlank { null }) }) { Text(if (existingAccount == null) "Add account" else "Save changes") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ManualUsageDialog(account: AccountEntity, initialQuota: DashboardQuota?, onDismiss: () -> Unit, onSave: (Int, Long, WindowKind) -> Unit) {
    val initialResetHours = initialQuota?.resetAtEpochSeconds?.let { resetAt ->
        (((resetAt - System.currentTimeMillis() / 1000).coerceAtLeast(3600) / 3600).coerceAtMost(720)).toString()
    } ?: "5"
    var percentText by remember(initialQuota) { mutableStateOf(initialQuota?.usedPercent?.toString().orEmpty()) }
    var resetText by remember(initialQuota) { mutableStateOf(initialResetHours) }
    var kind by remember(initialQuota) { mutableStateOf(initialQuota?.kind ?: WindowKind.SESSION_5H) }
    val percent = percentText.toIntOrNull()
    val hours = resetText.toLongOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Enter usage") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${providerName(account.platform)} · ${account.label}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("This is a manual estimate, not a provider reading.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                OutlinedTextField(percentText, { percentText = it.filter(Char::isDigit).take(3) }, label = { Text("Usage used (%)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(resetText, { resetText = it.filter(Char::isDigit).take(3) }, label = { Text("Hours until reset") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                Text("Quota window", style = MaterialTheme.typography.labelMedium)
                WindowKind.entries.forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = kind == item, onClick = { kind = item })
                        Text(item.label())
                    }
                }
                if (percentText.isNotBlank() && (percent == null || percent !in 0..100)) Text("Enter a value from 0 to 100.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                if (resetText.isNotBlank() && (hours == null || hours !in 1..720)) Text("Reset must be between 1 and 720 hours.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
            }
        },
        confirmButton = {
            TextButton(enabled = percent != null && percent in 0..100 && hours != null && hours in 1..720, onClick = { onSave(percent!!, hours!!, kind) }) { Text("Save estimate") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun apiKeyHelp(platform: Platform) = when (platform) {
    Platform.CLAUDE -> "Use an Anthropic Console API key. An organization Admin/Analytics key is required for daily token analytics; a standard API key verifies API access only."
    Platform.CHATGPT -> "Use an OpenAI Platform API key. An organization Admin API key is required for organization usage analytics. This does not read ChatGPT Plus/Pro quota."
    Platform.CODEX -> "Use an OpenAI Platform API key to verify API-key mode. This does not sign in to your Codex subscription or read its quota; API requests are billed separately."
    Platform.ANTIGRAVITY -> "Use a Google AI Studio Gemini API key to verify Gemini API access. This is separate from Google Antigravity sign-in and plan quota."
}
private fun connectionLabel(status: ConnectionStatus) = when (status) {
    ConnectionStatus.CONNECTED -> "API key verified"
    ConnectionStatus.SYNCING -> "Connecting…"
    ConnectionStatus.STALE -> "Not connected"
    ConnectionStatus.ERROR -> "Connection error"
    ConnectionStatus.NEEDS_REAUTH -> "Credential rejected · reconnect"
}
private fun providerName(platform: Platform) = when (platform) {
    Platform.CLAUDE -> "Claude"
    Platform.CHATGPT -> "ChatGPT"
    Platform.CODEX -> "Codex"
    Platform.ANTIGRAVITY -> "Antigravity"
}
private fun stateLabel(state: DataState) = when (state) { DataState.LIVE -> "Live"; DataState.ESTIMATED -> "Estimate"; DataState.UNAVAILABLE -> "Unavailable" }
private fun WindowKind.label() = when (this) {
    WindowKind.SESSION_5H -> "5-hour session"
    WindowKind.DAILY -> "Daily"
    WindowKind.WEEKLY -> "Weekly"
    WindowKind.MODEL_WEEKLY -> "Model weekly"
    WindowKind.CREDITS -> "Credits"
}
private fun Long.formatted() = java.text.NumberFormat.getIntegerInstance().format(this)

private fun countdown(seconds: Long): String {
    if (seconds <= 0) return "Reset due"
    val hours = TimeUnit.SECONDS.toHours(seconds)
    val minutes = TimeUnit.SECONDS.toMinutes(seconds) % 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}


private fun formatUsd(micros: Long): String {
    val amount = BigDecimal.valueOf(micros, 6)
    return NumberFormat.getCurrencyInstance(Locale.US).format(amount)
}
