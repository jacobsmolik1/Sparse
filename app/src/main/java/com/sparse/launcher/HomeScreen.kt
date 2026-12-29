package com.sparse.launcher

import android.Manifest
import android.annotation.SuppressLint
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.BatteryManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.sparse.launcher.ui.theme.LocalSparseFont
import com.sparse.launcher.ui.theme.dimContent
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.ceil
import kotlinx.coroutines.delay

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(vm: LauncherViewModel) {
    val ctx = LocalContext.current
    val pinnedApps by vm.pinnedApps.collectAsState()
    val theme by vm.themeState.collectAsState()
    val weatherState by vm.weatherState.collectAsState()
    val calendarEvents by vm.calendarEvents.collectAsState()
    val notifPackages by NotificationStore.active.collectAsState()
    val focusModeEnabled by vm.focusModeEnabled.collectAsState()
    val focusEndTimeMs by vm.focusEndTimeMs.collectAsState()
    val focusBlockedApps by vm.focusBlockedApps.collectAsState()
    val font = LocalSparseFont.current

    var time by remember { mutableStateOf(currentTimeStr(theme.clock24h)) }
    var date by remember { mutableStateOf(currentDateStr()) }
    var batteryLabel by remember { mutableStateOf<String?>(null) }
    var listenerEnabled by remember { mutableStateOf(NowPlayingStore.isListenerEnabled(ctx)) }
    var focusRemainingMin by remember { mutableStateOf<Int?>(null) }

    // Minute-aligned clock ticker
    LaunchedEffect(theme.clock24h) {
        while (true) {
            time = currentTimeStr(theme.clock24h)
            date = currentDateStr()
            val delayMs = 60_000L - (System.currentTimeMillis() % 60_000L) + 50L
            delay(delayMs)
        }
    }

    // Immediate clock refresh on time/timezone broadcasts
    DisposableEffect(ctx, theme.clock24h) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                time = currentTimeStr(theme.clock24h)
                date = currentDateStr()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ctx.registerReceiver(receiver, filter)
        onDispose { runCatching { ctx.unregisterReceiver(receiver) } }
    }

    // Battery status listener
    DisposableEffect(ctx) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                batteryLabel = formatBattery(intent)
            }
        }
        val sticky = ctx.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (sticky != null) batteryLabel = formatBattery(sticky)
        onDispose { runCatching { ctx.unregisterReceiver(receiver) } }
    }

    // Keep timed focus label updated
    LaunchedEffect(focusModeEnabled, focusEndTimeMs) {
        while (focusModeEnabled && focusEndTimeMs > 0L) {
            val remainingMs = focusEndTimeMs - System.currentTimeMillis()
            if (remainingMs <= 0L) {
                vm.checkFocusExpiry()
                focusRemainingMin = null
                break
            }
            focusRemainingMin = ceil(remainingMs / 60_000.0).toInt().coerceAtLeast(1)
            delay(15_000L)
        }
        if (!focusModeEnabled || focusEndTimeMs <= 0L) {
            focusRemainingMin = null
        }
    }

    val horizAlign = theme.textAlign.toColumnAlign()
    val composeTextAlign = theme.textAlign.toTextAlign()
    val vertArrangement = theme.verticalLayout.toArrangement()
    val clockSp = theme.clockSize.toClockSp()
    val bodySp = theme.bodySize.toBodySp()

    // Calendar permission launcher (launched sequentially after location if both needed)
    val calendarPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) vm.refreshCalendar(ctx)
    }

    fun requestCalendarIfNeeded() {
        if (theme.showCalendar && !hasCalendarPermission(ctx) && !vm.calendarPermissionAsked) {
            vm.calendarPermissionAsked = true
            calendarPermLauncher.launch(Manifest.permission.READ_CALENDAR)
        }
    }

    // Location permission launcher
    val locationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (perms.values.any { it }) {
            getLastLocation(ctx)?.let { (lat, lon) ->
                vm.updateLocation(lat, lon)
                vm.fetchWeather()
            } ?: vm.setWeatherError()
        } else {
            vm.setWeatherError()
        }
        requestCalendarIfNeeded()
    }

    // First-time: request permissions sequentially so Android does not drop the second dialog
    LaunchedEffect(theme.showWeather, theme.showCalendar) {
        var launchedLocation = false
        if (theme.showWeather) {
            if (hasLocationPermission(ctx)) {
                getLastLocation(ctx)?.let { (lat, lon) ->
                    vm.updateLocation(lat, lon)
                    vm.fetchWeather()
                } ?: vm.setWeatherError()
            } else if (!vm.weatherPermissionDenied) {
                launchedLocation = true
                locationPermLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    )
                )
            }
        }
        if (!launchedLocation) {
            requestCalendarIfNeeded()
        }
    }

    // Refresh on every resume
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        listenerEnabled = NowPlayingStore.isListenerEnabled(ctx)
        vm.checkFocusExpiry()
        if (theme.showWeather && hasLocationPermission(ctx)) {
            getLastLocation(ctx)?.let { (lat, lon) ->
                vm.updateLocation(lat, lon)
                vm.refreshWeather()
            }
        }
        if (theme.showCalendar) {
            vm.refreshCalendar(ctx)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            // Tap gestures: detectTapGestures uses requireUnconsumed=true by default,
            // so it only fires when NO child (app label) consumed the down event.
            .pointerInput(theme.doubleTapLock) {
                var lastTapMs = 0L
                detectTapGestures(
                    onLongPress = { vm.navigate(Screen.Settings) },
                    onTap = {
                        if (!theme.doubleTapLock) return@detectTapGestures
                        val now = System.currentTimeMillis()
                        if (now - lastTapMs < 500L) {
                            tryLockScreen(ctx)
                            lastTapMs = 0L
                        } else {
                            lastTapMs = now
                        }
                    },
                )
            }
            // Swipe gestures
            .pointerInput(theme.swipeLeftPackage, theme.swipeRightPackage) {
                var dragAccum = Offset.Zero
                detectDragGestures(
                    onDragStart = { dragAccum = Offset.Zero },
                    onDrag = { _, amount -> dragAccum += amount },
                    onDragEnd = {
                        val dx = dragAccum.x; val dy = dragAccum.y
                        val adx = abs(dx); val ady = abs(dy)
                        when {
                            ady >= 80f && ady >= adx * 2f -> {
                                if (dy < 0f) vm.navigate(Screen.Drawer)
                                else expandNotifications(ctx)
                            }
                            adx >= 100f && adx >= ady * 2f -> {
                                if (dx < 0f) theme.swipeLeftPackage?.let { vm.launchByPackage(it) }
                                else theme.swipeRightPackage?.let { vm.launchByPackage(it) }
                            }
                        }
                    },
                    onDragCancel = { dragAccum = Offset.Zero },
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 32.dp, vertical = 40.dp),
            verticalArrangement = vertArrangement,
            horizontalAlignment = horizAlign,
        ) {
            // Clock / date / battery / focus / weather / now playing / calendar block
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = horizAlign,
            ) {
                if (theme.showClock) {
                    Text(
                        text = time,
                        fontSize = clockSp,
                        fontWeight = FontWeight.Light,
                        color = MaterialTheme.colorScheme.onBackground,
                        lineHeight = clockSp * 1.05,
                        textAlign = composeTextAlign,
                        fontFamily = font,
                        modifier = Modifier.then(
                            if (theme.clockTapPackage != null)
                                Modifier.clickable { vm.launchByPackage(theme.clockTapPackage!!) }
                            else Modifier
                        ),
                    )
                }

                val showBat = theme.showBattery && batteryLabel != null
                if (theme.showDate) {
                    val dateText = if (showBat) "$date  ·  $batteryLabel" else date
                    Text(
                        text = dateText,
                        fontSize = bodySp * 0.88f,
                        color = MaterialTheme.dimContent,
                        textAlign = composeTextAlign,
                        fontFamily = font,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .then(
                                if (theme.calendarTapPackage != null)
                                    Modifier.clickable { vm.launchByPackage(theme.calendarTapPackage!!) }
                                else Modifier
                            ),
                    )
                } else if (showBat) {
                    Text(
                        text = batteryLabel!!,
                        fontSize = bodySp * 0.83f,
                        color = MaterialTheme.dimContent,
                        textAlign = composeTextAlign,
                        fontFamily = font,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                if (focusModeEnabled) {
                    val focusText = if (focusRemainingMin != null) {
                        "focus  ·  ${focusRemainingMin}m"
                    } else {
                        "focus"
                    }
                    Text(
                        text = focusText,
                        fontSize = bodySp * 0.78f,
                        color = MaterialTheme.dimContent,
                        letterSpacing = 1.sp,
                        textAlign = composeTextAlign,
                        fontFamily = font,
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .clickable { vm.navigate(Screen.FocusSettings) },
                    )
                }

                if (theme.showWeather) {
                    WeatherLine(
                        state = weatherState,
                        textAlign = composeTextAlign,
                        bodySp = bodySp,
                        font = font,
                        tapPackage = theme.weatherTapPackage,
                        onTap = { pkg -> vm.launchByPackage(pkg) },
                    )
                }
                if (theme.showNowPlaying) {
                    NowPlayingLine(
                        isEnabled = listenerEnabled,
                        horizAlign = horizAlign,
                        textAlign = composeTextAlign,
                        bodySp = bodySp,
                        font = font,
                        tapPackage = theme.musicTapPackage,
                        onTap = { pkg -> vm.launchByPackage(pkg) },
                    )
                }
                if (theme.showCalendar && calendarEvents.isNotEmpty()) {
                    CalendarBlock(
                        events = calendarEvents,
                        clock24h = theme.clock24h,
                        textAlign = composeTextAlign,
                        horizAlign = horizAlign,
                        bodySp = bodySp,
                        font = font,
                        tapPackage = theme.calendarTapPackage,
                        onTap = { pkg -> vm.launchByPackage(pkg) },
                    )
                }
            }

            // Gap between clock block and apps (not needed for spread — SpaceBetween handles it)
            if (theme.verticalLayout != "spread") {
                Spacer(Modifier.height(40.dp))
            }

            // Pinned apps
            val appSpacing = when {
                pinnedApps.size >= 9 -> 8.dp
                pinnedApps.size >= 7 -> 12.dp
                else -> 18.dp
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(appSpacing),
                horizontalAlignment = horizAlign,
            ) {
                if (pinnedApps.isEmpty()) {
                    Text(
                        text = "swipe up for apps  ·  long press for settings",
                        fontSize = bodySp * 0.78f,
                        color = MaterialTheme.dimContent,
                        textAlign = composeTextAlign,
                        fontFamily = font,
                    )
                } else {
                    pinnedApps.forEach { app ->
                        val isBlocked = focusModeEnabled && app.packageName in focusBlockedApps
                        val hasNotif = app.packageName in notifPackages
                        Text(
                            text = if (hasNotif) "${app.displayLabel} ·" else app.displayLabel,
                            fontSize = bodySp,
                            color = if (isBlocked) MaterialTheme.dimContent else MaterialTheme.colorScheme.onBackground,
                            textAlign = composeTextAlign,
                            fontFamily = font,
                            modifier = Modifier
                                .combinedClickable(
                                    onClick = { vm.launchApp(app) },
                                    onLongClick = { vm.navigate(Screen.AppSettings(app)) },
                                )
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherLine(
    state: WeatherState,
    textAlign: TextAlign,
    bodySp: TextUnit,
    font: androidx.compose.ui.text.font.FontFamily,
    tapPackage: String?,
    onTap: (String) -> Unit,
) {
    val baseMod = Modifier.padding(top = 6.dp)
    when (state) {
        is WeatherState.Ready -> {
            val unit = if (state.isFahrenheit) "°F" else "°C"
            Text(
                text = "${state.temp}$unit  ${state.condition}",
                fontSize = bodySp * 0.83f,
                color = MaterialTheme.dimContent,
                textAlign = textAlign,
                fontFamily = font,
                modifier = baseMod.then(if (tapPackage != null) Modifier.clickable { onTap(tapPackage) } else Modifier),
            )
        }
        is WeatherState.Loading -> {
            Text(
                text = "·  ·  ·",
                fontSize = bodySp * 0.83f,
                color = MaterialTheme.dimContent,
                textAlign = textAlign,
                fontFamily = font,
                modifier = baseMod,
            )
        }
        else -> {}
    }
}

@Composable
private fun NowPlayingLine(
    isEnabled: Boolean,
    horizAlign: Alignment.Horizontal,
    textAlign: TextAlign,
    bodySp: TextUnit,
    font: androidx.compose.ui.text.font.FontFamily,
    tapPackage: String?,
    onTap: (String) -> Unit,
) {
    val info by NowPlayingStore.nowPlaying.collectAsState()
    if (isEnabled && info != null) {
        val nowInfo = info!!
        val displayText = if (nowInfo.artist.isNotBlank()) {
            "${nowInfo.title}  ·  ${nowInfo.artist}"
        } else {
            nowInfo.title
        }
        val targetPkg = tapPackage ?: nowInfo.packageName
        Column(
            modifier = Modifier.padding(top = 6.dp),
            horizontalAlignment = horizAlign,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = displayText,
                fontSize = bodySp * 0.83f,
                color = MaterialTheme.dimContent,
                textAlign = textAlign,
                fontFamily = font,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable { onTap(targetPkg) },
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "‹",
                    fontSize = bodySp * 0.95f,
                    color = MaterialTheme.dimContent,
                    fontFamily = font,
                    modifier = Modifier
                        .clickable { NowPlayingStore.skipPrevious() }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                )
                Text(
                    text = if (nowInfo.isPlaying) "❚❚" else "▶",
                    fontSize = bodySp * 0.72f,
                    color = MaterialTheme.dimContent,
                    fontFamily = font,
                    modifier = Modifier
                        .clickable { NowPlayingStore.togglePlayPause() }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                )
                Text(
                    text = "›",
                    fontSize = bodySp * 0.95f,
                    color = MaterialTheme.dimContent,
                    fontFamily = font,
                    modifier = Modifier
                        .clickable { NowPlayingStore.skipNext() }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun CalendarBlock(
    events: List<CalendarEvent>,
    clock24h: Boolean,
    textAlign: TextAlign,
    horizAlign: Alignment.Horizontal,
    bodySp: TextUnit,
    font: androidx.compose.ui.text.font.FontFamily,
    tapPackage: String?,
    onTap: (String) -> Unit,
) {
    val clickMod = if (tapPackage != null) Modifier.clickable { onTap(tapPackage) } else Modifier
    Column(
        modifier = Modifier
            .padding(top = 10.dp)
            .then(clickMod),
        horizontalAlignment = horizAlign,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        events.forEach { event ->
            val label = "${event.timeLabel(clock24h)}  ${event.title}"
            Text(
                text = label,
                fontSize = bodySp * 0.83f,
                color = MaterialTheme.dimContent,
                textAlign = textAlign,
                fontFamily = font,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun String.toClockSp(): TextUnit = when (this) {
    "small" -> 52.sp
    "large" -> 92.sp
    else -> 72.sp
}

private fun String.toBodySp(): TextUnit = when (this) {
    "small" -> 15.sp
    "large" -> 22.sp
    else -> 18.sp
}

private fun String.toColumnAlign(): Alignment.Horizontal = when (this) {
    "center" -> Alignment.CenterHorizontally
    "right" -> Alignment.End
    else -> Alignment.Start
}

private fun String.toTextAlign(): TextAlign = when (this) {
    "center" -> TextAlign.Center
    "right" -> TextAlign.End
    else -> TextAlign.Start
}

private fun String.toArrangement(): Arrangement.Vertical = when (this) {
    "top" -> Arrangement.Top
    "center" -> Arrangement.Center
    "bottom" -> Arrangement.Bottom
    else -> Arrangement.SpaceBetween
}

private fun currentTimeStr(clock24h: Boolean): String {
    val pattern = if (clock24h) "HH:mm" else "h:mm a"
    return LocalTime.now().format(DateTimeFormatter.ofPattern(pattern))
}

private fun currentDateStr(): String =
    LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d"))

private fun formatBattery(intent: Intent): String? {
    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    if (level < 0 || scale <= 0) return null
    val pct = (level * 100) / scale
    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL
    return if (charging) "$pct%+" else "$pct%"
}

private fun hasLocationPermission(ctx: Context): Boolean =
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

private fun hasCalendarPermission(ctx: Context): Boolean =
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CALENDAR) ==
        PackageManager.PERMISSION_GRANTED

@SuppressLint("MissingPermission")
private fun getLastLocation(ctx: Context): Pair<Double, Double>? {
    val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    return listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
    )
        .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
        .maxByOrNull { it.time }
        ?.let { it.latitude to it.longitude }
}

private fun tryLockScreen(ctx: Context) {
    val dpm = ctx.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    val admin = ComponentName(ctx, SparseDeviceAdmin::class.java)
    if (dpm.isAdminActive(admin)) {
        runCatching { dpm.lockNow() }
    }
}

private fun expandNotifications(ctx: Context) {
    try {
        val sm = ctx.getSystemService("statusbar")
        val cls = Class.forName("android.app.StatusBarManager")
        cls.getMethod("expandNotificationsPanel").invoke(sm)
    } catch (_: Exception) {}
}
