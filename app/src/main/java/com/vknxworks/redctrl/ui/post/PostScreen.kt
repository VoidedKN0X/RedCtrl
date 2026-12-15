package com.vknxworks.redctrl.ui.post

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vknxworks.redctrl.R
import com.vknxworks.redctrl.container
import com.vknxworks.redctrl.data.reddit.Comment
import com.vknxworks.redctrl.data.reddit.Html
import com.vknxworks.redctrl.data.reddit.More
import com.vknxworks.redctrl.data.reddit.Node
import com.vknxworks.redctrl.data.reddit.Poll
import com.vknxworks.redctrl.data.reddit.Post
import com.vknxworks.redctrl.data.reddit.RedditApi
import com.vknxworks.redctrl.data.reddit.countReplies
import com.vknxworks.redctrl.ui.Actions
import com.vknxworks.redctrl.ui.Fmt
import com.vknxworks.redctrl.ui.LocalOverlays
import com.vknxworks.redctrl.ui.Overlays
import com.vknxworks.redctrl.ui.SheetAction
import com.vknxworks.redctrl.ui.components.CtrlProgressBar
import com.vknxworks.redctrl.ui.components.CtrlSquareButton
import com.vknxworks.redctrl.ui.components.ScreenTopBar
import com.vknxworks.redctrl.ui.copy
import com.vknxworks.redctrl.ui.feed.ByLine
import com.vknxworks.redctrl.ui.feed.Chip
import com.vknxworks.redctrl.ui.feed.Crosspost
import com.vknxworks.redctrl.ui.feed.ErrorView
import com.vknxworks.redctrl.ui.feed.Loading
import com.vknxworks.redctrl.ui.feed.PostActions
import com.vknxworks.redctrl.ui.feed.PostMedia
import com.vknxworks.redctrl.ui.feed.SmallIcon
import com.vknxworks.redctrl.ui.feed.Tags
import com.vknxworks.redctrl.ui.feed.VotePill
import com.vknxworks.redctrl.ui.feed.block
import com.vknxworks.redctrl.ui.feed.postMenu
import com.vknxworks.redctrl.ui.feed.report
import com.vknxworks.redctrl.ui.feed.shareLink
import com.vknxworks.redctrl.ui.feed.sortName
import com.vknxworks.redctrl.ui.humanize
import com.vknxworks.redctrl.ui.media.Covered
import com.vknxworks.redctrl.ui.media.RemoteImage
import com.vknxworks.redctrl.ui.nav.EditRoute
import com.vknxworks.redctrl.ui.nav.LocalNavigator
import com.vknxworks.redctrl.ui.nav.Navigator
import com.vknxworks.redctrl.ui.nav.PostRoute
import com.vknxworks.redctrl.ui.nav.ReplyRoute
import com.vknxworks.redctrl.ui.rememberActions
import com.vknxworks.redctrl.ui.showImages
import com.vknxworks.redctrl.ui.theme.CtrlColors
import com.vknxworks.redctrl.ui.theme.Gutter
import com.vknxworks.redctrl.ui.toast
import kotlinx.coroutines.launch

/** A post and its comment tree: what the post page shows and changes (sort, folds, replies, "load more"). */
class PostModel(private val c: com.vknxworks.redctrl.AppContainer, val id: String, focus: String?, private val context: Int?) : ViewModel() {
    var post by mutableStateOf(c.knownPost(id))
    var nodes by mutableStateOf<List<Node>>(emptyList())
    var loaded by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var error by mutableStateOf<Throwable?>(null)
    var sort by mutableStateOf(c.settings.settings.value.commentSort)
    var focus by mutableStateOf(focus)
    val folded = mutableStateListOf<String>()
    val loadingMore = mutableStateListOf<String>()

    fun load() {
        loading = true
        error = null
        viewModelScope.launch {
            runCatching { c.api.comments(id, sort, focus, if (focus != null) context else null) }
                .onSuccess { (p, n) ->
                    post = p
                    c.remember(p)
                    if (c.settings.settings.value.historyEnabled) c.history.opened(p, System.currentTimeMillis() / 1000)
                    nodes = n
                    folded.clear()
                    folded += collapsedIn(n)
                    loaded = true
                }
                .onFailure { error = it }
            loading = false
        }
    }

    private fun collapsedIn(n: List<Node>): List<String> = n.flatMap {
        when (it) {
            is Node.C -> (if (it.comment.collapsed) listOf(it.comment.name) else emptyList()) + collapsedIn(it.comment.replies)
            is Node.M -> emptyList()
        }
    }

    fun toggleFold(name: String) {
        if (name in folded) folded.remove(name) else folded.add(name)
    }

    fun loadMore(m: More) {
        val p = post ?: return
        loadingMore += m.id
        viewModelScope.launch {
            runCatching { c.api.moreChildren(p.name, m.children, sort) }
                .onSuccess { got -> nodes = replaceMore(nodes, m.id, got) }
                .onFailure { toast(c.context, humanize(c.context, it)) }
            loadingMore -= m.id
        }
    }

    private fun replaceMore(list: List<Node>, moreId: String, with: List<Node>): List<Node> = list.flatMap {
        when (it) {
            is Node.M -> if (it.more.id == moreId) with else listOf(it)
            is Node.C -> listOf(Node.C(it.comment.copy(replies = replaceMore(it.comment.replies, moreId, with))))
        }
    }

    /** Puts your new reply on top under [parent] (the post: at the top of the comments). */
    fun addReply(parent: String, cm: Comment) {
        if (parent == post?.name) {
            nodes = listOf(Node.C(cm)) + nodes
            return
        }
        fun ins(list: List<Node>): List<Node> = list.map {
            if (it is Node.C) {
                if (it.comment.name == parent) Node.C(it.comment.copy(replies = listOf(Node.C(cm)) + it.comment.replies))
                else Node.C(it.comment.copy(replies = ins(it.comment.replies)))
            } else it
        }
        nodes = ins(nodes)
    }

    fun changeComment(name: String, f: (Comment) -> Comment) {
        fun ch(list: List<Node>): List<Node> = list.map {
            if (it is Node.C) {
                if (it.comment.name == name) Node.C(f(it.comment)) else Node.C(it.comment.copy(replies = ch(it.comment.replies)))
            } else it
        }
        nodes = ch(nodes)
    }
}

/** One line of the visible comment list. */
private sealed interface Line {
    val key: String
    data class C(val c: Comment, val depth: Int) : Line { override val key get() = c.name.ifEmpty { "c" + c.hashCode() } }
    data class M(val m: More, val depth: Int) : Line { override val key get() = "more:" + m.id + m.parent }
}

private fun flatten(nodes: List<Node>, depth: Int, folded: List<String>, out: MutableList<Line>) {
    for (n in nodes) when (n) {
        is Node.C -> {
            out += Line.C(n.comment, depth)
            if (n.comment.name !in folded) flatten(n.comment.replies, depth + 1, folded, out)
        }
        is Node.M -> out += Line.M(n.more, depth)
    }
}

private val RAILS = listOf(Color(0xFFF06CD8), Color(0xFF8B9CF7), Color(0xFF4FD1C5), Color(0xFFF6AD55), Color(0xFF68D391), Color(0xFFFC8181))

/** The post page: the whole post, then its comments (RedCtrl for Linux's post.rs and comments.rs). */
@Composable
fun PostScreen(r: PostRoute) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val o = LocalOverlays.current
    val actions = rememberActions()
    val m: PostModel = viewModel(key = "post:${r.id}:${r.comment}") { PostModel(c, r.id, r.comment, r.context.takeIf { it >= 0 }) }
    val s by c.settings.settings.collectAsStateWithLifecycle()
    LaunchedEffect(m) { if (!m.loaded && !m.loading) m.load() }
    val p = m.post
    val state = rememberLazyListState()
    fun reply(parent: String) {
        if (actions.needAccount()) return
        val key = java.util.UUID.randomUUID().toString()
        c.pending[key] = { res -> (res as? Comment)?.let { m.addReply(parent, it) } }
        nav.navigate(ReplyRoute(parent, key))
    }
    Column(Modifier.fillMaxSize()) {
        ScreenTopBar(p?.let { "r/${it.subreddit}" } ?: "") {
            CtrlSquareButton(Icons.AutoMirrored.Outlined.Sort, stringResource(R.string.sort_comments), onClick = {
                o.choose(context.getString(R.string.sort_comments_by), RedditApi.COMMENT_SORTS.map { it to sortName(context, it) }, m.sort) {
                    m.sort = it
                    m.load()
                }
            })
            if (p != null) CtrlSquareButton(Icons.Outlined.MoreVert, stringResource(R.string.more), onClick = { postMenu(context, o, actions, nav, p) { nav.back() } })
        }
        val lines = mutableListOf<Line>().also { flatten(m.nodes, 0, m.folded, it) }
        LazyColumn(Modifier.fillMaxSize().navigationBarsPadding(), state = state, contentPadding = PaddingValues(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            item(key = "post") {
                if (p != null) FullPost(p, s, actions) { reply(p.name) } else if (m.error == null) Loading()
            }
            item(key = "head") {
                Row(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(p?.let { Fmt.comments(context, it.numComments) } ?: stringResource(R.string.comments), style = MaterialTheme.typography.titleMedium, color = CtrlColors.Text, modifier = Modifier.weight(1f))
                    Text(sortName(context, m.sort), style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted)
                }
                if (m.focus != null) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = Gutter).clip(RoundedCornerShape(14.dp)).background(CtrlColors.Raised).padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.viewing_one_thread), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Text, modifier = Modifier.weight(1f))
                        TextButton(onClick = { m.focus = null; m.load() }) { Text(stringResource(R.string.view_all_comments), color = CtrlColors.AccentText) }
                    }
                }
            }
            items(lines, key = { it.key }) { line ->
                when (line) {
                    is Line.C -> CommentRow(line.c, line.depth, m, p, actions, o, nav, ::reply)
                    is Line.M -> MoreRow(line.m, line.depth, m, nav)
                }
            }
            item(key = "status") {
                val e = m.error
                when {
                    e != null -> ErrorView(humanize(context, e)) { m.load() }
                    m.loading && p != null -> Loading()
                    m.loaded && m.nodes.isEmpty() -> Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.ChatBubbleOutline, null, Modifier.size(28.dp), tint = CtrlColors.Muted)
                        Text(stringResource(R.string.no_comments_yet), style = MaterialTheme.typography.titleMedium, color = CtrlColors.Text, modifier = Modifier.padding(top = 8.dp))
                        Text(stringResource(if (p?.locked == true) R.string.comments_locked else R.string.be_first), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun FullPost(p: Post, s: com.vknxworks.redctrl.data.settings.AppSettings, actions: Actions, onReply: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ByLine(p, com.vknxworks.redctrl.ui.feed.Ctx())
        if (p.authorFlair.isNotEmpty()) Chip(p.authorFlair, CtrlColors.Text)
        androidx.compose.foundation.text.selection.SelectionContainer {
            Text(p.title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), color = CtrlColors.Text)
        }
        Tags(p)
        if (p.removed) Text(stringResource(R.string.post_removed), style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted)
        val x = p.crosspost
        if (x != null) Crosspost(x, s, "post") else PostMedia(p, s, "post")
        val caps = p.gallery.mapIndexedNotNull { i, g -> g.caption.takeIf { it.isNotEmpty() }?.let { "${i + 1}. $it" } }
        if (caps.isNotEmpty()) Text(caps.joinToString("\n"), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
        if (p.selftextHtml.isNotBlank() || p.selftext.isNotBlank()) {
            Covered(if (p.spoiler && s.blurSpoilers) stringResource(R.string.spoiler) else null) {
                Markdown(Html.blocks(p.selftextHtml, p.selftext), Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge)
            }
        }
        p.poll?.let { PollView(it) }
        PostActions(p, actions, null)
        if (!p.locked && !p.archived) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(CtrlColors.Raised).clickable(onClick = onReply).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.ChatBubbleOutline, null, Modifier.size(18.dp), tint = CtrlColors.Muted)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.add_comment), style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted)
            }
        } else {
            Text(stringResource(if (p.archived) R.string.post_archived else R.string.comments_locked), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
        }
    }
}

/** A poll's options with results when Reddit gives them. */
@Composable
private fun PollView(poll: Poll) {
    val context = LocalContext.current
    val open = poll.endsAt > System.currentTimeMillis() / 1000
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CtrlColors.Raised).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        poll.options.forEach { o ->
            val mine = poll.voted == o.id
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(o.text, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (mine) FontWeight.Bold else FontWeight.Normal), color = CtrlColors.Text, modifier = Modifier.weight(1f))
                    o.votes?.let { v -> Text("${if (poll.total > 0) v * 100 / poll.total else 0}%", style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted) }
                }
                o.votes?.let { v -> CtrlProgressBar(if (poll.total > 0) v.toFloat() / poll.total else 0f, color = if (mine) CtrlColors.Accent else CtrlColors.ProgressFill) }
            }
        }
        val votes = context.getString(if (poll.total == 1L) R.string.n_vote else R.string.n_votes, poll.total.toString())
        Text(if (open) context.getString(R.string.poll_ends, votes, Fmt.date(poll.endsAt)) else context.getString(R.string.poll_closed, votes), style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted)
        if (open && poll.options.all { it.votes == null }) Text(stringResource(R.string.poll_results_note), style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted)
    }
}

/** The coloured thread rails left of a reply. */
@Composable
private fun Rails(depth: Int) {
    Row(Modifier.fillMaxHeight()) {
        for (d in 0 until depth.coerceAtMost(8)) {
            Spacer(Modifier.width(if (d == 0) 0.dp else 10.dp))
            Box(Modifier.width(2.dp).fillMaxHeight().background(RAILS[d % RAILS.size].copy(alpha = 0.55f)))
        }
        if (depth > 0) Spacer(Modifier.width(10.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CommentRow(cm: Comment, depth: Int, m: PostModel, p: Post?, actions: Actions, o: Overlays, nav: Navigator, reply: (String) -> Unit) {
    val context = LocalContext.current
    val c = context.container
    val folded = cm.name in m.folded
    val gone = c.gone[cm.name] == true
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(start = Gutter, end = Gutter - 6.dp)) {
        Rails(depth)
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            FlowRow(
                Modifier.fillMaxWidth().clickable { m.toggleFold(cm.name) }.padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                val op = cm.isOp || (p != null && p.author.isNotEmpty() && cm.author == p.author)
                Text(
                    if (cm.deleted) "[deleted]" else "u/${cm.author}",
                    style = MaterialTheme.typography.labelLarge,
                    color = when {
                        cm.distinguished == "moderator" -> Color(0xFF68D391)
                        op -> CtrlColors.AccentText
                        else -> CtrlColors.Text
                    },
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (cm.isOp) Chip("OP", CtrlColors.AccentText)
                if (cm.distinguished == "moderator") Chip("MOD", Color(0xFF68D391))
                if (cm.authorFlair.isNotEmpty()) Chip(cm.authorFlair)
                if (cm.stickied) Icon(Icons.Outlined.PushPin, stringResource(R.string.pinned), Modifier.size(14.dp), tint = CtrlColors.AccentText)
                var meta = Fmt.shortAgo(context, cm.created)
                if (cm.edited) meta += " · " + stringResource(R.string.edited)
                Text("· $meta", style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted)
                if (folded) {
                    val n = countReplies(cm.replies)
                    Text(if (n > 0) context.getString(if (n == 1L) R.string.plus_reply else R.string.plus_replies, n.toString()) else stringResource(R.string.folded), style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted)
                }
            }
            if (!folded) {
                Column(Modifier.then(if (gone) Modifier.padding(0.dp) else Modifier), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.then(if (gone) Modifier.background(Color.Transparent) else Modifier)) {
                        Markdown(Html.blocks(cm.bodyHtml, cm.body), Modifier.fillMaxWidth().then(if (gone) Modifier.padding(0.dp) else Modifier))
                    }
                    if (cm.images.isNotEmpty() && !cm.bodyHtml.contains("preview.redd.it")) {
                        cm.images.forEachIndexed { i, im ->
                            Box(Modifier.heightIn(max = 160.dp).width(220.dp).clip(RoundedCornerShape(12.dp)).clickable { showImages(context, nav, cm.images, i) }) {
                                RemoteImage(im.forWidth(480), Modifier.height(160.dp).width(220.dp))
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VotePill(cm.name, cm.likes, cm.score, cm.scoreHidden, cm.locked || gone, actions)
                        val canReply = !cm.locked && p?.locked != true && !cm.deleted && !gone
                        TextButton(onClick = { reply(cm.name) }, enabled = canReply) {
                            Icon(Icons.AutoMirrored.Outlined.Reply, null, Modifier.size(18.dp), tint = if (canReply) CtrlColors.Text else CtrlColors.Inactive)
                            if (depth < 3) {
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.reply), color = if (canReply) CtrlColors.Text else CtrlColors.Inactive)
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        SmallIcon(Icons.Outlined.MoreVert, stringResource(R.string.more)) { commentMenu(context, o, actions, nav, cm, m) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreRow(more: More, depth: Int, m: PostModel, nav: Navigator) {
    val context = LocalContext.current
    val busy = more.id in m.loadingMore
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(start = Gutter, end = Gutter)) {
        Rails(depth)
        TextButton(enabled = !busy, onClick = {
            if (more.continueThread) nav.navigate(PostRoute(m.id, more.parent.removePrefix("t1_")))
            else m.loadMore(more)
        }) {
            val n = maxOf(more.count, more.children.size.toLong())
            Text(
                when {
                    busy -> context.getString(R.string.loading)
                    more.continueThread -> context.getString(R.string.continue_thread)
                    else -> context.getString(if (n == 1L) R.string.load_more_reply else R.string.load_more_replies, n.toString())
                },
                color = CtrlColors.AccentText,
            )
        }
    }
}

/** A comment's menu: fold, save, share, copy text; edit and delete yours; report and block others. */
private fun commentMenu(context: android.content.Context, o: Overlays, actions: Actions, nav: Navigator, cm: Comment, m: PostModel) {
    val c = context.container
    val mine = c.reddit.username?.equals(cm.author, ignoreCase = true) == true
    val link = "https://www.reddit.com${cm.permalink}"
    val a = mutableListOf<SheetAction>()
    a += SheetAction(Icons.Outlined.KeyboardArrowUp, context.getString(R.string.fold)) { m.toggleFold(cm.name) }
    val saved = c.saved[cm.name] ?: cm.saved
    a += SheetAction(Icons.Outlined.Bookmark, context.getString(if (saved) R.string.unsave else R.string.save)) {
        if (!actions.needAccount()) {
            c.saved[cm.name] = !saved
            actions.act(if (saved) R.string.removed_from_saved else R.string.saved, { c.api.save(cm.name, !saved) }, failed = { c.saved[cm.name] = saved })
        }
    }
    a += SheetAction(Icons.Outlined.Share, context.getString(R.string.share)) { shareLink(context, o, link) }
    a += SheetAction(Icons.Outlined.ContentCopy, context.getString(R.string.copy_text)) { copy(context, cm.body) }
    if (mine) {
        a += SheetAction(Icons.Outlined.Edit, context.getString(R.string.edit)) {
            val key = java.util.UUID.randomUUID().toString()
            c.pending[key] = { res ->
                @Suppress("UNCHECKED_CAST")
                (res as? Pair<String, String>)?.let { (md, html) -> m.changeComment(cm.name) { it.copy(body = md, bodyHtml = html) } }
            }
            nav.navigate(EditRoute(cm.name, cm.body, key))
        }
        a += SheetAction(Icons.Outlined.Delete, context.getString(R.string.delete)) {
            o.confirm(context.getString(R.string.delete_comment_q), null, context.getString(R.string.delete)) {
                actions.act(R.string.deleted, { c.api.delete(cm.name) }, then = { c.gone[cm.name] = true; m.changeComment(cm.name) { it.copy(author = "[deleted]", body = "[deleted]", bodyHtml = "") } })
            }
        }
    } else if (!cm.deleted) {
        a += SheetAction(Icons.Outlined.Flag, context.getString(R.string.report)) { report(context, o, actions, cm.name, cm.subreddit.ifEmpty { m.post?.subreddit ?: "" }) }
        a += SheetAction(Icons.Outlined.Block, context.getString(R.string.block_u, cm.author)) { block(context, o, actions, cm.author, null) }
    }
    o.sheet("u/${cm.author}", a)
}
