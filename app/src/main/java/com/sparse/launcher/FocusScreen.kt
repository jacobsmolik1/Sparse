package com.sparse.launcher

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sparse.launcher.ui.theme.LocalSparseFont
import com.sparse.launcher.ui.theme.dimContent
import kotlin.math.ceil
import kotlinx.coroutines.delay

@Composable
fun FocusScreen(vm: LauncherViewModel) {
    val font = LocalSparseFont.current
    val allApps by vm.allApps.collectAsState()
    val theme by vm.themeState.collectAsState()
    val focusModeEnabled by vm.focusModeEnabled.collectAsState()
    val focusEndTimeMs by vm.focusEndTimeMs.collectAsState()
    val focusBlockedApps by vm.focusBlockedApps.collectAsState()
    val mindfulApps by vm.mindfulApps.collectAsState()
    val usageVersion by vm.usageVersion.collectAsState()

    var query by remember { mutableStateOf("") }
    var remainingLabel by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(focusModeEnabled, focusEndTimeMs) {
        while (focusModeEnabled && focusEndTimeMs > 0L) {
            val ms = focusEndTimeMs - System.currentTimeMillis()
            if (ms <= 0L) {
                vm.checkFocusExpiry()
                remainingLabel = null
                break
            }
            val mins = ceil(ms / 60_000.0).toInt().coerceAtLeast(1)
            remainingLabel = "${mins}m remaining"
            delay(15_000L)
        }
        if (!focusModeEnabled || focusEndTimeMs <= 0L) {
            remainingLabel = null
        }
    }

    val todayMap = remember(usageVersion) { vm.usage.getTodayOpensMap() }
    val totalToday = remember(todayMap) { todayMap.values.sum() }
    val topToday = remember(todayMap, allApps) {
        val byPkg = allApps.associateBy { it.packageName }
        todayMap.entries
            .sortedByDescending { it.value }
            .take(5)
            .mapNotNull { (pkg, count) ->
                val label = byPkg[pkg]?.displayLabel ?: return@mapNotNull null
                label to count
            }
    }

    val filteredApps = remember(query, allApps) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) allApps
        else allApps.filter { it.displayLabel.lowercase().contains(q) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 32.dp),
        contentPadding = PaddingValues(top = 40.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(key = "__header__") {
            Text(
                text = "focus & wellbeing",
                fontSize = 24.sp,
                fontWeight = FontWeight.Light,
                color = MaterialTheme.colorScheme.onBackground,
                fontFamily = font,
            )
        }

        // Focus mode toggle + timed sessions
        item(key = "__focus_toggle__") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "focus mode",
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontFamily = font,
                        )
                        Text(
                            text = when {
                                focusModeEnabled && remainingLabel != null -> remainingLabel!!
                                focusModeEnabled -> "on indefinitely"
                                else -> "blocks selected apps"
                            },
                            fontSize = 12.sp,
                            color = MaterialTheme.dimContent,
                            fontFamily = font,
                        )
                    }
                    Switch(
                        checked = focusModeEnabled,
                        onCheckedChange = { checked -> vm.setFocusMode(checked) },
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    listOf(
                        "25m" to 25,
                        "1h" to 60,
                        "2h" to 120,
                        "indefinite" to null,
                    ).forEach { (label, mins) ->
                        val isIndefSelected = focusModeEnabled && focusEndTimeMs == 0L && mins == null
                        Text(
                            text = label,
                            fontSize = 14.sp,
                            color = if (isIndefSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.dimContent,
                            fontFamily = font,
                            modifier = Modifier.clickable {
                                vm.setFocusMode(true, mins)
                            },
                        )
                    }
                }
            }
        }

        // Mindful pause duration
        item(key = "__pause_duration__") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "mindful pause duration",
                    fontSize = 12.sp,
                    color = MaterialTheme.dimContent,
                    letterSpacing = 1.sp,
                    fontFamily = font,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    listOf(3, 5, 10).forEach { sec ->
                        val selected = theme.mindfulDelaySec == sec
                        Text(
                            text = "${sec}s",
                            fontSize = 17.sp,
                            fontWeight = if (selected) FontWeight.Normal else FontWeight.Light,
                            color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.dimContent,
                            fontFamily = font,
                            modifier = Modifier.clickable { vm.setMindfulDelaySec(sec) },
                        )
                    }
                }
            }
        }

        // Today's opens summary
        item(key = "__usage_summary__") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "today's opens",
                    fontSize = 12.sp,
                    color = MaterialTheme.dimContent,
                    letterSpacing = 1.sp,
                    fontFamily = font,
                )
                Text(
                    text = "$totalToday total opens today",
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontFamily = font,
                )
                if (topToday.isNotEmpty()) {
                    topToday.forEach { (label, count) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = label,
                                fontSize = 14.sp,
                                color = MaterialTheme.dimContent,
                                fontFamily = font,
                            )
                            Text(
                                text = count.toString(),
                                fontSize = 14.sp,
                                color = MaterialTheme.dimContent,
                                fontFamily = font,
                            )
                        }
                    }
                }
            }
        }

        // Search header for inline app toggles
        item(key = "__apps_header__") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "app controls",
                    fontSize = 12.sp,
                    color = MaterialTheme.dimContent,
                    letterSpacing = 1.sp,
                    fontFamily = font,
                )
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontFamily = font,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.onBackground),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        if (query.isEmpty()) {
                            Text(
                                text = "search apps…",
                                fontSize = 16.sp,
                                color = MaterialTheme.dimContent,
                                fontFamily = font,
                            )
                        }
                        inner()
                    },
                )
            }
        }

        items(filteredApps, key = { it.id }) { app ->
            val isBlocked = app.packageName in focusBlockedApps
            val isMindful = app.packageName in mindfulApps
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = app.displayLabel,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontFamily = font,
                    modifier = Modifier.weight(1f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        text = if (isBlocked) "focus ✓" else "focus",
                        fontSize = 13.sp,
                        color = if (isBlocked) MaterialTheme.colorScheme.onBackground else MaterialTheme.dimContent,
                        fontFamily = font,
                        modifier = Modifier.clickable { vm.toggleFocusBlocked(app.packageName) },
                    )
                    Text(
                        text = if (isMindful) "pause ✓" else "pause",
                        fontSize = 13.sp,
                        color = if (isMindful) MaterialTheme.colorScheme.onBackground else MaterialTheme.dimContent,
                        fontFamily = font,
                        modifier = Modifier.clickable { vm.toggleMindful(app.packageName) },
                    )
                }
            }
        }

        item(key = "__done__") {
            TextButton(
                onClick = { vm.back() },
                contentPadding = PaddingValues(0.dp),
            ) {
                Text(
                    text = "done",
                    color = MaterialTheme.dimContent,
                    fontFamily = font,
                )
            }
        }
    }
}
