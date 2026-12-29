package com.sparse.launcher

class NavigationStack(initial: Screen = Screen.Home) {
    private val history = ArrayDeque<Screen>()

    var current: Screen = initial
        private set

    fun navigate(target: Screen): Screen {
        if (target == Screen.Home) {
            return goHome()
        }
        if (current != target) {
            if (current !is Screen.Gate) {
                history.addLast(current)
            }
            current = target
        }
        return current
    }

    fun back(): Screen {
        current = if (history.isNotEmpty()) history.removeLast() else Screen.Home
        return current
    }

    fun goHome(): Screen {
        history.clear()
        current = Screen.Home
        return current
    }
}
