package com.bootscreen.quotameter.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.bootscreen.quotameter.core.data.local.QuotaMeterDao
import com.bootscreen.quotameter.core.data.model.ConnectionStatus
import com.bootscreen.quotameter.core.security.EncryptedCredentialStore
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

@EntryPoint
@InstallIn(SingletonComponent::class)
interface QuotaSyncWorkerEntryPoint {
    fun quotaMeterDao(): QuotaMeterDao
    fun credentialStore(): EncryptedCredentialStore
}

class QuotaSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val dependencies = EntryPointAccessors.fromApplication(
            applicationContext,
            QuotaSyncWorkerEntryPoint::class.java
        )
        val dao = dependencies.quotaMeterDao()
        val credentialStore = dependencies.credentialStore()
        val accounts = dao.observeAccounts().first()
        val client = ApiUsageClient()
        var retryRequired = false

        for (account in accounts) {
            try {
                val key = withContext(Dispatchers.IO) { credentialStore.get(account.id) }
                    ?.takeIf { it.isNotBlank() } ?: continue
                dao.upsertAccount(account.copy(status = ConnectionStatus.SYNCING))
                val result = client.connect(account.id, account.platform, key)
                if (result.usageRows.isNotEmpty()) dao.insertApiUsage(result.usageRows)
                dao.upsertAccount(
                    account.copy(
                        status = ConnectionStatus.CONNECTED,
                        lastSyncAtEpochMillis = System.currentTimeMillis()
                    )
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (shouldRetrySync(error)) retryRequired = true
                val status = if (error is ProviderApiException && error.statusCode in setOf(401, 403)) {
                    ConnectionStatus.NEEDS_REAUTH
                } else {
                    ConnectionStatus.ERROR
                }
                try {
                    dao.upsertAccount(account.copy(status = status))
                } catch (persistenceError: CancellationException) {
                    throw persistenceError
                } catch (_: Exception) {
                    // A failed status write must not turn this worker into a permanent failure.
                    // Retry the work so the account state can be persisted on a later attempt.
                    retryRequired = true
                }
            }
        }
        return if (retryRequired) Result.retry() else Result.success()
    }
}

internal fun shouldRetrySync(error: Throwable): Boolean = when (error) {
    is IOException -> true
    is ProviderApiException -> error.statusCode in setOf(408, 425, 429) || error.statusCode in 500..599
    else -> false
}
