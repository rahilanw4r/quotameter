package com.bootscreen.quotameter

import android.os.Bundle
import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.net.Uri
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.bootscreen.quotameter.core.data.local.AccountEntity
import com.bootscreen.quotameter.core.data.local.QuotaMeterDao
import com.bootscreen.quotameter.core.data.local.UsageSnapshotEntity
import com.bootscreen.quotameter.core.data.local.UsageWindowEntity
import com.bootscreen.quotameter.core.data.model.ConnectionStatus
import com.bootscreen.quotameter.core.data.model.DataState
import com.bootscreen.quotameter.core.data.model.Platform
import com.bootscreen.quotameter.core.data.model.WindowKind
import com.bootscreen.quotameter.core.designsystem.QuotaMeterTheme
import com.bootscreen.quotameter.core.security.EncryptedCredentialStore
import com.bootscreen.quotameter.data.ApiUsageClient
import com.bootscreen.quotameter.data.ProviderApiException
import com.bootscreen.quotameter.data.UsageCsvExporter
import com.bootscreen.quotameter.data.shouldNotifyUsageEstimate
import com.bootscreen.quotameter.widget.UsageWidgetProvider
import com.bootscreen.quotameter.feature.dashboard.DashboardCardModel
import com.bootscreen.quotameter.feature.dashboard.DashboardHistoryItem
import com.bootscreen.quotameter.feature.dashboard.DashboardQuota
import com.bootscreen.quotameter.feature.dashboard.DashboardScreen
import com.bootscreen.quotameter.feature.dashboard.aggregateApiUsage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var quotaMeterDao: QuotaMeterDao
    @Inject lateinit var credentialStore: EncryptedCredentialStore
    private var pendingCsvExport: String? = null
    private val exportCsvLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        val csv = pendingCsvExport
        pendingCsvExport = null
        if (uri != null && csv != null) {
            runCatching {
                contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(csv) }
                    ?: error("Could not open the selected file.")
            }.onSuccess {
                Toast.makeText(this, "Usage CSV exported.", Toast.LENGTH_LONG).show()
            }.onFailure { error ->
                Toast.makeText(this, "Export failed: ${error.message.orEmpty().take(120)}", Toast.LENGTH_LONG).show()
            }
        }
    }

    fun exportUsageCsv(csv: String) {
        pendingCsvExport = csv
        exportCsvLauncher.launch("quotameter-usage.csv")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            QuotaMeterTheme {
                QuotaMeterApp(dao = quotaMeterDao, credentialStore = credentialStore)
            }
        }
    }
}

@Composable
private fun QuotaMeterApp(dao: QuotaMeterDao, credentialStore: EncryptedCredentialStore) {
    val context = LocalContext.current
    val accounts by dao.observeAccounts().collectAsState(initial = emptyList())
    val windows by dao.observeAllWindows().collectAsState(initial = emptyList())
    val snapshots by dao.observeAllSnapshots().collectAsState(initial = emptyList())
    val apiRows by dao.observeAllApiUsage().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val apiUsageClient = remember { ApiUsageClient() }
    val notificationPreferences = remember { context.getSharedPreferences("notification_preferences", Context.MODE_PRIVATE) }
    var notificationsEnabled by remember { mutableStateOf(notificationPreferences.getBoolean("usage_estimate_alerts", false)) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsEnabled = granted
        notificationPreferences.edit().putBoolean("usage_estimate_alerts", granted).apply()
    }
    val updateNotificationsEnabled: (Boolean) -> Unit = { enabled ->
        if (!enabled) {
            notificationsEnabled = false
            notificationPreferences.edit().putBoolean("usage_estimate_alerts", false).apply()
        } else if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            notificationsEnabled = true
            notificationPreferences.edit().putBoolean("usage_estimate_alerts", true).apply()
        }
    }

    val accountById = remember(accounts) { accounts.associateBy { it.id } }
    val snapshotById = remember(snapshots) { snapshots.associateBy { it.id } }
    val apiUsageByAccount = remember(apiRows) {
        val cutoff = System.currentTimeMillis() / 1000 - 31L * 24L * 60L * 60L
        apiRows.filter { it.periodStartEpochSeconds >= cutoff }
            .groupBy { it.accountId }
            .mapValues { (_, rows) -> aggregateApiUsage(rows) }
    }
    val cards = remember(accounts, windows, snapshots, apiUsageByAccount) {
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
                additionalQuotas = latestByKind.drop(1).map(toQuota),
                apiUsage = apiUsageByAccount[account.id]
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

    suspend fun syncAccount(account: AccountEntity, secret: String) {
        dao.upsertAccount(account.copy(status = ConnectionStatus.SYNCING))
        try {
            val result = apiUsageClient.connect(account.id, account.platform, secret)
            if (result.usageRows.isNotEmpty()) dao.insertApiUsage(result.usageRows)
            dao.upsertAccount(account.copy(status = ConnectionStatus.CONNECTED, lastSyncAtEpochMillis = System.currentTimeMillis()))
            Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            val status = if (error is ProviderApiException && error.statusCode in setOf(401, 403)) {
                ConnectionStatus.NEEDS_REAUTH
            } else {
                ConnectionStatus.ERROR
            }
            val message = error.message.orEmpty()
            dao.upsertAccount(account.copy(status = status))
            Toast.makeText(context, "Sync failed: ${message.take(160)}", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(Unit) {
        val savedAccounts = dao.observeAccounts().first()
        savedAccounts.forEach { account ->
            val secret = try {
                withContext(Dispatchers.IO) { credentialStore.get(account.id) }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                dao.upsertAccount(account.copy(status = ConnectionStatus.ERROR))
                null
            }
            if (!secret.isNullOrBlank()) syncAccount(account, secret)
        }
    }

    DashboardScreen(
        cards = cards,
        history = history,
        onAddAccount = { platform, label, plan, apiKey ->
            scope.launch {
                val account = AccountEntity(
                    id = UUID.randomUUID().toString(),
                    platform = platform,
                    label = label,
                    plan = plan,
                    status = ConnectionStatus.STALE,
                    lastSyncAtEpochMillis = null
                )
                dao.upsertAccount(account)
                if (!apiKey.isNullOrBlank()) {
                    try {
                        withContext(Dispatchers.IO) { credentialStore.put(account.id, apiKey) }
                        syncAccount(account, apiKey)
                    } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
                        dao.upsertAccount(account.copy(status = ConnectionStatus.ERROR))
                        Toast.makeText(context, "Could not securely save credential: ${error.message.orEmpty().take(120)}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        },
        onUpdateAccount = { account, label, plan, apiKey ->
            scope.launch {
                val hasReplacementKey = !apiKey.isNullOrBlank()
                val updated = account.copy(
                    label = label,
                    plan = plan,
                    status = if (hasReplacementKey) ConnectionStatus.STALE else account.status,
                    lastSyncAtEpochMillis = if (hasReplacementKey) null else account.lastSyncAtEpochMillis
                )
                dao.upsertAccount(updated)
                if (hasReplacementKey) {
                    try {
                        withContext(Dispatchers.IO) { credentialStore.put(account.id, apiKey!!) }
                        syncAccount(updated, apiKey!!)
                    } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
                        dao.upsertAccount(updated.copy(status = ConnectionStatus.ERROR))
                        Toast.makeText(context, "Could not securely save credential: ${error.message.orEmpty().take(120)}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        },
        onSyncAccount = { accountId ->
            scope.launch {
                val account = accountById[accountId]
                val secret = try {
                    withContext(Dispatchers.IO) { credentialStore.get(accountId) }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    account?.let { dao.upsertAccount(it.copy(status = ConnectionStatus.ERROR)) }
                    Toast.makeText(context, "Could not read the saved API key. Reconnect it to continue.", Toast.LENGTH_LONG).show()
                    null
                }
                if (account == null || secret.isNullOrBlank()) {
                    Toast.makeText(context, "Edit this account and add its provider API key first.", Toast.LENGTH_LONG).show()
                } else {
                    syncAccount(account, secret)
                }
            }
        },
        onDisconnectAccount = { accountId ->
            scope.launch {
                credentialStore.remove(accountId)
                accountById[accountId]?.let { account ->
                    dao.upsertAccount(account.copy(status = ConnectionStatus.STALE, lastSyncAtEpochMillis = null))
                }
                Toast.makeText(context, "API key disconnected. Account and usage history kept.", Toast.LENGTH_LONG).show()
            }
        },
        onSaveManualUsage = { accountId, usedPercent, resetAt, kind ->
            val account = accountById[accountId]
            if (account != null) {
                scope.launch {
                    val previousUsage = windows
                        .filter { it.accountId == accountId && it.kind == kind }
                        .maxByOrNull { snapshotById[it.snapshotId]?.takenAtEpochMillis ?: 0L }
                        ?.usedPercent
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
                    dao.upsertAccount(account)
                    UsageWidgetProvider.requestRefresh(context)
                    if (notificationsEnabled && shouldNotifyUsageEstimate(previousUsage, usedPercent)) {
                        postUsageEstimateNotification(context, account.label, kind.name)
                    }
                }
            }
        },
        onRemoveAccount = { accountId ->
            scope.launch {
                dao.deleteAccount(accountId)
                dao.deleteApiUsageForAccount(accountId)
                withContext(Dispatchers.IO) { credentialStore.remove(accountId) }
            }
        },
        onExportUsage = {
            val csv = UsageCsvExporter.export(history, apiRows, accountById)
            (context as? MainActivity)?.exportUsageCsv(csv)
        },
        notificationsEnabled = notificationsEnabled,
        onNotificationsEnabledChange = updateNotificationsEnabled
    )
}


private fun postUsageEstimateNotification(context: Context, accountLabel: String, windowName: String) {
    if (Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return

    val manager = context.getSystemService(NotificationManager::class.java)
    val channelId = "usage_estimate_alerts"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        manager.createNotificationChannel(
            NotificationChannel(channelId, "Usage estimate alerts", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Alerts when a saved manual usage estimate first reaches 80%."
            }
        )
    }
    val notification = Notification.Builder(context, channelId)
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle("Usage estimate reached 80%")
        .setContentText("$accountLabel · ${windowName.lowercase().replace('_', ' ')}. This is a manually entered estimate.")
        .setAutoCancel(true)
        .build()
    manager.notify("$accountLabel:$windowName".hashCode(), notification)
}
