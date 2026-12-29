package com.sparse.launcher

data class AppInfo(
    val packageName: String,
    val label: String,
    val customLabel: String? = null,
    val activityName: String? = null,
    val isSystemApp: Boolean = false,
) {
    val displayLabel: String get() = customLabel?.takeIf { it.isNotBlank() } ?: label
    val id: String get() = if (!activityName.isNullOrBlank()) "$packageName/$activityName" else packageName
}
