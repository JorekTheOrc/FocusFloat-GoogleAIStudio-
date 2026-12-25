package com.example.ui.components

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Thread-local cache of [SimpleDateFormat] instances keyed by locale and pattern
 * to avoid allocating formatters inside scrolling list items and summary loops.
 */
object DateFormatCache {
    private val cache = object : ThreadLocal<MutableMap<String, SimpleDateFormat>>() {
        override fun initialValue(): MutableMap<String, SimpleDateFormat> = HashMap()
    }

    fun format(
        pattern: String,
        millis: Long,
        locale: Locale = Locale.getDefault(),
    ): String {
        val formatter = getOrCreate(pattern, locale)
        return formatter.format(Date(millis))
    }

    fun get(
        pattern: String,
        locale: Locale = Locale.getDefault(),
    ): SimpleDateFormat = getOrCreate(pattern, locale)

    private fun getOrCreate(pattern: String, locale: Locale): SimpleDateFormat {
        val map = cache.get() ?: HashMap<String, SimpleDateFormat>().also { cache.set(it) }
        val key = "${locale.toLanguageTag()}|$pattern"
        return map.getOrPut(key) { SimpleDateFormat(pattern, locale) }
    }
}
