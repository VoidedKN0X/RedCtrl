package com.vknxworks.redctrl.data.reddit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RedirectsTest {
    private val from = "https://oauth.reddit.com/r/all/hot?limit=25"

    @Test fun sameHostIsFollowed() {
        assertEquals("https://oauth.reddit.com/r/popular", Redirects.sameHostTarget(from, 302, "/r/popular"))
        assertEquals("https://OAUTH.reddit.com/r/popular?x=1", Redirects.sameHostTarget(from, 301, "https://OAUTH.reddit.com/r/popular?x=1"))
        assertEquals("https://oauth.reddit.com:443/x", Redirects.sameHostTarget(from, 307, "https://oauth.reddit.com:443/x"))
    }

    @Test fun anotherHostSchemeOrPortIsNot() {
        assertNull(Redirects.sameHostTarget(from, 302, "https://evil.example/r/all"))
        assertNull(Redirects.sameHostTarget(from, 302, "https://www.reddit.com/r/all"))
        assertNull(Redirects.sameHostTarget(from, 302, "http://oauth.reddit.com/r/all"))
        assertNull(Redirects.sameHostTarget(from, 302, "https://oauth.reddit.com:8443/r/all"))
        assertNull(Redirects.sameHostTarget(from, 302, "//evil.example/x"))
        assertNull(Redirects.sameHostTarget("http://127.0.0.1:18901/a", 302, "/b"))
    }

    @Test fun onlyRedirectAnswers() {
        assertNull(Redirects.sameHostTarget(from, 200, "/r/popular"))
        assertNull(Redirects.sameHostTarget(from, 302, null))
        assertNull(Redirects.sameHostTarget(from, 302, " "))
        assertNull(Redirects.sameHostTarget(from, 302, "ht tp://bad"))
    }
}
