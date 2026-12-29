package com.sparse.launcher

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Telephony
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class GateReason { Mindful, LimitReached, FocusBlock }

sealed class Screen {
    object Home : Screen()
    object Drawer : Screen()
    object Settings : Screen()
    object FocusSettings : Screen()
    object ManageHomeApps : Screen()
    object HiddenApps : Screen()
    data class Gate(val app: AppInfo, val reason: GateReason = GateReason.Mindful) : Screen()
    data class AppSettings(val app: AppInfo) : Screen()
    data class PickApp(val target: String) : Screen()
}

data class ThemeState(
    val bgColorIndex: Int,
    val textColorIndex: Int,
    val clock24h: Boolean,
    val useFahrenheit: Boolean,
    val textAlign: String,
    val verticalLayout: String,
    val clockSize: String,
    val bodySize: String,
    val showClock: Boolean,
    val showDate: Boolean,
    val showBattery: Boolean,
    val showWeather: Boolean,
    val showNowPlaying: Boolean,
    val fontFamily: String,
    val swipeLeftPackage: String?,
    val swipeRightPackage: String?,
    val clockTapPackage: String?,
    val weatherTapPackage: String?,
    val musicTapPackage: String?,
    val showCalendar: Boolean,
    val calendarTapPackage: String?,
    val hideStatusBar: Boolean,
    val doubleTapLock: Boolean,
    val autoLaunchSingleMatch: Boolean,
    val drawerAutoKeyboard: Boolean,
    val drawerSort: String,
    val mindfulDelaySec: Int,
)

sealed class WeatherState {
    object Idle : WeatherState()
    object Loading : WeatherState()
    data class Ready(val temp: Int, val condition: String, val isFahrenheit: Boolean) : WeatherState()
    object Error : WeatherState()
}

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    val prefs = AppPrefs(application)
    val usage = UsageStore(application)

    private val navStack = NavigationStack(Screen.Home)

    private val _screen = MutableStateFlow<Screen>(Screen.Home)
    val screen: StateFlow<Screen> = _screen.asStateFlow()

    private val _allApps = MutableStateFlow<List<AppInfo>>(emptyList())
    val allApps: StateFlow<List<AppInfo>> = _allApps.asStateFlow()

    private val _pinnedApps = MutableStateFlow<List<AppInfo>>(emptyList())
    val pinnedApps: StateFlow<List<AppInfo>> = _pinnedApps.asStateFlow()

    private val _drawerQuery = MutableStateFlow("")
    val drawerQuery: StateFlow<String> = _drawerQuery.asStateFlow()

    private val _hiddenApps = MutableStateFlow(prefs.hiddenApps)
    val hiddenApps: StateFlow<Set<String>> = _hiddenApps.asStateFlow()

    private val _mindfulApps = MutableStateFlow(prefs.mindfulApps)
    val mindfulApps: StateFlow<Set<String>> = _mindfulApps.asStateFlow()

    private val _focusBlockedApps = MutableStateFlow(prefs.focusBlockedApps)
    val focusBlockedApps: StateFlow<Set<String>> = _focusBlockedApps.asStateFlow()

    private val _focusModeEnabled = MutableStateFlow(prefs.focusModeEnabled)
    val focusModeEnabled: StateFlow<Boolean> = _focusModeEnabled.asStateFlow()

    private val _focusEndTimeMs = MutableStateFlow(prefs.focusEndTimeMs)
    val focusEndTimeMs: StateFlow<Long> = _focusEndTimeMs.asStateFlow()

    private val _usageVersion = MutableStateFlow(0)
    val usageVersion: StateFlow<Int> = _usageVersion.asStateFlow()

    private val _themeState = MutableStateFlow(
        ThemeState(
            bgColorIndex = prefs.bgColorIndex,
            textColorIndex = prefs.textColorIndex,
            clock24h = prefs.clock24h,
            useFahrenheit = prefs.useFahrenheit,
            textAlign = prefs.textAlign,
            verticalLayout = prefs.verticalLayout,
            clockSize = prefs.clockSize,
            bodySize = prefs.bodySize,
            showClock = prefs.showClock,
            showDate = prefs.showDate,
            showBattery = prefs.showBattery,
            showWeather = prefs.showWeather,
            showNowPlaying = prefs.showNowPlaying,
            fontFamily = prefs.fontFamily,
            swipeLeftPackage = prefs.swipeLeftPackage,
            swipeRightPackage = prefs.swipeRightPackage,
            clockTapPackage = prefs.clockTapPackage,
            weatherTapPackage = prefs.weatherTapPackage,
            musicTapPackage = prefs.musicTapPackage,
            showCalendar = prefs.showCalendar,
            calendarTapPackage = prefs.calendarTapPackage,
            hideStatusBar = prefs.hideStatusBar,
            doubleTapLock = prefs.doubleTapLock,
            autoLaunchSingleMatch = prefs.autoLaunchSingleMatch,
            drawerAutoKeyboard = prefs.drawerAutoKeyboard,
            drawerSort = prefs.drawerSort,
            mindfulDelaySec = prefs.mindfulDelaySec,
        )
    )
    val themeState: StateFlow<ThemeState> = _themeState.asStateFlow()

    private val _weatherState = MutableStateFlow<WeatherState>(WeatherState.Idle)
    val weatherState: StateFlow<WeatherState> = _weatherState.asStateFlow()

    private val _calendarEvents = MutableStateFlow<List<CalendarEvent>>(emptyList())
    val calendarEvents: StateFlow<List<CalendarEvent>> = _calendarEvents.asStateFlow()

    private var lastLat = Double.NaN
    private var lastLon = Double.NaN
    var weatherPermissionDenied = false
    var calendarPermissionAsked = false
    private var focusTickerJob: Job? = null

    init {
        checkFocusExpiry()
        startFocusTickerIfNeeded()
        loadApps()
        usage.clearOldEntries()
    }

    private fun queryActivities(pm: PackageManager, intent: Intent): List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

    private fun resolveDefaultPackage(pm: PackageManager, intent: Intent): String? {
        val ri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        val pkg = ri?.activityInfo?.packageName ?: return null
        return if (pkg == "android" || pkg == getApplication<Application>().packageName) null else pkg
    }

    fun loadApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val appCtx = getApplication<Application>()
            val pm = appCtx.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = queryActivities(pm, intent)

            val apps = resolved
                .mapNotNull { ri ->
                    val ai = ri.activityInfo ?: return@mapNotNull null
                    val pkg = ai.packageName
                    if (pkg == appCtx.packageName) return@mapNotNull null
                    val label = ri.loadLabel(pm).toString()
                    val custom = prefs.getCustomLabel(pkg)
                    val appFlags = ai.applicationInfo?.flags ?: 0
                    val isSystem = (appFlags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                        (appFlags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
                    AppInfo(
                        packageName = pkg,
                        label = label,
                        customLabel = custom,
                        activityName = ai.name,
                        isSystemApp = isSystem,
                    )
                }
                .distinctBy { it.id }
                .sortedBy { it.displayLabel.lowercase() }

            if (!prefs.initializedDefaults && apps.isNotEmpty()) {
                seedDefaults(appCtx, pm, apps)
            }

            _allApps.value = apps
            refreshPinned(apps)
        }
    }

    private fun seedDefaults(appCtx: Application, pm: PackageManager, apps: List<AppInfo>) {
        prefs.initializedDefaults = true
        val installedPkgs = apps.map { it.packageName }.toSet()

        if (prefs.pinnedApps.isEmpty()) {
            val dialer = resolveDefaultPackage(pm, Intent(Intent.ACTION_DIAL))
            val sms = Telephony.Sms.getDefaultSmsPackage(appCtx)
                ?: resolveDefaultPackage(pm, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING))
            val browser = resolveDefaultPackage(
                pm,
                Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
            )
            val camera = resolveDefaultPackage(pm, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))

            val seeded = listOfNotNull(dialer, sms, browser, camera)
                .filter { it in installedPkgs }
                .distinct()
            if (seeded.isNotEmpty()) {
                prefs.pinnedApps = seeded
            }
        }

        if (prefs.clockTapPackage == null) {
            val clockPkg = resolveDefaultPackage(pm, Intent(AlarmClock.ACTION_SHOW_ALARMS))
                ?.takeIf { it in installedPkgs }
                ?: apps.firstOrNull {
                    val p = it.packageName.lowercase()
                    p.contains("deskclock") || p.contains(".clock")
                }?.packageName
            if (clockPkg != null) {
                prefs.clockTapPackage = clockPkg
                _themeState.value = _themeState.value.copy(clockTapPackage = clockPkg)
            }
        }

        if (prefs.calendarTapPackage == null) {
            val calPkg = resolveDefaultPackage(
                pm,
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR),
            )?.takeIf { it in installedPkgs }
            if (calPkg != null) {
                prefs.calendarTapPackage = calPkg
                _themeState.value = _themeState.value.copy(calendarTapPackage = calPkg)
            }
        }
    }

    private fun refreshPinned(apps: List<AppInfo> = _allApps.value) {
        val byId = apps.associateBy { it.id }
        val byPkg = apps.groupBy { it.packageName }.mapValues { it.value.first() }
        _pinnedApps.value = prefs.pinnedApps.mapNotNull { entry -> byId[entry] ?: byPkg[entry] }
    }

    fun navigate(screen: Screen) {
        _screen.value = navStack.navigate(screen)
    }

    fun back() {
        _screen.value = navStack.back()
    }

    fun goHome() {
        _screen.value = navStack.goHome()
    }

    fun setDrawerQuery(q: String) { _drawerQuery.value = q }

    fun setFocusMode(enabled: Boolean, durationMinutes: Int? = null) {
        if (!enabled) {
            prefs.focusModeEnabled = false
            prefs.focusEndTimeMs = 0L
            _focusModeEnabled.value = false
            _focusEndTimeMs.value = 0L
            focusTickerJob?.cancel()
            focusTickerJob = null
        } else {
            val endMs = if (durationMinutes != null && durationMinutes > 0) {
                System.currentTimeMillis() + durationMinutes * 60_000L
            } else {
                0L
            }
            prefs.focusModeEnabled = true
            prefs.focusEndTimeMs = endMs
            _focusModeEnabled.value = true
            _focusEndTimeMs.value = endMs
            startFocusTickerIfNeeded()
        }
    }

    fun checkFocusExpiry() {
        val enabled = prefs.focusModeEnabled
        val endMs = prefs.focusEndTimeMs
        if (enabled && endMs > 0L && System.currentTimeMillis() >= endMs) {
            setFocusMode(false)
        }
    }

    private fun startFocusTickerIfNeeded() {
        focusTickerJob?.cancel()
        if (!_focusModeEnabled.value || _focusEndTimeMs.value <= 0L) return
        focusTickerJob = viewModelScope.launch {
            while (_focusModeEnabled.value && _focusEndTimeMs.value > 0L) {
                delay(15_000L)
                checkFocusExpiry()
            }
        }
    }

    fun launchApp(app: AppInfo) {
        checkFocusExpiry()
        val isBlocked = _focusModeEnabled.value && app.packageName in _focusBlockedApps.value
        if (isBlocked) {
            navigate(Screen.Gate(app, GateReason.FocusBlock))
            return
        }
        val limit = prefs.getDailyLimit(app.packageName)
        if (limit > 0 && usage.getOpensToday(app.packageName) >= limit) {
            navigate(Screen.Gate(app, GateReason.LimitReached))
            return
        }
        val isMindful = app.packageName in _mindfulApps.value
        if (isMindful) {
            navigate(Screen.Gate(app, GateReason.Mindful))
            return
        }
        doLaunch(app)
    }

    fun doLaunch(app: AppInfo) {
        val ctx = getApplication<Application>()
        val launchIntent = if (!app.activityName.isNullOrBlank()) {
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(app.packageName, app.activityName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
        } else {
            ctx.packageManager.getLaunchIntentForPackage(app.packageName)
                ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        }

        val launched = if (launchIntent != null) {
            runCatching { ctx.startActivity(launchIntent) }.isSuccess
        } else {
            false
        }
        val fallbackLaunched = if (!launched) {
            val fallback = ctx.packageManager.getLaunchIntentForPackage(app.packageName)
                ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            if (fallback != null) runCatching { ctx.startActivity(fallback) }.isSuccess else false
        } else {
            true
        }

        if (fallbackLaunched) {
            usage.recordOpen(app.packageName)
            _usageVersion.value += 1
        }
        goHome()
    }

    fun pinApp(packageName: String) {
        val current = prefs.pinnedApps.toMutableList()
        if (packageName !in current) {
            current.add(packageName)
            prefs.pinnedApps = current
            refreshPinned()
        }
    }

    fun unpinApp(packageName: String) {
        prefs.pinnedApps = prefs.pinnedApps.filter { it != packageName && !it.startsWith("$packageName/") }
        refreshPinned()
    }

    fun movePinnedUp(packageName: String) {
        val list = prefs.pinnedApps.toMutableList()
        val idx = list.indexOfFirst { it == packageName || it.startsWith("$packageName/") }
        if (idx > 0) {
            val item = list.removeAt(idx)
            list.add(idx - 1, item)
            prefs.pinnedApps = list
            refreshPinned()
        }
    }

    fun movePinnedDown(packageName: String) {
        val list = prefs.pinnedApps.toMutableList()
        val idx = list.indexOfFirst { it == packageName || it.startsWith("$packageName/") }
        if (idx in 0 until list.size - 1) {
            val item = list.removeAt(idx)
            list.add(idx + 1, item)
            prefs.pinnedApps = list
            refreshPinned()
        }
    }

    fun toggleMindful(packageName: String) {
        val current = _mindfulApps.value.toMutableSet()
        if (packageName in current) current.remove(packageName) else current.add(packageName)
        prefs.mindfulApps = current
        _mindfulApps.value = current
    }

    fun toggleFocusBlocked(packageName: String) {
        val current = _focusBlockedApps.value.toMutableSet()
        if (packageName in current) current.remove(packageName) else current.add(packageName)
        prefs.focusBlockedApps = current
        _focusBlockedApps.value = current
    }

    fun hideApp(pkg: String) {
        val current = _hiddenApps.value.toMutableSet()
        current.add(pkg)
        prefs.hiddenApps = current
        _hiddenApps.value = current
    }

    fun unhideApp(pkg: String) {
        val current = _hiddenApps.value.toMutableSet()
        current.remove(pkg)
        prefs.hiddenApps = current
        _hiddenApps.value = current
    }

    fun setTapApp(target: String, pkg: String?) {
        when (target) {
            "swipeLeft" -> { prefs.swipeLeftPackage = pkg; _themeState.value = _themeState.value.copy(swipeLeftPackage = pkg) }
            "swipeRight" -> { prefs.swipeRightPackage = pkg; _themeState.value = _themeState.value.copy(swipeRightPackage = pkg) }
            "clockTap" -> { prefs.clockTapPackage = pkg; _themeState.value = _themeState.value.copy(clockTapPackage = pkg) }
            "weatherTap" -> { prefs.weatherTapPackage = pkg; _themeState.value = _themeState.value.copy(weatherTapPackage = pkg) }
            "musicTap" -> { prefs.musicTapPackage = pkg; _themeState.value = _themeState.value.copy(musicTapPackage = pkg) }
            "calendarTap" -> { prefs.calendarTapPackage = pkg; _themeState.value = _themeState.value.copy(calendarTapPackage = pkg) }
        }
    }

    fun setHideStatusBar(v: Boolean) {
        prefs.hideStatusBar = v
        _themeState.value = _themeState.value.copy(hideStatusBar = v)
    }

    fun setDoubleTapLock(v: Boolean) {
        prefs.doubleTapLock = v
        _themeState.value = _themeState.value.copy(doubleTapLock = v)
    }

    fun setAutoLaunchSingleMatch(v: Boolean) {
        prefs.autoLaunchSingleMatch = v
        _themeState.value = _themeState.value.copy(autoLaunchSingleMatch = v)
    }

    fun setDrawerAutoKeyboard(v: Boolean) {
        prefs.drawerAutoKeyboard = v
        _themeState.value = _themeState.value.copy(drawerAutoKeyboard = v)
    }

    fun setDrawerSort(v: String) {
        prefs.drawerSort = v
        _themeState.value = _themeState.value.copy(drawerSort = v)
    }

    fun setMindfulDelaySec(sec: Int) {
        prefs.mindfulDelaySec = sec
        _themeState.value = _themeState.value.copy(mindfulDelaySec = sec)
    }

    fun setShowBattery(v: Boolean) {
        prefs.showBattery = v
        _themeState.value = _themeState.value.copy(showBattery = v)
    }

    fun setShowCalendar(v: Boolean) {
        prefs.showCalendar = v
        _themeState.value = _themeState.value.copy(showCalendar = v)
    }

    fun refreshCalendar(ctx: android.content.Context) {
        viewModelScope.launch(Dispatchers.IO) {
            _calendarEvents.value = CalendarRepository.upcoming(ctx)
        }
    }

    fun launchByPackage(pkg: String) {
        val app = _allApps.value.find { it.id == pkg || it.packageName == pkg } ?: return
        launchApp(app)
    }

    fun setCustomLabel(packageName: String, label: String) {
        val trimmed = label.trim()
        prefs.setCustomLabel(packageName, trimmed)
        val updated = _allApps.value.map {
            if (it.packageName == packageName) it.copy(customLabel = trimmed.takeIf { s -> s.isNotBlank() })
            else it
        }.sortedBy { it.displayLabel.lowercase() }
        _allApps.value = updated
        refreshPinned(updated)
    }

    fun setDailyLimit(packageName: String, opens: Int) {
        prefs.setDailyLimit(packageName, opens)
    }

    fun setBgColor(index: Int) {
        prefs.bgColorIndex = index
        _themeState.value = _themeState.value.copy(bgColorIndex = index)
    }

    fun setTextColor(index: Int) {
        prefs.textColorIndex = index
        _themeState.value = _themeState.value.copy(textColorIndex = index)
    }

    fun setClock24h(value: Boolean) {
        prefs.clock24h = value
        _themeState.value = _themeState.value.copy(clock24h = value)
    }

    fun setUseFahrenheit(value: Boolean) {
        prefs.useFahrenheit = value
        WeatherRepository.invalidate()
        _themeState.value = _themeState.value.copy(useFahrenheit = value)
        _weatherState.value = WeatherState.Idle
    }

    fun setTextAlign(value: String) {
        prefs.textAlign = value
        _themeState.value = _themeState.value.copy(textAlign = value)
    }

    fun setVerticalLayout(value: String) {
        prefs.verticalLayout = value
        _themeState.value = _themeState.value.copy(verticalLayout = value)
    }

    fun setClockSize(value: String) {
        prefs.clockSize = value
        _themeState.value = _themeState.value.copy(clockSize = value)
    }

    fun setBodySize(value: String) {
        prefs.bodySize = value
        _themeState.value = _themeState.value.copy(bodySize = value)
    }

    fun setShowClock(v: Boolean) {
        prefs.showClock = v
        _themeState.value = _themeState.value.copy(showClock = v)
    }

    fun setShowDate(v: Boolean) {
        prefs.showDate = v
        _themeState.value = _themeState.value.copy(showDate = v)
    }

    fun setShowWeather(v: Boolean) {
        prefs.showWeather = v
        _themeState.value = _themeState.value.copy(showWeather = v)
    }

    fun setShowNowPlaying(v: Boolean) {
        prefs.showNowPlaying = v
        _themeState.value = _themeState.value.copy(showNowPlaying = v)
    }

    fun setFontFamily(v: String) {
        prefs.fontFamily = v
        _themeState.value = _themeState.value.copy(fontFamily = v)
    }

    fun updateLocation(lat: Double, lon: Double) {
        lastLat = lat
        lastLon = lon
    }

    fun fetchWeather() {
        if (lastLat.isNaN() || _weatherState.value is WeatherState.Loading) return
        _weatherState.value = WeatherState.Loading
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val data = WeatherRepository.fetch(lastLat, lastLon, prefs.useFahrenheit)
                _weatherState.value = WeatherState.Ready(data.temp, data.condition, data.isFahrenheit)
            } catch (_: Exception) {
                _weatherState.value = WeatherState.Error
            }
        }
    }

    fun refreshWeather() {
        if (lastLat.isNaN()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val data = WeatherRepository.fetch(lastLat, lastLon, prefs.useFahrenheit)
                _weatherState.value = WeatherState.Ready(data.temp, data.condition, data.isFahrenheit)
            } catch (_: Exception) { /* keep existing Ready state on transient error */ }
        }
    }

    fun setWeatherError() {
        weatherPermissionDenied = true
        _weatherState.value = WeatherState.Error
    }

    fun filteredApps(): List<AppInfo> = AppSearch.filterAndRank(
        apps = _allApps.value,
        query = _drawerQuery.value,
        hiddenPackages = _hiddenApps.value,
        sortMode = _themeState.value.drawerSort,
        opensToday = { usage.getOpensToday(it) },
        opens7d = { usage.getOpensLast7Days(it) },
    )
}
