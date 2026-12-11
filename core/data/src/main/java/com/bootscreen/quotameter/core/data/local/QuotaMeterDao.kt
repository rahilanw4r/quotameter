package com.bootscreen.quotameter.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface QuotaMeterDao {
    @Query("SELECT * FROM accounts ORDER BY platform, label")
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM usage_windows WHERE accountId = :accountId ORDER BY kind")
    fun observeWindows(accountId: String): Flow<List<UsageWindowEntity>>

    @Query("SELECT * FROM usage_snapshots WHERE accountId = :accountId ORDER BY takenAtEpochMillis DESC")
    fun observeSnapshots(accountId: String): Flow<List<UsageSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: AccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: UsageSnapshotEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWindows(windows: List<UsageWindowEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<QuotaEventEntity>)
}
