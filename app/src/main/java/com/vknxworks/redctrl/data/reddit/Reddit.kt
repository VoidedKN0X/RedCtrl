package com.vknxworks.redctrl.data.reddit

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.SecureRandom
import java.util.Base64

/*
 * Reddit's official API (oauth.reddit.com) as an "installed app", the same way as RedCtrl for Linux
 * (src/reddit/mod.rs and auth.rs): your own client id (made at reddit.com/prefs/apps), a refresh token after you
 * sign in, or application-only tokens for reading without an account. Access tokens are renewed by themselves;
 * Reddit's rate-limit headers are respected (requests wait for the window to reset instead of going over); the
 * User-Agent follows Reddit's rules.
 */

/** Why a call failed, in a form the screens turn into words ([com.vknxworks.redctrl.ui.humanize]). */
sealed class Problem(message: String = "") : Exception(message) {
    /** No client id yet. */
    class NotSetUp : Problem()
    /** Reddit signed you out (the app was removed or access was taken back). */
    class SignedOut : Problem()
    /** Needs an account. */
    class NeedAccount : Problem()
    /** The request window is used up for longer than a minute. */
    class RateLimited(val seconds: Long) : Problem()
    class TooMany : Problem()
    class Forbidden : Problem()
    class NotFound : Problem()
    class ServerTrouble : Problem()
    /** An error number without Reddit's words. */
    class Status(val status: Int) : Problem()
    /** Reddit's own words (shown as is, cut short). */
    class Said(text: String) : Problem(short(text))
    class NotUnderstood : Problem()
    class BadClientId : Problem()
    class Refused(val reason: String) : Problem(short(reason))
    class Denied : Problem()
    class WrongState : Problem()
    class NoCode : Problem()
    class NoRefreshToken : Problem()
    class PortInUse : Problem()
    class TookTooLong : Problem()
    class UploadFailed(val status: Int) : Problem()
    class Network(val kind: NetKind) : Problem()
}

enum class NetKind { OFFLINE, REFUSED, TIMEOUT, TLS, OTHER }

/** A server's text, cut to a length a message can show (a broken or hostile answer can be huge). */
fun short(s: String): String {
    val clean = s.trim().filter { c ->
        !c.isISOControl() && c != '‎' && c != '‏' && c !in '‪'..'‮' && c !in '⁦'..'⁩'
    }
    val cps = clean.codePointCount(0, clean.length)
    if (cps <= 80) return clean
    return clean.substring(0, clean.offsetByCodePoints(0, 80)) + "…"
}

/** One HTTP request. */
data class Req(
    val method: String,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val body: ByteArray? = null,
    val contentType: String? = null,
    val followRedirects: Boolean = true,
)

data class Resp(val status: Int, val headers: Map<String, String>, val body: ByteArray) {
    fun text(): String = String(body, Charsets.UTF_8)
    fun header(k: String): String? = headers[k.lowercase()]
}

/** Sends requests; [HttpTransport] in the app, a fake in tests. */
fun interface Transport {
    @Throws(IOException::class)
    fun send(req: Req): Resp
}

/** The phone's own HTTP stack (HttpURLConnection, gzip by itself). At most [maxBytes] of an answer are read. */
class HttpTransport(private val maxBytes: Int = 16 * 1024 * 1024) : Transport {
    /**
     * A request that carries your token (an Authorization header) never follows a redirect to another host: the
     * phone's HTTP stack would send the token along. Redirects within the same host over HTTPS are followed here by
     * hand; one to anywhere else comes back as it is (a 3xx answer), so the token stays with Reddit.
     */
    override fun send(req: Req): Resp {
        val credentialed = req.headers.keys.any { it.equals("Authorization", ignoreCase = true) }
        if (!credentialed || !req.followRedirects) return sendOnce(req)
        var cur = req.copy(followRedirects = false)
        repeat(5) {
            val resp = sendOnce(cur)
            val next = Redirects.sameHostTarget(cur.url, resp.status, resp.header("location")) ?: return resp
            // 303 (and 301/302 after a POST, as browsers do) turn into a GET without the body.
            cur = if (resp.status == 303 || (resp.status in 301..302 && cur.method == "POST")) cur.copy(method = "GET", url = next, body = null, contentType = null) else cur.copy(url = next)
        }
        return sendOnce(cur)
    }

    private fun sendOnce(req: Req): Resp {
        val c = URL(req.url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = req.method
            c.connectTimeout = 12_000
            c.readTimeout = 30_000
            c.instanceFollowRedirects = req.followRedirects
            c.useCaches = false
            req.headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            if (req.body != null) {
                c.doOutput = true
                req.contentType?.let { c.setRequestProperty("Content-Type", it) }
                c.setFixedLengthStreamingMode(req.body.size)
                c.outputStream.use { it.write(req.body) }
            }
            val status = c.responseCode
            val headers = c.headerFields.filterKeys { it != null }.mapKeys { it.key.lowercase() }.mapValues { it.value.firstOrNull() ?: "" }
            val stream: InputStream? = if (status >= 400) c.errorStream else runCatching { c.inputStream }.getOrNull()
            val body = stream?.use { readCapped(it, maxBytes) } ?: ByteArray(0)
            return Resp(status, headers, body)
        } finally {
            c.disconnect()
        }
    }

    private fun readCapped(input: InputStream, max: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > max) throw IOException("answer too big")
        }
        return out.toByteArray()
    }
}

/** Where a redirect may be followed with credentials: only to the same host, over HTTPS. */
object Redirects {
    fun sameHostTarget(from: String, status: Int, location: String?): String? {
        if (status !in setOf(301, 302, 303, 307, 308) || location.isNullOrBlank()) return null
        return try {
            val a = java.net.URI(from)
            val b = a.resolve(location.trim())
            val port = { u: java.net.URI -> if (u.port == -1) 443 else u.port }
            if (b.scheme.equals("https", true) && a.scheme.equals("https", true) && b.host != null && b.host.equals(a.host, true) && port(a) == port(b)) b.toString() else null
        } catch (e: Exception) {
            null
        }
    }
}

/** The signed-in account (kept encrypted on this phone, never in a settings file). */
@Serializable
data class Account(
    val clientId: String = "",
    val refreshToken: String = "",
    val username: String = "",
    val icon: String = "",
)

/** Where the account is kept. */
interface AccountStore {
    fun load(): Account?
    fun save(a: Account?)
}

/** Reddit's request window: requests left and when it resets. */
class RateWindow(private val clock: () -> Long = System::currentTimeMillis) {
    private var remaining = 0.0
    private var resetAt = 0L
    private var used = 0.0
    private var known = false

    /** (used, remaining, seconds to reset), for Settings → Reddit connection. */
    @Synchronized
    fun status(): Triple<Int, Int, Long>? = if (!known) null else Triple(used.toInt(), remaining.toInt(), ((resetAt - clock()) / 1000).coerceAtLeast(0))

    /** Remembers X-Ratelimit-Remaining / -Reset / -Used. */
    @Synchronized
    fun note(remaining: String?, reset: String?, used: String?) {
        val rem = remaining?.trim()?.toDoubleOrNull() ?: return
        val rs = reset?.trim()?.toDoubleOrNull() ?: return
        this.remaining = rem
        this.resetAt = clock() + (rs.coerceAtLeast(0.0) * 1000).toLong()
        this.used = used?.trim()?.toDoubleOrNull() ?: 0.0
        known = true
    }

    /** Milliseconds to wait before the next request (0: go now, and it's counted). */
    @Synchronized
    fun take(): Long {
        if (!known) return 0
        if (remaining < 1.0) {
            val left = resetAt - clock()
            if (left <= 0) {
                known = false
                return 0
            }
            return left
        }
        // Counted now, so parallel requests don't all go out on the last one.
        remaining -= 1.0
        return 0
    }
}

/** Where the API lives: Reddit, or (debug builds only) a local mock. */
data class Endpoints(val oauth: String = "https://oauth.reddit.com", val www: String = "https://www.reddit.com")

/**
 * The connection to Reddit: tokens, the request window and every call ([RedditApi] has the calls). One per app.
 */
class Reddit(
    private val transport: Transport,
    private val store: AccountStore,
    private val settingsClientId: () -> String,
    private val deviceId: () -> String,
    private val version: String,
    @Volatile var endpoints: Endpoints = Endpoints(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    val json = Json { ignoreUnknownKeys = true }
    val window = RateWindow(clock)

    private class Token(val value: String, val until: Long, val user: Boolean)

    @Volatile private var token: Token? = null
    private val refreshing = Mutex()
    private val accountLock = Any()
    @Volatile private var accountRead = false
    @Volatile private var cachedAccount: Account? = null

    /** Changes when you sign in or out (the screens watch it). */
    val accountFlow = kotlinx.coroutines.flow.MutableStateFlow<Account?>(null)

    fun account(): Account? {
        if (!accountRead) synchronized(accountLock) {
            if (!accountRead) {
                cachedAccount = runCatching { store.load() }.getOrNull()?.takeIf { it.refreshToken.isNotEmpty() }
                accountRead = true
                accountFlow.value = cachedAccount
            }
        }
        return cachedAccount
    }

    val signedIn: Boolean get() = account() != null
    val username: String? get() = account()?.username?.takeIf { it.isNotEmpty() }

    private fun keep(a: Account?) {
        synchronized(accountLock) {
            runCatching { store.save(a) }
            cachedAccount = a
            accountRead = true
            accountFlow.value = a
        }
        token = null
    }

    /** The client id to use: the account's, else the one in the settings. */
    fun clientId(): String = account()?.clientId?.takeIf { it.isNotEmpty() } ?: settingsClientId()

    /** `android:com.vknxworks.redctrl:0.1.0 (by /u/name)` once we know who you are (Reddit's API rules). */
    fun userAgent(): String {
        val who = username
        return if (who != null) "android:$APP_ID:$version (by /u/$who)" else "android:$APP_ID:$version"
    }

    /** After changing the client id: tokens of the old one go. */
    fun clientChanged() {
        token = null
    }

    /** Updates the account picture once it's known. */
    fun setIcon(icon: String) {
        val a = account() ?: return
        if (a.icon != icon) keep(a.copy(icon = icon))
    }

    /** Forgets the account without asking Reddit ("Forgot PIN?"). */
    fun forget() = keep(null)

    // ---------- tokens ----------

    private fun basic(clientId: String) = "Basic " + Base64.getEncoder().encodeToString("$clientId:".toByteArray())

    private fun form(vararg pairs: Pair<String, String>): ByteArray = formOf(pairs.toList())

    fun formOf(pairs: List<Pair<String, String>>): ByteArray =
        pairs.joinToString("&") { (k, v) -> enc(k) + "=" + enc(v) }.toByteArray(Charsets.UTF_8)

    private fun send(req: Req): Resp = try {
        transport.send(req)
    } catch (e: java.net.UnknownHostException) {
        throw Problem.Network(NetKind.OFFLINE)
    } catch (e: java.net.ConnectException) {
        throw Problem.Network(if (e.message?.contains("refused", true) == true) NetKind.REFUSED else NetKind.OFFLINE)
    } catch (e: java.net.SocketTimeoutException) {
        throw Problem.Network(NetKind.TIMEOUT)
    } catch (e: javax.net.ssl.SSLException) {
        throw Problem.Network(NetKind.TLS)
    } catch (e: IOException) {
        throw Problem.Network(NetKind.OTHER)
    }

    private fun tokenRequest(clientId: String, body: ByteArray): JsonElement {
        val r = send(
            Req(
                "POST", "${endpoints.www}/api/v1/access_token",
                mapOf("User-Agent" to userAgent(), "Authorization" to basic(clientId)),
                body, "application/x-www-form-urlencoded",
            ),
        )
        val v = runCatching { json.parseToJsonElement(r.text()) }.getOrDefault(JsonNull)
        val err = v["error"].str() ?: v["error"].long()?.toString()
        if (err != null) {
            if (err == "invalid_grant" || err == "401") throw Problem.SignedOut()
            throw when (err) {
                "unsupported_grant_type", "invalid_client", "unauthorized_client" -> Problem.BadClientId()
                else -> Problem.Refused(err)
            }
        }
        if (r.status !in 200..299 || v["access_token"] == null) {
            throw when (r.status) {
                401 -> Problem.BadClientId()
                in 200..299 -> Problem.NotUnderstood()
                in 500..599 -> Problem.ServerTrouble()
                else -> Problem.Status(r.status)
            }
        }
        return v
    }

    private fun keepToken(v: JsonElement, user: Boolean): String {
        val value = v["access_token"].str() ?: ""
        val secs = v["expires_in"].long() ?: 3600
        token = Token(value, clock() + (secs - 90).coerceAtLeast(30) * 1000, user)
        return value
    }

    /** A valid access token: the cached one, a renewed one for the account, or an application-only one. */
    suspend fun accessToken(force: Boolean): String {
        val wantUser = account() != null
        fun cached(): String? = token?.takeIf { !force && it.until > clock() && it.user == wantUser }?.value
        cached()?.let { return it }
        return refreshing.withLock {
            if (!force) cached()?.let { return@withLock it }
            withContext(Dispatchers.IO) {
                val a = account()
                if (a != null) {
                    try {
                        keepToken(tokenRequest(a.clientId, form("grant_type" to "refresh_token", "refresh_token" to a.refreshToken)), true)
                    } catch (e: Problem.SignedOut) {
                        keep(null)
                        throw e
                    }
                } else {
                    val cid = clientId()
                    if (cid.isEmpty()) throw Problem.NotSetUp()
                    keepToken(tokenRequest(cid, form("grant_type" to "https://oauth.reddit.com/grants/installed_client", "device_id" to deviceId())), false)
                }
            }
        }
    }

    /** The page that asks you to allow RedCtrl, for [state]. */
    fun authorizeUrl(clientId: String, state: String): String =
        "${endpoints.www}/api/v1/authorize.compact?" + listOf(
            "client_id" to clientId, "response_type" to "code", "state" to state, "redirect_uri" to REDIRECT_URI,
            "duration" to "permanent", "scope" to SCOPES,
        ).joinToString("&") { (k, v) -> enc(k) + "=" + enc(v) }

    /** Swaps the code for tokens, finds out who you are and keeps the account. */
    suspend fun finishSignIn(clientId: String, code: String): Account = withContext(Dispatchers.IO) {
        val v = tokenRequest(clientId, form("grant_type" to "authorization_code", "code" to code, "redirect_uri" to REDIRECT_URI))
        val refresh = v["refresh_token"].str() ?: ""
        if (refresh.isEmpty()) throw Problem.NoRefreshToken()
        val access = v["access_token"].str() ?: ""
        val r = send(Req("GET", "${endpoints.oauth}/api/v1/me?raw_json=1", mapOf("User-Agent" to userAgent(), "Authorization" to "bearer $access")))
        val me = runCatching { json.parseToJsonElement(r.text()) }.getOrDefault(JsonNull)
        val a = Account(clientId, refresh, me.s("name"), me["icon_img"].str()?.substringBefore('?') ?: "")
        keep(a)
        keepToken(v, true)
        a
    }

    /** Signs out: tells Reddit to forget the refresh token, then forgets it here. */
    suspend fun signOut() = withContext(Dispatchers.IO) {
        account()?.let { a ->
            runCatching {
                send(
                    Req(
                        "POST", "${endpoints.www}/api/v1/revoke_token",
                        mapOf("User-Agent" to userAgent(), "Authorization" to basic(a.clientId)),
                        form("token" to a.refreshToken, "token_type_hint" to "refresh_token"), "application/x-www-form-urlencoded",
                    ),
                )
            }
        }
        keep(null)
    }

    // ---------- requests ----------

    sealed interface Body {
        data object None : Body
        data class Form(val pairs: List<Pair<String, String>>) : Body
        data class Json(val value: JsonElement) : Body
    }

    /** Calls the API with the current token (renewing it when needed, once more after a 401). */
    suspend fun call(method: String, path: String, query: List<Pair<String, String>> = emptyList(), body: Body = Body.None): JsonElement {
        var retried = false
        while (true) {
            val tok = accessToken(retried)
            val wait = window.take()
            if (wait > 60_000) throw Problem.RateLimited(wait / 1000)
            if (wait > 0) delay(wait)
            val base = if (path.startsWith("http")) path else endpoints.oauth + path
            val q = (query + ("raw_json" to "1")).joinToString("&") { (k, v) -> enc(k) + "=" + enc(v) }
            val url = base + (if (base.contains('?')) "&" else "?") + q
            val headers = mapOf("User-Agent" to userAgent(), "Authorization" to "bearer $tok")
            val req = when (body) {
                Body.None -> Req(method, url, headers)
                is Body.Form -> Req(method, url, headers, formOf(body.pairs), "application/x-www-form-urlencoded")
                is Body.Json -> Req(method, url, headers, body.value.toString().toByteArray(), "application/json")
            }
            val r = withContext(Dispatchers.IO) { send(req) }
            window.note(r.header("x-ratelimit-remaining"), r.header("x-ratelimit-reset"), r.header("x-ratelimit-used"))
            if (r.status == 401 && !retried) {
                retried = true
                continue
            }
            val text = r.text()
            if (r.status == 429) throw Problem.TooMany()
            if (r.status !in 200..299) {
                // Reddit's own texts for these ("Not Found", "Forbidden", …) are English only.
                when (r.status) {
                    403 -> throw Problem.Forbidden()
                    404 -> throw Problem.NotFound()
                    in 500..599 -> throw Problem.ServerTrouble()
                }
                val v = runCatching { json.parseToJsonElement(text) }.getOrNull()
                val msg = v.os("message") ?: v.os("explanation") ?: v.os("reason")
                throw if (msg != null) Problem.Said(msg) else Problem.Status(r.status)
            }
            if (text.isBlank()) return JsonNull
            val v = runCatching { json.parseToJsonElement(text) }.getOrNull()
                ?.takeIf { it is kotlinx.serialization.json.JsonObject || it is kotlinx.serialization.json.JsonArray } ?: throw Problem.NotUnderstood()
            checkJsonErrors(v)
            return v
        }
    }

    suspend fun get(path: String, query: List<Pair<String, String>> = emptyList()): JsonElement = call("GET", path, query)

    suspend fun post(path: String, form: List<Pair<String, String>>): JsonElement = call("POST", path, body = Body.Form(form))

    /** Sends [req] as is (picture uploads, share links), with the app's User-Agent. */
    suspend fun raw(req: Req): Resp = withContext(Dispatchers.IO) { send(req.copy(headers = req.headers + ("User-Agent" to userAgent()))) }

    companion object {
        const val APP_ID = "com.vknxworks.redctrl"

        /** The redirect address to register with the Reddit app (exactly this, the same as on Linux). */
        const val REDIRECT_URI = "http://127.0.0.1:65010/authorize_callback"
        const val REDIRECT_PORT = 65010

        /** What RedCtrl asks to be allowed (Reddit shows these on its sign-in page). */
        const val SCOPES = "identity edit flair history mysubreddits privatemessages read report save submit subscribe vote wikiread account"

        fun enc(s: String): String = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

        /** A client id looks like Reddit's: 10-40 letters, digits, - and _. */
        fun validClientId(s: String): Boolean {
            val t = s.trim()
            return t.length in 10..40 && t.all { (it.isLetterOrDigit() && it.code < 128) || it == '-' || it == '_' }
        }

        private val random = SecureRandom()

        fun randomId(n: Int): String {
            val a = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
            return (1..n).map { a[random.nextInt(a.length)] }.joinToString("")
        }

        fun newState(): String = randomId(24)

        /** The code from the address Reddit sends you back to (`?state=…&code=…` or `?error=…`). */
        fun parseRedirect(addr: String, state: String): String {
            var q = addr.substringAfter('?', addr)
            q = q.substringBefore('#')
            var code: String? = null
            var gotState: String? = null
            var error: String? = null
            for (part in q.split('&')) {
                val k = part.substringBefore('=')
                val v = runCatching { java.net.URLDecoder.decode(part.substringAfter('=', ""), "UTF-8") }.getOrDefault("")
                when (k) {
                    "code" -> code = v
                    "state" -> gotState = v
                    "error" -> error = v
                }
            }
            error?.let { throw if (it == "access_denied") Problem.Denied() else Problem.Refused(it) }
            if (gotState != state) throw Problem.WrongState()
            return code?.takeIf { it.isNotEmpty() } ?: throw Problem.NoCode()
        }

        /** `{"json": {"errors": [["RATELIMIT", "you are doing that too much…", "ratelimit"]]}}` */
        fun checkJsonErrors(v: JsonElement) {
            val e = v.at("/json/errors").arr()?.firstOrNull() ?: return
            throw Problem.Said(e[1].str() ?: e[0].str() ?: "error")
        }
    }
}
