package com.bootscreen.quotameter.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.bootscreen.quotameter.MainActivity
import com.bootscreen.quotameter.R
import com.bootscreen.quotameter.data.QuotaSyncWorkerEntryPoint
import com.bootscreen.quotameter.core.data.local.QuotaMeterDao
import com.bootscreen.quotameter.core.data.model.DataState
import com.bootscreen.quotameter.core.data.model.WindowKind
import dagger.hilt.android.EntryPointAccessors
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class UsageWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                updateWidgets(context, manager, widgetIds)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                showUnavailable(context, manager, widgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun updateWidgets(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
        if (widgetIds.isEmpty()) return
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            QuotaSyncWorkerEntryPoint::class.java
        )
        val dao: QuotaMeterDao = entryPoint.quotaMeterDao()
        val accounts = dao.observeAccounts().first().associateBy { it.id }
        val snapshots = dao.observeAllSnapshots().first().associateBy { it.id }
        val latest = dao.observeAllWindows().first()
            .mapNotNull { window ->
                val snapshot = snapshots[window.snapshotId] ?: return@mapNotNull null
                val account = accounts[window.accountId] ?: return@mapNotNull null
                Triple(snapshot.takenAtEpochMillis, account, window)
            }
            .maxByOrNull { it.first }

        widgetIds.forEach { widgetId ->
            val views = RemoteViews(context.packageName, R.layout.widget_usage)
            val openApp = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_title, openApp)
            views.setOnClickPendingIntent(R.id.widget_account, openApp)
            views.setOnClickPendingIntent(R.id.widget_usage, openApp)

            if (latest == null) {
                views.setTextViewText(R.id.widget_account, "No saved usage yet")
                views.setTextViewText(R.id.widget_usage, "—")
                views.setTextViewText(R.id.widget_state, "Open QuotaMeter to add an estimate.")
                views.setViewVisibility(R.id.widget_progress, android.view.View.GONE)
            } else {
                val (takenAt, account, window) = latest
                val kindLabel = when (window.kind) {
                    WindowKind.SESSION_5H -> "5-hour session"
                    WindowKind.DAILY -> "Daily"
                    WindowKind.WEEKLY -> "Weekly"
                    WindowKind.MODEL_WEEKLY -> "Model weekly"
                    WindowKind.CREDITS -> "Credits"
                }
                val percentage = window.usedPercent
                views.setTextViewText(R.id.widget_account, "${account.label} · $kindLabel")
                views.setTextViewText(R.id.widget_usage, percentage?.let { "$it% used" } ?: "Usage unavailable")
                if (percentage != null) {
                    views.setViewVisibility(R.id.widget_progress, android.view.View.VISIBLE)
                    views.setProgressBar(R.id.widget_progress, 100, percentage.coerceIn(0, 100), false)
                } else {
                    views.setViewVisibility(R.id.widget_progress, android.view.View.GONE)
                }
                val source = when (window.dataState) {
                    DataState.LIVE -> "Provider-reported"
                    DataState.ESTIMATED -> "Manual estimate"
                    DataState.UNAVAILABLE -> "Unavailable"
                }
                val reset = window.resetAtEpochSeconds?.let {
                    " · Resets ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(it * 1000))}"
                }.orEmpty()
                views.setTextViewText(
                    R.id.widget_state,
                    "$source · Updated ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(takenAt))}$reset"
                )
            }
            manager.updateAppWidget(widgetId, views)
        }
    }

    private fun showUnavailable(context: Context, manager: AppWidgetManager, widgetIds: IntArray) {
        widgetIds.forEach { widgetId ->
            val views = RemoteViews(context.packageName, R.layout.widget_usage)
            views.setTextViewText(R.id.widget_account, "Usage temporarily unavailable")
            views.setTextViewText(R.id.widget_usage, "—")
            views.setTextViewText(R.id.widget_state, "Open QuotaMeter to refresh.")
            views.setViewVisibility(R.id.widget_progress, android.view.View.GONE)
            val openApp = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_title, openApp)
            views.setOnClickPendingIntent(R.id.widget_account, openApp)
            views.setOnClickPendingIntent(R.id.widget_usage, openApp)
            manager.updateAppWidget(widgetId, views)
        }
    }

    companion object {
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun requestRefresh(context: Context) {
            widgetScope.launch {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, UsageWidgetProvider::class.java))
                try {
                    UsageWidgetProvider().updateWidgets(context, manager, ids)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    UsageWidgetProvider().showUnavailable(context, manager, ids)
                }
            }
        }
    }
}
