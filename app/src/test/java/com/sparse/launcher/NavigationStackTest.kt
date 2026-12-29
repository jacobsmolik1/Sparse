package com.sparse.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class NavigationStackTest {
    @Test
    fun pushesAndPopsMultiLevelSettingsHistory() {
        val stack = NavigationStack()
        assertEquals(Screen.Home, stack.current)

        assertEquals(Screen.Settings, stack.navigate(Screen.Settings))
        assertEquals(Screen.ManageHomeApps, stack.navigate(Screen.ManageHomeApps))
        assertEquals(Screen.Settings, stack.back())
        assertEquals(Screen.Home, stack.back())
        assertEquals(Screen.Home, stack.back())
    }

    @Test
    fun drawerToAppSettingsReturnsToDrawer() {
        val stack = NavigationStack()
        val app = AppInfo("com.example.app", "Example")

        stack.navigate(Screen.Drawer)
        stack.navigate(Screen.AppSettings(app))
        assertEquals(Screen.Drawer, stack.back())
        assertEquals(Screen.Home, stack.back())
    }

    @Test
    fun gateScreenIsNotPushedOntoHistory() {
        val stack = NavigationStack()
        val app = AppInfo("com.example.app", "Example")

        stack.navigate(Screen.Drawer)
        stack.navigate(Screen.Gate(app, GateReason.Mindful))
        stack.navigate(Screen.FocusSettings)
        assertEquals(Screen.Drawer, stack.back())
        assertEquals(Screen.Home, stack.back())
    }

    @Test
    fun goHomeAndNavigateHomeClearHistory() {
        val stack = NavigationStack()
        stack.navigate(Screen.Settings)
        stack.navigate(Screen.FocusSettings)
        assertEquals(Screen.Home, stack.goHome())
        assertEquals(Screen.Home, stack.back())

        stack.navigate(Screen.Drawer)
        stack.navigate(Screen.Settings)
        assertEquals(Screen.Home, stack.navigate(Screen.Home))
        assertEquals(Screen.Home, stack.back())
    }
}
