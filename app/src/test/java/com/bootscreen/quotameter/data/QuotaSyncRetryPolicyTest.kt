package com.bootscreen.quotameter.data

import java.io.IOException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuotaSyncRetryPolicyTest {
    @Test
    fun retriesNetworkFailures() {
        assertTrue(shouldRetrySync(IOException("network unavailable")))
    }

    @Test
    fun retriesRateLimitsAndServerErrors() {
        listOf(408, 425, 429, 500, 502, 503, 599).forEach { status ->
            assertTrue("Expected retry for HTTP $status", shouldRetrySync(ProviderApiException(status, "temporary")))
        }
    }

    @Test
    fun doesNotRetryAuthenticationOrOtherClientErrors() {
        listOf(400, 401, 403, 404, 422).forEach { status ->
            assertFalse("Unexpected retry for HTTP $status", shouldRetrySync(ProviderApiException(status, "permanent")))
        }
    }

    @Test
    fun doesNotRetryUnknownProgrammingErrors() {
        assertFalse(shouldRetrySync(IllegalArgumentException("invalid state")))
    }
}
