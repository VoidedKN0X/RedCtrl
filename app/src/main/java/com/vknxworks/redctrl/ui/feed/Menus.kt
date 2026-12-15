package com.vknxworks.redctrl.ui.feed

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Warning
import com.vknxworks.redctrl.R
import com.vknxworks.redctrl.container
import com.vknxworks.redctrl.data.reddit.Post
import com.vknxworks.redctrl.ui.Actions
import com.vknxworks.redctrl.ui.Overlays
import com.vknxworks.redctrl.ui.SheetAction
import com.vknxworks.redctrl.ui.copy
import com.vknxworks.redctrl.ui.nav.EditRoute
import com.vknxworks.redctrl.ui.nav.Navigator
import com.vknxworks.redctrl.ui.nav.SubredditRoute
import com.vknxworks.redctrl.ui.nav.UserRoute
import com.vknxworks.redctrl.ui.openUrl
import com.vknxworks.redctrl.ui.shareText
import com.vknxworks.redctrl.ui.toast
import kotlinx.coroutines.launch

/** A post's menu (RedCtrl for Linux's menus.rs): save, hide, share, go to, edit/mark/delete yours, report, block, filter. */
fun postMenu(context: Context, o: Overlays, actions: Actions, nav: Navigator, p: Post, onGone: () -> Unit) {
    val c = context.container
    val mine = c.reddit.username?.equals(p.author, ignoreCase = true) == true
    val a = mutableListOf<SheetAction>()
    val saved = c.saved[p.name] ?: p.saved
    a += SheetAction(Icons.Outlined.Bookmark, context.getString(if (saved) R.string.unsave else R.string.save)) {
        if (!actions.needAccount()) {
            c.saved[p.name] = !saved
            actions.act(if (saved) R.string.removed_from_saved else R.string.saved, { c.api.save(p.name, !saved) }, failed = { c.saved[p.name] = saved })
        }
    }
    if (p.hidden) {
        a += SheetAction(Icons.Outlined.VisibilityOff, context.getString(R.string.unhide)) {
            if (!actions.needAccount()) actions.act(R.string.unhidden_done, { c.api.hide(p.name, false) }, then = { c.gone[p.name] = true; onGone() })
        }
    } else {
        a += SheetAction(Icons.Outlined.VisibilityOff, context.getString(R.string.hide)) {
            if (!actions.needAccount()) actions.act(R.string.hidden_done, { c.api.hide(p.name, true) }, then = { c.gone[p.name] = true; onGone() })
        }
    }
    a += SheetAction(Icons.Outlined.Share, context.getString(R.string.share)) { sharePost(context, o, p) }
    a += SheetAction(Icons.Outlined.Groups, context.getString(R.string.go_to_r, p.subreddit)) { nav.navigate(SubredditRoute(p.subreddit)) }
    if (p.author != "[deleted]") a += SheetAction(Icons.Outlined.Person, context.getString(R.string.go_to_u, p.author)) { nav.navigate(UserRoute(p.author)) }
    if (mine) {
        if (p.isSelf) {
            a += SheetAction(Icons.Outlined.Edit, context.getString(R.string.edit)) {
                val key = java.util.UUID.randomUUID().toString()
                c.pending[key] = { toast(context, R.string.saved) }
                nav.navigate(EditRoute(p.name, p.selftext, key))
            }
        }
        a += SheetAction(Icons.Outlined.Warning, context.getString(if (p.nsfw) R.string.remove_nsfw else R.string.mark_nsfw)) {
            actions.act(R.string.saved, { c.api.mark(p.name, nsfw = true, on = !p.nsfw) })
        }
        a += SheetAction(Icons.Outlined.Warning, context.getString(if (p.spoiler) R.string.remove_spoiler else R.string.mark_spoiler)) {
            actions.act(R.string.saved, { c.api.mark(p.name, nsfw = false, on = !p.spoiler) })
        }
        a += SheetAction(Icons.Outlined.Delete, context.getString(R.string.delete)) {
            o.confirm(context.getString(R.string.delete_post_q), context.getString(R.string.cant_be_undone), context.getString(R.string.delete)) {
                actions.act(R.string.deleted, { c.api.delete(p.name) }, then = { c.gone[p.name] = true; onGone() })
            }
        }
    } else {
        a += SheetAction(Icons.Outlined.Flag, context.getString(R.string.report)) { report(context, o, actions, p.name, p.subreddit) }
        if (p.author != "[deleted]") a += SheetAction(Icons.Outlined.Block, context.getString(R.string.block_u, p.author)) { block(context, o, actions, p.author, onGone) }
    }
    a += SheetAction(Icons.Outlined.FilterAlt, context.getString(R.string.filter_sub, p.subreddit)) {
        val sub = p.subreddit.lowercase()
        c.appScope.launch { c.settings.update { s -> if (sub in s.filteredSubs) s else s.copy(filteredSubs = s.filteredSubs + sub) } }
        onGone()
        toast(context, R.string.filtered_undo)
    }
    o.sheet(p.title.take(60), a)
}

/** Share: Android's share sheet, or copy the link, title and link, or the post's own link; open in the browser. */
fun sharePost(context: Context, o: Overlays, p: Post) {
    val a = mutableListOf<SheetAction>()
    a += SheetAction(Icons.Outlined.Share, context.getString(R.string.share_with)) { shareText(context, p.webUrl) }
    a += SheetAction(Icons.Outlined.ContentCopy, context.getString(R.string.copy_link)) { copy(context, p.webUrl) }
    a += SheetAction(Icons.Outlined.ContentCopy, context.getString(R.string.copy_title_link)) { copy(context, "${p.title}\n${p.webUrl}") }
    p.ownLink?.let { u -> a += SheetAction(Icons.Outlined.Link, context.getString(R.string.copy_post_link)) { copy(context, u) } }
    a += SheetAction(Icons.AutoMirrored.Outlined.OpenInNew, context.getString(R.string.open_in_browser)) { openUrl(context, p.webUrl) }
    o.sheet(context.getString(R.string.share), a)
}

fun shareLink(context: Context, o: Overlays, link: String) {
    o.sheet(
        context.getString(R.string.share),
        listOf(
            SheetAction(Icons.Outlined.Share, context.getString(R.string.share_with)) { shareText(context, link) },
            SheetAction(Icons.Outlined.ContentCopy, context.getString(R.string.copy_link)) { copy(context, link) },
            SheetAction(Icons.AutoMirrored.Outlined.OpenInNew, context.getString(R.string.open_in_browser)) { openUrl(context, link) },
        ),
    )
}

/** Report with the community's rules or Reddit's. */
fun report(context: Context, o: Overlays, actions: Actions, fullname: String, sub: String) {
    if (actions.needAccount()) return
    val c = context.container
    c.appScope.launch {
        val (subRules, site) = runCatching { c.api.rules(sub) }.getOrDefault(emptyList<com.vknxworks.redctrl.data.reddit.Rule>() to emptyList())
        val opts = subRules.map { (true to it.reason) to "r/$sub: ${it.name}" }.toMutableList()
        opts += site.map { (false to it) to it }
        if (opts.isEmpty()) opts += (false to "Spam") to context.getString(R.string.spam)
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
            o.choose(context.getString(R.string.report_why), opts, null, note = context.getString(R.string.report_note)) { (subRule, reason) ->
                actions.act(R.string.reported, { c.api.report(fullname, reason, subRule) })
            }
        }
    }
}

fun block(context: Context, o: Overlays, actions: Actions, user: String, onGone: (() -> Unit)?) {
    if (actions.needAccount()) return
    val c = context.container
    o.confirm(context.getString(R.string.block_u_q, user), context.getString(R.string.block_body), context.getString(R.string.block)) {
        actions.act(R.string.blocked, { c.api.blockUser(user) }, then = { onGone?.invoke() })
    }
}
