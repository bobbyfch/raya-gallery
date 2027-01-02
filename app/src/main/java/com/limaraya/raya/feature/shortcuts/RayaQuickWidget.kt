package com.limaraya.raya.feature.shortcuts

import com.limaraya.raya.data.safeString

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.limaraya.raya.R
import com.limaraya.raya.data.QuickDestination
import com.limaraya.raya.data.QuickWidgetLayout
import com.limaraya.raya.data.defaultQuickWidgetActions
import com.limaraya.raya.data.normalizeQuickWidgetActions
import com.limaraya.raya.data.quickWidgetLayout

/** Ordered public actions only. No photo IDs, private metadata, user titles or media queries. */
internal object RayaQuickWidgetStore {
    private fun prefs(context: Context) = context.getSharedPreferences("raya_quick_widgets", Context.MODE_PRIVATE)
    private fun key(id: Int) = "widget_$id"
    fun owns(context: Context, id: Int): Boolean = id != AppWidgetManager.INVALID_APPWIDGET_ID && runCatching {
        AppWidgetManager.getInstance(context).getAppWidgetInfo(id)?.provider == ComponentName(context, RayaQuickWidget::class.java)
    }.getOrDefault(false)
    fun load(context: Context, id: Int): List<QuickDestination> = normalizeQuickWidgetActions(
        prefs(context).safeString(key(id), "").orEmpty().split(',')).ifEmpty { defaultQuickWidgetActions }
    fun save(context: Context, id: Int, actions: List<QuickDestination>): Boolean = actions.isNotEmpty() && owns(context, id) &&
        prefs(context).edit().putString(key(id), normalizeQuickWidgetActions(actions.map { it.wireId }).joinToString(",") { it.wireId }).commit()
    fun delete(context: Context, ids: IntArray) { prefs(context).edit().apply { ids.forEach { remove(key(it)) } }.apply() }
    fun restore(context: Context, oldIds: IntArray, newIds: IntArray) {
        val saved = oldIds.map { prefs(context).safeString(key(it)) }
        prefs(context).edit().apply {
            oldIds.forEach { remove(key(it)) }
            newIds.forEachIndexed { index, id -> saved.getOrNull(index)?.let { putString(key(id), it) } }
        }.apply()
    }
}

class RayaQuickWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { updateQuickWidget(context, manager, it) }
    }
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        updateQuickWidget(context, manager, appWidgetId, newOptions)
    }
    override fun onDeleted(context: Context, appWidgetIds: IntArray) { RayaQuickWidgetStore.delete(context, appWidgetIds) }
    override fun onRestored(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) {
        RayaQuickWidgetStore.restore(context, oldWidgetIds, newWidgetIds)
    }
}

private val slots = intArrayOf(R.id.raya_quick_1, R.id.raya_quick_2, R.id.raya_quick_3, R.id.raya_quick_4)
private val icons = intArrayOf(R.id.raya_quick_icon_1, R.id.raya_quick_icon_2, R.id.raya_quick_icon_3, R.id.raya_quick_icon_4)
private val labels = intArrayOf(R.id.raya_quick_label_1, R.id.raya_quick_label_2, R.id.raya_quick_label_3, R.id.raya_quick_label_4)

internal fun updateQuickWidget(context: Context, manager: AppWidgetManager, id: Int, options: Bundle? = null): Boolean = runCatching {
    check(RayaQuickWidgetStore.owns(context, id))
    val choices = RayaQuickWidgetStore.load(context, id)
    fun view(layout: QuickWidgetLayout): RemoteViews {
        val rv = RemoteViews(context.packageName, if (layout == QuickWidgetLayout.Grid)
            R.layout.raya_quick_widget_grid else R.layout.raya_quick_widget)
        val active = choices.take(layout.capacity)
        slots.forEachIndexed { index, slot ->
            val link = active.getOrNull(index)?.let { destination -> QuickLink.entries.first { it.destination == destination } }
            rv.setViewVisibility(slot, if (link == null) View.GONE else View.VISIBLE)
            if (link != null) {
                val label = context.getString(link.label)
                rv.setTextViewText(labels[index], label)
                rv.setImageViewResource(icons[index], link.icon)
                rv.setContentDescription(slot, label)
                val intent = link.openIntent(context).setData(Uri.parse("raya-shortcut://public/$id/${link.target}"))
                rv.setOnClickPendingIntent(slot, PendingIntent.getActivity(context, id, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            }
        }
        if (layout == QuickWidgetLayout.Grid) rv.setViewVisibility(R.id.raya_quick_row2,
            if (active.size > 2) View.VISIBLE else View.GONE)
        return rv
    }
    val views = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        // Three bounded responsive alternatives, selected by the host on resize.
        RemoteViews(mapOf(SizeF(110f, 64f) to view(QuickWidgetLayout.Compact),
            SizeF(244f, 64f) to view(QuickWidgetLayout.Wide), SizeF(110f, 112f) to view(QuickWidgetLayout.Grid)))
    } else {
        // Android 11 receives orientation-dependent size estimates.
        val bounds = options ?: manager.getAppWidgetOptions(id)
        val minWidth = bounds.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 244).toFloat()
        val minHeight = bounds.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 56).toFloat()
        val maxWidth = bounds.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, minWidth.toInt()).toFloat()
        val maxHeight = bounds.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, minHeight.toInt()).toFloat()
        RemoteViews(view(quickWidgetLayout(maxWidth, minHeight)), view(quickWidgetLayout(minWidth, maxHeight)))
    }
    manager.updateAppWidget(id, views)
}.isSuccess
