package com.bootscreen.quotameter.data

import java.io.IOException
import org.junit.Assert.assertDoesNotThrow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PaginationCompletenessTest {
    @Test
    fun completePaginationIsAccepted() {
        assertDoesNotThrow {
            requireCompletePagination(null, maxPages = 10, pageCount = 3, source = "OpenAI usage")
        }
    }

    @Test
    fun exhaustedPaginationWithAnotherPageIsRejected() {
        val error = assertThrows(IOException::class.java) {
            requireCompletePagination("next-token", maxPages = 10, pageCount = 10, source = "Anthropic usage")
        }
        assertEquals(
            "Anthropic usage pagination exceeded 10 pages after 10 pages; results are incomplete.",
            error.message
        )
    }

    @Test
    fun emptyPageTokenIsStillRejectedWhenPresent() {
        assertThrows(IOException::class.java) {
            requireCompletePagination("", maxPages = 10, pageCount = 10, source = "OpenAI cost")
        }
    }

    @Test
    fun nonPositivePageLimitIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            requireCompletePagination(null, maxPages = 0, pageCount = 0, source = "OpenAI usage")
        }
    }
}
