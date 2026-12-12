package com.bootscreen.quotameter.data

import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Parses provider-reported OpenAI organization costs into integer micro-USD.
 * A bucket is omitted if any result is missing a valid USD amount.
 */
internal object OpenAiCostParser {
    fun parsePage(json: JSONObject): Map<Long, Long> {
        val costs = linkedMapOf<Long, Long>()
        val data = json.optJSONArray("data") ?: return costs
        for (i in 0 until data.length()) {
            val bucket = data.optJSONObject(i) ?: continue
            val start = bucket.optLong("start_time")
            if (start <= 0L) continue
            val results = bucket.optJSONArray("results") ?: continue
            var total = BigDecimal.ZERO
            var completeUsdBucket = true
            for (j in 0 until results.length()) {
                val amount = results.optJSONObject(j)?.optJSONObject("amount")
                val currency = amount?.optString("currency")
                val value = amount?.optString("value")
                if (!currency.equals("usd", ignoreCase = true) || value.isNullOrBlank() || value == "null") {
                    completeUsdBucket = false
                    break
                }
                val parsed = runCatching { BigDecimal(value) }.getOrNull()
                if (parsed == null || parsed.signum() < 0) {
                    completeUsdBucket = false
                    break
                }
                total = total.add(parsed)
            }
            if (completeUsdBucket) {
                val micros = runCatching {
                    total.multiply(BigDecimal("1000000"))
                        .setScale(0, RoundingMode.HALF_UP)
                        .longValueExact()
                }.getOrNull()
                if (micros != null) costs[start] = micros
            }
        }
        return costs
    }
}
