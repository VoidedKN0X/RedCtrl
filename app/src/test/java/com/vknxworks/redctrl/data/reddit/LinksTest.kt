package com.vknxworks.redctrl.data.reddit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** RedCtrl for Linux's links.rs tests. */
class LinksTest {
    @Test
    fun links() {
        assertEquals(Target.Subreddit("rust"), Links.parse("https://www.reddit.com/r/rust/"))
        assertEquals(Target.Subreddit("rust", "top"), Links.parse("https://old.reddit.com/r/rust/top/?t=week"))
        assertEquals(Target.Post("abc123"), Links.parse("https://www.reddit.com/r/rust/comments/abc123/some_title/"))
        assertEquals(Target.Post("abc123", "def456", 3), Links.parse("https://reddit.com/r/rust/comments/abc123/t/def456/?context=3"))
        assertEquals(Target.Post("abc123"), Links.parse("https://redd.it/abc123"))
        assertEquals(Target.User("alex"), Links.parse("https://www.reddit.com/user/alex/"))
        assertEquals(Target.Multi("alex", "news"), Links.parse("https://www.reddit.com/u/alex/m/news"))
        assertEquals(Target.Share("https://www.reddit.com/r/rust/s/AbCdEf"), Links.parse("https://www.reddit.com/r/rust/s/AbCdEf"))
        assertEquals(Target.Search("gtk"), Links.parse("https://www.reddit.com/search/?q=gtk"))
        assertEquals(Target.Search("phosh shell", "linux"), Links.parse("https://www.reddit.com/r/linux/search?q=phosh+shell&restrict_sr=1"))
        assertEquals(Target.Subreddit("linux"), Links.parse("reddit://r/linux"))
        assertEquals(Target.User("y"), Links.parse("reddit:/u/y"))
        assertEquals(Target.Subreddit("linux"), Links.parse("r/linux"))
        assertEquals(Target.User("alex"), Links.parse("/u/alex"))
        assertEquals(Target.Media("https://i.redd.it/x.jpg"), Links.parse("https://i.redd.it/x.jpg"))
        assertEquals(Target.Share("https://v.redd.it/abc"), Links.parse("https://v.redd.it/abc/DASH_720.mp4"))
        assertNull(Links.parse("https://example.com/r/rust"))
        assertNull(Links.parse("ftp://www.reddit.com/r/rust"))
        assertEquals(Target.Home, Links.parse("https://www.reddit.com/"))
        assertEquals(Target.Inbox, Links.parse("https://www.reddit.com/message/inbox"))
        assertEquals(Target.Submit("x"), Links.parse("https://www.reddit.com/r/x/submit"))
        assertEquals(Target.Post("q1w2e3"), Links.parse("https://www.reddit.com/gallery/q1w2e3"))
    }
}
