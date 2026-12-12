package com.bootscreen.quotameter.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.bootscreen.quotameter.core.data.local.QuotaMeterDao
import com.bootscreen.quotameter.core.data.local.QuotaMeterDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS api_usage (id TEXT NOT NULL, accountId TEXT NOT NULL, periodStartEpochSeconds INTEGER NOT NULL, periodEndEpochSeconds INTEGER NOT NULL, inputTokens INTEGER NOT NULL, outputTokens INTEGER NOT NULL, cachedInputTokens INTEGER NOT NULL, requests INTEGER NOT NULL, costMicrosUsd INTEGER, model TEXT, fetchedAtEpochMillis INTEGER NOT NULL, PRIMARY KEY(id))")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_api_usage_accountId ON api_usage(accountId)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_api_usage_periodStartEpochSeconds ON api_usage(periodStartEpochSeconds)")
        }
    }
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): QuotaMeterDatabase =
        Room.databaseBuilder(context, QuotaMeterDatabase::class.java, "quotameter.db")
            .addMigrations(MIGRATION_1_2)
            .build()

    @Provides
    fun provideQuotaMeterDao(database: QuotaMeterDatabase): QuotaMeterDao =
        database.quotaMeterDao()
}
