package com.limaraya.raya.feature.collections

import com.limaraya.raya.data.safeString

import android.content.Context

/** A tiny local preference, independent from all collection and media stores. */
internal class YouPersonalizationStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("raya_you_layout", Context.MODE_PRIVATE)

    fun read(): YouPersonalization = decodeYouPersonalization(preferences.safeString("layout"))

    fun write(value: YouPersonalization) {
        preferences.edit().putString("layout", encodeYouPersonalization(value)).apply()
    }
}
