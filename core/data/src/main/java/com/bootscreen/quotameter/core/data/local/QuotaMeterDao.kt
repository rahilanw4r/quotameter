package com.bootscreen.quotameter.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface QuotaMeterDao {
    @Query("SELECT * FROM accounts ORDER BY platform, label")
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM usage_windows WHERE accountId = :accountId ORDER BY kind")
    fun observeWindows(accountId: String): Flow<List<UsageWindowEntity>>

    @Query("SELECT * FROM usage_snapshots WHERE accountId = :accountId ORDER BY takenAtEpochMillis DESC")
    fun observeSnapshots(accountId: String): Flow<List<UsageSnapshotEntity>>

    @Query("SELECT usage_windows.* FROM usage_windows INNER JOIN usage_snapshots ON usage_windows.snapshotId = usage_snapshots.id ORDER BY usage_snapshots.takenAtEpochMillis DESC")
    fun observeAllWindows(): Flow<List<UsageWindowEntity>>

    @Query("SELECT * FROM usage_snapshots ORDER BY takenAtEpochMillis DESC")
    fun observeAllSnapshots(): Flow<List<UsageSnapshotEntity>>

    @Query("SELECT * FROM api_usage WHERE accountId = :accountId ORDER BY periodStartEpochSeconds DESC")
    fun observeApiUsage(accountId: String): Flow<List<ApiUsageEntity>>

    @Query("SELECT * FROM api_usage ORDER BY periodStartEpochSeconds DESC")
    fun observeAllApiUsage(): Flow<List<ApiUsageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApiUsage(rows: List<ApiUsageEntity>)

    @Query("DELETE FROM api_usage WHERE accountId = :accountId")
    suspend fun deleteApiUsageForAccount(accountId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: AccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: UsageSnapshotEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWindows(windows: List<UsageWindowEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<QuotaEventEntity>)

    @Transaction
    suspend fun saveUsageSnapshot(snapshot: UsageSnapshotEntity, windows: List<UsageWindowEntity>) {
        insertSnapshot(snapshot)
        insertWindows(windows)
    }

    @Query("DELETE FROM usage_windows WHERE accountId = :accountId")
    suspend fun deleteWindowsForAccount(accountId: String)

    @Query("DELETE FROM usage_snapshots WHERE accountId = :accountId")
    suspend fun deleteSnapshotsForAccount(accountId: String)

    @Query("DELETE FROM quota_events WHERE accountId = :accountId")
    suspend fun deleteEventsForAccount(accountId: String)

    @Query("DELETE FROM accounts WHERE id = :accountId")
    suspend fun deleteAccountRow(accountId: String)

    @Transaction
    suspend fun deleteAccount(accountId: String) {
        deleteWindowsForAccount(accountId)
        deleteSnapshotsForAccount(accountId)
        deleteEventsForAccount(accountId)
        deleteAccountRow(accountId)
    }
}
