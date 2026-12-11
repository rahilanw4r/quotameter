package com.bootscreen.quotameter.di

import android.content.Context
import androidx.room.Room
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
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): QuotaMeterDatabase =
        Room.databaseBuilder(context, QuotaMeterDatabase::class.java, "quotameter.db").build()

    @Provides
    fun provideQuotaMeterDao(database: QuotaMeterDatabase): QuotaMeterDao =
        database.quotaMeterDao()
}
