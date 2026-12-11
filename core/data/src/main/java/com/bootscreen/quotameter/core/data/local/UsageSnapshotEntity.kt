package com.bootscreen.quotameter.core.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "usage_snapshots")
data class UsageSnapshotEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val takenAtEpochMillis: Long
)
