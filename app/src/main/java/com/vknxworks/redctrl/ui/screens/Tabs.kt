package com.vknxworks.redctrl.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.automirrored.outlined.Launch
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vknxworks.redctrl.R
import com.vknxworks.redctrl.container
import com.vknxworks.redctrl.data.reddit.Feed
import com.vknxworks.redctrl.data.reddit.Html
import com.vknxworks.redctrl.data.reddit.Message
import com.vknxworks.redctrl.data.reddit.Multi
import com.vknxworks.redctrl.data.reddit.RedditApi
import com.vknxworks.redctrl.data.reddit.Sort
import com.vknxworks.redctrl.data.reddit.Subreddit
import com.vknxworks.redctrl.data.reddit.Thing
import com.vknxworks.redctrl.ui.Fmt
import com.vknxworks.redctrl.ui.LocalOverlays
import com.vknxworks.redctrl.ui.SheetAction
import com.vknxworks.redctrl.ui.components.CtrlSquareButton
import com.vknxworks.redctrl.ui.components.CtrlTextField
import com.vknxworks.redctrl.ui.components.Group
import com.vknxworks.redctrl.ui.components.GroupRow
import com.vknxworks.redctrl.ui.components.LocalBottomClearance
import com.vknxworks.redctrl.ui.components.MessageView
import com.vknxworks.redctrl.ui.components.PillButton
import com.vknxworks.redctrl.ui.components.TabTitle
import com.vknxworks.redctrl.ui.feed.Avatar
import com.vknxworks.redctrl.ui.feed.Chips
import com.vknxworks.redctrl.ui.feed.ErrorView
import com.vknxworks.redctrl.ui.feed.FeedList
import com.vknxworks.redctrl.ui.feed.ListModel
import com.vknxworks.redctrl.ui.feed.Loading
import com.vknxworks.redctrl.ui.feed.Pill
import com.vknxworks.redctrl.ui.feed.SortButton
import com.vknxworks.redctrl.ui.feed.block
import com.vknxworks.redctrl.ui.humanize
import com.vknxworks.redctrl.ui.nav.HistoryRoute
import com.vknxworks.redctrl.ui.nav.ListRoute
import com.vknxworks.redctrl.ui.nav.LocalNavigator
import com.vknxworks.redctrl.ui.nav.MessageRoute
import com.vknxworks.redctrl.ui.nav.MultiRoute
import com.vknxworks.redctrl.ui.nav.ReplyRoute
import com.vknxworks.redctrl.ui.nav.SearchRoute
import com.vknxworks.redctrl.ui.nav.SignInRoute
import com.vknxworks.redctrl.ui.nav.SubmitRoute
import com.vknxworks.redctrl.ui.nav.SubredditRoute
import com.vknxworks.redctrl.ui.nav.UserRoute
import com.vknxworks.redctrl.ui.openLink
import com.vknxworks.redctrl.ui.post.Markdown
import com.vknxworks.redctrl.ui.rememberActions
import com.vknxworks.redctrl.ui.theme.CtrlColors
import com.vknxworks.redctrl.ui.theme.CtrlShapes
import com.vknxworks.redctrl.ui.theme.Gutter
import com.vknxworks.redctrl.ui.theme.glass
import kotlinx.coroutines.launch

/** The top of each tab: the wordmark (five taps: the easter egg), create, search and your picture, then the title. */
@Composable
fun TabTop(title: String) {
    val nav = LocalNavigator.current
    val actions = rememberActions()
    TabTitle(title, Modifier.statusBarsPadding()) {
        // Posting needs an account: without one, offer to sign in instead of an editor that can't post.
        CtrlSquareButton(Icons.Outlined.Add, stringResource(R.string.create_post), onClick = { if (!actions.needAccount()) nav.navigate(SubmitRoute()) })
        CtrlSquareButton(Icons.Outlined.Search, stringResource(R.string.search), onClick = { nav.navigate(SearchRoute()) })
    }
}

private fun feedOf(key: String): Feed = when (key) {
    "popular" -> Feed.Popular
    "all" -> Feed.All
    else -> Feed.Home
}

/** Home: your subscriptions (Reddit's front page without an account), Popular and All, with sort. */
@Composable
fun HomeScreen() {
    val context = LocalContext.current
    val c = context.container
    val start = remember { c.settings.settings.value }
    var feed by rememberSaveable { mutableStateOf(start.startFeed) }
    var by by rememberSaveable { mutableStateOf(start.sort) }
    var t by rememberSaveable { mutableStateOf(start.sortTime) }
    val sort = Sort(by, t)
    val model: ListModel = viewModel(key = "home") { ListModel { after -> c.api.feed(feedOf(feed), Sort(by, t), after) } }
    val state = rememberLazyListState()
    val account by c.reddit.accountFlow.collectAsStateWithLifecycle()
    val s by c.settings.settings.collectAsStateWithLifecycle()
    // Reload when you sign in or out, and when the filters or NSFW change.
    var lastKey by rememberSaveable { mutableStateOf("") }
    val key = "${account?.username}|${s.showNsfw}|${s.layout}|${s.filteredSubs}|${s.filteredWords}|${s.clientId}|${s.testApi}"
    LaunchedEffect(key) {
        if (lastKey.isNotEmpty() && lastKey != key) model.restart { after -> c.api.feed(feedOf(feed), Sort(by, t), after) }
        lastKey = key
    }
    fun reload() = model.restart { after -> c.api.feed(feedOf(feed), Sort(by, t), after) }
    FeedList(
        model, state,
        bottom = LocalBottomClearance.current + 24.dp,
        emptyBody = if (account == null) stringResource(R.string.home_empty_signed_out) else null,
    ) {
        item(key = "top") { TabTop(stringResource(R.string.tab_home)) }
        item(key = "bar") {
            Row(Modifier.fillMaxWidth().padding(end = Gutter), verticalAlignment = Alignment.CenterVertically) {
                Chips(listOf("home" to stringResource(R.string.tab_home), "popular" to stringResource(R.string.popular), "all" to stringResource(R.string.all)), feed, Modifier.weight(1f)) {
                    feed = it
                    reload()
                }
                Spacer(Modifier.width(8.dp))
                SortButton(sort, withBest = true) { n ->
                    by = n.by
                    t = n.t
                    c.appScope.launch { c.settings.update { it.copy(sort = n.by, sortTime = n.t) } }
                    reload()
                }
            }
        }
    }
}

/** Communities: Popular and All, your custom feeds and communities (Reddit's popular ones without an account). */
@Composable
fun CommunitiesScreen() {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val o = LocalOverlays.current
    val actions = rememberActions()
    val account by c.reddit.accountFlow.collectAsStateWithLifecycle()
    val s by c.settings.settings.collectAsStateWithLifecycle()
    val changed by c.communitiesChanged.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf("") }
    var subs by remember { mutableStateOf<List<Subreddit>?>(null) }
    var multis by remember { mutableStateOf<List<Multi>>(emptyList()) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    var tries by remember { mutableStateOf(0) }
    val signed = account != null
    LaunchedEffect(signed, changed, tries, s.clientId, s.testApi) {
        error = null
        runCatching {
            if (signed) {
                val l = c.api.subscriptions()
                val m = runCatching { c.api.multis() }.getOrDefault(emptyList())
                c.mySubs.value = l
                c.myMultis.value = m
                l to m
            } else {
                c.api.popularSubs() to emptyList()
            }
        }.onSuccess { (l, m) -> subs = l; multis = m }.onFailure { error = it }
    }
    val q = filter.trim().lowercase()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalBottomClearance.current + 24.dp)) {
        item { TabTop(stringResource(R.string.tab_communities)) }
        item {
            CtrlTextField(
                filter, { filter = it }, singleLine = true,
                placeholder = { Text(stringResource(R.string.filter_communities)) },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 4.dp),
            )
        }
        item {
            Group(stringResource(R.string.feeds)) {
                GroupRow(stringResource(R.string.popular), icon = Icons.Outlined.Star, showChevron = true, onClick = { nav.navigate(SubredditRoute("popular")) })
                GroupRow(stringResource(R.string.all), icon = Icons.Outlined.Apps, showChevron = true, onClick = { nav.navigate(SubredditRoute("all")) })
                if (signed) {
                    GroupRow(stringResource(R.string.saved_list), icon = Icons.Outlined.Bookmark, showChevron = true, onClick = { nav.navigate(ListRoute("saved")) })
                    GroupRow(stringResource(R.string.history), icon = Icons.Outlined.History, showChevron = true, onClick = { nav.navigate(HistoryRoute) })
                }
            }
        }
        if (signed) {
            item {
                Group(stringResource(R.string.custom_feeds)) {
                    multis.filter { q.isEmpty() || it.displayName.lowercase().contains(q) }.forEach { m ->
                        GroupRow(
                            m.displayName,
                            plural(context, m.subreddits.size),
                            icon = Icons.AutoMirrored.Outlined.List,
                            onClick = { nav.navigate(MultiRoute(m.path, m.displayName)) },
                            trailing = {
                                CtrlSquareButton(Icons.Outlined.Delete, stringResource(R.string.delete), onClick = {
                                    o.confirm(context.getString(R.string.delete_q, m.displayName), context.getString(R.string.multi_delete_body), context.getString(R.string.delete)) {
                                        actions.act(R.string.deleted, { c.api.deleteMulti(m.path) }, then = { c.communitiesChanged.value++ })
                                    }
                                }, size = 36.dp, tint = CtrlColors.Muted)
                            },
                        )
                    }
                    GroupRow(stringResource(R.string.new_custom_feed), icon = Icons.Outlined.Add, onClick = { newMulti(context, o, actions, null) })
                }
            }
        }
        item {
            val e = error
            val list = subs
            when {
                e != null -> ErrorView(humanize(context, e)) { tries++ }
                list == null -> Loading()
                else -> Group(
                    stringResource(if (signed) R.string.your_communities else R.string.popular_communities),
                    footer = if (!signed) stringResource(R.string.communities_sign_in_note) else null,
                ) {
                    val shown = list.filter { (q.isEmpty() || it.name.lowercase().contains(q)) && (!it.nsfw || s.showNsfw) }
                    if (shown.isEmpty()) GroupRow(stringResource(if (q.isEmpty()) R.string.no_communities_yet else R.string.no_match))
                    shown.forEach { sub ->
                        GroupRow(
                            "r/${sub.name}",
                            Fmt.members(context, sub.subscribers),
                            onClick = { nav.navigate(SubredditRoute(sub.name)) },
                            trailing = { Avatar(sub.icon, sub.name, 36) },
                        )
                    }
                }
            }
        }
    }
}

private fun plural(context: android.content.Context, n: Int) =
    context.getString(if (n == 1) R.string.n_community else R.string.n_communities, n.toString())

/** Asks for a name and makes a private custom feed (with [first] in it). */
fun newMulti(context: android.content.Context, o: com.vknxworks.redctrl.ui.Overlays, actions: com.vknxworks.redctrl.ui.Actions, first: String?) {
    val c = context.container
    o.prompt(context.getString(R.string.new_custom_feed), context.getString(R.string.new_custom_feed_body), context.getString(R.string.name), context.getString(R.string.create)) { name ->
        actions.act(R.string.created, { c.api.createMulti(name, listOfNotNull(first)) }, then = { c.communitiesChanged.value++ })
    }
}

/** Adds a community to one of your custom feeds (or a new one). */
fun addToMulti(context: android.content.Context, o: com.vknxworks.redctrl.ui.Overlays, actions: com.vknxworks.redctrl.ui.Actions, sub: String) {
    if (actions.needAccount()) return
    val c = context.container
    val opts = c.myMultis.value.map { it.path to it.displayName } + ("" to context.getString(R.string.new_custom_feed))
    o.choose(context.getString(R.string.add_to_custom_feed), opts, null) { path ->
        if (path.isEmpty()) newMulti(context, o, actions, sub)
        else actions.act(R.string.added, { c.api.multiAdd(path, sub, true) }, then = { c.communitiesChanged.value++ })
    }
}

private val INBOX_LABELS = mapOf(
    "inbox" to R.string.all, "unread" to R.string.unread, "messages" to R.string.messages, "comments" to R.string.comment_replies,
    "selfreply" to R.string.post_replies, "mentions" to R.string.mentions, "sent" to R.string.sent,
)

/** Inbox: all, unread, messages, replies, mentions and sent; reply, mark read, context, new message, mark all read. */
@Composable
fun InboxScreen(filter: String? = null) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val actions = rememberActions()
    val account by c.reddit.accountFlow.collectAsStateWithLifecycle()
    if (account == null) {
        Column(Modifier.fillMaxSize()) {
            TabTop(stringResource(R.string.tab_inbox))
            MessageView(Icons.Outlined.Inbox, stringResource(R.string.your_inbox), stringResource(R.string.inbox_sign_in), actionLabel = stringResource(R.string.sign_in), onAction = { nav.navigate(SignInRoute) })
        }
        return
    }
    var which by rememberSaveable { mutableStateOf(filter?.takeIf { it in RedditApi.INBOX } ?: "inbox") }
    val model: ListModel = viewModel(key = "inbox:${account?.username}") { ListModel { after -> c.api.inbox(which, after) } }
    val state = rememberLazyListState()
    LaunchedEffect(filter) {
        if (filter != null && filter in RedditApi.INBOX && filter != which) {
            which = filter
            model.restart { after -> c.api.inbox(which, after) }
        }
    }
    LaunchedEffect(model) { model.start() }
    val nearEnd by remember(state) { androidx.compose.runtime.derivedStateOf { (state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= state.layoutInfo.totalItemsCount - 4 } }
    LaunchedEffect(nearEnd) { if (nearEnd && model.items.isNotEmpty()) model.more() }
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(model.refreshing, onRefresh = { model.reload(pull = true); c.refreshUnread(true) }) {
        LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = PaddingValues(bottom = LocalBottomClearance.current + 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { TabTop(stringResource(R.string.tab_inbox)) }
            item {
                Chips(RedditApi.INBOX.map { it to stringResource(INBOX_LABELS.getValue(it)) }, which) {
                    which = it
                    model.restart { after -> c.api.inbox(which, after) }
                }
            }
            item {
                Row(Modifier.padding(horizontal = Gutter), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill(stringResource(R.string.new_message), Icons.Outlined.Edit) { nav.navigate(MessageRoute()) }
                    Pill(stringResource(R.string.mark_all_read), Icons.Outlined.DoneAll) {
                        actions.act(R.string.all_read, { c.api.markAllRead() }, then = {
                            c.unread.value = 0
                            model.restart { after -> c.api.inbox(which, after) }
                        })
                    }
                }
            }
            val msgs = model.items.mapNotNull {
                when (it) {
                    is Thing.Msg -> it.message
                    is Thing.C -> Message.fromComment(it.comment)
                    else -> null
                }
            }
            items(msgs, key = { it.name.ifEmpty { it.id } }) { m -> InboxItem(m, which == "sent") }
            item {
                val e = model.error
                when {
                    e != null -> ErrorView(humanize(context, e)) { model.more() }
                    model.loading && !model.refreshing -> Loading()
                    model.done && msgs.isEmpty() -> Box(Modifier.padding(top = 40.dp)) { MessageView(Icons.Outlined.Inbox, stringResource(R.string.nothing_here)) }
                }
            }
        }
    }
}

@Composable
private fun InboxItem(m: Message, sent: Boolean) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val o = LocalOverlays.current
    val actions = rememberActions()
    var unread by rememberSaveable(m.name) { mutableStateOf(m.unread) }
    val myReplies = c.sentReplies[m.name].orEmpty()
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Gutter - 8.dp).glass(CtrlShapes.Card)
            .then(if (unread) Modifier.background(CtrlColors.AccentText.copy(alpha = 0.06f)) else Modifier).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val icon = when (m.kind) {
                "username_mention" -> Icons.Outlined.AlternateEmail
                "post_reply", "comment_reply" -> Icons.Outlined.ChatBubbleOutline
                else -> Icons.Outlined.Mail
            }
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(com.vknxworks.redctrl.ui.theme.PulseColors.Tile), contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(18.dp), tint = CtrlColors.Text)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(if (sent) context.getString(R.string.to_u, m.dest) else "u/${m.author}", style = MaterialTheme.typography.titleSmall, color = CtrlColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val what = when (m.kind) {
                    "username_mention" -> context.getString(R.string.mentioned_you_in, m.subreddit)
                    "post_reply" -> context.getString(R.string.replied_to_post_in, m.subreddit)
                    "comment_reply" -> context.getString(R.string.replied_to_comment_in, m.subreddit)
                    else -> m.subject
                }
                Text("$what · ${Fmt.shortAgo(context, m.created)}", style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted)
            }
        }
        if (m.linkTitle.isNotEmpty()) Text(m.linkTitle, style = MaterialTheme.typography.titleSmall, color = CtrlColors.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Markdown(Html.blocks(m.bodyHtml, m.body))
        m.replies.forEach { r ->
            Column(Modifier.padding(start = 12.dp)) {
                Text("u/${r.author} · ${Fmt.shortAgo(context, r.created)}", style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted)
                Markdown(Html.blocks(r.bodyHtml, r.body))
            }
        }
        myReplies.forEach { Text("${stringResource(R.string.you)}: $it", style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted, modifier = Modifier.padding(start = 12.dp)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!sent) {
                TextButton(onClick = {
                    val key = java.util.UUID.randomUUID().toString()
                    c.pending[key] = { r -> (r as? com.vknxworks.redctrl.data.reddit.Comment)?.let { c.sentReplies[m.name] = c.sentReplies[m.name].orEmpty() + it.body } }
                    nav.navigate(ReplyRoute(m.name, key))
                }) {
                    Icon(Icons.AutoMirrored.Outlined.Reply, null, Modifier.size(18.dp), tint = CtrlColors.Text)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.reply), color = CtrlColors.Text)
                }
            }
            if (m.wasComment && m.context.isNotEmpty()) {
                TextButton(onClick = { openLink(context, nav, "https://www.reddit.com${m.context}") }) {
                    Icon(Icons.AutoMirrored.Outlined.Launch, null, Modifier.size(18.dp), tint = CtrlColors.Text)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.context), color = CtrlColors.Text)
                }
            }
            Spacer(Modifier.weight(1f))
            if (!sent) {
                com.vknxworks.redctrl.ui.feed.SmallIcon(
                    if (unread) Icons.Outlined.MarkEmailRead else Icons.Outlined.MarkEmailUnread,
                    stringResource(if (unread) R.string.mark_read else R.string.mark_unread),
                ) {
                    val now = !unread
                    unread = now
                    if (!now) com.vknxworks.redctrl.notify.InboxChecks.withdraw(context, m.name)
                    actions.act(null, { c.api.markRead(listOf(m.name), !now) }, then = { c.refreshUnread(true) }, failed = { unread = !now })
                }
                if (m.author.isNotEmpty() && m.author != "[deleted]") {
                    com.vknxworks.redctrl.ui.feed.SmallIcon(Icons.Outlined.MoreVert, stringResource(R.string.more)) {
                        o.sheet(
                            "u/${m.author}",
                            listOf(
                                SheetAction(Icons.Outlined.Person, context.getString(R.string.go_to_u, m.author)) { nav.navigate(UserRoute(m.author)) },
                                SheetAction(Icons.Outlined.Block, context.getString(R.string.block_u, m.author)) { block(context, o, actions, m.author, null) },
                            ),
                        )
                    }
                }
            }
        }
    }
}
