package com.sparse.launcher

object AppSearch {
    private val WORD_SPLIT = Regex("[\\s\\-_./:]+")
    private val CAMEL_BOUNDARY = Regex("(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])")

    fun filterAndRank(
        apps: List<AppInfo>,
        query: String,
        hiddenPackages: Set<String>,
        sortMode: String,
        opensToday: (String) -> Int,
        opens7d: (String) -> Int,
    ): List<AppInfo> {
        val visible = apps.filter { it.packageName !in hiddenPackages }
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            return if (sortMode == "az") {
                visible.sortedBy { it.displayLabel.lowercase() }
            } else {
                visible.sortedWith(
                    compareByDescending<AppInfo> { opensToday(it.packageName) }
                        .thenByDescending { opens7d(it.packageName) }
                        .thenBy { it.displayLabel.lowercase() }
                )
            }
        }

        return visible
            .mapNotNull { app ->
                val tier = matchTier(app.displayLabel, q) ?: return@mapNotNull null
                app to tier
            }
            .sortedWith(
                compareBy<Pair<AppInfo, Int>> { it.second }
                    .thenByDescending { opens7d(it.first.packageName) }
                    .thenBy { it.first.displayLabel.lowercase() }
            )
            .map { it.first }
    }

    private fun matchTier(label: String, queryLower: String): Int? {
        val labelLower = label.lowercase()
        if (labelLower == queryLower) return 0
        if (labelLower.startsWith(queryLower)) return 1

        val rawWords = label.split(WORD_SPLIT).filter { it.isNotEmpty() }
        if (rawWords.any { it.lowercase().startsWith(queryLower) }) return 2

        if (queryLower.length >= 2) {
            val wordInitials = buildString {
                for (w in rawWords) append(w[0].lowercaseChar())
            }
            val camelInitials = buildString {
                for (w in rawWords) {
                    for (sub in w.split(CAMEL_BOUNDARY)) {
                        if (sub.isNotEmpty()) append(sub[0].lowercaseChar())
                    }
                }
            }
            if (wordInitials.startsWith(queryLower) || camelInitials.startsWith(queryLower)) {
                return 3
            }
        }

        if (labelLower.contains(queryLower)) return 4
        return null
    }
}
