package com.sparse.launcher

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sparse.launcher.ui.theme.LocalSparseFont
import com.sparse.launcher.ui.theme.dimContent

@Composable
fun AppSettingsScreen(vm: LauncherViewModel, app: AppInfo) {
    val ctx = LocalContext.current
    val prefs = vm.prefs
    val font = LocalSparseFont.current
    val pinnedApps by vm.pinnedApps.collectAsState()
    val mindfulApps by vm.mindfulApps.collectAsState()
    val focusBlockedApps by vm.focusBlockedApps.collectAsState()
    val hiddenApps by vm.hiddenApps.collectAsState()
    val theme by vm.themeState.collectAsState()

    val isPinned = pinnedApps.any { it.packageName == app.packageName }
    val isMindful = app.packageName in mindfulApps
    val isFocusBlocked = app.packageName in focusBlockedApps
    val isHidden = app.packageName in hiddenApps
    var labelText by remember(app.packageName) { mutableStateOf(prefs.getCustomLabel(app.packageName) ?: "") }
    val opensToday = remember(app.packageName) { vm.usage.getOpensToday(app.packageName) }
    val opens7d = remember(app.packageName) { vm.usage.getOpensLast7Days(app.packageName) }
    var dailyLimit by remember(app.packageName) { mutableIntStateOf(prefs.getDailyLimit(app.packageName)) }

    fun saveAndBack() {
        vm.setCustomLabel(app.packageName, labelText)
        vm.back()
    }

    BackHandler { saveAndBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 32.dp, vertical = 40.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column {
            Text(
                text = app.label,
                fontSize = 24.sp,
                fontWeight = FontWeight.Light,
                color = MaterialTheme.colorScheme.onBackground,
                fontFamily = font,
            )
            Text(
                text = app.packageName,
                fontSize = 11.sp,
                color = MaterialTheme.dimContent,
                fontFamily = font,
                modifier = Modifier.padding(top = 2.dp),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "pin to home",
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onBackground,
                fontFamily = font,
            )
            Switch(
                checked = isPinned,
                onCheckedChange = { checked ->
                    if (checked) vm.pinApp(app.packageName)
                    else vm.unpinApp(app.packageName)
                },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "mindful pause",
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontFamily = font,
                )
                Text(
                    text = "${theme.mindfulDelaySec}s delay before opening",
                    fontSize = 12.sp,
                    color = MaterialTheme.dimContent,
                    fontFamily = font,
                )
            }
            Switch(
                checked = isMindful,
                onCheckedChange = { vm.toggleMindful(app.packageName) },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "block in focus mode",
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontFamily = font,
                )
                Text(
                    text = "blocked when focus is on",
                    fontSize = 12.sp,
                    color = MaterialTheme.dimContent,
                    fontFamily = font,
                )
            }
            Switch(
                checked = isFocusBlocked,
                onCheckedChange = { vm.toggleFocusBlocked(app.packageName) },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "hidden from drawer",
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onBackground,
                fontFamily = font,
            )
            Switch(
                checked = isHidden,
                onCheckedChange = { checked ->
                    if (checked) vm.hideApp(app.packageName)
                    else vm.unhideApp(app.packageName)
                },
            )
        }

        // Daily limit row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "daily limit",
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onBackground,
                fontFamily = font,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "-",
                    fontSize = 20.sp,
                    color = if (dailyLimit > 0) MaterialTheme.colorScheme.onBackground else MaterialTheme.dimContent,
                    fontFamily = font,
                    modifier = Modifier
                        .clickable {
                            if (dailyLimit > 0) {
                                dailyLimit -= 1
                                vm.setDailyLimit(app.packageName, dailyLimit)
                            }
                        }
                        .padding(horizontal = 4.dp),
                )
                Text(
                    text = if (dailyLimit == 0) "no limit" else "$dailyLimit opens",
                    fontSize = 14.sp,
                    color = MaterialTheme.dimContent,
                    fontFamily = font,
                )
                Text(
                    text = "+",
                    fontSize = 20.sp,
                    color = if (dailyLimit < 50) MaterialTheme.colorScheme.onBackground else MaterialTheme.dimContent,
                    fontFamily = font,
                    modifier = Modifier
                        .clickable {
                            if (dailyLimit < 50) {
                                dailyLimit += 1
                                vm.setDailyLimit(app.packageName, dailyLimit)
                            }
                        }
                        .padding(horizontal = 4.dp),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "custom label",
                    fontSize = 14.sp,
                    color = MaterialTheme.dimContent,
                    fontFamily = font,
                )
                if (labelText.isNotEmpty()) {
                    Text(
                        text = "reset",
                        fontSize = 13.sp,
                        color = MaterialTheme.dimContent,
                        fontFamily = font,
                        modifier = Modifier.clickable {
                            labelText = ""
                            vm.setCustomLabel(app.packageName, "")
                        },
                    )
                }
            }
            BasicTextField(
                value = labelText,
                onValueChange = { labelText = it },
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontFamily = font,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.onBackground),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    if (labelText.isEmpty()) {
                        Text(
                            text = app.label,
                            fontSize = 16.sp,
                            color = MaterialTheme.dimContent,
                            fontFamily = font,
                        )
                    }
                    inner()
                },
            )
        }

        Text(
            text = "opened today: $opensToday  ·  7 days: $opens7d",
            fontSize = 14.sp,
            color = MaterialTheme.dimContent,
            fontFamily = font,
        )

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "app info →",
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onBackground,
                fontFamily = font,
                modifier = Modifier.clickable {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", app.packageName, null)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    runCatching { ctx.startActivity(intent) }
                },
            )
            if (!app.isSystemApp) {
                Text(
                    text = "uninstall →",
                    fontSize = 15.sp,
                    color = MaterialTheme.dimContent,
                    fontFamily = font,
                    modifier = Modifier.clickable {
                        val intent = Intent(Intent.ACTION_DELETE).apply {
                            data = Uri.fromParts("package", app.packageName, null)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { ctx.startActivity(intent) }
                        vm.goHome()
                    },
                )
            }
        }

        TextButton(
            onClick = { saveAndBack() },
            contentPadding = PaddingValues(0.dp),
        ) {
            Text(
                text = "done",
                color = MaterialTheme.colorScheme.onBackground,
                fontFamily = font,
            )
        }
    }
}
