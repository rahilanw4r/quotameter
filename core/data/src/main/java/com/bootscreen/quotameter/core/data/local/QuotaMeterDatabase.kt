package com.bootscreen.quotameter.core.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        AccountEntity::class,
        UsageWindowEntity::class,
        UsageSnapshotEntity::class,
        QuotaEventEntity::class,
        ApiUsageEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(QuotaMeterConverters::class)
abstract class QuotaMeterDatabase : RoomDatabase() {
    abstract fun quotaMeterDao(): QuotaMeterDao
}
