package com.vknxworks.redctrl.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.annotation.StringRes
import com.vknxworks.redctrl.R
import com.vknxworks.redctrl.container
import com.vknxworks.redctrl.data.reddit.Links
import com.vknxworks.redctrl.data.reddit.NetKind
import com.vknxworks.redctrl.data.reddit.Problem
import com.vknxworks.redctrl.data.reddit.Target
import com.vknxworks.redctrl.ui.lock.AppLock
import com.vknxworks.redctrl.ui.nav.ImagesRoute
import com.vknxworks.redctrl.ui.nav.InboxRoute
import com.vknxworks.redctrl.ui.nav.MultiRoute
import com.vknxworks.redctrl.ui.nav.Navigator
import com.vknxworks.redctrl.ui.nav.PostRoute
import com.vknxworks.redctrl.ui.nav.SearchRoute
import com.vknxworks.redctrl.ui.nav.SubmitRoute
import com.vknxworks.redctrl.ui.nav.SubredditRoute
import com.vknxworks.redctrl.ui.nav.UserRoute
import com.vknxworks.redctrl.data.reddit.Image
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** A failure in plain words, the same everywhere. Addresses never show up in them. */
fun humanize(context: Context, e: Throwable): String {
    fun s(@StringRes id: Int, vararg a: Any) = context.getString(id, *a)
    return when (e) {
        is Problem.NotSetUp -> s(R.string.err_not_set_up)
        is Problem.SignedOut -> s(R.string.err_signed_out)
        is Problem.NeedAccount -> s(R.string.err_sign_in_to_see)
        is Problem.RateLimited -> s(R.string.err_rate_limited, e.seconds)
        is Problem.TooMany -> s(R.string.err_too_many)
        is Problem.Forbidden -> s(R.string.err_forbidden)
        is Problem.NotFound -> s(R.string.err_not_found)
        is Problem.ServerTrouble -> s(R.string.err_server)
        is Problem.Status -> s(R.string.err_status, e.status)
        is Problem.Said -> e.message ?: s(R.string.err_something)
        is Problem.NotUnderstood -> s(R.string.err_not_understood)
        is Problem.BadClientId -> s(R.string.err_bad_client_id)
        is Problem.Refused -> s(R.string.err_refused, e.reason)
        is Problem.Denied -> s(R.string.err_denied)
        is Problem.WrongState -> s(R.string.err_wrong_state)
        is Problem.NoCode -> s(R.string.err_no_code)
        is Problem.NoRefreshToken -> s(R.string.err_no_refresh)
        is Problem.PortInUse -> s(R.string.err_port_in_use)
        is Problem.TookTooLong -> s(R.string.err_took_too_long)
        is Problem.UploadFailed -> s(R.string.err_upload_failed, e.status)
        is Problem.Network -> if (networkBlocked(context)) s(R.string.err_background_data) else when (e.kind) {
            NetKind.OFFLINE -> s(R.string.err_offline)
            NetKind.REFUSED -> s(R.string.err_refused_conn)
            NetKind.TIMEOUT -> s(R.string.err_timeout)
            NetKind.TLS -> s(R.string.err_tls, s(R.string.err_certificate))
            NetKind.OTHER -> s(R.string.err_network)
        }
        else -> s(R.string.err_something)
    }
}

fun toast(context: Context, text: String) = Toast.makeText(context.applicationContext, text, Toast.LENGTH_SHORT).show()
fun toast(context: Context, @StringRes id: Int) = toast(context, context.getString(id))

/** "1 comment" / "5 comments": two plain strings (Linux has them as a pair), the number compact. */
fun plural(context: Context, @StringRes one: Int, @StringRes other: Int, n: Long): String =
    context.getString(if (n == 1L) one else other, Fmt.compact(context, n))

/** Copies [text] and says so. */
fun copy(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("RedCtrl", text).apply { description.extras = android.os.PersistableBundle().apply { putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE, true) } })
    toast(context, R.string.copied)
}

/** Opens a web address in the browser (or whichever app takes it). */
fun openUrl(context: Context, url: String) {
    try {
        AppLock.expectReturn()
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        toast(context, R.string.no_app_for_link)
    } catch (_: SecurityException) {
        toast(context, R.string.no_app_for_link)
    }
}

/** Android's share sheet with [text]. */
fun shareText(context: Context, text: String) {
    try {
        AppLock.expectReturn()
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        copy(context, text)
    }
}

/**
 * Opens a Reddit link in the app (from a post, another app, a notification or the clipboard); other links go to
 * the browser. Share links (/r/x/s/…) are followed to where they point.
 */
fun openLink(context: Context, nav: Navigator, link: String, scope: CoroutineScope? = null) {
    when (val t = Links.parse(link)) {
        Target.Home -> nav.home()
        is Target.Subreddit -> nav.navigate(SubredditRoute(t.name, t.sort))
        is Target.Post -> nav.navigate(PostRoute(t.id, t.comment, t.context ?: -1))
        is Target.User -> nav.navigate(UserRoute(t.name))
        is Target.Multi -> nav.navigate(MultiRoute("/user/${t.user}/m/${t.name}", t.name))
        is Target.Search -> nav.navigate(SearchRoute(t.query, t.within))
        Target.Inbox -> nav.navigate(InboxRoute)
        is Target.Submit -> nav.navigate(SubmitRoute(t.subreddit))
        is Target.Media -> {
            val u = t.url
            if (u.contains(".gif") || u.contains(".mp4")) openUrl(context, u) else showImages(context, nav, listOf(Image(url = u)), 0)
        }
        is Target.Share -> {
            val c = context.container
            (scope ?: c.appScope).launch {
                val to = runCatching { c.api.resolve(t.url) }.getOrNull()
                withContext(Dispatchers.Main) {
                    val target = to?.let { Links.parse(it) }
                    if (to != null && target != null && target !is Target.Share) openLink(context, nav, to) else openUrl(context, t.url)
                }
            }
        }
        null -> if (link.startsWith("http://") || link.startsWith("https://")) openUrl(context, link) else toast(context, R.string.not_a_reddit_link)
    }
}

/** The full-screen picture viewer with [images], starting at [start]. */
fun showImages(context: Context, nav: Navigator, images: List<Image>, start: Int) {
    if (images.isEmpty()) return
    val key = java.util.UUID.randomUUID().toString()
    context.container.galleries[key] = images to start
    nav.navigate(ImagesRoute(key))
}

/** Numbers and times in the phone's language: scores, member counts, ages (RedCtrl for Linux's fmt.rs). */
object Fmt {
    /** 1234 → "1234", 12345 → "12.3K", 1700000 → "1.7M" (the decimal sign of the language); negative too. */
    fun compact(context: Context, n: Long): String {
        val (num, unit) = compactParts(n) ?: return n.toString()
        val lang = context.resources.configuration.locales[0].language
        val s = if (lang == "en") num else num.replace('.', ',')
        return s + context.getString(unit.res)
    }

    enum class Unit(@StringRes val res: Int) { K(R.string.unit_k), M(R.string.unit_m), B(R.string.unit_b) }

    /** The number part ("12.3", "-1.7") and its unit, or null when the number is shown whole. */
    fun compactParts(n: Long): Pair<String, Unit>? {
        val neg = n < 0
        val a = if (n == Long.MIN_VALUE) Long.MAX_VALUE else kotlin.math.abs(n)
        val (v, unit) = when {
            a >= 1_000_000_000 -> a / 1e9 to Unit.B
            a >= 1_000_000 -> a / 1e6 to Unit.M
            a >= 10_000 -> a / 1e3 to Unit.K
            else -> return null
        }
        var s = if (v < 10.0) String.format(Locale.ROOT, "%.1f", v) else String.format(Locale.ROOT, "%.0f", v)
        s = s.removeSuffix(".0")
        return (if (neg) "-$s" else s) to unit
    }

    /** "3d", "5h", "2mo": Reddit's short ages. */
    fun shortAgo(context: Context, at: Long, now: Long = System.currentTimeMillis() / 1000): String {
        val d = (now - at).coerceAtLeast(0)
        val (n, unit) = when {
            d >= 365 * 86_400 -> d / (365 * 86_400) to R.string.age_y
            d >= 30 * 86_400 -> d / (30 * 86_400) to R.string.age_mo
            d >= 86_400 -> d / 86_400 to R.string.age_d
            d >= 3600 -> d / 3600 to R.string.age_h
            d >= 60 -> d / 60 to R.string.age_min
            else -> return context.getString(R.string.age_now)
        }
        return "$n${context.getString(unit)}"
    }

    /** "1:02:03" or "2:03". */
    fun clock(ms: Long): String {
        val total = (ms / 1000).coerceAtLeast(0)
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s) else String.format(Locale.ROOT, "%d:%02d", m, s)
    }

    /** A date like "14 Dec 2026" in the phone's language. */
    fun date(at: Long): String = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withZone(ZoneId.systemDefault()).format(Instant.ofEpochSecond(at))

    fun members(context: Context, n: Long) = plural(context, R.string.n_member, R.string.n_members, n)
    fun comments(context: Context, n: Long) = plural(context, R.string.n_comment, R.string.n_comments, n)
    fun points(context: Context, n: Long) = plural(context, R.string.n_point, R.string.n_points, n)
}

/**
 * Android's data saver (or the phone maker's background-data switch) blocks RedCtrl's network while it's not in
 * front. True when that is so right now.
 */
fun networkBlocked(context: Context): Boolean = runCatching {
    val cm = context.getSystemService(android.net.ConnectivityManager::class.java)
    cm.restrictBackgroundStatus == android.net.ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED ||
        @Suppress("DEPRECATION") (cm.activeNetworkInfo?.detailedState == android.net.NetworkInfo.DetailedState.BLOCKED)
}.getOrDefault(false)

/** RedCtrl's page in Android's settings (Mobile data → Background data, battery). */
fun openAppSettings(context: Context) {
    runCatching {
        AppLock.expectReturn()
        context.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
