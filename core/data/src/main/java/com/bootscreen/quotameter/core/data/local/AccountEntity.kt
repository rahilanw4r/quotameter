package com.bootscreen.quotameter.core.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.bootscreen.quotameter.core.data.model.ConnectionStatus
import com.bootscreen.quotameter.core.data.model.Platform

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val platform: Platform,
    val label: String,
    val plan: String?,
    val status: ConnectionStatus,
    val lastSyncAtEpochMillis: Long?
)
