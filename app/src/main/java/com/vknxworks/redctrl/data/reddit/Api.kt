package com.vknxworks.redctrl.data.reddit

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Where a feed comes from. */
sealed interface Feed {
    /** Your home feed (signed in), or Reddit's front page without an account. */
    data object Home : Feed
    data object Popular : Feed
    data object All : Feed
    data class Sub(val name: String) : Feed
    /** A multireddit by its path ("/user/alex/m/news"). */
    data class Multi(val path: String) : Feed
    data class User(val name: String, val what: String) : Feed
    data object Saved : Feed
    data object Hidden : Feed
    data object Upvoted : Feed
}

/** "best", "hot", "new", "top", "rising", "controversial"; [t] for top and controversial. */
data class Sort(val by: String = "best", val t: String = "day")

/** The Reddit API calls the app makes (docs: reddit.com/dev/api), the same as RedCtrl for Linux (src/reddit/api.rs). */
class RedditApi(val r: Reddit) {
    companion object {
        const val PAGE = 25
        val SORTS = listOf("best", "hot", "new", "top", "rising", "controversial")
        val TIMES = listOf("hour", "day", "week", "month", "year", "all")
        val COMMENT_SORTS = listOf("confidence", "top", "new", "controversial", "old", "qa", "random")
        val SEARCH_SORTS = listOf("relevance", "hot", "top", "new", "comments")
        val INBOX = listOf("inbox", "unread", "messages", "comments", "selfreply", "mentions", "sent")

        /** The path and query of one page of [feed] (pure, for tests). */
        fun feedRequest(feed: Feed, sort: Sort, after: String?, signedIn: Boolean, me: String?): Pair<String, List<Pair<String, String>>> {
            val by = sort.by
            // "best" only exists for the home feed.
            val subBy = if (by == "best") "hot" else by
            fun mine(): String = me ?: throw Problem.NeedAccount()
            val path = when (feed) {
                Feed.Home -> if (signedIn) "/$by" else "/$subBy"
                Feed.Popular -> "/r/popular/$subBy"
                Feed.All -> "/r/all/$subBy"
                is Feed.Sub -> "/r/${feed.name}/$subBy"
                is Feed.Multi -> "${feed.path.trimEnd('/')}/$subBy"
                is Feed.User -> "/user/${feed.name}/${feed.what}"
                Feed.Saved -> "/user/${mine()}/saved"
                Feed.Hidden -> "/user/${mine()}/hidden"
                Feed.Upvoted -> "/user/${mine()}/upvoted"
            }
            val q = mutableListOf("limit" to PAGE.toString(), "sr_detail" to "1")
            after?.let { q += "after" to it }
            if (feed is Feed.User) q += "sort" to (if (by in SORTS && by != "best" && by != "rising") by else "new")
            if (by == "top" || by == "controversial") q += "t" to sort.t
            return path to q
        }
    }

    private fun me(): String = r.username ?: throw Problem.NeedAccount()

    /** One page of a feed (never ads). */
    suspend fun feed(feed: Feed, sort: Sort, after: String?): Listing {
        val (path, q) = feedRequest(feed, sort, after, r.signedIn, r.username)
        val l = listing(r.get(path, q))
        return l.copy(items = l.items.filterNot { it is Thing.P && it.post.promoted })
    }

    /** A post and its comments ([comment]: just the thread from that comment, with [context] parents). */
    suspend fun comments(id: String, sort: String, comment: String?, context: Int?): Pair<Post, List<Node>> {
        val path = if (comment != null) "/comments/$id/_/$comment" else "/comments/$id"
        val q = mutableListOf("sort" to sort, "limit" to "200", "sr_detail" to "1")
        context?.let { q += "context" to it.toString() }
        val v = r.get(path, q)
        val arr = v.arr() ?: throw Problem.NotUnderstood()
        val post = arr.firstOrNull()?.at("/data/children/0/data")?.let { Post.from(it) } ?: throw Problem.NotFound()
        val n = arr.getOrNull(1)?.at("/data/children").arr()?.let { nodes(it) }.orEmpty()
        return post to n
    }

    /** The comments behind a "load more" (at most 100 ids per call). */
    suspend fun moreChildren(link: String, children: List<String>, sort: String): List<Node> {
        val out = mutableListOf<Node>()
        for (chunk in children.chunked(100)) {
            val v = r.get("/api/morechildren", listOf("api_type" to "json", "link_id" to link, "children" to chunk.joinToString(","), "sort" to sort, "limit_children" to "false"))
            out += treeFromFlat(v.at("/json/data/things").arr().orEmpty())
        }
        return out
    }

    /** 1 up, -1 down, 0 none. */
    suspend fun vote(fullname: String, dir: Int) { r.post("/api/vote", listOf("id" to fullname, "dir" to dir.toString())) }

    suspend fun save(fullname: String, on: Boolean) { r.post(if (on) "/api/save" else "/api/unsave", listOf("id" to fullname)) }

    suspend fun hide(fullname: String, on: Boolean) { r.post(if (on) "/api/hide" else "/api/unhide", listOf("id" to fullname)) }

    /** Replies to a post (t3), comment (t1) or message (t4); returns the new comment. */
    suspend fun reply(parent: String, text: String): Comment? =
        r.post("/api/comment", listOf("api_type" to "json", "thing_id" to parent, "text" to text)).at("/json/data/things/0/data")?.let { Comment.from(it) }

    /** Returns the edited thing's data (body_html or selftext_html). */
    suspend fun edit(fullname: String, text: String): JsonElement? =
        r.post("/api/editusertext", listOf("api_type" to "json", "thing_id" to fullname, "text" to text)).at("/json/data/things/0/data")

    suspend fun delete(fullname: String) { r.post("/api/del", listOf("id" to fullname)) }

    suspend fun report(fullname: String, reason: String, subRule: Boolean) {
        r.post("/api/report", listOf("api_type" to "json", "thing_id" to fullname, "reason" to reason, (if (subRule) "rule_reason" else "site_reason") to reason))
    }

    /** Marks your own post NSFW or spoiler, or takes the mark off. */
    suspend fun mark(fullname: String, nsfw: Boolean, on: Boolean) {
        val path = if (nsfw) (if (on) "/api/marknsfw" else "/api/unmarknsfw") else (if (on) "/api/spoiler" else "/api/unspoiler")
        r.post(path, listOf("id" to fullname))
    }

    suspend fun about(sub: String): Subreddit = Subreddit.from(r.get("/r/$sub/about")["data"])

    suspend fun rules(sub: String): Pair<List<Rule>, List<String>> = rules(r.get("/r/$sub/about/rules"))

    suspend fun linkFlairs(sub: String): List<Flair> = flairs(r.get("/r/$sub/api/link_flair_v2"))

    suspend fun subscribe(sub: String, on: Boolean) {
        r.post("/api/subscribe", listOf("action" to (if (on) "sub" else "unsub"), "sr_name" to sub, "skip_initial_defaults" to "true"))
    }

    /** Every subreddit you follow (all pages), by name. */
    suspend fun subscriptions(): List<Subreddit> {
        val out = mutableListOf<Subreddit>()
        var after: String? = null
        repeat(20) {
            val q = mutableListOf("limit" to "100")
            after?.let { q += "after" to it }
            val l = listing(r.get("/subreddits/mine/subscriber", q))
            out += l.items.filterIsInstance<Thing.S>().map { it.sub }
            after = l.after ?: return out.sortedBy { it.name.lowercase() }
        }
        return out.sortedBy { it.name.lowercase() }
    }

    /** Reddit's popular communities (Communities without an account). */
    suspend fun popularSubs(): List<Subreddit> = listing(r.get("/subreddits/popular", listOf("limit" to "50"))).items.filterIsInstance<Thing.S>().map { it.sub }

    suspend fun multis(): List<Multi> = r.get("/api/multi/mine", listOf("expand_srs" to "false")).arr().orEmpty().mapNotNull { m -> m["data"]?.let { Multi.from(it) } }

    /** Makes a private multireddit ([name] becomes its path). */
    suspend fun createMulti(name: String, subs: List<String>) {
        val user = me()
        val slug = name.filter { (it.isLetterOrDigit() && it.code < 128) || it == '_' }.take(50).lowercase()
        val model = buildJsonObject {
            put("display_name", name)
            put("visibility", "private")
            put("subreddits", buildJsonArray { subs.forEach { s -> add(buildJsonObject { put("name", s) }) } })
        }
        r.post("/api/multi/user/$user/m/$slug", listOf("model" to model.toString()))
    }

    suspend fun deleteMulti(path: String) { r.call("DELETE", "/api/multi$path") }

    suspend fun multiAdd(path: String, sub: String, on: Boolean) {
        val p = "/api/multi$path/r/$sub"
        if (on) r.call("PUT", p, body = Reddit.Body.Form(listOf("model" to buildJsonObject { put("name", sub) }.toString())))
        else r.call("DELETE", p)
    }

    /** Search: [kind] "link", "sr" or "user". */
    suspend fun search(q: String, kind: String, sort: String, t: String, within: String?, after: String?, nsfw: Boolean): Listing {
        val path = if (within != null) "/r/$within/search" else "/search"
        val query = mutableListOf("q" to q, "type" to kind, "limit" to PAGE.toString(), "sr_detail" to "1")
        if (kind == "link") {
            query += "sort" to sort
            query += "t" to t
        }
        if (within != null) query += "restrict_sr" to "1"
        if (nsfw) query += "include_over_18" to "on"
        after?.let { query += "after" to it }
        val l = listing(r.get(path, query))
        return l.copy(items = l.items.filterNot { it is Thing.P && it.post.promoted })
    }

    /** Subreddit names starting with [q] (the community pickers). */
    suspend fun autocomplete(q: String, nsfw: Boolean): List<Subreddit> =
        listing(r.get("/api/subreddit_autocomplete_v2", listOf("query" to q, "include_over_18" to nsfw.toString(), "include_profiles" to "false", "limit" to "10")))
            .items.filterIsInstance<Thing.S>().map { it.sub }

    suspend fun user(name: String): User = User.from(r.get("/user/$name/about")["data"])

    suspend fun meAbout(): User = User.from(r.get("/api/v1/me"))

    /** "inbox", "unread", "messages", "comments", "selfreply", "mentions", "sent". */
    suspend fun inbox(which: String, after: String?): Listing {
        val q = mutableListOf("limit" to PAGE.toString())
        after?.let { q += "after" to it }
        return inboxListing(r.get("/message/$which", q))
    }

    /** An inbox page: comments in it (replies, mentions) read as messages, so their kind is kept. */
    private fun inboxListing(v: JsonElement): Listing {
        val l = listing(v)
        val raw = (v["data"] ?: v)["children"].arr().orEmpty()
        val items = raw.mapIndexedNotNull { i, c ->
            if (c["kind"].str() == "t1") c["data"]?.let { Thing.Msg(Message.from(it).copy(wasComment = true, unread = it.b("new"))) } else l.items.getOrNull(i)
        }
        return l.copy(items = if (items.size == l.items.size) items else l.items)
    }

    /** Unread inbox items, without marking them read. */
    suspend fun unread(): List<Message> =
        inboxListing(r.get("/message/unread", listOf("limit" to "50", "mark" to "false"))).items.mapNotNull {
            when (it) {
                is Thing.Msg -> it.message
                is Thing.C -> Message.fromComment(it.comment, unread = true)
                else -> null
            }
        }

    suspend fun markRead(fullnames: List<String>, read: Boolean) {
        r.post(if (read) "/api/read_message" else "/api/unread_message", listOf("id" to fullnames.joinToString(",")))
    }

    suspend fun markAllRead() { r.post("/api/read_all_messages", emptyList()) }

    suspend fun compose(to: String, subject: String, text: String) {
        r.post("/api/compose", listOf("api_type" to "json", "to" to to, "subject" to subject, "text" to text))
    }

    /** Blocks someone: you no longer see them, they can't message you. */
    suspend fun blockUser(name: String) { r.post("/api/block_user", listOf("name" to name)) }

    suspend fun unblockUser(name: String) {
        val my = r.get("/api/v1/me")
        r.post("/api/unfriend", listOf("name" to name, "type" to "enemy", "container" to "t2_${my.s("id")}"))
    }

    /** The people you blocked. */
    suspend fun blocked(): List<String> = r.get("/prefs/blocked").at("/data/children").arr().orEmpty().map { it.s("name") }

    /** Your Reddit account's "show mature content" setting. */
    suspend fun setAccountNsfw(on: Boolean) {
        r.call("PATCH", "/api/v1/me/prefs", body = Reddit.Body.Json(buildJsonObject { put("over_18", JsonPrimitive(on)); put("search_include_over_18", JsonPrimitive(on)) }))
    }

    /** A new post. */
    data class Submission(
        val subreddit: String,
        val title: String,
        /** "self", "link" or "image". */
        val kind: String,
        val text: String = "",
        val url: String = "",
        val nsfw: Boolean = false,
        val spoiler: Boolean = false,
        val flairId: String = "",
        val flairText: String = "",
        val replies: Boolean = true,
    )

    /** Sends a post; returns its address when Reddit says it. */
    suspend fun submit(s: Submission): String? {
        val f = mutableListOf("api_type" to "json", "sr" to s.subreddit, "title" to s.title, "kind" to s.kind, "resubmit" to "true", "sendreplies" to s.replies.toString())
        if (s.kind == "self") f += "text" to s.text else f += "url" to s.url
        if (s.nsfw) f += "nsfw" to "true"
        if (s.spoiler) f += "spoiler" to "true"
        if (s.flairId.isNotEmpty()) {
            f += "flair_id" to s.flairId
            if (s.flairText.isNotEmpty()) f += "flair_text" to s.flairText
        }
        val v = r.post("/api/submit", f)
        return v.at("/json/data/url").str() ?: v.at("/json/data/user_submitted_page").str()
    }

    /**
     * Uploads a picture through Reddit's media asset flow: ask for an upload slot, send the file to the storage
     * address Reddit names, return the picture's address for an "image" post.
     */
    suspend fun uploadImage(name: String, mime: String, bytes: ByteArray): String {
        val v = r.post("/api/media/asset.json", listOf("filepath" to name, "mimetype" to mime))
        var action = v.at("/args/action").str() ?: throw Problem.NotUnderstood()
        // "//bucket.s3…": https (plain http only for a local test mock).
        if (action.startsWith("//")) action = (if (r.endpoints.oauth.startsWith("http://")) "http:" else "https:") + action
        val fields = v.at("/args/fields").arr().orEmpty().map { it.s("name") to it.s("value") }
        val key = fields.firstOrNull { it.first == "key" }?.second ?: ""
        val boundary = "----RedCtrl" + Reddit.randomId(16)
        val body = multipart(boundary, fields, name, mime, bytes)
        val resp = r.raw(Req("POST", action, emptyMap(), body, "multipart/form-data; boundary=$boundary"))
        if (resp.status !in 200..299) throw Problem.UploadFailed(resp.status)
        // The storage answers with XML: <Location>…</Location>.
        val text = resp.text()
        val loc = text.substringAfter("<Location>", "").substringBefore("</Location>", "")
        return if (loc.isNotEmpty()) Html.unescape(loc) else action.trimEnd('/') + "/" + key
    }

    /** Follows a share link (/r/x/s/abc, v.redd.it/<id>) to the address it points to, without downloading the page. */
    suspend fun resolve(link: String): String {
        var cur = link
        repeat(5) {
            val resp = r.raw(Req("HEAD", cur, followRedirects = false))
            val loc = resp.header("location") ?: return cur
            cur = java.net.URI(cur).resolve(loc).toString()
            if (Links.parse(cur) is Target.Post) return cur
        }
        return cur
    }
}

/** A multipart/form-data body: the text [fields], then the file. */
fun multipart(boundary: String, fields: List<Pair<String, String>>, fileName: String, mime: String, bytes: ByteArray): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    fun w(s: String) = out.write(s.toByteArray(Charsets.UTF_8))
    for ((k, v) in fields) {
        w("--$boundary\r\nContent-Disposition: form-data; name=\"${k.replace("\"", "")}\"\r\n\r\n$v\r\n")
    }
    w("--$boundary\r\nContent-Disposition: form-data; name=\"file\"; filename=\"${fileName.replace("\"", "")}\"\r\nContent-Type: $mime\r\n\r\n")
    out.write(bytes)
    w("\r\n--$boundary--\r\n")
    return out.toByteArray()
}
