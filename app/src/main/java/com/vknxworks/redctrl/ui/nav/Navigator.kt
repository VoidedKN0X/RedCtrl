package com.vknxworks.redctrl.ui.nav

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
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

    /**
     * Back from a pushed screen. Ignored while a navigation is still running (a second tap, or Space on a still-focused
     * back button, arrives while the previous screen animates out) and on the root screen: popping the root left an
     * empty NavHost (a blank tab under the bar).
     */
    fun back() {
        if (shouldPop(nav.previousBackStackEntry != null, nav.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED)) nav.popBackStack()
    }

    companion object {
        /** Whether Back may pop: there is a screen under this one, and this one has finished arriving. */
        fun shouldPop(hasPrevious: Boolean, currentResumed: Boolean): Boolean = hasPrevious && currentResumed
    }
}

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator") }
