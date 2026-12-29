package com.sparse.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class AppSearchTest {
    private val sampleApps = listOf(
        AppInfo("com.spotify.music", "Spotify"),
        AppInfo("com.google.android.apps.youtube.music", "YouTube Music"),
        AppInfo("com.google.android.apps.maps", "Google Maps"),
        AppInfo("com.example.cam", "Camera"),
        AppInfo("com.example.notes", "My Maps Notes"),
        AppInfo("com.example.yt", "YouTube"),
        AppInfo("com.example.hidden", "Hidden App"),
        AppInfo("com.example.amap", "Amap"),
        AppInfo("com.example.map", "Maps"),
    )

    @Test
    fun filtersHiddenApps() {
        val result = AppSearch.filterAndRank(
            apps = sampleApps,
            query = "",
            hiddenPackages = setOf("com.example.hidden"),
            sortMode = "az",
            opensToday = { 0 },
            opens7d = { 0 },
        )
        assertEquals(false, result.any { it.packageName == "com.example.hidden" })
    }

    @Test
    fun sortsAlphabeticallyInAzMode() {
        val result = AppSearch.filterAndRank(
            apps = listOf(
                AppInfo("c", "Zebra"),
                AppInfo("a", "alpha"),
                AppInfo("b", "Beta"),
            ),
            query = "",
            hiddenPackages = emptySet(),
            sortMode = "az",
            opensToday = { if (it == "c") 10 else 0 },
            opens7d = { if (it == "c") 50 else 0 },
        )
        assertEquals(listOf("a", "b", "c"), result.map { it.packageName })
    }

    @Test
    fun sortsByTodayThen7dThenAlphabeticallyInFrequentMode() {
        val today = mapOf("b" to 3, "a" to 3)
        val week = mapOf("b" to 10, "a" to 5, "c" to 7, "d" to 0)
        val result = AppSearch.filterAndRank(
            apps = listOf(
                AppInfo("d", "Delta"),
                AppInfo("c", "Charlie"),
                AppInfo("a", "Alpha"),
                AppInfo("b", "Bravo"),
            ),
            query = "",
            hiddenPackages = emptySet(),
            sortMode = "frequent",
            opensToday = { today[it] ?: 0 },
            opens7d = { week[it] ?: 0 },
        )
        assertEquals(listOf("b", "a", "c", "d"), result.map { it.packageName })
    }

    @Test
    fun ranksExactPrefixWordPrefixAcronymAndSubstring() {
        val result = AppSearch.filterAndRank(
            apps = sampleApps,
            query = "maps",
            hiddenPackages = emptySet(),
            sortMode = "az",
            opensToday = { 0 },
            opens7d = { 0 },
        )
        // Exact ("Maps") -> word-prefix ("Google Maps", "My Maps Notes")
        assertEquals(
            listOf("com.example.map", "com.google.android.apps.maps", "com.example.notes"),
            result.map { it.packageName },
        )

        val prefixVsSubstring = AppSearch.filterAndRank(
            apps = listOf(
                AppInfo("sub", "Xmap"),
                AppInfo("word", "Best Map"),
                AppInfo("pref", "Maps"),
                AppInfo("exact", "map"),
            ),
            query = "map",
            hiddenPackages = emptySet(),
            sortMode = "az",
            opensToday = { 0 },
            opens7d = { 0 },
        )
        assertEquals(
            listOf("exact", "pref", "word", "sub"),
            prefixVsSubstring.map { it.packageName },
        )
    }

    @Test
    fun matchesInitialismsAndAcronyms() {
        val ytm = AppSearch.filterAndRank(
            apps = sampleApps,
            query = "ytm",
            hiddenPackages = emptySet(),
            sortMode = "az",
            opensToday = { 0 },
            opens7d = { 0 },
        )
        assertEquals(listOf("com.google.android.apps.youtube.music"), ytm.map { it.packageName })

        val gm = AppSearch.filterAndRank(
            apps = sampleApps,
            query = "gm",
            hiddenPackages = emptySet(),
            sortMode = "az",
            opensToday = { 0 },
            opens7d = { 0 },
        )
        assertEquals(listOf("com.google.android.apps.maps"), gm.map { it.packageName })
    }
}
