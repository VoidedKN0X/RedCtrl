package com.vknxworks.redctrl.data.reddit

import java.net.URI
import java.net.URLDecoder

/**
 * Reddit addresses opened in the app: reddit.com (www., old., new., np., m., i.), redd.it short links, the
 * reddit: scheme (reddit://r/x, reddit:/u/y) and bare "r/x", "u/y". The same rules as RedCtrl for Linux
 * (src/reddit/links.rs).
 */
sealed interface Target {
    /** A subreddit (or several joined with +), with a sort when the address has one. */
    data class Subreddit(val name: String, val sort: String? = null) : Target
    /** A post by id, optionally one comment in it (the thread from there) and the context depth. */
    data class Post(val id: String, val comment: String? = null, val context: Int? = null) : Target
    data class User(val name: String) : Target
    data class Multi(val user: String, val name: String) : Target
    data class Search(val query: String, val within: String? = null) : Target
    /** A share link (/r/x/s/abc) that only Reddit can resolve: followed to where it points. */
    data class Share(val url: String) : Target
    data object Inbox : Target
    data class Submit(val subreddit: String? = null) : Target
    /** A picture or video file on Reddit's servers. */
    data class Media(val url: String) : Target
    data object Home : Target
}

object Links {
    private val HOSTS = setOf(
        "reddit.com", "old.reddit.com", "new.reddit.com", "np.reddit.com", "m.reddit.com", "i.reddit.com", "sh.reddit.com",
        "amp.reddit.com", "redd.it", "i.redd.it", "v.redd.it", "preview.redd.it",
    )

    fun hostOk(h: String): Boolean = h.removePrefix("www.") in HOSTS

    private val SORTS = setOf("hot", "new", "top", "rising", "controversial", "best")

    /** Is [link] something this app opens? */
    fun parse(link: String): Target? {
        val l = link.trim()
        if (l.startsWith("r/") || l.startsWith("/r/") || l.startsWith("u/") || l.startsWith("/u/")) {
            return pathTarget("/" + l.trimStart('/'), "")
        }
        val (rest, schemeApp) = when {
            l.startsWith("reddit://") -> "https://www.reddit.com/" + l.removePrefix("reddit://") to true
            l.startsWith("reddit:") -> "https://www.reddit.com/" + l.removePrefix("reddit:").trimStart('/') to true
            else -> l to false
        }
        val u = runCatching { URI(rest) }.getOrNull() ?: return null
        if (u.scheme?.lowercase() !in setOf("http", "https")) return null
        val host = u.host?.lowercase() ?: return null
        if (!schemeApp && !hostOk(host)) return null
        val path = u.rawPath?.let { runCatching { URLDecoder.decode(it.replace("+", "%2B"), "UTF-8") }.getOrDefault(it) } ?: ""
        val query = u.rawQuery ?: ""
        when (host) {
            "i.redd.it", "preview.redd.it" -> return Target.Media(l)
            "v.redd.it" -> {
                // v.redd.it/<id> is a post's video: open the post.
                val id = path.trim('/').substringBefore('/')
                return if (id.isNotEmpty()) Target.Share("https://v.redd.it/$id") else null
            }
            "redd.it" -> {
                val id = path.trim('/')
                return if (id.isNotEmpty() && id.all { it.isLetterOrDigit() && it.code < 128 }) Target.Post(id.lowercase()) else null
            }
        }
        return pathTarget(path, query)
    }

    private fun query(q: String, k: String): String? = q.split('&').firstNotNullOfOrNull { part ->
        val (a, b) = part.split('=', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
        if (runCatching { URLDecoder.decode(a, "UTF-8") }.getOrDefault(a) == k) runCatching { URLDecoder.decode(b, "UTF-8") }.getOrDefault(b) else null
    }

    private fun pathTarget(path: String, q: String): Target? {
        val p = path.split('/').filter { it.isNotEmpty() }
        val trimmed = path.trimEnd('/')
        fun isUser(s: String) = s == "u" || s == "user"
        return when {
            p.isEmpty() -> Target.Home
            p.size == 1 && p[0] in SORTS -> Target.Home
            p.size >= 2 && p[0] == "comments" -> Target.Post(p[1], p.getOrNull(3)?.takeIf { it.isNotEmpty() }, query(q, "context")?.toIntOrNull())
            p.size >= 4 && p[0] == "r" && p[2] == "comments" -> Target.Post(p[3], p.getOrNull(5)?.takeIf { it.isNotEmpty() }, query(q, "context")?.toIntOrNull())
            p.size == 4 && p[0] == "r" && p[2] == "s" -> Target.Share("https://www.reddit.com$trimmed")
            p.size >= 3 && p[0] == "r" && p[2] == "search" -> Target.Search(query(q, "q") ?: "", p[1])
            p.size == 3 && p[0] == "r" && p[2] == "submit" -> Target.Submit(p[1])
            p.size >= 3 && p[0] == "r" && (p[2] == "wiki" || p[2] == "about") -> Target.Subreddit(p[1])
            p.size >= 3 && p[0] == "r" && p[2] in SORTS -> Target.Subreddit(p[1], p[2])
            p.size >= 2 && p[0] == "r" -> Target.Subreddit(p[1])
            p.size >= 4 && isUser(p[0]) && p[2] == "m" -> Target.Multi(p[1], p[3])
            p.size >= 4 && isUser(p[0]) && p[2] == "comments" -> Target.Post(p[3], p.getOrNull(5))
            p.size == 4 && isUser(p[0]) && p[2] == "s" -> Target.Share("https://www.reddit.com$trimmed")
            p.size >= 2 && isUser(p[0]) -> Target.User(p[1])
            p[0] == "search" -> Target.Search(query(q, "q") ?: "")
            p[0] == "message" -> Target.Inbox
            p.size == 1 && p[0] == "submit" -> Target.Submit()
            p.size == 2 && (p[0] == "gallery" || p[0] == "video") -> Target.Post(p[1])
            p.size == 1 && p[0].length in 5..8 && p[0].all { it.isLetterOrDigit() && it.code < 128 } -> Target.Post(p[0])
            else -> null
        }
    }
}
