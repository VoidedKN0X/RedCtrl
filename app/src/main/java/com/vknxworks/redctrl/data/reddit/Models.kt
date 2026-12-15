package com.vknxworks.redctrl.data.reddit

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/*
 * What Reddit sends, read from its JSON "things" (t1 comment, t2 account, t3 post, t4 message, t5 subreddit,
 * more). Read by hand with defaults everywhere: Reddit leaves fields out often. The same rules as RedCtrl for
 * Linux (src/reddit/models.rs).
 */

// ---------- JSON helpers ----------

operator fun JsonElement?.get(key: String): JsonElement? = (this as? JsonObject)?.get(key)
operator fun JsonElement?.get(index: Int): JsonElement? = (this as? JsonArray)?.getOrNull(index)

/** `/a/b/0/c` like serde_json's pointer. */
fun JsonElement?.at(path: String): JsonElement? {
    var cur = this
    for (part in path.split('/').filter { it.isNotEmpty() }) {
        cur = when (cur) {
            is JsonObject -> cur[part]
            is JsonArray -> part.toIntOrNull()?.let { cur.getOrNull(it) }
            else -> null
        }
        if (cur == null) return null
    }
    return cur
}

/** The string, or null when it isn't one. */
fun JsonElement?.str(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

fun JsonElement?.arr(): List<JsonElement>? = this as? JsonArray

fun JsonElement?.obj(): JsonObject? = this as? JsonObject

fun JsonElement?.bool(): Boolean? = (this as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull

fun JsonElement?.long(): Long? = (this as? JsonPrimitive)?.takeIf { !it.isString }?.let { it.longOrNull ?: it.doubleOrNull?.toLong() }

fun JsonElement?.double(): Double? = (this as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull

fun JsonElement?.isNullish(): Boolean = this == null || this is JsonNull

internal fun JsonElement?.s(k: String): String = this[k].str() ?: ""
internal fun JsonElement?.os(k: String): String? = this[k].str()?.takeIf { it.isNotEmpty() }
internal fun JsonElement?.i(k: String): Long = this[k].long() ?: 0
internal fun JsonElement?.b(k: String): Boolean = this[k].bool() ?: false
internal fun JsonElement?.f(k: String): Double = this[k].double() ?: 0.0

/** Reddit's addresses in JSON can still carry &amp; (older fields). */
fun unamp(u: String): String = u.replace("&amp;", "&")

// ---------- Things ----------

/** An image Reddit made in several sizes. */
data class Image(
    val url: String = "",
    val width: Int = 0,
    val height: Int = 0,
    /** Smaller copies, smallest first (url, width). */
    val sizes: List<Pair<String, Int>> = emptyList(),
    /** An animated image as an mp4 (GIFs), when there is one. */
    val mp4: String? = null,
    val caption: String = "",
    val link: String? = null,
) {
    /** The smallest copy at least [w] wide, else the largest. */
    fun forWidth(w: Int): String =
        sizes.firstOrNull { it.second >= w }?.first ?: if (url.isEmpty()) sizes.lastOrNull()?.first ?: "" else url

    val aspect: Float get() = if (width > 0 && height > 0) width.toFloat() / height else 16f / 9f
}

/** A video hosted on v.redd.it (sound in the HLS manifest). */
data class Video(
    val hls: String = "",
    val dash: String = "",
    val fallback: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val duration: Long = 0,
    val isGif: Boolean = false,
) {
    /** HLS first (it has the sound), else the soundless fallback mp4. */
    val playUrl: String get() = hls.ifEmpty { fallback }
}

data class PollOption(val id: String, val text: String, val votes: Long?)

data class Poll(val options: List<PollOption>, val total: Long, val endsAt: Long, val voted: String?)

/** What a post shows. */
enum class Kind { TEXT, LINK, IMAGE, GALLERY, VIDEO, EMBED }

data class Post(
    val id: String = "",
    val name: String = "",
    val title: String = "",
    val subreddit: String = "",
    val subredditIcon: String? = null,
    val author: String = "",
    val authorFlair: String = "",
    val created: Long = 0,
    val edited: Boolean = false,
    val score: Long = 0,
    val upvoteRatio: Double = 0.0,
    val numComments: Long = 0,
    /** true up, false down, null none. */
    val likes: Boolean? = null,
    val saved: Boolean = false,
    val hidden: Boolean = false,
    val nsfw: Boolean = false,
    val spoiler: Boolean = false,
    val stickied: Boolean = false,
    val locked: Boolean = false,
    val archived: Boolean = false,
    val distinguished: String = "",
    val flair: String = "",
    val flairBg: String = "",
    val domain: String = "",
    val url: String = "",
    val permalink: String = "",
    val selftext: String = "",
    val selftextHtml: String = "",
    val kind: Kind = Kind.TEXT,
    val preview: Image? = null,
    val gallery: List<Image> = emptyList(),
    val video: Video? = null,
    val thumbnail: String? = null,
    val poll: Poll? = null,
    val crosspost: Post? = null,
    val isSelf: Boolean = false,
    val promoted: Boolean = false,
    val removed: Boolean = false,
) {
    /** reddit.com address of the post. */
    val webUrl: String get() = "https://www.reddit.com$permalink"

    /** Its own link (a link post's address), when it isn't the post itself. */
    val ownLink: String? get() = url.takeIf { !isSelf && it.isNotEmpty() && (permalink.isEmpty() || !it.contains(permalink)) }

    companion object {
        fun from(d: JsonElement?): Post {
            var url = unamp(d.s("url_overridden_by_dest"))
            if (url.isEmpty()) url = unamp(d.s("url"))
            val permalink = d.s("permalink")
            val isSelf = d.b("is_self")
            val domain = d.s("domain")
            var preview = d.at("/preview/images/0")?.let(::imageFromPreview)
            val th = d.s("thumbnail")
            val gallery = mutableListOf<Image>()
            if (d.b("is_gallery")) {
                val items = d.at("/gallery_data/items").arr()
                val meta = d["media_metadata"]
                if (items != null && meta != null) {
                    for (it in items) {
                        val im = imageFromMetadata(meta[it.s("media_id")]) ?: continue
                        gallery += im.copy(caption = it.s("caption"), link = it.os("outbound_url"))
                    }
                }
            }
            val video = videoFrom(d["secure_media"]) ?: videoFrom(d["media"])
                ?: d.at("/preview/reddit_video_preview")?.let { videoFromRv(it) }
            val hint = d.s("post_hint")
            val lower = url.lowercase()
            val kind = when {
                gallery.isNotEmpty() -> Kind.GALLERY
                d.b("is_video") || hint == "hosted:video" -> Kind.VIDEO
                hint == "image" || domain == "i.redd.it" || listOf(".jpg", ".jpeg", ".png", ".webp", ".gif").any { lower.endsWith(it) } ->
                    // A GIF as a picture is shown as its mp4 (the video preview).
                    if (video != null && lower.endsWith(".gif")) Kind.VIDEO else Kind.IMAGE
                hint == "rich:video" -> Kind.EMBED
                isSelf || domain.startsWith("self.") || (permalink.isNotEmpty() && url.contains(permalink)) -> Kind.TEXT
                hint == "link" && video != null && domain.contains("imgur") -> Kind.VIDEO
                else -> Kind.LINK
            }
            if (kind == Kind.IMAGE && preview == null) preview = Image(url = url)
            val poll = d["poll_data"]?.takeIf { !it.isNullish() }?.let { pd ->
                Poll(
                    options = pd["options"].arr().orEmpty().map { o -> PollOption(o.s("id"), o.s("text"), o["vote_count"].long()) },
                    total = pd.i("total_vote_count"),
                    endsAt = pd.i("voting_end_timestamp") / 1000,
                    voted = pd.os("user_selection"),
                )
            }
            val icon = (d.at("/sr_detail/community_icon").str()?.takeIf { it.isNotEmpty() } ?: d.at("/sr_detail/icon_img").str()?.takeIf { it.isNotEmpty() })
                ?.let { unamp(it.substringBefore('?')) }
            return Post(
                id = d.s("id"),
                name = d.s("name"),
                title = d.s("title"),
                subreddit = d.s("subreddit"),
                subredditIcon = icon,
                author = d.s("author"),
                authorFlair = d.s("author_flair_text"),
                created = d.i("created_utc"),
                edited = d["edited"].double() != null && d["edited"].bool() == null,
                score = d.i("score"),
                upvoteRatio = d.f("upvote_ratio"),
                numComments = d.i("num_comments"),
                likes = d["likes"].bool(),
                saved = d.b("saved"),
                hidden = d.b("hidden"),
                nsfw = d.b("over_18"),
                spoiler = d.b("spoiler"),
                stickied = d.b("stickied"),
                locked = d.b("locked"),
                archived = d.b("archived"),
                distinguished = d.s("distinguished"),
                flair = d.s("link_flair_text"),
                flairBg = d.s("link_flair_background_color"),
                domain = domain,
                url = url,
                permalink = permalink,
                selftext = d.s("selftext"),
                selftextHtml = d.s("selftext_html"),
                kind = kind,
                preview = preview,
                gallery = gallery,
                video = video,
                thumbnail = if (th.startsWith("http")) unamp(th) else null,
                poll = poll,
                crosspost = d.at("/crosspost_parent_list/0")?.let { from(it) },
                isSelf = isSelf,
                promoted = d.b("promoted") || d.b("is_ad") || !d["promoted_by"].isNullish(),
                removed = !d["removed_by_category"].isNullish(),
            )
        }
    }
}

/** The score as shown (Reddit fuzzes it; a fresh vote moves it by one). */
fun shownScore(score: Long, original: Boolean?, now: Boolean?): Long {
    fun delta(l: Boolean?) = when (l) { true -> 1; false -> -1; null -> 0 }
    return score - delta(original) + delta(now)
}

private fun imageFromPreview(img: JsonElement): Image? {
    val src = img["source"] ?: return null
    val im = Image(
        url = unamp(src.s("url")),
        width = src.i("width").toInt(),
        height = src.i("height").toInt(),
        sizes = img["resolutions"].arr().orEmpty().map { unamp(it.s("url")) to it.i("width").toInt() },
        mp4 = img.at("/variants/mp4/source/url").str()?.let(::unamp),
    )
    return im.takeIf { it.url.isNotEmpty() }
}

private fun imageFromMetadata(m: JsonElement?): Image? {
    if (m == null) return null
    if (m["status"] != null && m.s("status") != "valid") return null
    val src = m["s"] ?: return null
    val url = (src.os("u") ?: src.os("gif"))?.let(::unamp) ?: ""
    val im = Image(
        url = url,
        width = src.i("x").toInt(),
        height = src.i("y").toInt(),
        mp4 = src.os("mp4")?.let(::unamp),
        sizes = m["p"].arr().orEmpty().map { unamp(it.s("u")) to it.i("x").toInt() },
    )
    return im.takeIf { it.url.isNotEmpty() || it.mp4 != null }
}

private fun videoFrom(v: JsonElement?): Video? = v["reddit_video"]?.let(::videoFromRv)

private fun videoFromRv(rv: JsonElement): Video? {
    if (rv !is JsonObject) return null
    return Video(
        hls = unamp(rv.s("hls_url")),
        dash = unamp(rv.s("dash_url")),
        fallback = unamp(rv.s("fallback_url")),
        width = rv.i("width").toInt(),
        height = rv.i("height").toInt(),
        duration = rv.i("duration"),
        isGif = rv.b("is_gif"),
    )
}

/** A comment, with its replies; [More] nodes are "load more" under it. */
data class Comment(
    val id: String = "",
    val name: String = "",
    val parent: String = "",
    val linkId: String = "",
    val author: String = "",
    val authorFlair: String = "",
    val body: String = "",
    val bodyHtml: String = "",
    val score: Long = 0,
    val scoreHidden: Boolean = false,
    val created: Long = 0,
    val edited: Boolean = false,
    val likes: Boolean? = null,
    val saved: Boolean = false,
    val stickied: Boolean = false,
    val locked: Boolean = false,
    val distinguished: String = "",
    val isOp: Boolean = false,
    val depth: Int = 0,
    val collapsed: Boolean = false,
    val replies: List<Node> = emptyList(),
    val permalink: String = "",
    /** For comments listed on a profile or in saved: the post's title and subreddit. */
    val linkTitle: String = "",
    val subreddit: String = "",
    /** Pictures put in the comment (media_metadata). */
    val images: List<Image> = emptyList(),
) {
    val deleted: Boolean get() = author == "[deleted]"

    companion object {
        fun from(d: JsonElement?): Comment = Comment(
            id = d.s("id"),
            name = d.s("name"),
            parent = d.s("parent_id"),
            linkId = d.s("link_id"),
            author = d.s("author"),
            authorFlair = d.s("author_flair_text"),
            body = d.s("body"),
            bodyHtml = d.s("body_html"),
            score = d.i("score"),
            scoreHidden = d.b("score_hidden"),
            created = d.i("created_utc"),
            edited = d["edited"].double() != null && d["edited"].bool() == null,
            likes = d["likes"].bool(),
            saved = d.b("saved"),
            stickied = d.b("stickied"),
            locked = d.b("locked"),
            distinguished = d.s("distinguished"),
            isOp = d.b("is_submitter"),
            depth = d.i("depth").toInt(),
            collapsed = d.b("collapsed"),
            permalink = d.s("permalink"),
            linkTitle = d.s("link_title"),
            subreddit = d.s("subreddit"),
            images = d["media_metadata"].obj()?.values?.mapNotNull { imageFromMetadata(it) }.orEmpty(),
            replies = d.at("/replies/data/children").arr()?.let { nodes(it) }.orEmpty(),
        )
    }
}

/** "Load more comments": the ids still to fetch (none, or count 0: "continue this thread"). */
data class More(val id: String, val parent: String, val count: Long, val children: List<String>, val depth: Int) {
    val continueThread: Boolean get() = children.isEmpty() || id == "_" || count == 0L
}

sealed interface Node {
    data class C(val comment: Comment) : Node
    data class M(val more: More) : Node
}

/** Comment trees from a listing's children. */
fun nodes(children: List<JsonElement>): List<Node> = children.mapNotNull { c ->
    val d = c["data"] ?: return@mapNotNull null
    when (c["kind"].str()) {
        "t1" -> Node.C(Comment.from(d))
        "more" -> Node.M(More(d.s("id"), d.s("parent_id"), d.i("count"), d["children"].arr().orEmpty().mapNotNull { it.str() }, d.i("depth").toInt()))
        else -> null
    }
}

private fun Node.parentName(): String = when (this) {
    is Node.C -> comment.parent
    is Node.M -> more.parent
}

/** The flat list /api/morechildren sends, put back into trees by parent ids. */
fun treeFromFlat(things: List<JsonElement>): List<Node> {
    val roots = mutableListOf<Node>()
    for (n in nodes(things)) {
        val (next, placed) = insertInto(roots, n)
        if (placed) {
            roots.clear()
            roots += next
        } else {
            roots += n
        }
    }
    return roots
}

/** [list] with [n] put under its parent somewhere in it; false when the parent isn't there. */
private fun insertInto(list: List<Node>, n: Node): Pair<List<Node>, Boolean> {
    val parent = n.parentName()
    for ((i, x) in list.withIndex()) {
        if (x !is Node.C) continue
        val c = x.comment
        if (c.name == parent) {
            val out = list.toMutableList()
            out[i] = Node.C(c.copy(replies = c.replies + n))
            return out to true
        }
        val (inner, placed) = insertInto(c.replies, n)
        if (placed) {
            val out = list.toMutableList()
            out[i] = Node.C(c.copy(replies = inner))
            return out to true
        }
    }
    return list to false
}

/** Comments and "more" under [nodes], counted ("+5 replies" on a folded comment). */
fun countReplies(nodes: List<Node>): Long = nodes.sumOf {
    when (it) {
        is Node.C -> 1 + countReplies(it.comment.replies)
        is Node.M -> it.more.count
    }
}

data class Subreddit(
    val name: String = "",
    val fullname: String = "",
    val title: String = "",
    val description: String = "",
    val sidebarHtml: String = "",
    val subscribers: Long = 0,
    val active: Long = 0,
    val icon: String? = null,
    val banner: String? = null,
    val colour: String = "",
    val subscribed: Boolean = false,
    val nsfw: Boolean = false,
    val created: Long = 0,
    val kind: String = "",
    val isUser: Boolean = false,
    val submitText: String = "",
    val allowImages: Boolean = true,
    val allowText: Boolean = true,
    val allowLinks: Boolean = true,
    val allowPolls: Boolean = false,
) {
    companion object {
        fun from(d: JsonElement?): Subreddit {
            val st = d.s("submission_type")
            return Subreddit(
                name = d.s("display_name"),
                fullname = d.s("name"),
                title = d.s("title"),
                description = d.s("public_description"),
                sidebarHtml = d.s("description_html"),
                subscribers = d.i("subscribers"),
                active = d["active_user_count"].long() ?: d["accounts_active"].long() ?: 0,
                icon = cleanImg(d.os("community_icon")) ?: cleanImg(d.os("icon_img")),
                banner = cleanImg(d.os("banner_background_image")) ?: cleanImg(d.os("banner_img")) ?: cleanImg(d.os("mobile_banner_image")),
                colour = d.os("primary_color") ?: d.os("key_color") ?: "",
                subscribed = d.b("user_is_subscriber"),
                nsfw = d.b("over18"),
                created = d.i("created_utc"),
                kind = d.s("subreddit_type"),
                isUser = d.s("subreddit_type") == "user",
                submitText = d.s("submit_text"),
                allowImages = d.b("allow_images") || d["allow_images"] == null,
                allowText = st != "link",
                allowLinks = st != "self",
                allowPolls = d.b("allow_polls"),
            )
        }
    }
}

private fun cleanImg(u: String?): String? = u?.takeIf { it.startsWith("http") }?.let { unamp(it.substringBefore('?')) }

data class Rule(val name: String, val description: String, val reason: String, val kind: String)

/** A community's rules and Reddit's own (site) rules. */
fun rules(v: JsonElement?): Pair<List<Rule>, List<String>> {
    val list = v["rules"].arr().orEmpty().map { r -> Rule(r.s("short_name"), r.s("description"), r.os("violation_reason") ?: r.s("short_name"), r.s("kind")) }
    val site = v["site_rules"].arr().orEmpty().mapNotNull { it.str() }
    return list to site
}

data class Flair(val id: String, val text: String, val bg: String, val editable: Boolean)

fun flairs(v: JsonElement?): List<Flair> = v.arr().orEmpty().map { Flair(it.s("id"), it.s("text"), it.s("background_color"), it.b("text_editable")) }

data class User(
    val name: String = "",
    val fullname: String = "",
    val icon: String? = null,
    val banner: String? = null,
    val linkKarma: Long = 0,
    val commentKarma: Long = 0,
    val created: Long = 0,
    val description: String = "",
    val nsfw: Boolean = false,
    val isBlocked: Boolean = false,
    val suspended: Boolean = false,
) {
    companion object {
        fun from(d: JsonElement?): User = User(
            name = d.s("name"),
            fullname = if (d.s("name").isEmpty()) "" else "t2_${d.s("id")}",
            icon = cleanImg(d.os("icon_img")) ?: cleanImg(d.at("/subreddit/icon_img").str()),
            banner = cleanImg(d.at("/subreddit/banner_img").str()),
            linkKarma = d.i("link_karma"),
            commentKarma = d.i("comment_karma"),
            created = d.i("created_utc"),
            description = d.at("/subreddit/public_description").str() ?: "",
            nsfw = d.at("/subreddit/over_18").bool() ?: false,
            isBlocked = d.b("is_blocked"),
            suspended = d.b("is_suspended"),
        )
    }
}

/** An inbox item: a private message (t4) or a reply/mention (t1 in the inbox). */
data class Message(
    val id: String = "",
    val name: String = "",
    val author: String = "",
    val dest: String = "",
    val subject: String = "",
    val body: String = "",
    val bodyHtml: String = "",
    val created: Long = 0,
    val unread: Boolean = false,
    val wasComment: Boolean = false,
    val context: String = "",
    val linkTitle: String = "",
    val subreddit: String = "",
    /** "comment_reply", "post_reply", "username_mention" or "" for private messages. */
    val kind: String = "",
    val likes: Boolean? = null,
    val score: Long = 0,
    val replies: List<Message> = emptyList(),
) {
    companion object {
        fun from(d: JsonElement?): Message {
            val subject = d.s("subject")
            val wasComment = d.b("was_comment")
            val kind = when {
                !wasComment -> ""
                subject == "username mention" || d.s("type") == "username_mention" -> "username_mention"
                subject == "post reply" || d.s("type") == "post_reply" -> "post_reply"
                else -> "comment_reply"
            }
            return Message(
                id = d.s("id"),
                name = d.s("name"),
                author = d.os("author") ?: d.s("subreddit"),
                dest = d.s("dest"),
                subject = subject,
                body = d.s("body"),
                bodyHtml = d.s("body_html"),
                created = d.i("created_utc"),
                unread = d.b("new"),
                wasComment = wasComment,
                context = d.s("context"),
                linkTitle = d.s("link_title"),
                subreddit = d.s("subreddit"),
                kind = kind,
                likes = d["likes"].bool(),
                score = d.i("score"),
                replies = d.at("/replies/data/children").arr().orEmpty().mapNotNull { c -> c["data"]?.let { from(it) } },
            )
        }

        /** A comment in the inbox listing as a message. */
        fun fromComment(c: Comment, unread: Boolean = false) = Message(
            id = c.id, name = c.name, author = c.author, body = c.body, bodyHtml = c.bodyHtml, created = c.created,
            unread = unread, wasComment = true, kind = "comment_reply", context = c.permalink, linkTitle = c.linkTitle, subreddit = c.subreddit,
        )
    }
}

data class Multi(
    val name: String = "",
    val displayName: String = "",
    val path: String = "",
    val subreddits: List<String> = emptyList(),
    val icon: String? = null,
    val owner: String = "",
    val visibility: String = "",
    val description: String = "",
) {
    companion object {
        fun from(d: JsonElement?): Multi = Multi(
            name = d.s("name"),
            displayName = d.os("display_name") ?: d.s("name"),
            path = d.s("path").trimEnd('/'),
            subreddits = d["subreddits"].arr().orEmpty().map { it.s("name") },
            icon = cleanImg(d.os("icon_url")),
            owner = d.s("owner"),
            visibility = d.s("visibility"),
            description = d.s("description_md"),
        )
    }
}

/** One item of a mixed listing (profiles, saved, search). */
sealed interface Thing {
    data class P(val post: Post) : Thing
    data class C(val comment: Comment) : Thing
    data class S(val sub: Subreddit) : Thing
    data class U(val user: User) : Thing
    data class Msg(val message: Message) : Thing
}

/** A page of a listing and the cursor for the next one. */
data class Listing(val items: List<Thing> = emptyList(), val after: String? = null)

fun listing(v: JsonElement?): Listing {
    val data = v["data"] ?: v
    val items = data["children"].arr().orEmpty().mapNotNull { c ->
        val d = c["data"] ?: return@mapNotNull null
        when (c["kind"].str()) {
            "t3" -> Thing.P(Post.from(d))
            "t1" -> Thing.C(Comment.from(d))
            "t5" -> Thing.S(Subreddit.from(d))
            "t2" -> Thing.U(User.from(d))
            "t4" -> Thing.Msg(Message.from(d))
            else -> null
        }
    }
    return Listing(items, data["after"].str()?.takeIf { it.isNotEmpty() })
}
