package com.sparse.launcher

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sparse.launcher.ui.theme.BG_COLORS
import com.sparse.launcher.ui.theme.BG_COLOR_NAMES
import com.sparse.launcher.ui.theme.LocalSparseFont
import com.sparse.launcher.ui.theme.TEXT_COLORS
import com.sparse.launcher.ui.theme.TEXT_COLOR_NAMES
import com.sparse.launcher.ui.theme.dimContent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: LauncherViewModel) {
    val theme by vm.themeState.collectAsState()
    val allApps by vm.allApps.collectAsState()
    val hiddenApps by vm.hiddenApps.collectAsState()
    val focusModeEnabled by vm.focusModeEnabled.collectAsState()
    val font = LocalSparseFont.current
    val ctx = LocalContext.current

    var isDefaultLauncher by remember { mutableStateOf(isSparseDefaultLauncher(ctx)) }
    var isAdminActive by remember { mutableStateOf(isDeviceAdminActive(ctx)) }
    var isListenerEnabled by remember { mutableStateOf(NowPlayingStore.isListenerEnabled(ctx)) }
    var hasLocationPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasCalendarPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CALENDAR) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        isDefaultLauncher = isSparseDefaultLauncher(ctx)
    }

    val adminLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        isAdminActive = isDeviceAdminActive(ctx)
    }

    val locationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        hasLocationPerm = perms.values.any { it }
    }

    val calendarPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCalendarPerm = granted
        if (granted) vm.refreshCalendar(ctx)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isDefaultLauncher = isSparseDefaultLauncher(ctx)
        isAdminActive = isDeviceAdminActive(ctx)
        isListenerEnabled = NowPlayingStore.isListenerEnabled(ctx)
        hasLocationPerm = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        hasCalendarPerm = ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .systemBarsPadding()
            .padding(horizontal = 32.dp, vertical = 40.dp),
        verticalArrangement = Arrangement.spacedBy(36.dp),
    ) {
        Text(
            text = "settings",
            fontSize = 28.sp,
            fontWeight = FontWeight.Light,
            color = MaterialTheme.colorScheme.onBackground,
            fontFamily = font,
        )

        // Default launcher status
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("default launcher", font)
            if (isDefaultLauncher) {
                Text(
                    text = "sparse is your default launcher",
                    fontSize = 14.sp,
                    color = MaterialTheme.dimContent,
                    fontFamily = font,
                )
            } else {
                TextButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            val rm = ctx.getSystemService(RoleManager::class.java)
                            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                                roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
                                return@TextButton
                            }
                        }
                        runCatching {
                            ctx.startActivity(
                                Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Text(
                        text = "set as default launcher →",
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontFamily = font,
                    )
                }
            }
        }

        // Home screen apps
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("home screen apps", font)
            TextButton(
                onClick = { vm.navigate(Screen.ManageHomeApps) },
                contentPadding = PaddingValues(0.dp),
            ) {
                Text(
                    text = "manage apps →",
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontFamily = font,
                )
            }
            Text(
                text = "pick and reorder the apps shown on your home screen",
                fontSize = 13.sp,
                color = MaterialTheme.dimContent,
                fontFamily = font,
            )
        }

        // Focus & wellbeing
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("focus & wellbeing", font)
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
                        text = "blocks flagged apps",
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
            TextButton(
                onClick = { vm.navigate(Screen.FocusSettings) },
                contentPadding = PaddingValues(0.dp),
            ) {
                Text(
                    text = "focus & wellbeing →",
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontFamily = font,
                )
            }
        }

        // Drawer preferences
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionLabel("drawer", font)
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OptionChip(label = "frequent", selected = theme.drawerSort == "frequent", font = font) {
                    vm.setDrawerSort("frequent")
                }
                OptionChip(label = "a–z", selected = theme.drawerSort == "az", font = font) {
                    vm.setDrawerSort("az")
                }
            }
            ToggleRow("auto-open keyboard", theme.drawerAutoKeyboard, font) {
                vm.setDrawerAutoKeyboard(it)
            }
            ToggleRow("auto-launch single match", theme.autoLaunchSingleMatch, font) {
                vm.setAutoLaunchSingleMatch(it)
            }
        }

        // Font section
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("font", font)
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                listOf("default", "serif", "mono").forEach { opt ->
                    OptionChip(label = opt, selected = theme.fontFamily == opt, font = font) {
                        vm.setFontFamily(opt)
                    }
                }
            }
        }

        // Show / hide section
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("show / hide", font)
            ToggleRow("clock", theme.showClock, font) { vm.setShowClock(it) }
            ToggleRow("date", theme.showDate, font) { vm.setShowDate(it) }
            ToggleRow("battery", theme.showBattery, font) { vm.setShowBattery(it) }
            ToggleRow("weather", theme.showWeather, font) { vm.setShowWeather(it) }
            if (theme.showWeather && !hasLocationPerm) {
                Text(
                    text = "grant location permission →",
                    fontSize = 13.sp,
                    color = MaterialTheme.dimContent,
                    fontFamily = font,
                    modifier = Modifier.clickable {
                        locationPermLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            )
                        )
                    },
                )
            }
            ToggleRow("now playing", theme.showNowPlaying, font) { vm.setShowNowPlaying(it) }
            ToggleRow("calendar", theme.showCalendar, font) { vm.setShowCalendar(it) }
            if (theme.showCalendar && !hasCalendarPerm) {
                Text(
                    text = "grant calendar permission →",
                    fontSize = 13.sp,
                    color = MaterialTheme.dimContent,
                    fontFamily = font,
                    modifier = Modifier.clickable {
                        calendarPermLauncher.launch(Manifest.permission.READ_CALENDAR)
                    },
                )
            }
            ToggleRow("status bar", !theme.hideStatusBar, font) { vm.setHideStatusBar(!it) }
        }

        // Double-tap to sleep & Device Admin
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("double-tap to sleep", font)
            ToggleRow("enabled", theme.doubleTapLock, font) { vm.setDoubleTapLock(it) }
            if (isAdminActive) {
                Text(
                    text = "deactivate device admin",
                    fontSize = 14.sp,
                    color = MaterialTheme.dimContent,
                    fontFamily = font,
                    modifier = Modifier.clickable {
                        val dpm = ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
                        val admin = ComponentName(ctx, SparseDeviceAdmin::class.java)
                        runCatching { dpm.removeActiveAdmin(admin) }
                        isAdminActive = isDeviceAdminActive(ctx)
                    },
                )
            } else {
                Text(
                    text = "enable device admin →",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontFamily = font,
                    modifier = Modifier.clickable {
                        val admin = ComponentName(ctx, SparseDeviceAdmin::class.java)
                        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                            .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin)
                            .putExtra(
                                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                                "Allows double-tap on the home screen to lock the device.",
                            )
                        adminLauncher.launch(intent)
                    },
                )
            }
        }

        // Clock format
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("clock format", font)
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OptionChip(label = "24h", selected = theme.clock24h, font = font) {
                    vm.setClock24h(true)
                }
                OptionChip(label = "12h", selected = !theme.clock24h, font = font) {
                    vm.setClock24h(false)
                }
            }
        }

        // Temperature unit
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("temperature", font)
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OptionChip(label = "°F", selected = theme.useFahrenheit, font = font) {
                    vm.setUseFahrenheit(true)
                }
                OptionChip(label = "°C", selected = !theme.useFahrenheit, font = font) {
                    vm.setUseFahrenheit(false)
                }
            }
        }

        // Clock size
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("clock size", font)
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                listOf("small", "medium", "large").forEach { opt ->
                    OptionChip(label = opt, selected = theme.clockSize == opt, font = font) {
                        vm.setClockSize(opt)
                    }
                }
            }
        }

        // Body text size
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("text size", font)
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                listOf("small", "medium", "large").forEach { opt ->
                    OptionChip(label = opt, selected = theme.bodySize == opt, font = font) {
                        vm.setBodySize(opt)
                    }
                }
            }
        }

        // Text alignment
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("text alignment", font)
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                listOf("left", "center", "right").forEach { opt ->
                    OptionChip(label = opt, selected = theme.textAlign == opt, font = font) {
                        vm.setTextAlign(opt)
                    }
                }
            }
        }

        // Vertical layout
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("vertical layout", font)
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                listOf("spread", "top", "center", "bottom").forEach { opt ->
                    OptionChip(label = opt, selected = theme.verticalLayout == opt, font = font) {
                        vm.setVerticalLayout(opt)
                    }
                }
            }
            Text(
                text = "spread: clock top, apps bottom",
                fontSize = 12.sp,
                color = MaterialTheme.dimContent,
                fontFamily = font,
            )
        }

        // Tap targets section
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("tap actions", font)
            listOf(
                Triple("clock", "clockTap", theme.clockTapPackage),
                Triple("weather", "weatherTap", theme.weatherTapPackage),
                Triple("music", "musicTap", theme.musicTapPackage),
                Triple("calendar", "calendarTap", theme.calendarTapPackage),
            ).forEach { (label, target, pkg) ->
                val appLabel = allApps.find { it.packageName == pkg }?.displayLabel ?: "none"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = label, fontSize = 16.sp, color = MaterialTheme.colorScheme.onBackground, fontFamily = font)
                    Text(
                        text = appLabel,
                        fontSize = 16.sp,
                        color = MaterialTheme.dimContent,
                        fontFamily = font,
                        modifier = Modifier.clickable { vm.navigate(Screen.PickApp(target)) },
                    )
                }
            }
        }

        // Swipe gestures section
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("swipe gestures", font)
            val swipeLeftLabel = allApps.find { it.packageName == theme.swipeLeftPackage }?.displayLabel ?: "none"
            val swipeRightLabel = allApps.find { it.packageName == theme.swipeRightPackage }?.displayLabel ?: "none"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "swipe left",
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontFamily = font,
                )
                Text(
                    text = swipeLeftLabel,
                    fontSize = 16.sp,
                    color = MaterialTheme.dimContent,
                    fontFamily = font,
                    modifier = Modifier.clickable { vm.navigate(Screen.PickApp("swipeLeft")) },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "swipe right",
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontFamily = font,
                )
                Text(
                    text = swipeRightLabel,
                    fontSize = 16.sp,
                    color = MaterialTheme.dimContent,
                    fontFamily = font,
                    modifier = Modifier.clickable { vm.navigate(Screen.PickApp("swipeRight")) },
                )
            }
        }

        // Hidden apps section
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("hidden apps", font)
            TextButton(
                onClick = { vm.navigate(Screen.HiddenApps) },
                contentPadding = PaddingValues(0.dp),
            ) {
                Text(
                    text = "manage →",
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontFamily = font,
                )
            }
            val count = hiddenApps.size
            Text(
                text = if (count == 1) "1 app hidden" else "$count apps hidden",
                fontSize = 13.sp,
                color = MaterialTheme.dimContent,
                fontFamily = font,
            )
        }

        // Background color
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val activeBgName = BG_COLOR_NAMES.getOrElse(theme.bgColorIndex) { BG_COLOR_NAMES[0] }
            SectionLabel("background  ·  ${activeBgName.lowercase()}", font)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BG_COLORS.forEachIndexed { i, color ->
                    ColorSwatch(
                        color = color,
                        selected = i == theme.bgColorIndex,
                        onClick = { vm.setBgColor(i) },
                    )
                }
            }
        }

        // Text color
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val activeTextName = TEXT_COLOR_NAMES.getOrElse(theme.textColorIndex) { TEXT_COLOR_NAMES[0] }
            SectionLabel("text color  ·  ${activeTextName.lowercase()}", font)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TEXT_COLORS.forEachIndexed { i, color ->
                    ColorSwatch(
                        color = color,
                        selected = i == theme.textColorIndex,
                        onClick = { vm.setTextColor(i) },
                    )
                }
            }
        }

        // Music widget & notification dots section
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionLabel("music widget & dots", font)
            Text(
                text = "works with any active media session and shows subtle notification dots on app labels",
                fontSize = 13.sp,
                color = MaterialTheme.dimContent,
                fontFamily = font,
            )
            if (!isListenerEnabled) {
                Text(
                    text = "enable notification access →",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontFamily = font,
                    modifier = Modifier.clickable {
                        runCatching {
                            ctx.startActivity(
                                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                )
            } else {
                Text(
                    text = "notification access enabled",
                    fontSize = 13.sp,
                    color = MaterialTheme.dimContent,
                    fontFamily = font,
                )
            }
        }

        // Gestures hint
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel("gestures", font)
            listOf(
                "swipe up → app drawer",
                "swipe down → notifications",
                "swipe left / right → custom apps",
                "double-tap home → sleep",
                "long press home → settings",
                "long press app → app settings",
            ).forEach {
                Text(
                    text = it,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontFamily = font,
                )
            }
        }

        TextButton(onClick = { vm.back() }, contentPadding = PaddingValues(0.dp)) {
            Text(
                text = "done",
                color = MaterialTheme.dimContent,
                fontFamily = font,
            )
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    font: androidx.compose.ui.text.font.FontFamily,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onBackground,
            fontFamily = font,
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun SectionLabel(text: String, font: androidx.compose.ui.text.font.FontFamily) {
    Text(
        text = text,
        fontSize = 12.sp,
        color = MaterialTheme.dimContent,
        letterSpacing = 1.sp,
        fontFamily = font,
    )
}

@Composable
private fun OptionChip(
    label: String,
    selected: Boolean,
    font: androidx.compose.ui.text.font.FontFamily,
    onClick: () -> Unit,
) {
    val color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.dimContent
    Text(
        text = label,
        fontSize = 18.sp,
        fontWeight = if (selected) FontWeight.Normal else FontWeight.Light,
        color = color,
        fontFamily = font,
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun ColorSwatch(
    color: androidx.compose.ui.graphics.Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val borderMod = if (selected) {
        Modifier.border(2.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
    } else {
        Modifier.border(1.dp, MaterialTheme.dimContent.copy(alpha = 0.4f), CircleShape)
    }
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(color)
            .then(borderMod)
            .clickable(onClick = onClick),
    )
}

private fun isSparseDefaultLauncher(ctx: Context): Boolean {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val ri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ctx.packageManager.resolveActivity(
            intent,
            PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
        )
    } else {
        @Suppress("DEPRECATION")
        ctx.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
    }
    return ri?.activityInfo?.packageName == ctx.packageName
}

private fun isDeviceAdminActive(ctx: Context): Boolean {
    val dpm = ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    val admin = ComponentName(ctx, SparseDeviceAdmin::class.java)
    return dpm.isAdminActive(admin)
}
