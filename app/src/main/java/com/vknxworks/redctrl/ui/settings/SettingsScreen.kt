package com.vknxworks.redctrl.ui.settings

import android.Manifest
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DataSaverOn
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DeveloperMode
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.redctrl.BuildConfig
import com.vknxworks.redctrl.R
import com.vknxworks.redctrl.container
import com.vknxworks.redctrl.data.lock.LockVault
import com.vknxworks.redctrl.data.reddit.RedditApi
import com.vknxworks.redctrl.data.settings.AppSettings
import com.vknxworks.redctrl.data.settings.Choices
import com.vknxworks.redctrl.data.settings.LockTimeout
import com.vknxworks.redctrl.notify.InboxChecks
import com.vknxworks.redctrl.ui.LocalOverlays
import com.vknxworks.redctrl.ui.components.CtrlSquareButton
import com.vknxworks.redctrl.ui.components.Group
import com.vknxworks.redctrl.ui.components.GroupChoice
import com.vknxworks.redctrl.ui.components.GroupRow
import com.vknxworks.redctrl.ui.components.GroupSwitch
import com.vknxworks.redctrl.ui.components.ScreenTopBar
import com.vknxworks.redctrl.ui.copy
import com.vknxworks.redctrl.ui.feed.ErrorView
import com.vknxworks.redctrl.ui.feed.Loading
import com.vknxworks.redctrl.ui.feed.sortName
import com.vknxworks.redctrl.ui.humanize
import com.vknxworks.redctrl.ui.lock.AppLock
import com.vknxworks.redctrl.ui.lock.PinRequest
import com.vknxworks.redctrl.ui.lock.findActivity
import com.vknxworks.redctrl.ui.nav.BlockedRoute
import com.vknxworks.redctrl.ui.nav.FiltersRoute
import com.vknxworks.redctrl.ui.nav.LocalNavigator
import com.vknxworks.redctrl.ui.nav.SetupRoute
import com.vknxworks.redctrl.ui.openLink
import com.vknxworks.redctrl.ui.rememberActions
import com.vknxworks.redctrl.ui.theme.CtrlColors
import com.vknxworks.redctrl.ui.theme.PulseAccent
import com.vknxworks.redctrl.ui.toast
import kotlinx.coroutines.launch

/**
 * Settings, opened from the You page: look, privacy and security (the app lock, history), feeds and filters,
 * content, the data saver and videos, notifications, links, the Reddit connection and backups (RedCtrl for
 * Linux's settings.rs). RedCtrl follows the phone's dark theme, like every Ctrl app on Android.
 */
@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val o = LocalOverlays.current
    val actions = rememberActions()
    val s by c.settings.settings.collectAsStateWithLifecycle()
    val account by c.reddit.accountFlow.collectAsStateWithLifecycle()
    fun set(t: (AppSettings) -> AppSettings) {
        c.appScope.launch { c.settings.update(t) }
    }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) toast(context, R.string.notifications_denied)
        c.applyBackground()
    }
    fun askNotifications() {
        if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            AppLock.expectReturn()
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.settings))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(top = 4.dp, bottom = 24.dp)) {
            Group(stringResource(R.string.pulse_appearance)) {
                GroupSwitch(stringResource(R.string.pulse_wallpaper), stringResource(R.string.pulse_wallpaper_subtitle), checked = PulseAccent.enabled, icon = Icons.Outlined.WbTwilight) { PulseAccent.set(it) }
                GroupSwitch(stringResource(R.string.island_reduce_transparency), stringResource(R.string.island_reduce_transparency_subtitle), checked = PulseAccent.reduceTransparency, icon = Icons.Outlined.Layers) { PulseAccent.changeReduceTransparency(it) }
                GroupChoice(stringResource(R.string.post_layout), listOf("card" to stringResource(R.string.layout_card), "compact" to stringResource(R.string.layout_compact)), s.layout, icon = Icons.AutoMirrored.Outlined.ViewList) { v -> set { it.copy(layout = v) } }
                GroupSwitch(stringResource(R.string.dim_read), checked = s.dimRead, icon = Icons.Outlined.MarkEmailRead) { v -> set { it.copy(dimRead = v) } }
            }

            PrivacyGroup(s, ::set)

            Group(stringResource(R.string.feeds)) {
                GroupChoice(stringResource(R.string.start_with), listOf("home" to stringResource(R.string.tab_home), "popular" to stringResource(R.string.popular), "all" to stringResource(R.string.all)), s.startFeed, icon = Icons.Outlined.Home) { v -> set { it.copy(startFeed = v) } }
                GroupChoice(stringResource(R.string.sort_posts_by), RedditApi.SORTS.map { it to sortName(context, it) }, s.sort, icon = Icons.AutoMirrored.Outlined.Sort) { v -> set { it.copy(sort = v) } }
                GroupChoice(stringResource(R.string.sort_comments_by), RedditApi.COMMENT_SORTS.map { it to sortName(context, it) }, s.commentSort, icon = Icons.AutoMirrored.Outlined.Comment) { v -> set { it.copy(commentSort = v) } }
                val n = s.filteredSubs.size + s.filteredWords.size
                GroupRow(stringResource(R.string.filters), context.getString(if (n == 1) R.string.n_filter else R.string.n_filters, n.toString()), icon = Icons.Outlined.FilterAlt, showChevron = true, onClick = { nav.navigate(FiltersRoute) })
            }

            Group(stringResource(R.string.content), footer = stringResource(R.string.content_footer)) {
                GroupSwitch(stringResource(R.string.show_nsfw), stringResource(R.string.show_nsfw_sub), checked = s.showNsfw, icon = Icons.Outlined.Warning) { v ->
                    set { it.copy(showNsfw = v) }
                    if (c.reddit.signedIn) actions.act(null, { c.api.setAccountNsfw(v) })
                }
                GroupSwitch(stringResource(R.string.blur_nsfw), stringResource(R.string.tap_to_see), checked = s.blurNsfw, icon = Icons.Outlined.VisibilityOff) { v -> set { it.copy(blurNsfw = v) } }
                GroupSwitch(stringResource(R.string.cover_spoilers), stringResource(R.string.cover_spoilers_sub), checked = s.blurSpoilers, icon = Icons.Outlined.Visibility) { v -> set { it.copy(blurSpoilers = v) } }
                GroupRow(stringResource(R.string.blocked_people), icon = Icons.Outlined.Block, showChevron = true, onClick = { if (!actions.needAccount()) nav.navigate(BlockedRoute) })
            }

            Group(stringResource(R.string.data_saver_videos), footer = stringResource(R.string.data_saver_footer)) {
                GroupChoice(stringResource(R.string.data_saver), listOf("mobile" to stringResource(R.string.on_mobile_data), "always" to stringResource(R.string.always), "off" to stringResource(R.string.off)), s.dataSaver, icon = Icons.Outlined.DataSaverOn) { v -> set { it.copy(dataSaver = v) } }
                GroupSwitch(stringResource(R.string.start_muted), checked = s.muteVideos, icon = Icons.AutoMirrored.Outlined.VolumeOff) { v -> set { it.copy(muteVideos = v) } }
                GroupSwitch(stringResource(R.string.loop_videos), checked = s.loopVideos, icon = Icons.Outlined.Repeat) { v -> set { it.copy(loopVideos = v) } }
            }

            Group(stringResource(R.string.notifications), footer = stringResource(R.string.notifications_footer)) {
                GroupSwitch(stringResource(R.string.run_in_background), stringResource(R.string.run_in_background_sub), checked = s.runInBackground, icon = Icons.Outlined.Schedule) { v ->
                    set { it.copy(runInBackground = v) }
                    if (v) askNotifications()
                    c.applyBackground()
                }
                val signed = account != null
                GroupSwitch(stringResource(R.string.inbox_notifications), stringResource(if (signed) R.string.inbox_notifications_sub else R.string.sign_in_first), checked = s.notifyInbox && signed, icon = Icons.Outlined.Notifications) { v ->
                    if (!signed) {
                        actions.needAccount()
                        return@GroupSwitch
                    }
                    set { it.copy(notifyInbox = v) }
                    if (v) askNotifications()
                    c.applyBackground()
                }
                GroupChoice(
                    stringResource(R.string.check),
                    Choices.CHECK_MINUTES.map { m -> m to if (m < 60) context.getString(R.string.every_n_minutes, m.toString()) else context.getString(if (m == 60) R.string.every_n_hour else R.string.every_n_hours, (m / 60).toString()) },
                    s.checkMinutes,
                    icon = Icons.Outlined.Timer,
                ) { v ->
                    set { it.copy(checkMinutes = v) }
                    c.applyBackground()
                }
                GroupRow(stringResource(R.string.check_now), icon = Icons.Outlined.Refresh, onClick = if (signed) ({
                    c.appScope.launch {
                        InboxChecks.check(context, c, force = true)
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { toast(context, R.string.checked) }
                    }
                }) else null)
            }

            Group(stringResource(R.string.links), footer = stringResource(R.string.links_footer)) {
                GroupRow(stringResource(R.string.open_reddit_links), stringResource(R.string.open_reddit_links_sub), icon = Icons.Outlined.Link, showChevron = true, onClick = {
                    runCatching {
                        AppLock.expectReturn()
                        context.startActivity(Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                })
                GroupRow(stringResource(R.string.open_clipboard_link), icon = Icons.Outlined.ContentPaste, onClick = {
                    val text = context.getSystemService(ClipboardManager::class.java)?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
                    if (text.isNullOrEmpty()) toast(context, R.string.clipboard_no_link) else openLink(context, nav, text)
                })
            }

            ConnectionGroup(s, ::set)

            BackupGroup()

            if (BuildConfig.DEBUG) {
                Group(stringResource(R.string.debug_title), footer = stringResource(R.string.debug_footer)) {
                    GroupRow(stringResource(R.string.debug_api), s.testApi.ifEmpty { "https://oauth.reddit.com" }, icon = Icons.Outlined.DeveloperMode, onClick = {
                        o.prompt(context.getString(R.string.debug_api), null, "http://10.0.2.2:18765", context.getString(R.string.save), s.testApi) { v ->
                            set { it.copy(testApi = if (v.startsWith("http://127.0.0.1:") || v.startsWith("http://10.0.2.2:")) v else "") }
                        }
                    })
                }
            }
        }
    }
}

@Composable
private fun ConnectionGroup(s: AppSettings, set: ((AppSettings) -> AppSettings) -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val rate = c.reddit.window.status()?.let { (used, left, reset) -> context.getString(R.string.rate_status, used.toString(), left.toString(), reset.toString()) } ?: stringResource(R.string.no_requests_yet)
    Group(stringResource(R.string.reddit_connection), footer = context.getString(R.string.rate_footer, rate)) {
        GroupRow(stringResource(R.string.your_reddit_app), c.reddit.clientId().ifEmpty { stringResource(R.string.not_set_up) }, icon = Icons.Outlined.Key, showChevron = true, onClick = { nav.navigate(SetupRoute) })
        GroupRow(stringResource(R.string.clear_picture_cache), icon = Icons.Outlined.CleaningServices, onClick = {
            c.appScope.launch {
                c.images.clear()
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { toast(context, R.string.done) }
            }
        })
        GroupSwitch(stringResource(R.string.playback_diagnostics), stringResource(R.string.playback_diagnostics_sub), checked = s.playbackDiagnostics, icon = Icons.Outlined.Description) { on ->
            set { it.copy(playbackDiagnostics = on) }
            if (!on) c.players.clearLog()
        }
        GroupRow(stringResource(R.string.copy_playback_log), stringResource(R.string.copy_playback_log_sub), icon = Icons.Outlined.ContentCopy, onClick = {
            val text = runCatching { c.players.logFile.readText() }.getOrDefault("")
            if (text.isEmpty()) toast(context, R.string.log_empty) else copy(context, text)
        })
    }
}

/** Privacy and security: the shared Ctrl series app lock, hiding RedCtrl, and the history. */
@Composable
private fun PrivacyGroup(s: AppSettings, set: ((AppSettings) -> AppSettings) -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val o = LocalOverlays.current
    val bioAvailable = remember { AppLock.biometricAvailable(context) }
    val lockOn = c.vault.enabled
    Group(stringResource(R.string.group_privacy), footer = stringResource(R.string.privacy_footer)) {
        GroupSwitch(stringResource(R.string.app_lock), stringResource(R.string.app_lock_subtitle), checked = lockOn, icon = Icons.Outlined.Lock) { on ->
            AppLock.request = if (on) PinRequest.ENABLE else PinRequest.DISABLE
        }
        if (lockOn) {
            GroupRow(stringResource(R.string.lock_change_pin), stringResource(R.string.lock_change_pin_subtitle, LockVault.PIN_MIN), icon = Icons.Outlined.Password, showChevron = true, onClick = { AppLock.request = PinRequest.CHANGE })
            GroupSwitch(
                stringResource(R.string.lock_fingerprint),
                stringResource(if (bioAvailable || c.vault.biometricEnabled) R.string.lock_fingerprint_subtitle else R.string.lock_fingerprint_unavailable),
                checked = c.vault.biometricEnabled,
                icon = Icons.Outlined.Fingerprint,
            ) { on ->
                if (!on) {
                    c.vault.disableBiometric()
                } else if (bioAvailable) {
                    val activity = context.findActivity()
                    val cipher = c.vault.biometricEnrolCipher()
                    if (activity == null || cipher == null) {
                        Toast.makeText(context, context.getString(R.string.lock_fingerprint_setup_failed), Toast.LENGTH_SHORT).show()
                    } else {
                        AppLock.biometricPrompt(activity, context.getString(R.string.lock_fingerprint_enable_title), context.getString(R.string.lock_fingerprint_enable_subtitle), cipher) { unlocked ->
                            if (!c.vault.finishBiometricEnrol(unlocked)) Toast.makeText(context, context.getString(R.string.lock_fingerprint_setup_failed), Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            GroupChoice(stringResource(R.string.lock_again), LockTimeout.entries.map { it to stringResource(it.label) }, s.lockTimeout, icon = Icons.Outlined.Timer) { t -> set { it.copy(lockTimeout = t) } }
        }
        GroupSwitch(stringResource(R.string.hide_screenshots), stringResource(R.string.hide_screenshots_subtitle), checked = s.hideScreenshots, icon = Icons.Outlined.VisibilityOff) { on -> set { it.copy(hideScreenshots = on) } }
        GroupSwitch(stringResource(R.string.hide_recents), stringResource(R.string.hide_recents_subtitle), checked = s.hideRecents, icon = Icons.Outlined.Layers) { on -> set { it.copy(hideRecents = on) } }
        GroupSwitch(stringResource(R.string.history), stringResource(R.string.history_sub), checked = s.historyEnabled, icon = Icons.Outlined.History) { on -> set { it.copy(historyEnabled = on) } }
        GroupSwitch(stringResource(R.string.search_history), checked = s.searchHistory, icon = Icons.Outlined.Search) { on -> set { it.copy(searchHistory = on) } }
        GroupRow(stringResource(R.string.clear_history), icon = Icons.Outlined.DeleteSweep, onClick = {
            o.confirm(context.getString(R.string.clear_history_q), context.getString(R.string.clear_history_body), context.getString(R.string.clear)) {
                c.history.update { it.copy(posts = emptyList()) }
                toast(context, R.string.done)
            }
        })
        GroupRow(stringResource(R.string.clear_search_history), icon = Icons.Outlined.SearchOff, onClick = {
            c.history.update { it.copy(searches = emptyList()) }
            toast(context, R.string.done)
        })
    }
}

/** Filters: communities left out of Popular, All and search, and words that hide a post by its title. */
@Composable
fun FiltersScreen() {
    val context = LocalContext.current
    val c = context.container
    val o = LocalOverlays.current
    val s by c.settings.settings.collectAsStateWithLifecycle()
    fun set(t: (AppSettings) -> AppSettings) {
        c.appScope.launch { c.settings.update(t) }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.filters))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            for (words in listOf(false, true)) {
                val items = if (words) s.filteredWords else s.filteredSubs
                Group(stringResource(if (words) R.string.words else R.string.tab_communities), footer = stringResource(if (words) R.string.filter_words_footer else R.string.filter_subs_footer)) {
                    items.forEach { it ->
                        GroupRow(if (words) it else "r/$it", trailing = {
                            CtrlSquareButton(Icons.Outlined.Delete, stringResource(R.string.remove), onClick = {
                                set { st -> if (words) st.copy(filteredWords = st.filteredWords - it) else st.copy(filteredSubs = st.filteredSubs - it) }
                            }, size = 36.dp, tint = CtrlColors.Muted)
                        })
                    }
                    val title = context.getString(if (words) R.string.add_word else R.string.add_community)
                    GroupRow(title, icon = Icons.Outlined.Add, onClick = {
                        o.prompt(title, null, context.getString(if (words) R.string.word else R.string.community_name), context.getString(R.string.add)) { v ->
                            val x = v.trim().removePrefix("r/").lowercase()
                            if (x.isNotEmpty()) set { st ->
                                if (words) st.copy(filteredWords = (st.filteredWords + x).distinct()) else st.copy(filteredSubs = (st.filteredSubs + x).distinct())
                            }
                        }
                    })
                }
            }
        }
    }
}

/** People you blocked, with Unblock. */
@Composable
fun BlockedScreen() {
    val context = LocalContext.current
    val c = context.container
    val actions = rememberActions()
    var names by remember { mutableStateOf<List<String>?>(null) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    var tries by remember { mutableStateOf(0) }
    LaunchedEffect(tries) {
        error = null
        runCatching { c.api.blocked() }.onSuccess { names = it }.onFailure { error = it }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.blocked_people))
        val e = error
        val list = names
        when {
            e != null -> ErrorView(humanize(context, e)) { tries++ }
            list == null -> Loading()
            else -> LazyColumn {
                item {
                    Group(footer = stringResource(R.string.blocked_footer)) {
                        if (list.isEmpty()) GroupRow(stringResource(R.string.blocked_none))
                        list.forEach { n ->
                            GroupRow("u/$n", icon = Icons.Outlined.Person, trailing = {
                                TextButton(onClick = { actions.act(R.string.unblocked, { c.api.unblockUser(n) }, then = { names = names?.minus(n) }) }) {
                                    Text(stringResource(R.string.unblock), color = CtrlColors.AccentText)
                                }
                            })
                        }
                    }
                }
            }
        }
    }
}
