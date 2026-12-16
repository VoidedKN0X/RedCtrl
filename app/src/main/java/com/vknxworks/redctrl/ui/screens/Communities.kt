package com.vknxworks.redctrl.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vknxworks.redctrl.R
import com.vknxworks.redctrl.container
import com.vknxworks.redctrl.data.reddit.Feed
import com.vknxworks.redctrl.data.reddit.Flair
import com.vknxworks.redctrl.data.reddit.Rule
import com.vknxworks.redctrl.data.reddit.Sort
import com.vknxworks.redctrl.data.reddit.Subreddit
import com.vknxworks.redctrl.data.reddit.User
import com.vknxworks.redctrl.data.reddit.Html
import com.vknxworks.redctrl.ui.Fmt
import com.vknxworks.redctrl.ui.LocalOverlays
import com.vknxworks.redctrl.ui.SheetAction
import com.vknxworks.redctrl.ui.components.CtrlSquareButton
import com.vknxworks.redctrl.ui.components.Group
import com.vknxworks.redctrl.ui.components.GroupRow
import com.vknxworks.redctrl.ui.components.MessageView
import com.vknxworks.redctrl.ui.components.ScreenTopBar
import com.vknxworks.redctrl.ui.feed.Avatar
import com.vknxworks.redctrl.ui.feed.Chip
import com.vknxworks.redctrl.ui.feed.Chips
import com.vknxworks.redctrl.ui.feed.Ctx
import com.vknxworks.redctrl.ui.feed.ErrorView
import com.vknxworks.redctrl.ui.feed.FeedList
import com.vknxworks.redctrl.ui.feed.JoinButton
import com.vknxworks.redctrl.ui.feed.ListModel
import com.vknxworks.redctrl.ui.feed.Loading
import com.vknxworks.redctrl.ui.feed.SortButton
import com.vknxworks.redctrl.ui.feed.block
import com.vknxworks.redctrl.ui.feed.shareLink
import com.vknxworks.redctrl.ui.humanize
import com.vknxworks.redctrl.ui.media.RemoteImage
import com.vknxworks.redctrl.ui.nav.AboutRoute
import com.vknxworks.redctrl.ui.nav.LocalNavigator
import com.vknxworks.redctrl.ui.nav.MessageRoute
import com.vknxworks.redctrl.ui.nav.SearchRoute
import com.vknxworks.redctrl.ui.nav.SubmitRoute
import com.vknxworks.redctrl.ui.post.Markdown
import com.vknxworks.redctrl.ui.rememberActions
import com.vknxworks.redctrl.ui.theme.CtrlColors
import com.vknxworks.redctrl.ui.theme.Gutter
import com.vknxworks.redctrl.ui.toast
import kotlinx.coroutines.launch

/** A community's header: banner, picture, members and online count, Join, description, About. */
@Composable
private fun SubHeader(s: Subreddit, showAbout: Boolean) {
    val context = LocalContext.current
    val nav = LocalNavigator.current
    Column(Modifier.fillMaxWidth().padding(horizontal = Gutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        s.banner?.let { b ->
            Box(Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(16.dp))) { RemoteImage(b, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(s.icon, s.name, 56)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("r/${s.name}", style = MaterialTheme.typography.titleLarge, color = CtrlColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                var meta = Fmt.members(context, s.subscribers)
                if (s.active > 0) meta += " · " + context.getString(R.string.n_online, Fmt.compact(context, s.active))
                Text(meta, style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted)
            }
            JoinButton(s.name, s.subscribed)
        }
        if (s.description.isNotEmpty()) Text(s.description, style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Text, maxLines = 3, overflow = TextOverflow.Ellipsis)
        if (showAbout) {
            TextButton(onClick = { nav.navigate(AboutRoute(s.name)) }) {
                Icon(Icons.Outlined.Info, null, tint = CtrlColors.AccentText)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.about_rules_flairs), color = CtrlColors.AccentText)
            }
        }
    }
}

/** A community's posts with sort, search within, Create, and its menu; Popular and All too. */
@Composable
fun SubredditScreen(nameIn: String, sortIn: String?) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val o = LocalOverlays.current
    val actions = rememberActions()
    val name = nameIn.removePrefix("r/")
    val special = name.equals("popular", true) || name.equals("all", true) || name.contains('+')
    val start = remember { c.settings.settings.value }
    var by by rememberSaveable { mutableStateOf(sortIn ?: if (start.sort == "best") "hot" else start.sort) }
    var t by rememberSaveable { mutableStateOf(start.sortTime) }
    val feed = when (name.lowercase()) {
        "popular" -> Feed.Popular
        "all" -> Feed.All
        else -> Feed.Sub(name)
    }
    val model: ListModel = viewModel(key = "sub:$name") { ListModel { after -> c.api.feed(feed, Sort(by, t), after) } }
    var about by remember { mutableStateOf<Subreddit?>(null) }
    var aboutError by remember { mutableStateOf<String?>(null) }
    val s by c.settings.settings.collectAsStateWithLifecycle()
    LaunchedEffect(name) {
        if (!special) runCatching { c.api.about(name) }.onSuccess { about = it }.onFailure { aboutError = humanize(context, it) }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar("r/$name") {
            if (!special) {
                CtrlSquareButton(Icons.Outlined.Search, stringResource(R.string.search_community), onClick = { nav.navigate(SearchRoute(null, name)) })
                CtrlSquareButton(Icons.Outlined.Add, stringResource(R.string.create_post), onClick = { if (!actions.needAccount()) nav.navigate(SubmitRoute(name)) })
            }
            CtrlSquareButton(Icons.Outlined.MoreVert, stringResource(R.string.more), onClick = {
                val a = mutableListOf<SheetAction>()
                if (!special) {
                    a += SheetAction(Icons.Outlined.Info, context.getString(R.string.about_rules_flairs)) { nav.navigate(AboutRoute(name)) }
                    a += SheetAction(Icons.AutoMirrored.Outlined.List, context.getString(R.string.add_to_custom_feed)) { addToMulti(context, o, actions, name) }
                    a += SheetAction(Icons.Outlined.Mail, context.getString(R.string.message_mods)) { if (!actions.needAccount()) nav.navigate(MessageRoute("r/$name")) }
                    a += SheetAction(Icons.Outlined.FilterAlt, context.getString(R.string.filter_this_sub)) {
                        val n = name.lowercase()
                        c.appScope.launch { c.settings.update { st -> if (n in st.filteredSubs) st else st.copy(filteredSubs = st.filteredSubs + n) } }
                        toast(context, R.string.filtered_undo)
                    }
                }
                a += SheetAction(Icons.Outlined.Share, context.getString(R.string.share)) { shareLink(context, o, "https://www.reddit.com/r/$name/") }
                o.sheet("r/$name", a)
            })
        }
        FeedList(model, rememberLazyListState(), ctx = Ctx(inSubreddit = !special)) {
            if (!special) {
                item(key = "head") {
                    val a = about
                    when {
                        a != null -> {
                            if (a.nsfw && !s.showNsfw) MessageView(Icons.Outlined.Block, stringResource(R.string.community_nsfw), stringResource(R.string.community_nsfw_body), Modifier.heightIn(min = 260.dp))
                            SubHeader(a, true)
                        }
                        aboutError != null -> Text(aboutError ?: "", style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, modifier = Modifier.padding(horizontal = Gutter))
                    }
                }
            }
            item(key = "sort") {
                Row(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 4.dp), horizontalArrangement = Arrangement.End) {
                    SortButton(Sort(by, t), withBest = false) { n ->
                        by = n.by
                        t = n.t
                        model.restart { after -> c.api.feed(feed, Sort(by, t), after) }
                    }
                }
            }
        }
    }
}

/** About a community: header, description, sidebar, rules and post flairs. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutScreen(name: String) {
    val context = LocalContext.current
    val c = context.container
    var data by remember { mutableStateOf<Triple<Subreddit, List<Rule>, List<Flair>>?>(null) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    var tries by remember { mutableStateOf(0) }
    LaunchedEffect(name, tries) {
        error = null
        runCatching {
            val about = c.api.about(name)
            val rules = runCatching { c.api.rules(name).first }.getOrDefault(emptyList())
            val flairs = if (c.reddit.signedIn) runCatching { c.api.linkFlairs(name) }.getOrDefault(emptyList()) else emptyList()
            Triple(about, rules, flairs)
        }.onSuccess { data = it }.onFailure { error = it }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar("r/$name")
        val d = data
        val e = error
        when {
            e != null -> ErrorView(humanize(context, e)) { tries++ }
            d == null -> Loading()
            else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
                val (s, rules, flairs) = d
                SubHeader(s, false)
                if (s.title.isNotEmpty()) {
                    Group(stringResource(R.string.about)) {
                        GroupRow(s.title, context.getString(R.string.created_on, Fmt.date(s.created)), icon = Icons.Outlined.Info)
                    }
                }
                if (s.sidebarHtml.isNotEmpty()) {
                    Group(stringResource(R.string.sidebar)) {
                        Markdown(Html.parse(s.sidebarHtml), Modifier.padding(16.dp))
                    }
                }
                Group(stringResource(R.string.rules)) {
                    if (rules.isEmpty()) GroupRow(stringResource(R.string.no_rules))
                    rules.forEachIndexed { i, r ->
                        var open by remember { mutableStateOf(false) }
                        GroupRow("${i + 1}. ${r.name}", if (open) r.description else null, onClick = if (r.description.isNotEmpty()) ({ open = !open }) else null)
                    }
                }
                if (flairs.isNotEmpty()) {
                    Group(stringResource(R.string.post_flairs)) {
                        FlowRow(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            flairs.forEach { Chip(it.text, CtrlColors.Text) }
                        }
                    }
                }
            }
        }
    }
}

/** A custom feed's posts with sort. */
@Composable
fun MultiScreen(path: String, name: String) {
    val c = LocalContext.current.container
    val start = remember { c.settings.settings.value }
    var by by rememberSaveable { mutableStateOf(if (start.sort == "best") "hot" else start.sort) }
    var t by rememberSaveable { mutableStateOf(start.sortTime) }
    val model: ListModel = viewModel(key = "multi:$path") { ListModel { after -> c.api.feed(Feed.Multi(path), Sort(by, t), after) } }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(name)
        FeedList(model, rememberLazyListState()) {
            item(key = "sort") {
                Row(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 4.dp), horizontalArrangement = Arrangement.End) {
                    SortButton(Sort(by, t), withBest = false) { n ->
                        by = n.by
                        t = n.t
                        model.restart { after -> c.api.feed(Feed.Multi(path), Sort(by, t), after) }
                    }
                }
            }
        }
    }
}

/** A profile: picture, karma, Reddit birthday, description; Overview, Posts, Comments (yours: Saved, Upvoted). */
@Composable
fun UserScreen(nameIn: String) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val o = LocalOverlays.current
    val actions = rememberActions()
    val name = nameIn.removePrefix("/u/").removePrefix("u/")
    val me = c.reddit.username?.equals(name, true) == true
    var what by rememberSaveable { mutableStateOf("overview") }
    var by by rememberSaveable { mutableStateOf("new") }
    var t by rememberSaveable { mutableStateOf("all") }
    val model: ListModel = viewModel(key = "user:$name") { ListModel { after -> c.api.feed(Feed.User(name, what), Sort(by, t), after) } }
    var user by remember { mutableStateOf<User?>(null) }
    var userError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(name) { runCatching { c.api.user(name) }.onSuccess { user = it }.onFailure { userError = humanize(context, it) } }
    val kinds = buildList {
        add("overview" to stringResource(R.string.overview))
        add("submitted" to stringResource(R.string.posts))
        add("comments" to stringResource(R.string.comments))
        if (me) {
            add("saved" to stringResource(R.string.saved_list))
            add("upvoted" to stringResource(R.string.upvoted))
        }
    }
    fun reload() = model.restart { after -> c.api.feed(Feed.User(name, what), Sort(by, t), after) }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar("u/$name") {
            CtrlSquareButton(Icons.Outlined.MoreVert, stringResource(R.string.more), onClick = {
                val a = mutableListOf<SheetAction>()
                if (!me) {
                    a += SheetAction(Icons.Outlined.Mail, context.getString(R.string.send_message)) { if (!actions.needAccount()) nav.navigate(MessageRoute(name)) }
                    a += SheetAction(Icons.Outlined.Block, context.getString(R.string.block_u, name)) { block(context, o, actions, name, null) }
                }
                a += SheetAction(Icons.Outlined.Share, context.getString(R.string.share)) { shareLink(context, o, "https://www.reddit.com/user/$name/") }
                o.sheet("u/$name", a)
            })
        }
        FeedList(model, rememberLazyListState(), ctx = Ctx(onProfile = true)) {
            item(key = "head") {
                val u = user
                if (u != null) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = Gutter), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(u.icon, u.name, 64)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("u/${u.name}", style = MaterialTheme.typography.titleLarge, color = CtrlColors.Text)
                                Text(context.getString(R.string.karma_both, Fmt.compact(context, u.linkKarma), Fmt.compact(context, u.commentKarma)), style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted)
                                if (u.created > 0) Text(context.getString(R.string.on_reddit_since, Fmt.date(u.created)), style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted)
                            }
                        }
                        if (u.description.isNotEmpty()) Text(u.description, style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Text)
                        if (u.suspended) Text(stringResource(R.string.account_suspended), style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted)
                    }
                } else if (userError != null) {
                    Text(userError ?: "", style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, modifier = Modifier.padding(horizontal = Gutter))
                }
            }
            item(key = "bar") {
                Row(Modifier.fillMaxWidth().padding(end = Gutter, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Chips(kinds, what, Modifier.weight(1f)) {
                        what = it
                        reload()
                    }
                    SortButton(Sort(by, t), withBest = false) { n ->
                        by = if (n.by == "rising") "new" else n.by
                        t = n.t
                        reload()
                    }
                }
            }
        }
    }
}
