package com.limaraya.raya.data

import android.content.SharedPreferences

/**
 * Typed SharedPreferences reads that survive a wrong-typed value.
 *
 * A backup/restore, downgrade, or key-type change between versions can
 * leave another type under a key; the platform getter then throws
 * ClassCastException. Several screens read prefs directly in
 * composition, so that exception crashed the screen on every open
 * until app data was cleared. Wrong type reads as the default, which
 * is the same state as a fresh install for that one setting.
 */
internal fun SharedPreferences.safeString(key: String, default: String? = null): String? =
    runCatching { getString(key, default) }.getOrDefault(default)

internal fun SharedPreferences.safeStringSet(
    key: String,
    default: Set<String> = emptySet(),
): Set<String> = runCatching { getStringSet(key, default).orEmpty().toSet() }
    .getOrDefault(default)

internal fun SharedPreferences.safeBoolean(key: String, default: Boolean = false): Boolean =
    runCatching { getBoolean(key, default) }.getOrDefault(default)

internal fun SharedPreferences.safeInt(key: String, default: Int = 0): Int =
    runCatching { getInt(key, default) }.getOrDefault(default)

internal fun SharedPreferences.safeLong(key: String, default: Long = 0L): Long =
    runCatching { getLong(key, default) }.getOrDefault(default)
