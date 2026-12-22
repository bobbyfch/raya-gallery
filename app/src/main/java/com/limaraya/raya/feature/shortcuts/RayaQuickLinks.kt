package com.limaraya.raya.feature.shortcuts

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.limaraya.raya.MainActivity
import com.limaraya.raya.R
import com.limaraya.raya.data.QUICK_TAB_ACTION
import com.limaraya.raya.data.QUICK_TAB_EXTRA

internal enum class QuickLink(
    val shortcutId: String,
    val target: String,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
) {
    Moments("raya_moments", "moments", R.string.quick_link_moments, R.drawable.ic_photo),
    Albums("raya_albums", "albums", R.string.quick_link_albums, R.drawable.ic_photo_album),
    Collections("raya_collections", "collections", R.string.quick_link_collections, R.drawable.ic_grid_view);

    // No source URI, collection ID, private metadata, or extras from a caller.
    fun openIntent(context: Context) = Intent(context, MainActivity::class.java)
        .setAction(QUICK_TAB_ACTION)
        .putExtra(QUICK_TAB_EXTRA, target)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
}

internal object RayaQuickLinks {
    /** Publish top-level navigation only, against the currently enabled icon alias. */
    fun publish(context: Context) {
        runCatching {
            val manager = context.getSystemService(ShortcutManager::class.java) ?: return
            if (manager.isRateLimitingActive) return
            val aliases = context.packageManager.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    .setPackage(context.packageName), 0,
            ).map { ComponentName(it.activityInfo.packageName, it.activityInfo.name) }
                .filter { it.className.startsWith("com.limaraya.raya.RayaLauncher") }
                .distinct()
            // A failed/ambiguous alias change should not touch existing shortcuts.
            val activity = aliases.singleOrNull() ?: return
            val ids = QuickLink.entries.map(QuickLink::shortcutId).toSet()
            val unrelated = (manager.dynamicShortcuts + manager.manifestShortcuts)
                .filter { it.activity == activity && it.id !in ids }.map { it.id }.toSet().size
            val available = (manager.maxShortcutCountPerActivity - unrelated).coerceAtLeast(0)
            val links = QuickLink.entries.take(available)
            if (links.isEmpty()) return
            val existing = manager.dynamicShortcuts.filter { it.id in ids }
            val desired = links.map { link ->
                ShortcutInfo.Builder(context, link.shortcutId)
                    .setActivity(activity)
                    .setShortLabel(context.getString(link.label))
                    .setIcon(Icon.createWithResource(context, link.icon))
                    .setIntent(link.openIntent(context))
                    .setRank(link.ordinal)
                    .build()
            }
            // Idempotent: avoid rewriting the launcher database on every cold start.
            if (existing.size == desired.size && desired.all { want ->
                    existing.any { old -> old.id == want.id && old.activity == activity &&
                        old.shortLabel?.toString() == want.shortLabel?.toString()
                    }
                }) return
            // Remove only stale IDs we own, never other application shortcuts.
            manager.removeDynamicShortcuts(existing.filter { it.id !in links.map(QuickLink::shortcutId) }.map { it.id })
            manager.addDynamicShortcuts(desired)
        }
    }
}
