package com.vknxworks.redctrl.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vknxworks.redctrl.R
import com.vknxworks.redctrl.container
import com.vknxworks.redctrl.data.reddit.Links
import com.vknxworks.redctrl.data.reddit.Listing
import com.vknxworks.redctrl.data.reddit.RedditApi
import com.vknxworks.redctrl.data.reddit.Target
import com.vknxworks.redctrl.ui.LocalOverlays
import com.vknxworks.redctrl.ui.components.CtrlSquareButton
import com.vknxworks.redctrl.ui.components.CtrlTextField
import com.vknxworks.redctrl.ui.components.Group
import com.vknxworks.redctrl.ui.components.GroupRow
import com.vknxworks.redctrl.ui.components.MessageView
import com.vknxworks.redctrl.ui.feed.Chips
import com.vknxworks.redctrl.ui.feed.FeedList
import com.vknxworks.redctrl.ui.feed.ListModel
import com.vknxworks.redctrl.ui.feed.Pill
import com.vknxworks.redctrl.ui.feed.sortName
import com.vknxworks.redctrl.ui.feed.timeName
import com.vknxworks.redctrl.ui.nav.LocalNavigator
import com.vknxworks.redctrl.ui.openLink
import com.vknxworks.redctrl.ui.theme.CtrlColors
import com.vknxworks.redctrl.ui.theme.Gutter

/** Search: posts (sort and time), communities and people; within one community; recent searches; r/x and u/x go there. */
@Composable
fun SearchScreen(query: String?, within: String?) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val o = LocalOverlays.current
    var text by rememberSaveable { mutableStateOf(query ?: "") }
    var q by rememberSaveable { mutableStateOf(query ?: "") }
    var kind by rememberSaveable { mutableStateOf("link") }
    var sort by rememberSaveable { mutableStateOf("relevance") }
    var time by rememberSaveable { mutableStateOf("all") }
    val s by c.settings.settings.collectAsStateWithLifecycle()
    val history by c.history.flow.collectAsStateWithLifecycle()
    fun loader(): suspend (String?) -> Listing = { after -> c.api.search(q, kind, sort, time, within, after, c.settings.settings.value.showNsfw) }
    val model: ListModel = viewModel(key = "search:$within:$query") { ListModel(loader()) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        c.history.get()
        if (q.isBlank()) runCatching { focus.requestFocus() } else if (!model.started) model.reload(loader())
    }
    fun go(t: String) {
        val v = t.trim()
        if (v.isEmpty()) return
        if ((v.startsWith("r/") || v.startsWith("u/")) && Links.parse(v).let { it is Target.Subreddit || it is Target.User }) {
            openLink(context, nav, v)
            return
        }
        if (s.searchHistory) c.history.update { it.searched(v) }
        q = v
        model.reload(loader())
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = Gutter, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            CtrlSquareButton(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back), onClick = nav::back)
            Spacer(Modifier.width(10.dp))
            CtrlTextField(
                text, { text = it }, singleLine = true,
                placeholder = { Text(if (within != null) stringResource(R.string.search_r, within) else stringResource(R.string.search_reddit)) },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = if (text.isNotEmpty()) ({ CtrlSquareButton(Icons.Outlined.Close, stringResource(R.string.clear), onClick = { text = ""; q = "" }, size = 36.dp, tint = CtrlColors.Muted) }) else null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { go(text) }),
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
        }
        if (q.isBlank()) {
            val recent = history?.searches.orEmpty()
            if (recent.isEmpty()) {
                MessageView(Icons.Outlined.Search, stringResource(R.string.search_reddit), stringResource(R.string.search_hint))
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    item {
                        Group(stringResource(R.string.recent_searches)) {
                            recent.forEach { r ->
                                GroupRow(r, icon = Icons.Outlined.History, onClick = { text = r; go(r) }, trailing = {
                                    CtrlSquareButton(Icons.Outlined.Close, stringResource(R.string.remove), onClick = { c.history.update { h -> h.copy(searches = h.searches - r) } }, size = 36.dp, tint = CtrlColors.Muted)
                                })
                            }
                        }
                    }
                }
            }
        } else {
            val kinds = buildList {
                add("link" to stringResource(R.string.posts))
                if (within == null) {
                    add("sr" to stringResource(R.string.tab_communities))
                    add("user" to stringResource(R.string.people))
                }
            }
            FeedList(model, rememberLazyListState(), emptyTitle = stringResource(R.string.no_results), emptyBody = stringResource(R.string.no_results_body)) {
                item(key = "kinds") {
                    Chips(kinds, kind) {
                        kind = it
                        model.reload(loader())
                    }
                }
                if (kind == "link") {
                    item(key = "sort") {
                        Row(Modifier.padding(horizontal = Gutter)) {
                            val label = if (sort == "new" || sort == "hot") sortName(context, sort) else "${sortName(context, sort)} · ${timeName(context, time)}"
                            Pill(label, Icons.AutoMirrored.Outlined.Sort) {
                                o.choose(context.getString(R.string.sort_results_by), RedditApi.SEARCH_SORTS.map { it to sortName(context, it) }, sort) { by ->
                                    sort = by
                                    if (by == "new" || by == "hot") model.reload(loader())
                                    else o.choose(sortName(context, by), RedditApi.TIMES.map { it to timeName(context, it) }, time) { t ->
                                        time = t
                                        model.reload(loader())
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
