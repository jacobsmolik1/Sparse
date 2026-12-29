package com.sparse.launcher

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate

class UsageStore(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("sparse_usage", Context.MODE_PRIVATE)

    private fun keyForDate(date: LocalDate, packageName: String): String =
        "opens_${date}_$packageName"

    private fun todayKey(packageName: String): String =
        keyForDate(LocalDate.now(), packageName)

    fun recordOpen(packageName: String) {
        val key = todayKey(packageName)
        val current = prefs.getInt(key, 0)
        prefs.edit().putInt(key, current + 1).apply()
    }

    fun getOpensToday(packageName: String): Int =
        prefs.getInt(todayKey(packageName), 0)

    fun getOpensLast7Days(packageName: String): Int {
        val today = LocalDate.now()
        var total = 0
        for (i in 0..6) {
            total += prefs.getInt(keyForDate(today.minusDays(i.toLong()), packageName), 0)
        }
        return total
    }

    fun getTodayOpensMap(): Map<String, Int> {
        val prefix = "opens_${LocalDate.now()}_"
        val result = mutableMapOf<String, Int>()
        for ((key, value) in prefs.all) {
            if (key.startsWith(prefix)) {
                val count = value as? Int ?: continue
                if (count > 0) {
                    result[key.removePrefix(prefix)] = count
                }
            }
        }
        return result
    }

    fun clearOldEntries() {
        val today = LocalDate.now()
        val keepPrefixes = (0..6).map { "opens_${today.minusDays(it.toLong())}_" }
        val toRemove = prefs.all.keys.filter { key ->
            key.startsWith("opens_") && keepPrefixes.none { key.startsWith(it) }
        }
        if (toRemove.isNotEmpty()) {
            val editor = prefs.edit()
            toRemove.forEach { editor.remove(it) }
            editor.apply()
        }
    }
}

