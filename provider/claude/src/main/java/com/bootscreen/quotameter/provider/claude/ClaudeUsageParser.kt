package com.bootscreen.quotameter.provider.claude

import com.bootscreen.quotameter.core.data.local.UsageWindowEntity
import com.bootscreen.quotameter.core.data.model.DataState
import com.bootscreen.quotameter.core.data.model.WindowKind
import org.json.JSONObject
import java.time.Instant
import java.time.OffsetDateTime

/** Defensive parser for the undocumented Claude subscription usage response. */
object ClaudeUsageParser {
    fun parse(accountId: String, snapshotId: String, payload: String): List<UsageWindowEntity> {
        val root = runCatching { JSONObject(payload) }.getOrNull() ?: return emptyList()
        val parsed = mutableListOf<UsageWindowEntity>()
        root.optJSONArray("limits")?.let { limits ->
            for (index in 0 until limits.length()) {
                val item = limits.optJSONObject(index) ?: continue
                parseLimit(accountId, snapshotId, item)?.let(parsed::add)
            }
        }
        if (parsed.isEmpty()) {
            parseLegacy(accountId, snapshotId, root, "five_hour", WindowKind.SESSION_5H, null)?.let(parsed::add)
            parseLegacy(accountId, snapshotId, root, "seven_day", WindowKind.WEEKLY, null)?.let(parsed::add)
            parseLegacy(accountId, snapshotId, root, "seven_day_opus", WindowKind.MODEL_WEEKLY, "Opus")?.let(parsed::add)
            parseLegacy(accountId, snapshotId, root, "seven_day_sonnet", WindowKind.MODEL_WEEKLY, "Sonnet")?.let(parsed::add)
        }
        return parsed.distinctBy { "${it.kind}:${it.modelGroup}" }
    }

    private fun parseLimit(accountId: String, snapshotId: String, item: JSONObject): UsageWindowEntity? {
        val kindName = item.optString("kind")
        val kind = when (kindName) {
            "session" -> WindowKind.SESSION_5H
            "weekly_all" -> WindowKind.WEEKLY
            "weekly_scoped" -> WindowKind.MODEL_WEEKLY
            else -> return null
        }
        val percent = item.optDouble("percent", Double.NaN)
        if (!percent.isFinite() || percent !in 0.0..100.0) return null
        val model = if (kind == WindowKind.MODEL_WEEKLY) {
            item.optJSONObject("scope")?.optJSONObject("model")?.optString("display_name")
                ?.takeIf { it.isNotBlank() }
        } else null
        if (kind == WindowKind.MODEL_WEEKLY && model == null) return null
        return makeWindow(accountId, snapshotId, kind, model, percent, item.optString("resets_at"), kindName)
    }

    private fun parseLegacy(
        accountId: String, snapshotId: String, root: JSONObject, key: String,
        kind: WindowKind, model: String?
    ): UsageWindowEntity? {
        val value = root.optJSONObject(key) ?: return null
        val percent = value.optDouble("utilization", Double.NaN)
        if (!percent.isFinite() || percent !in 0.0..100.0) return null
        return makeWindow(accountId, snapshotId, kind, model, percent, value.optString("resets_at"), key)
    }

    private fun makeWindow(
        accountId: String, snapshotId: String, kind: WindowKind, model: String?,
        percent: Double, reset: String, suffix: String
    ) = UsageWindowEntity(
        id = "$snapshotId-$suffix-${model.orEmpty()}",
        accountId = accountId,
        snapshotId = snapshotId,
        kind = kind,
        modelGroup = model,
        usedPercent = percent.toInt().coerceIn(0, 100),
        resetAtEpochSeconds = parseTimestamp(reset),
        dataState = DataState.LIVE
    )

    private fun parseTimestamp(value: String): Long? {
        if (value.isBlank() || value == "null") return null
        return runCatching { Instant.parse(value).epochSecond }.getOrElse {
            runCatching { OffsetDateTime.parse(value).toEpochSecond() }.getOrNull()
        }
    }
}
