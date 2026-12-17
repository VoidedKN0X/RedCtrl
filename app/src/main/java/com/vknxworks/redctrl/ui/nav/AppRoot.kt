package com.vknxworks.redctrl.ui.nav

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.vknxworks.redctrl.R
import com.vknxworks.redctrl.container
import com.vknxworks.redctrl.ui.LocalEgg
import com.vknxworks.redctrl.ui.OverlayHost
import com.vknxworks.redctrl.ui.components.CtrlBottomBar
import com.vknxworks.redctrl.ui.components.LocalBottomClearance
import com.vknxworks.redctrl.ui.components.TabItem
import com.vknxworks.redctrl.ui.media.ImagesScreen
import com.vknxworks.redctrl.ui.media.VideoScreen
import com.vknxworks.redctrl.ui.openLink
import com.vknxworks.redctrl.ui.post.PostScreen
import com.vknxworks.redctrl.ui.screens.AboutScreen
import com.vknxworks.redctrl.ui.screens.CommunitiesScreen
import com.vknxworks.redctrl.ui.screens.EditScreen
import com.vknxworks.redctrl.ui.screens.HistoryScreen
import com.vknxworks.redctrl.ui.screens.HomeScreen
import com.vknxworks.redctrl.ui.screens.InboxScreen
import com.vknxworks.redctrl.ui.screens.MessageScreen
import com.vknxworks.redctrl.ui.screens.MultiScreen
import com.vknxworks.redctrl.ui.screens.ReplyScreen
import com.vknxworks.redctrl.ui.screens.SavedListScreen
import com.vknxworks.redctrl.ui.screens.SearchScreen
import com.vknxworks.redctrl.ui.screens.SubmitScreen
import com.vknxworks.redctrl.ui.screens.SubredditScreen
import com.vknxworks.redctrl.ui.screens.UserScreen
import com.vknxworks.redctrl.ui.settings.BlockedScreen
import com.vknxworks.redctrl.ui.settings.FiltersScreen
import com.vknxworks.redctrl.ui.settings.SettingsScreen
import com.vknxworks.redctrl.ui.settings.SetupScreen
import com.vknxworks.redctrl.ui.settings.SignInScreen
import com.vknxworks.redctrl.ui.settings.YouScreen
import com.vknxworks.redctrl.ui.theme.CtrlColors
import com.vknxworks.redctrl.ui.theme.LocalCtrlColors
import com.vknxworks.redctrl.ui.theme.PulseStatusBar
import com.vknxworks.redctrl.ui.theme.islandSource
import com.vknxworks.redctrl.ui.theme.pulseBackground
import com.vknxworks.redctrl.ui.theme.pulseGlow
import com.vknxworks.redctrl.ui.theme.rememberEgg

@Composable
fun AppRoot() {
    Surface(Modifier.fillMaxSize().pulseBackground(), color = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) {
        val egg = rememberEgg()
        CompositionLocalProvider(LocalEgg provides egg) {
            OverlayHost { MainScaffold() }
        }
    }
}

private data class TopDest(val route: Any, @StringRes val label: Int, val icon: ImageVector, val selectedIcon: ImageVector)

/** Home, Communities and Inbox; You, Settings and About open from the profile picture. */
private val topDestinations = listOf(
    TopDest(HomeRoute, R.string.tab_home, Icons.Outlined.Home, Icons.Filled.Home),
    TopDest(CommunitiesRoute, R.string.tab_communities, Icons.Outlined.Groups, Icons.Filled.Groups),
    TopDest(InboxRoute, R.string.tab_inbox, Icons.Outlined.Inbox, Icons.Filled.Inbox),
)

/** What a notification or another app asked to open: "inbox" or a link. */
object OpenRequests {
    val pending = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
}

@Composable
private fun MainScaffold() {
    val context = LocalContext.current
    val c = context.container
    val navController = rememberNavController()
    val navigator = remember(navController) { Navigator(navController) }
    val opening by OpenRequests.pending.collectAsStateWithLifecycle()
    val loaded by c.settings.loaded.collectAsStateWithLifecycle()
    val unread by c.unread.collectAsStateWithLifecycle()
    LaunchedEffect(opening, loaded) {
        val r = opening ?: return@LaunchedEffect
        if (!loaded) return@LaunchedEffect
        OpenRequests.pending.value = null
        if (r == "inbox") navigator.navigate(InboxRoute) else openLink(context, navigator, r)
    }
    // The first start: your own Reddit app id (Reddit lets apps in only with one).
    LaunchedEffect(loaded) {
        if (loaded && c.reddit.clientId().isEmpty() && !c.reddit.signedIn) navigator.navigate(SetupRoute)
    }
    val backStack by navController.currentBackStackEntryAsState()
    val dest = backStack?.destination
    val selectedIndex = topDestinations.indexOfFirst { top -> dest?.hierarchy?.any { it.hasRoute(top.route::class) } == true }
    val items = topDestinations.map { TabItem(stringResource(it.label), it.icon, it.selectedIcon, if (it.route == InboxRoute) unread else 0) }

    fun selectTab(i: Int) {
        if (i == selectedIndex) return
        navigator.tab(topDestinations[i].route)
    }

    CompositionLocalProvider(LocalNavigator provides navigator) {
        BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).pulseGlow(LocalCtrlColors.current.isDark)) {
            if (maxWidth >= 600.dp) {
                // Tablets and unfolded foldables: a side rail.
                // Sideways, the navigation buttons and the camera cutout sit at the left or right edge: keep clear of them.
                Row(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal))) {
                    NavigationRail(containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground, modifier = Modifier.fillMaxHeight().statusBarsPadding()) {
                        Spacer(Modifier.weight(1f))
                        items.forEachIndexed { i, top ->
                            val selected = i == selectedIndex
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectTab(i) },
                                icon = {
                                    BadgedBox(badge = { if (top.badge > 0) Badge { Text(top.badge.toString()) } }) {
                                        Icon(if (selected) top.selectedIcon else top.icon, contentDescription = top.label)
                                    }
                                },
                                label = { Text(top.label, Modifier.padding(horizontal = 8.dp), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CtrlColors.OnAccent,
                                    selectedTextColor = CtrlColors.Text,
                                    indicatorColor = CtrlColors.Accent,
                                    unselectedIconColor = CtrlColors.Muted,
                                    unselectedTextColor = CtrlColors.Muted,
                                ),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                    Box(Modifier.weight(1f).fillMaxHeight().navigationBarsPadding()) { AppNavHost(navController) }
                }
            } else {
                PhoneLayout(navController, showTabs = selectedIndex >= 0, items = items, selectedIndex = selectedIndex, onSelect = ::selectTab)
            }
            PulseStatusBar(LocalCtrlColors.current.isDark)
        }
    }
}

/** Phones: content runs edge to edge and scrolls under the floating bottom bar, shown on the main tabs. */
@Composable
private fun PhoneLayout(navController: NavHostController, showTabs: Boolean, items: List<TabItem>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    val density = LocalDensity.current
    var overlayHeight by remember { mutableStateOf(0.dp) }
    CompositionLocalProvider(LocalBottomClearance provides if (showTabs) overlayHeight else 0.dp) {
        Box(Modifier.fillMaxSize()) {
            AppNavHost(navController)
            AnimatedVisibility(
                visible = showTabs,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged { overlayHeight = with(density) { it.height.toDp() } },
            ) {
                Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 12.dp)) {
                    CtrlBottomBar(items = items, selectedIndex = selectedIndex, onSelect = onSelect)
                }
            }
        }
    }
}

@Composable
private fun AppNavHost(navController: NavHostController) {
    NavHost(navController, startDestination = HomeRoute, modifier = Modifier.islandSource()) {
        composable<HomeRoute> { HomeScreen() }
        composable<CommunitiesRoute> { CommunitiesScreen() }
        composable<InboxRoute> { InboxScreen() }
        composable<YouRoute> { YouScreen() }
        composable<SettingsRoute> { SettingsScreen() }
        composable<FiltersRoute> { FiltersScreen() }
        composable<BlockedRoute> { BlockedScreen() }
        composable<HistoryRoute> { HistoryScreen() }
        composable<ListRoute> { SavedListScreen(it.toRoute<ListRoute>().what) }
        composable<SetupRoute> {
            val c = LocalContext.current.container
            val first = remember { c.reddit.clientId().isEmpty() && !c.reddit.signedIn }
            SetupScreen(first)
        }
        composable<SignInRoute> { SignInScreen() }
        composable<PostRoute> { PostScreen(it.toRoute()) }
        composable<SubredditRoute> { val r = it.toRoute<SubredditRoute>(); SubredditScreen(r.name, r.sort) }
        composable<AboutRoute> { AboutScreen(it.toRoute<AboutRoute>().name) }
        composable<UserRoute> { UserScreen(it.toRoute<UserRoute>().name) }
        composable<MultiRoute> { val r = it.toRoute<MultiRoute>(); MultiScreen(r.path, r.name) }
        composable<SearchRoute> { val r = it.toRoute<SearchRoute>(); SearchScreen(r.query, r.within) }
        composable<SubmitRoute> { SubmitScreen(it.toRoute<SubmitRoute>().subreddit) }
        composable<MessageRoute> { MessageScreen(it.toRoute<MessageRoute>().to) }
        composable<ReplyRoute> { val r = it.toRoute<ReplyRoute>(); ReplyScreen(r.parent, r.key) }
        composable<EditRoute> { val r = it.toRoute<EditRoute>(); EditScreen(r.fullname, r.text, r.key) }
        composable<ImagesRoute> { ImagesScreen(it.toRoute<ImagesRoute>().key) }
        composable<VideoRoute> { val r = it.toRoute<VideoRoute>(); VideoScreen(r.key, r.from) }
    }
}
