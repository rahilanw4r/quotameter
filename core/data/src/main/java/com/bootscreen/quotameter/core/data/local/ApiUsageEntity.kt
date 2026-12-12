package com.bootscreen.quotameter.core.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Provider-reported API usage. This is not a consumer subscription quota. */
@Entity(
    tableName = "api_usage",
    indices = [Index("accountId"), Index("periodStartEpochSeconds")]
)
data class ApiUsageEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val periodStartEpochSeconds: Long,
    val periodEndEpochSeconds: Long,
    val inputTokens: Long,
    val outputTokens: Long,
    val cachedInputTokens: Long,
    val requests: Long,
    val costMicrosUsd: Long?,
    val model: String?,
    val fetchedAtEpochMillis: Long
) {
    val totalTokens: Long get() = inputTokens + outputTokens
}
