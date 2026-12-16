package com.vknxworks.redctrl.ui.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.redctrl.R
import com.vknxworks.redctrl.container
import com.vknxworks.redctrl.data.reddit.Comment
import com.vknxworks.redctrl.data.reddit.Html
import com.vknxworks.redctrl.data.reddit.Kind
import com.vknxworks.redctrl.data.reddit.Post
import com.vknxworks.redctrl.data.reddit.Subreddit
import com.vknxworks.redctrl.data.reddit.User
import com.vknxworks.redctrl.data.reddit.shownScore
import com.vknxworks.redctrl.data.settings.AppSettings
import com.vknxworks.redctrl.ui.Actions
import com.vknxworks.redctrl.ui.Fmt
import com.vknxworks.redctrl.ui.LocalOverlays
import com.vknxworks.redctrl.ui.media.Covered
import com.vknxworks.redctrl.ui.media.Gallery
import com.vknxworks.redctrl.ui.media.Picture
import com.vknxworks.redctrl.ui.media.RemoteImage
import com.vknxworks.redctrl.ui.media.VideoInline
import com.vknxworks.redctrl.ui.media.wantedWidth
import com.vknxworks.redctrl.ui.nav.LocalNavigator
import com.vknxworks.redctrl.ui.nav.PostRoute
import com.vknxworks.redctrl.ui.nav.SubredditRoute
import com.vknxworks.redctrl.ui.nav.UserRoute
import com.vknxworks.redctrl.ui.openLink
import com.vknxworks.redctrl.ui.post.Markdown
import com.vknxworks.redctrl.ui.rememberActions
import com.vknxworks.redctrl.ui.theme.CtrlColors
import com.vknxworks.redctrl.ui.theme.CtrlShapes
import com.vknxworks.redctrl.ui.theme.Gutter
import com.vknxworks.redctrl.ui.theme.glass

/** Where a list of posts is: a subreddit's own page leaves its name out, a profile its author. */
data class Ctx(val inSubreddit: Boolean = false, val onProfile: Boolean = false, val hiddenList: Boolean = false)

/** Whether a post shows at all: never ads or hidden posts; NSFW only when allowed; the filters. */
fun keep(p: Post, s: AppSettings, ctx: Ctx = Ctx()): Boolean {
    if (p.promoted || (p.hidden && !ctx.hiddenList)) return false
    if (p.nsfw && !s.showNsfw) return false
    if (!ctx.inSubreddit && s.filteredSubs.any { it == p.subreddit.lowercase() }) return false
    val title = p.title.lowercase()
    return s.filteredWords.none { it.isNotEmpty() && title.contains(it) }
}

/** "NSFW" or "Spoiler" when the post's pictures are covered. */
@Composable
fun coverLabel(p: Post, s: AppSettings): String? = when {
    p.nsfw && s.blurNsfw -> "NSFW"
    p.spoiler && s.blurSpoilers -> stringResource(R.string.spoiler)
    else -> null
}

/** A small rounded tag (NSFW, spoiler, flair, OP, MOD). */
@Composable
fun Chip(text: String, color: Color = CtrlColors.Muted, fill: Color = CtrlColors.Raised) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(fill).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** A round picture (community, person) or its first letter. */
@Composable
fun Avatar(url: String?, name: String, size: Int) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(CtrlColors.Raised), contentAlignment = Alignment.Center) {
        Text(name.trimStart('r', 'u', '/').take(1).uppercase(), style = MaterialTheme.typography.labelLarge, color = CtrlColors.Muted)
        if (!url.isNullOrEmpty()) RemoteImage(url, Modifier.fillMaxSize(), placeholder = false)
    }
}

/** Up, the score, down. Votes show at once and go back if Reddit says no. */
@Composable
fun VotePill(fullname: String, likes: Boolean?, score: Long, hiddenScore: Boolean, closed: Boolean, actions: Actions) {
    val c = LocalContext.current.container
    val context = LocalContext.current
    val dir = c.votes[fullname] ?: when (likes) { true -> 1; false -> -1; null -> 0 }
    val now = when (dir) { 1 -> true; -1 -> false; else -> null }
    val shown = shownScore(score, likes, now)
    val tint = when (dir) { 1 -> CtrlColors.AccentText; -1 -> Color(0xFF8B9CF7); else -> CtrlColors.Muted }
    fun vote(up: Boolean) {
        if (closed || actions.needAccount()) return
        val before = dir
        val next = if ((up && dir == 1) || (!up && dir == -1)) 0 else if (up) 1 else -1
        c.votes[fullname] = next
        actions.act(null, { c.api.vote(fullname, next) }, failed = { c.votes[fullname] = before })
    }
    Row(Modifier.clip(RoundedCornerShape(50)).background(CtrlColors.Raised), verticalAlignment = Alignment.CenterVertically) {
        SmallIcon(Icons.Outlined.ArrowUpward, stringResource(R.string.upvote), if (dir == 1) tint else CtrlColors.Muted, enabled = !closed) { vote(true) }
        Text(if (hiddenScore) "•" else Fmt.compact(context, shown), style = MaterialTheme.typography.labelLarge, color = if (dir != 0) tint else CtrlColors.Text)
        SmallIcon(Icons.Outlined.ArrowDownward, stringResource(R.string.downvote), if (dir == -1) tint else CtrlColors.Muted, enabled = !closed) { vote(false) }
    }
}

@Composable
fun SmallIcon(icon: ImageVector, label: String, tint: Color = CtrlColors.Muted, enabled: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, Modifier.size(20.dp), tint = if (enabled) tint else tint.copy(alpha = 0.4f))
    }
}

/** Save / unsave (a star in Linux, a bookmark here). */
@Composable
fun SaveButton(fullname: String, saved: Boolean, actions: Actions) {
    val c = LocalContext.current.container
    val on = c.saved[fullname] ?: saved
    SmallIcon(if (on) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder, stringResource(if (on) R.string.unsave else R.string.save), if (on) CtrlColors.AccentText else CtrlColors.Muted) {
        if (actions.needAccount()) return@SmallIcon
        c.saved[fullname] = !on
        actions.act(if (!on) R.string.saved else R.string.removed_from_saved, { c.api.save(fullname, !on) }, failed = { c.saved[fullname] = on })
    }
}

/** r/sub · u/author · 3h · edited, pinned, locked. */
@Composable
fun ByLine(p: Post, ctx: Ctx) {
    val context = LocalContext.current
    val nav = LocalNavigator.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!ctx.inSubreddit) {
            Avatar(p.subredditIcon, p.subreddit, 22)
            Text(
                "r/${p.subreddit}", style = MaterialTheme.typography.labelLarge, color = CtrlColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).clickable { nav.navigate(SubredditRoute(p.subreddit)) },
            )
        }
        if (!ctx.onProfile) {
            Text(
                "u/${p.author}", style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).clickable(enabled = p.author != "[deleted]") { nav.navigate(UserRoute(p.author)) },
            )
        }
        var tail = Fmt.shortAgo(context, p.created)
        if (p.edited) tail += " · " + stringResource(R.string.edited)
        Text("· $tail", style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (p.stickied) Icon(Icons.Outlined.PushPin, stringResource(R.string.pinned), Modifier.size(14.dp), tint = CtrlColors.AccentText)
        if (p.locked) Icon(Icons.Outlined.Lock, stringResource(R.string.locked), Modifier.size(14.dp), tint = CtrlColors.Muted)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Tags(p: Post) {
    if (!p.nsfw && !p.spoiler && p.flair.isEmpty() && p.poll == null) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (p.nsfw) Chip("NSFW", Color.White, Color(0xFFD12B4A))
        if (p.spoiler) Chip(stringResource(R.string.spoiler), CtrlColors.Text)
        if (p.flair.isNotEmpty()) Chip(p.flair, CtrlColors.Text)
        if (p.poll != null) Chip(stringResource(R.string.poll), CtrlColors.Text)
    }
}

/** What a post shows: its picture, gallery, video or link (covered when NSFW or spoiler). */
@Composable
fun PostMedia(p: Post, s: AppSettings, idPrefix: String) {
    val label = coverLabel(p, s)
    when (p.kind) {
        Kind.IMAGE -> p.preview?.let { img ->
            Covered(label) {
                val all = listOf(img.copy(caption = ""))
                Picture(img, all, 0)
            }
        }
        Kind.GALLERY -> Covered(label) { Gallery(p.gallery) }
        Kind.VIDEO -> p.video?.let { v ->
            val w = wantedWidth()
            Covered(label) { VideoInline("$idPrefix:${p.id}", v, p.preview?.forWidth(w)) }
        }
        Kind.LINK, Kind.EMBED -> Covered(label) { LinkPreview(p) }
        Kind.TEXT -> {}
    }
}

/** A link post: its preview picture and where it goes. */
@Composable
fun LinkPreview(p: Post) {
    val context = LocalContext.current
    val nav = LocalNavigator.current
    val w = wantedWidth()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.dp, CtrlColors.ControlOutline, RoundedCornerShape(16.dp))
            .clickable { openLink(context, nav, p.url) },
    ) {
        p.preview?.let { img ->
            Box(Modifier.fillMaxWidth().aspectRatio(img.aspect.coerceIn(1.3f, 2.4f))) {
                RemoteImage(img.forWidth(w), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (p.kind == Kind.EMBED) Icons.Outlined.SmartDisplay else Icons.Outlined.Language, null, Modifier.size(18.dp), tint = CtrlColors.Muted)
            Spacer(Modifier.width(8.dp))
            Text(p.domain.ifEmpty { p.url }, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(16.dp), tint = CtrlColors.Muted)
        }
    }
}

/** A crosspost: the original post inside, tap to open it. */
@Composable
fun Crosspost(orig: Post, s: AppSettings, idPrefix: String) {
    val nav = LocalNavigator.current
    val c = LocalContext.current.container
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.dp, CtrlColors.ControlOutline, RoundedCornerShape(16.dp))
            .clickable { c.remember(orig); nav.navigate(PostRoute(orig.id)) }.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ByLine(orig, Ctx())
        Text(orig.title, style = MaterialTheme.typography.titleSmall, color = CtrlColors.Text)
        PostMedia(orig, s, "$idPrefix:x")
    }
}

/** Vote, comments, save, share. */
@Composable
fun PostActions(p: Post, actions: Actions, onComments: (() -> Unit)?) {
    val context = LocalContext.current
    val overlays = LocalOverlays.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        VotePill(p.name, p.likes, p.score, false, p.archived, actions)
        Spacer(Modifier.width(8.dp))
        Row(
            Modifier.clip(RoundedCornerShape(50)).background(CtrlColors.Raised).clickable(enabled = onComments != null) { onComments?.invoke() }.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.ChatBubbleOutline, stringResource(R.string.comments), Modifier.size(18.dp), tint = CtrlColors.Muted)
            Spacer(Modifier.width(6.dp))
            Text(Fmt.compact(context, p.numComments), style = MaterialTheme.typography.labelLarge, color = CtrlColors.Text)
        }
        Spacer(Modifier.weight(1f))
        SaveButton(p.name, p.saved, actions)
        SmallIcon(Icons.Outlined.Share, stringResource(R.string.share)) { sharePost(context, overlays, p) }
    }
}

/** A post in a list: by-line, title, tags, its media (or a few lines of text) and the actions. */
@Composable
fun PostCard(p: Post, ctx: Ctx, s: AppSettings, onGone: () -> Unit = {}) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val actions = rememberActions()
    val overlays = LocalOverlays.current
    val history by c.history.flow.collectAsStateWithLifecycle()
    val read = s.dimRead && history != null && c.history.wasOpened(p.id)
    fun open() {
        c.remember(p)
        nav.navigate(PostRoute(p.id))
    }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Gutter - 8.dp).glass(CtrlShapes.Card).clickable { open() }.padding(14.dp).alpha(if (read) 0.62f else 1f),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { ByLine(p, ctx) }
            SmallIcon(Icons.Outlined.MoreVert, stringResource(R.string.more)) { postMenu(context, overlays, actions, nav, p, onGone) }
        }
        val compact = s.layout == "compact"
        if (compact) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(p.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = CtrlColors.Text)
                    Tags(p)
                }
                val th = p.preview?.forWidth(216) ?: p.thumbnail ?: p.gallery.firstOrNull()?.forWidth(216)
                if (th != null) {
                    Covered(coverLabel(p, s), Modifier.size(72.dp).clip(RoundedCornerShape(12.dp))) {
                        RemoteImage(th, Modifier.size(72.dp))
                    }
                }
            }
        } else {
            Text(p.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = CtrlColors.Text)
            Tags(p)
            val x = p.crosspost
            if (x != null) {
                Crosspost(x, s, "card")
            } else if (p.kind != Kind.TEXT) {
                PostMedia(p, s, "card")
            } else if (p.selftext.isNotBlank()) {
                val excerpt = p.selftext.take(400).replace('\n', ' ')
                Covered(if (p.spoiler && s.blurSpoilers) stringResource(R.string.spoiler) else null) {
                    Text(excerpt, style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        PostActions(p, actions) { open() }
    }
}

/** A comment in a list (profiles, saved, search): where it is, the text, vote and save; a tap opens its thread. */
@Composable
fun CommentCard(cm: Comment) {
    val context = LocalContext.current
    val nav = LocalNavigator.current
    val actions = rememberActions()
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Gutter - 8.dp).glass(CtrlShapes.Card)
            .clickable(enabled = cm.permalink.isNotEmpty()) { openLink(context, nav, "https://www.reddit.com${cm.permalink}?context=3") }.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("r/${cm.subreddit} · u/${cm.author} · ${Fmt.shortAgo(context, cm.created)}", style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (cm.linkTitle.isNotEmpty()) Text(cm.linkTitle, style = MaterialTheme.typography.titleSmall, color = CtrlColors.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Markdown(Html.blocks(cm.bodyHtml, cm.body))
        Row(verticalAlignment = Alignment.CenterVertically) {
            VotePill(cm.name, cm.likes, cm.score, cm.scoreHidden, false, actions)
            Spacer(Modifier.weight(1f))
            SaveButton(cm.name, cm.saved, actions)
        }
    }
}

/** A community in a list: picture, name, members, description and Join. */
@Composable
fun SubredditRow(sub: Subreddit) {
    val context = LocalContext.current
    val nav = LocalNavigator.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Gutter - 8.dp).glass(CtrlShapes.Card).clickable { nav.navigate(SubredditRoute(sub.name)) }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(sub.icon, sub.name, 40)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("r/${sub.name}", style = MaterialTheme.typography.titleSmall, color = CtrlColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(Fmt.members(context, sub.subscribers) + if (sub.nsfw) " · NSFW" else "", style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted)
            if (sub.description.isNotEmpty()) Text(sub.description, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        JoinButton(sub.name, sub.subscribed)
    }
}

/** A person in a list: picture, name and karma. */
@Composable
fun UserRow(u: User) {
    val context = LocalContext.current
    val nav = LocalNavigator.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Gutter - 8.dp).glass(CtrlShapes.Card).clickable { nav.navigate(UserRoute(u.name)) }.padding(14.dp).heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(u.icon, u.name, 40)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("u/${u.name}", style = MaterialTheme.typography.titleSmall, color = CtrlColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(context.getString(R.string.karma_n, Fmt.compact(context, u.linkKarma + u.commentKarma)), style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted)
        }
    }
}

/** Join / Joined (leaving asks first). */
@Composable
fun JoinButton(name: String, joined: Boolean) {
    val context = LocalContext.current
    val c = context.container
    val actions = rememberActions()
    val overlays = LocalOverlays.current
    val on = c.joined[name.lowercase()] ?: joined
    val label = stringResource(if (on) R.string.joined else R.string.join)
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = if (on) CtrlColors.Text else CtrlColors.OnAccent,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) CtrlColors.Raised else CtrlColors.Accent)
            .clickable {
                if (actions.needAccount()) return@clickable
                fun go(now: Boolean) {
                    c.joined[name.lowercase()] = now
                    actions.act(null, { c.api.subscribe(name, now) }, then = {
                        com.vknxworks.redctrl.ui.toast(context, context.getString(if (now) R.string.joined_r else R.string.left_r, name))
                        c.communitiesChanged.value++
                    }, failed = { c.joined[name.lowercase()] = !now })
                }
                if (!on) go(true) else overlays.confirm(context.getString(R.string.leave_r_q, name), null, context.getString(R.string.leave)) { go(false) }
            }
            .padding(horizontal = 16.dp, vertical = 9.dp),
    )
}
