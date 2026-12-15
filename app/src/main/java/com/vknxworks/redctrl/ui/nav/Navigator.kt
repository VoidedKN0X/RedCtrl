package com.vknxworks.redctrl.ui.nav

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController

/** One place that knows where things open. */
class Navigator(val nav: NavHostController) {

    fun navigate(route: Any) {
        when (route) {
            HomeRoute, CommunitiesRoute, InboxRoute -> tab(route)
            else -> nav.navigate(route) { launchSingleTop = true }
        }
    }

    /** A main tab, keeping each tab's place. */
    fun tab(route: Any) = nav.navigate(route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    /** Back to Home, leaving every pushed screen (a saved tab state isn't restored here: it may hold them). */
    fun home() {
        if (!nav.popBackStack(HomeRoute, inclusive = false)) nav.navigate(HomeRoute) { launchSingleTop = true }
    }

    fun back() {
        nav.popBackStack()
    }
}

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator") }
