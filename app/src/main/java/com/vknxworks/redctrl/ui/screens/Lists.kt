package com.vknxworks.redctrl.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.History
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vknxworks.redctrl.R
import com.vknxworks.redctrl.container
import com.vknxworks.redctrl.data.reddit.Feed
import com.vknxworks.redctrl.data.reddit.Sort
import com.vknxworks.redctrl.ui.Fmt
import com.vknxworks.redctrl.ui.LocalOverlays
import com.vknxworks.redctrl.ui.components.CtrlSquareButton
import com.vknxworks.redctrl.ui.components.Group
import com.vknxworks.redctrl.ui.components.GroupRow
import com.vknxworks.redctrl.ui.components.MessageView
import com.vknxworks.redctrl.ui.components.ScreenTopBar
import com.vknxworks.redctrl.ui.feed.FeedList
import com.vknxworks.redctrl.ui.feed.ListModel
import com.vknxworks.redctrl.ui.media.RemoteImage
import com.vknxworks.redctrl.ui.nav.LocalNavigator
import com.vknxworks.redctrl.ui.nav.PostRoute
import com.vknxworks.redctrl.ui.toast

/** Your saved, upvoted or hidden posts. */
@Composable
fun SavedListScreen(what: String) {
    val c = LocalContext.current.container
    val (feed, title) = when (what) {
        "upvoted" -> Feed.Upvoted to R.string.upvoted
        "hidden" -> Feed.Hidden to R.string.hidden
        else -> Feed.Saved to R.string.saved_list
    }
    val model: ListModel = viewModel(key = "list:$what") { ListModel { after -> c.api.feed(feed, Sort(), after) } }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(title))
        FeedList(model, rememberLazyListState(), ctx = com.vknxworks.redctrl.ui.feed.Ctx(hiddenList = what == "hidden"))
    }
}

/** The posts you opened, on this phone only (Reddit isn't asked or told). */
@Composable
fun HistoryScreen() {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val o = LocalOverlays.current
    val h by c.history.flow.collectAsStateWithLifecycle()
    val s by c.settings.settings.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { c.history.get() }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(stringResource(R.string.history)) {
            CtrlSquareButton(Icons.Outlined.CleaningServices, stringResource(R.string.clear_history), onClick = {
                o.confirm(context.getString(R.string.clear_history_q), context.getString(R.string.clear_history_body), context.getString(R.string.clear)) {
                    c.history.update { it.copy(posts = emptyList()) }
                    toast(context, R.string.done)
                    nav.back()
                }
            })
        }
        val posts = h?.posts.orEmpty().filter { !it.nsfw || s.showNsfw }.take(300)
        if (posts.isEmpty()) {
            MessageView(Icons.Outlined.History, stringResource(R.string.no_history), stringResource(R.string.no_history_body))
        } else {
            LazyColumn(Modifier.fillMaxSize().navigationBarsPadding()) {
                item {
                    Group {
                        posts.forEach { p ->
                            GroupRow(
                                p.title,
                                "r/${p.subreddit} · ${Fmt.shortAgo(context, p.at)}",
                                showChevron = p.thumbnail == null,
                                onClick = { nav.navigate(PostRoute(p.id)) },
                                trailing = p.thumbnail?.let { th -> { RemoteImage(th, Modifier.size(48.dp).clip(RoundedCornerShape(10.dp))) } },
                            )
                        }
                    }
                }
            }
        }
    }
}
