package com.vknxworks.redctrl.ui.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.vknxworks.redctrl.R
import com.vknxworks.redctrl.container
import com.vknxworks.redctrl.data.reddit.Listing
import com.vknxworks.redctrl.data.reddit.Thing
import com.vknxworks.redctrl.ui.components.MessageView
import com.vknxworks.redctrl.ui.humanize
import com.vknxworks.redctrl.ui.theme.CtrlColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/** A paged Reddit listing ("after" cursors), endless: the next page loads while you near the end. */
class ListModel(private var load: suspend (String?) -> Listing) : ViewModel() {
    val items = mutableStateListOf<Thing>()
    private val seen = HashSet<String>()
    var after: String? = null
        private set
    var done by mutableStateOf(false)
        private set
    var loading by mutableStateOf(false)
        private set
    var refreshing by mutableStateOf(false)
        private set
    var error by mutableStateOf<Throwable?>(null)
        private set
    var started = false
        private set
    private var job: Job? = null

    private fun key(t: Thing): String = when (t) {
        is Thing.P -> t.post.name
        is Thing.C -> t.comment.name
        is Thing.S -> "sub:" + t.sub.name
        is Thing.U -> "user:" + t.user.name
        is Thing.Msg -> t.message.name
    }

    /** Starts over (with a new source when given). */
    fun reload(newLoad: (suspend (String?) -> Listing)? = null, pull: Boolean = false) {
        newLoad?.let { load = it }
        job?.cancel()
        started = true
        refreshing = pull
        after = null
        done = false
        error = null
        if (!pull) {
            items.clear()
            seen.clear()
        }
        loading = false
        more(fresh = true)
    }

    /** Starts over with a new source. */
    fun restart(newLoad: suspend (String?) -> Listing) = reload(newLoad)

    fun start() {
        if (!started) reload()
    }

    fun more(fresh: Boolean = false) {
        if (loading || (done && !fresh)) return
        loading = true
        error = null
        val cursor = after
        job = viewModelScope.launch {
            val r = runCatching { load(cursor) }
            loading = false
            r.onSuccess { l ->
                if (fresh) {
                    items.clear()
                    seen.clear()
                }
                for (t in l.items) if (seen.add(key(t))) items += t
                after = l.after
                done = l.after == null
            }.onFailure { error = it }
            refreshing = false
        }
    }
}

/**
 * The list every feed uses: posts as cards (only those [keep] lets through), comments, communities and people;
 * a spinner, an error with Retry or an empty note at the end; pull down to load again.
 */
@Composable
fun FeedList(
    model: ListModel,
    state: LazyListState,
    ctx: Ctx = Ctx(),
    bottom: androidx.compose.ui.unit.Dp = 24.dp,
    emptyTitle: String = stringResource(R.string.nothing_here),
    emptyBody: String? = null,
    emptyIcon: ImageVector = Icons.Outlined.Inbox,
    modifier: Modifier = Modifier,
    header: LazyListScope.() -> Unit = {},
) {
    val context = LocalContext.current
    val c = context.container
    val s by c.settings.settings.collectAsStateWithLifecycle()
    LaunchedEffect(model) { model.start() }
    val nearEnd by remember(state) {
        derivedStateOf {
            val info = state.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && last >= info.totalItemsCount - 6
        }
    }
    LaunchedEffect(state, model) {
        snapshotFlow { nearEnd }.distinctUntilChanged().filter { it }.collect { model.more() }
    }
    PullToRefreshBox(isRefreshing = model.refreshing, onRefresh = { model.reload(pull = true) }, modifier = modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = state,
            contentPadding = PaddingValues(bottom = bottom + androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            header()
            val shown = model.items.filter { t ->
                when (t) {
                    is Thing.P -> c.gone[t.post.name] != true && keep(t.post, s, ctx)
                    is Thing.S -> !t.sub.nsfw || s.showNsfw
                    is Thing.C -> c.gone[t.comment.name] != true
                    else -> true
                }
            }
            items(shown, key = { t ->
                when (t) {
                    is Thing.P -> t.post.name
                    is Thing.C -> t.comment.name
                    is Thing.S -> "sub:" + t.sub.name
                    is Thing.U -> "user:" + t.user.name
                    is Thing.Msg -> t.message.name
                }
            }) { t ->
                when (t) {
                    is Thing.P -> PostCard(t.post, ctx, s)
                    is Thing.C -> CommentCard(t.comment)
                    is Thing.S -> SubredditRow(t.sub)
                    is Thing.U -> UserRow(t.user)
                    is Thing.Msg -> {}
                }
            }
            item(key = "footer") {
                val e = model.error
                when {
                    e != null -> ErrorView(humanize(context, e)) { model.more() }
                    model.loading && !model.refreshing -> Loading()
                    model.done && shown.isEmpty() && model.items.isEmpty() -> Box(Modifier.heightIn(min = 320.dp)) { MessageView(emptyIcon, emptyTitle, emptyBody) }
                    model.done && shown.isEmpty() -> Box(Modifier.heightIn(min = 320.dp)) { MessageView(emptyIcon, emptyTitle, emptyBody) }
                    else -> {}
                }
            }
        }
    }
}

@Composable
fun Loading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(32.dp), color = CtrlColors.AccentText, strokeWidth = 3.dp)
    }
}

/** A problem in words and Retry. */
@Composable
fun ErrorView(text: String, onRetry: (() -> Unit)?) {
    Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        androidx.compose.material3.Icon(Icons.Outlined.CloudOff, null, Modifier.size(28.dp), tint = CtrlColors.Muted)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted, textAlign = TextAlign.Center)
        if (onRetry != null) TextButton(onClick = onRetry) { Text(stringResource(R.string.retry), color = CtrlColors.AccentText) }
    }
}
