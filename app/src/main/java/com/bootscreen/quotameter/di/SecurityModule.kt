package com.bootscreen.quotameter.di

import android.content.Context
import com.bootscreen.quotameter.core.security.EncryptedCredentialStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SecurityModule {
    @Provides
    @Singleton
    fun provideCredentialStore(@ApplicationContext context: Context): EncryptedCredentialStore =
        EncryptedCredentialStore(context)
}
