package com.vknxworks.redctrl.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.redctrl.BuildConfig
import com.vknxworks.redctrl.R
import com.vknxworks.redctrl.container
import com.vknxworks.redctrl.ui.Fmt
import com.vknxworks.redctrl.ui.LocalOverlays
import com.vknxworks.redctrl.ui.components.CtrlButton
import com.vknxworks.redctrl.ui.components.CtrlSquareButton
import com.vknxworks.redctrl.ui.components.Group
import com.vknxworks.redctrl.ui.components.GroupRow
import com.vknxworks.redctrl.ui.components.SectionLabel
import com.vknxworks.redctrl.ui.components.StatRow
import com.vknxworks.redctrl.ui.components.StatTile
import com.vknxworks.redctrl.ui.feed.Avatar
import com.vknxworks.redctrl.ui.nav.HistoryRoute
import com.vknxworks.redctrl.ui.nav.ListRoute
import com.vknxworks.redctrl.ui.nav.LocalNavigator
import com.vknxworks.redctrl.ui.nav.SettingsRoute
import com.vknxworks.redctrl.ui.nav.SetupRoute
import com.vknxworks.redctrl.ui.nav.SignInRoute
import com.vknxworks.redctrl.ui.nav.UserRoute
import com.vknxworks.redctrl.ui.openUrl
import com.vknxworks.redctrl.ui.theme.CtrlColors
import com.vknxworks.redctrl.ui.theme.CtrlType
import com.vknxworks.redctrl.ui.theme.Gutter
import com.vknxworks.redctrl.ui.toast
import com.vknxworks.redctrl.notify.InboxChecks
import kotlinx.coroutines.launch

private const val SPONSOR_URL = "https://github.com/sponsors/VoidedKN0X"
private const val REPO_URL = "https://github.com/VoidedKN0X/RedCtrl"
private const val ISSUES_URL = "https://github.com/VoidedKN0X/RedCtrl/issues"
private const val LICENCE_URL = "https://www.gnu.org/licenses/gpl-3.0.html"

/**
 * The You page, opened from the profile picture on every tab: your Reddit account (or reading without one),
 * your saved, upvoted and hidden posts and the history, Settings, and the About section every Ctrl app ends with.
 */
@Composable
fun YouScreen() {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val o = LocalOverlays.current
    val account by c.reddit.accountFlow.collectAsStateWithLifecycle()
    val history by c.history.flow.collectAsStateWithLifecycle()
    var karma by remember { mutableStateOf("…") }
    var since by remember { mutableStateOf("…") }
    LaunchedEffect(account?.username) {
        c.history.get()
        if (account != null) {
            runCatching { c.api.meAbout() }.onSuccess { u ->
                karma = Fmt.compact(context, u.linkKarma + u.commentKarma)
                since = Fmt.date(u.created)
                u.icon?.let { c.reddit.setIcon(it) }
            }
        }
    }
    val opened = history?.posts?.size ?: 0
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Gutter, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            CtrlSquareButton(Icons.Outlined.Close, stringResource(R.string.back), onClick = nav::back)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { SectionLabel(stringResource(R.string.label_profile)) }
            Spacer(Modifier.size(44.dp))
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 10.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                val a = account
                if (a != null) {
                    Avatar(a.icon.ifEmpty { null }, a.username, 68)
                } else {
                    Box(Modifier.size(68.dp).clip(RoundedCornerShape(22.dp)).background(CtrlColors.Accent), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Person, null, Modifier.size(30.dp), tint = CtrlColors.OnAccent)
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (a != null) "u/${a.username}" else stringResource(R.string.not_signed_in), style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(if (a != null) R.string.signed_in else R.string.reading_without_account), style = CtrlType.Data, color = CtrlColors.Muted)
                }
            }
            if (account != null) {
                StatRow({ StatTile(stringResource(R.string.karma), karma, it) }, { StatTile(stringResource(R.string.on_reddit_since_label), since, it) })
            }
            StatRow({ StatTile(stringResource(R.string.posts_opened), opened.toString(), it) }, { StatTile(stringResource(R.string.searches), (history?.searches?.size ?: 0).toString(), it) })

            Group(stringResource(R.string.reddit_account)) {
                val a = account
                if (a != null) {
                    GroupRow(stringResource(R.string.your_profile), "u/${a.username}", icon = Icons.Outlined.Person, showChevron = true, onClick = { nav.navigate(UserRoute(a.username)) })
                    GroupRow(stringResource(R.string.sign_out), stringResource(R.string.sign_out_sub), icon = Icons.AutoMirrored.Outlined.Logout, onClick = {
                        o.confirm(context.getString(R.string.sign_out_q), null, context.getString(R.string.sign_out)) {
                            c.appScope.launch {
                                c.reddit.signOut()
                                c.unread.value = 0
                                InboxChecks.apply(context, c)
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { toast(context, R.string.signed_out) }
                            }
                        }
                    })
                } else {
                    GroupRow(stringResource(R.string.sign_in_with_reddit), stringResource(R.string.sign_in_sub), icon = Icons.AutoMirrored.Outlined.Login, showChevron = true, onClick = { nav.navigate(SignInRoute) })
                }
                GroupRow(stringResource(R.string.your_reddit_app), c.reddit.clientId().ifEmpty { stringResource(R.string.not_set_up) }, icon = Icons.Outlined.Key, showChevron = true, onClick = { nav.navigate(SetupRoute) })
            }

            Group(stringResource(R.string.your_stuff), footer = stringResource(R.string.history_footer)) {
                if (account != null) {
                    GroupRow(stringResource(R.string.saved_list), icon = Icons.Outlined.Bookmark, showChevron = true, onClick = { nav.navigate(ListRoute("saved")) })
                    GroupRow(stringResource(R.string.upvoted), icon = Icons.Outlined.ArrowUpward, showChevron = true, onClick = { nav.navigate(ListRoute("upvoted")) })
                    GroupRow(stringResource(R.string.hidden), icon = Icons.Outlined.VisibilityOff, showChevron = true, onClick = { nav.navigate(ListRoute("hidden")) })
                }
                GroupRow(stringResource(R.string.history), context.getString(if (opened == 1) R.string.n_post else R.string.n_posts, opened.toString()), icon = Icons.Outlined.History, showChevron = true, onClick = { nav.navigate(HistoryRoute) })
            }

            Group(stringResource(R.string.label_app)) {
                GroupRow(stringResource(R.string.settings), stringResource(R.string.settings_subtitle), icon = Icons.Outlined.Tune, showChevron = true, onClick = { nav.navigate(SettingsRoute) })
            }

            Group(stringResource(R.string.group_about)) {
                GroupRow(stringResource(R.string.bugs_title), stringResource(R.string.bugs_subtitle), icon = Icons.Outlined.BugReport, showChevron = true, onClick = { openUrl(context, ISSUES_URL) })
                GroupRow(stringResource(R.string.source_title), stringResource(R.string.source_subtitle), icon = Icons.Outlined.Code, showChevron = true, onClick = { openUrl(context, REPO_URL) })
                GroupRow(stringResource(R.string.licence_title), stringResource(R.string.licence_subtitle), icon = Icons.Outlined.Gavel, value = "GPL-3.0", onClick = { openUrl(context, LICENCE_URL) })
                GroupRow(stringResource(R.string.unofficial), stringResource(R.string.unofficial_sub), icon = Icons.Outlined.Info)
            }

            Column(
                Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CtrlButton(stringResource(R.string.support_title), onClick = { openUrl(context, SPONSOR_URL) }, icon = Icons.Outlined.FavoriteBorder, modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.label_footer_badges).uppercase(), style = CtrlType.Label.copy(letterSpacing = 0.12.em), color = CtrlColors.Muted, textAlign = TextAlign.Center)
                Text(stringResource(R.string.about_footer, BuildConfig.VERSION_NAME), style = CtrlType.Data, color = CtrlColors.Muted, textAlign = TextAlign.Center)
            }
        }
    }
}
