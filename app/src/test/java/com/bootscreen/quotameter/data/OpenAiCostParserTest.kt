package com.bootscreen.quotameter.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class OpenAiCostParserTest {
    @Test
    fun sumsUsdAmountsAndConvertsToMicros() {
        val response = JSONObject(
            """{"data":[{"start_time":1000,"results":[
                {"amount":{"value":0.06,"currency":"usd"}},
                {"amount":{"value":0.04,"currency":"USD"}}
            ]}]}"""
        )

        assertEquals(100_000L, OpenAiCostParser.parsePage(response)[1000L])
    }

    @Test
    fun omitsBucketWhenCurrencyIsNotUsd() {
        val response = JSONObject(
            """{"data":[{"start_time":1000,"results":[
                {"amount":{"value":0.06,"currency":"usd"}},
                {"amount":{"value":2.0,"currency":"eur"}}
            ]}]}"""
        )

        assertFalse(OpenAiCostParser.parsePage(response).containsKey(1000L))
    }

    @Test
    fun omitsBucketWhenAmountIsMissing() {
        val response = JSONObject(
            """{"data":[{"start_time":1000,"results":[
                {"amount":{"currency":"usd"}}
            ]}]}"""
        )

        assertFalse(OpenAiCostParser.parsePage(response).containsKey(1000L))
    }
}
