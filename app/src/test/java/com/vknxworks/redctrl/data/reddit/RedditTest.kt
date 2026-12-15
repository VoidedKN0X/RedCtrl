package com.vknxworks.redctrl.data.reddit

import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.delay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket

/** The connection to Reddit against a fake transport: tokens, renewing, the request window, errors (RedCtrl for Linux's mock_test.rs, auth.rs and mod.rs tests). */
class RedditTest {
    private class Fake : Transport {
        val seen = mutableListOf<Req>()
        var handler: (Req) -> Resp = { Resp(404, emptyMap(), ByteArray(0)) }
        override fun send(req: Req): Resp {
            seen += req
            return handler(req)
        }
    }

    private class MemStore(var a: Account? = null) : AccountStore {
        override fun load() = a
        override fun save(a: Account?) { this.a = a }
    }

    private fun ok(body: String, headers: Map<String, String> = emptyMap()) = Resp(200, headers, body.toByteArray())

    private fun reddit(fake: Fake, store: MemStore = MemStore(), clientId: String = "testclient1234", now: () -> Long = System::currentTimeMillis) =
        Reddit(fake, store, { clientId }, { "device-id-0123456789abcdef" }, "0.1.0", Endpoints("http://mock", "http://mock"), now)

    @Test
    fun applicationOnlyTokenThenCall() = runBlocking {
        val fake = Fake()
        fake.handler = { r ->
            when {
                r.url.endsWith("/api/v1/access_token") -> ok("""{"access_token":"app-1","expires_in":3600}""")
                r.url.startsWith("http://mock/hot") -> ok("""{"data":{"after":null,"children":[{"kind":"t3","data":{"id":"p1","title":"x"}},{"kind":"t3","data":{"id":"ad","promoted":true}}]}}""", mapOf("x-ratelimit-remaining" to "99", "x-ratelimit-reset" to "500", "x-ratelimit-used" to "1"))
                else -> Resp(404, emptyMap(), ByteArray(0))
            }
        }
        val r = reddit(fake)
        val l = RedditApi(r).feed(Feed.Home, Sort("best"), null)
        assertEquals(1, l.items.size)
        val tokenReq = fake.seen[0]
        assertEquals("Basic dGVzdGNsaWVudDEyMzQ6", tokenReq.headers["Authorization"])
        val form = String(tokenReq.body!!)
        assertTrue(form.contains("grant_type=https%3A%2F%2Foauth.reddit.com%2Fgrants%2Finstalled_client"))
        assertTrue(form.contains("device_id=device-id-0123456789abcdef"))
        val call = fake.seen[1]
        assertEquals("bearer app-1", call.headers["Authorization"])
        assertEquals("android:com.vknxworks.redctrl:0.1.0", call.headers["User-Agent"])
        assertTrue(call.url.contains("raw_json=1") && call.url.contains("sr_detail=1") && call.url.contains("limit=25"))
        assertEquals(Triple(1, 99, 500L), r.window.status()?.let { Triple(it.first, it.second, (it.third + 1) / 100 * 100) })
    }

    @Test
    fun signedInRenewsAndRetriesAfter401() = runBlocking {
        val fake = Fake()
        var tokens = 0
        var calls = 0
        fake.handler = { r ->
            when {
                r.url.endsWith("/api/v1/access_token") -> { tokens++; ok("""{"access_token":"user-$tokens","expires_in":3600}""") }
                else -> { calls++; if (calls == 1) Resp(401, emptyMap(), ByteArray(0)) else ok("""{"name":"alex_test"}""") }
            }
        }
        val r = reddit(fake, MemStore(Account("testclient1234", "refresh-1", "alex_test")))
        r.get("/api/v1/me")
        assertEquals(2, tokens)
        assertTrue(String(fake.seen[0].body!!).contains("grant_type=refresh_token"))
        assertEquals("android:com.vknxworks.redctrl:0.1.0 (by /u/alex_test)", r.userAgent())
        assertEquals("bearer user-2", fake.seen.last().headers["Authorization"])
    }

    @Test
    fun revokedSignInForgetsTheAccount() = runBlocking {
        val fake = Fake()
        fake.handler = { ok("""{"error":"invalid_grant"}""") }
        val store = MemStore(Account("testclient1234", "refresh-1", "alex_test"))
        val r = reddit(fake, store)
        try {
            r.get("/api/v1/me")
            fail()
        } catch (e: Problem.SignedOut) {
        }
        assertNull(store.a)
        assertFalse(r.signedIn)
    }

    @Test
    fun notSetUpAndBadClientId() = runBlocking {
        val fake = Fake()
        try {
            reddit(fake, clientId = "").get("/hot")
            fail()
        } catch (e: Problem.NotSetUp) {
        }
        fake.handler = { Resp(401, emptyMap(), ByteArray(0)) }
        try {
            reddit(fake).get("/hot")
            fail()
        } catch (e: Problem.BadClientId) {
        }
    }

    @Test
    fun errorsInRedditsWords() = runBlocking {
        val fake = Fake()
        var status = 404
        var body = """{"message":"Not Found"}"""
        fake.handler = { r -> if (r.url.endsWith("access_token")) ok("""{"access_token":"a","expires_in":3600}""") else Resp(status, emptyMap(), body.toByteArray()) }
        val r = reddit(fake)
        suspend fun fails(): Throwable = runCatching { r.get("/x") }.exceptionOrNull()!!
        assertTrue(fails() is Problem.NotFound)
        status = 403; assertTrue(fails() is Problem.Forbidden)
        status = 503; assertTrue(fails() is Problem.ServerTrouble)
        status = 429; assertTrue(fails() is Problem.TooMany)
        status = 400; body = """{"explanation":"bad thing"}"""
        assertEquals("bad thing", fails().message)
        status = 200; body = """{"json":{"errors":[["RATELIMIT","you are doing that too much","ratelimit"]]}}"""
        assertEquals("you are doing that too much", fails().message)
        body = "<html>"
        assertTrue(fails() is Problem.NotUnderstood)
    }

    @Test
    fun windowWaitsAndRefusesLongWaits() = runBlocking {
        var now = 1_000_000L
        val w = RateWindow { now }
        assertEquals(0L, w.take())
        w.note("2", "30", "98")
        assertEquals(0L, w.take())
        assertEquals(0L, w.take())
        assertEquals(30_000L, w.take())
        now += 31_000
        assertEquals(0L, w.take())
        val fake = Fake()
        fake.handler = { r -> if (r.url.endsWith("access_token")) ok("""{"access_token":"a","expires_in":3600}""") else ok("{}", mapOf("x-ratelimit-remaining" to "0", "x-ratelimit-reset" to "300")) }
        val r = reddit(fake)
        r.get("/a")
        try {
            r.get("/b")
            fail()
        } catch (e: Problem.RateLimited) {
            assertTrue(e.seconds in 290..300)
        }
    }

    @Test
    fun redirectParsing() {
        assertEquals("XYZ", Reddit.parseRedirect("http://127.0.0.1:65010/authorize_callback?state=abc&code=XYZ#_", "abc"))
        assertTrue(runCatching { Reddit.parseRedirect("http://127.0.0.1:65010/authorize_callback?state=zzz&code=XYZ", "abc") }.exceptionOrNull() is Problem.WrongState)
        assertTrue(runCatching { Reddit.parseRedirect("http://127.0.0.1:65010/authorize_callback?state=abc&error=access_denied", "abc") }.exceptionOrNull() is Problem.Denied)
        assertTrue(runCatching { Reddit.parseRedirect("state=abc", "abc") }.exceptionOrNull() is Problem.NoCode)
    }

    @Test
    fun clientIds() {
        assertTrue(Reddit.validClientId("aB3dE5fG7hI9jK"))
        assertTrue(Reddit.validClientId(" p-q_r1234567890 "))
        assertFalse(Reddit.validClientId("short"))
        assertFalse(Reddit.validClientId("has space inside it"))
    }

    @Test
    fun authorizeHasEverything() {
        val u = reddit(Fake()).also { it.endpoints = Endpoints() }.authorizeUrl("abcdefghij1234", "st4te")
        assertTrue(u.startsWith("https://www.reddit.com/api/v1/authorize.compact?"))
        assertTrue(u.contains("client_id=abcdefghij1234"))
        assertTrue(u.contains("duration=permanent"))
        assertTrue(u.contains("redirect_uri=http%3A%2F%2F127.0.0.1%3A65010%2Fauthorize_callback"))
        assertTrue(u.contains("state=st4te"))
        assertTrue(u.contains("scope=identity%20edit"))
    }

    @Test
    fun shortTexts() {
        assertEquals("Not Found", short("  Not Found "))
        val s = short("‮😀".repeat(5000))
        assertEquals(81, s.codePointCount(0, s.length))
        assertFalse(s.contains('‮'))
        assertTrue(s.endsWith("…"))
    }

    @Test
    fun feedRequests() {
        assertEquals("/best", RedditApi.feedRequest(Feed.Home, Sort("best"), null, true, "me").first)
        assertEquals("/hot", RedditApi.feedRequest(Feed.Home, Sort("best"), null, false, null).first)
        val (p, q) = RedditApi.feedRequest(Feed.Sub("gtkdev"), Sort("top", "week"), "t3_x", false, null)
        assertEquals("/r/gtkdev/top", p)
        assertTrue(("t" to "week") in q && ("after" to "t3_x") in q)
        val (up, uq) = RedditApi.feedRequest(Feed.User("alex", "submitted"), Sort("rising"), null, false, null)
        assertEquals("/user/alex/submitted", up)
        assertTrue(("sort" to "new") in uq)
        assertEquals("/user/me/m/news/new", RedditApi.feedRequest(Feed.Multi("/user/me/m/news/"), Sort("new"), null, true, "me").first)
        assertTrue(runCatching { RedditApi.feedRequest(Feed.Saved, Sort(), null, false, null) }.exceptionOrNull() is Problem.NeedAccount)
    }

    @Test
    fun multipartBody() {
        val b = String(multipart("XX", listOf("key" to "k/1.png", "acl" to "private"), "a.png", "image/png", byteArrayOf(1, 2)), Charsets.ISO_8859_1)
        assertTrue(b.startsWith("--XX\r\nContent-Disposition: form-data; name=\"key\"\r\n\r\nk/1.png\r\n"))
        assertTrue(b.contains("name=\"file\"; filename=\"a.png\"\r\nContent-Type: image/png\r\n\r\n\u0001\u0002\r\n--XX--\r\n"))
    }

    @Test
    fun redirectListenerTakesTheAnswer() = runBlocking {
        val port = ServerSocket(0).use { it.localPort }
        val got = async { RedirectListener.await("RedCtrl", "You can go back to RedCtrl now.", port, 10_000, back = "intent://signin#Intent;scheme=redctrl;package=x;end") }
        var page = ""
        for (i in 0 until 50) {
            val s = runCatching { Socket(InetAddress.getByName("127.0.0.1"), port) }.getOrNull()
            if (s == null) {
                delay(50)
                continue
            }
            s.use {
                it.getOutputStream().write("GET /authorize_callback?state=s&code=c HTTP/1.1\r\nHost: x\r\n\r\n".toByteArray())
                page = it.getInputStream().readBytes().toString(Charsets.UTF_8)
            }
            break
        }
        assertEquals("http://127.0.0.1:$port/authorize_callback?state=s&code=c", got.await())
        assertTrue(page.startsWith("HTTP/1.1 200") && page.contains("You can go back to RedCtrl now."))
        // The page brings the app back to the front by itself (the token exchange waits for that).
        assertTrue(page.contains("http-equiv=refresh content=\"0;url=intent://signin#Intent;scheme=redctrl;package=x;end\""))
    }

    @Test
    fun inboxKeepsKinds() = runBlocking {
        val inbox = javaClass.getResource("/fixtures/inbox.json")!!.readText()
        val fake = Fake()
        fake.handler = { r -> if (r.url.endsWith("access_token")) ok("""{"access_token":"a","expires_in":3600}""") else ok(inbox) }
        val r = reddit(fake, MemStore(Account("testclient1234", "refresh-1", "alex_test")))
        val items = RedditApi(r).inbox("inbox", null).items.map { (it as Thing.Msg).message }
        assertEquals(listOf("", "comment_reply", "username_mention"), items.map { it.kind })
        assertEquals(listOf(true, true, false), items.map { it.unread })
        assertEquals(3, RedditApi(r).unread().size)
    }
}
