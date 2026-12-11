package com.bootscreen.quotameter.core.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.bootscreen.quotameter.core.data.model.DataState
import com.bootscreen.quotameter.core.data.model.WindowKind

@Entity(tableName = "usage_windows")
data class UsageWindowEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val snapshotId: String,
    val kind: WindowKind,
    val modelGroup: String?,
    val usedPercent: Int?,
    val resetAtEpochSeconds: Long?,
    val dataState: DataState
)
