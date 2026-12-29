package com.sparse.launcher

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sparse.launcher.ui.theme.LocalSparseFont
import com.sparse.launcher.ui.theme.dimContent

private fun targetTitle(target: String) = when (target) {
    "swipeLeft" -> "swipe left"
    "swipeRight" -> "swipe right"
    "clockTap" -> "clock tap"
    "weatherTap" -> "weather tap"
    "musicTap" -> "music tap"
    "calendarTap" -> "calendar tap"
    else -> target
}

private fun currentPackageForTarget(theme: ThemeState, target: String): String? = when (target) {
    "swipeLeft" -> theme.swipeLeftPackage
    "swipeRight" -> theme.swipeRightPackage
    "clockTap" -> theme.clockTapPackage
    "weatherTap" -> theme.weatherTapPackage
    "musicTap" -> theme.musicTapPackage
    "calendarTap" -> theme.calendarTapPackage
    else -> null
}

@Composable
fun PickAppScreen(vm: LauncherViewModel, target: String) {
    val font = LocalSparseFont.current
    val allApps by vm.allApps.collectAsState()
    val theme by vm.themeState.collectAsState()
    val selectedPkg = currentPackageForTarget(theme, target)
    var query by remember { mutableStateOf("") }

    val filtered = remember(query, allApps) {
        val q = query.trim().lowercase()
        if (q.isBlank()) allApps
        else allApps.filter { it.displayLabel.lowercase().contains(q) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 32.dp, vertical = 40.dp),
    ) {
        Text(
            text = targetTitle(target),
            fontSize = 24.sp,
            fontWeight = FontWeight.Light,
            color = MaterialTheme.colorScheme.onBackground,
            fontFamily = font,
        )

        Spacer(Modifier.height(24.dp))

        BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle = TextStyle(
                fontSize = 17.sp,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Light,
                fontFamily = font,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.onBackground),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            decorationBox = { inner ->
                if (query.isEmpty()) {
                    Text(
                        text = "search apps",
                        fontSize = 17.sp,
                        color = MaterialTheme.dimContent,
                        fontWeight = FontWeight.Light,
                        fontFamily = font,
                    )
                }
                inner()
            },
        )

        Spacer(Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "__none__") {
                val isSelected = selectedPkg == null
                Text(
                    text = if (isSelected) "none  ✓" else "none",
                    fontSize = 17.sp,
                    fontWeight = if (isSelected) FontWeight.Normal else FontWeight.Light,
                    color = if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.dimContent,
                    fontFamily = font,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vm.setTapApp(target, null); vm.back() }
                        .padding(vertical = 4.dp),
                )
            }
            items(filtered, key = { it.id }) { app ->
                val isSelected = app.packageName == selectedPkg
                Text(
                    text = if (isSelected) "${app.displayLabel}  ✓" else app.displayLabel,
                    fontSize = 17.sp,
                    fontWeight = if (isSelected) FontWeight.Normal else FontWeight.Light,
                    color = if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.dimContent,
                    fontFamily = font,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { vm.setTapApp(target, app.packageName); vm.back() }
                        .padding(vertical = 4.dp),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        TextButton(onClick = { vm.back() }, contentPadding = PaddingValues(0.dp)) {
            Text(text = "cancel", color = MaterialTheme.dimContent, fontFamily = font)
        }
    }
}
