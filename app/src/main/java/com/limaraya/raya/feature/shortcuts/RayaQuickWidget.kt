package com.limaraya.raya.feature.shortcuts

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import com.limaraya.raya.R

/** A static launcher for public tab names. No gallery read, thumbnail, count, user title or Vault data. */
class RayaQuickWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.raya_quick_widget)
        val links = listOf(
            R.id.raya_widget_moments to QuickLink.Moments,
            R.id.raya_widget_albums to QuickLink.Albums,
            R.id.raya_widget_collections to QuickLink.Collections,
        )
        for ((viewId, link) in links) {
            val target = PendingIntent.getActivity(
                context, link.ordinal + 7320, link.openIntent(context),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(viewId, target)
        }
        appWidgetManager.updateAppWidget(appWidgetIds, views)
    }
}
