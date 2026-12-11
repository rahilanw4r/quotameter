package com.bootscreen.quotameter.core.data.provider

import com.bootscreen.quotameter.core.data.local.AccountEntity
import com.bootscreen.quotameter.core.data.local.UsageWindowEntity
import com.bootscreen.quotameter.core.data.model.Platform

interface UsageProvider {
    val platform: Platform
    suspend fun authenticate(): AuthResult
    suspend fun fetchUsage(account: AccountEntity): ProviderResult
}

sealed interface AuthResult {
    data class Authenticated(val account: AccountEntity) : AuthResult
    data class Failed(val reason: String) : AuthResult
}

sealed interface ProviderResult {
    data class Live(val snapshot: ProviderSnapshot) : ProviderResult
    data class Unavailable(val reason: UnavailableReason) : ProviderResult
}

data class ProviderSnapshot(
    val account: AccountEntity,
    val windows: List<UsageWindowEntity>,
    val takenAtEpochMillis: Long
)

enum class UnavailableReason { NEEDS_REAUTH, RATE_LIMITED, ENDPOINT_CHANGED, NETWORK_ERROR, NOT_SUPPORTED }
