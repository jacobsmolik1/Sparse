package com.sparse.launcher

import android.app.Activity
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.sparse.launcher.ui.theme.BG_COLORS
import com.sparse.launcher.ui.theme.SparseTheme
import com.sparse.launcher.ui.theme.TEXT_COLORS

class MainActivity : ComponentActivity() {

    private val vm: LauncherViewModel by viewModels()
    val packageReceiver = PackageReceiver()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SparseApp(vm)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        vm.goHome()
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        registerReceiver(packageReceiver, filter)
    }

    override fun onStop() {
        super.onStop()
        runCatching { unregisterReceiver(packageReceiver) }
    }
}

@Composable
private fun SparseApp(vm: LauncherViewModel) {
    val screen by vm.screen.collectAsState()
    val theme by vm.themeState.collectAsState()
    val ctx = LocalContext.current

    // Reload app list when packages are installed/removed
    DisposableEffect(Unit) {
        val receiver = (ctx as? MainActivity)?.packageReceiver
        receiver?.onChanged = { vm.loadApps() }
        onDispose { receiver?.onChanged = null }
    }

    val bgColor = BG_COLORS.getOrElse(theme.bgColorIndex) { BG_COLORS[0] }
    val textColor = TEXT_COLORS.getOrElse(theme.textColorIndex) { TEXT_COLORS[0] }
    val isLightBg = bgColor.luminance() > 0.5f

    val view = LocalView.current
    SideEffect {
        val window = (view.context as Activity).window
        val ctrl = WindowInsetsControllerCompat(window, view)
        ctrl.isAppearanceLightStatusBars = isLightBg
        ctrl.isAppearanceLightNavigationBars = isLightBg
        if (theme.hideStatusBar) {
            ctrl.hide(WindowInsetsCompat.Type.statusBars())
            ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        } else {
            ctrl.show(WindowInsetsCompat.Type.statusBars())
        }
    }

    val fontFamily = when (theme.fontFamily) {
        "serif" -> FontFamily.Serif
        "mono" -> FontFamily.Monospace
        else -> FontFamily.SansSerif
    }

    SparseTheme(
        bgColor = bgColor,
        textColor = textColor,
        fontFamily = fontFamily,
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            BackHandler(enabled = screen != Screen.Home) { vm.back() }

            Box(modifier = Modifier.fillMaxSize()) {
                when (val s = screen) {
                    is Screen.Home -> HomeScreen(vm)
                    is Screen.Drawer -> DrawerScreen(vm)
                    is Screen.Settings -> SettingsScreen(vm)
                    is Screen.FocusSettings -> FocusScreen(vm)
                    is Screen.ManageHomeApps -> ManageHomeAppsScreen(vm)
                    is Screen.HiddenApps -> HiddenAppsScreen(vm)
                    is Screen.Gate -> GateScreen(vm, s.app, s.reason)
                    is Screen.AppSettings -> AppSettingsScreen(vm, s.app)
                    is Screen.PickApp -> PickAppScreen(vm, s.target)
                }
            }
        }
    }
}
