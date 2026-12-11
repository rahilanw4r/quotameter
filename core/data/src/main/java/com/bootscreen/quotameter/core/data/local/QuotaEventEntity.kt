package com.bootscreen.quotameter.core.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.bootscreen.quotameter.core.data.model.QuotaEventType
import com.bootscreen.quotameter.core.data.model.WindowKind

@Entity(tableName = "quota_events")
data class QuotaEventEntity(
    @PrimaryKey val id: String,
    val accountId: String,
    val windowKind: WindowKind,
    val type: QuotaEventType,
    val occurredAtEpochMillis: Long
)
