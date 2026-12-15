package com.vknxworks.redctrl.data.reddit

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** RedCtrl for Linux's models.rs tests, and the recorded answers of its mock (tests/mock/mock_reddit.py). */
class ModelsTest {
    private fun j(s: String): JsonElement = Json.parseToJsonElement(s)
    private fun fixture(name: String): JsonElement = j(javaClass.getResource("/fixtures/$name")!!.readText())

    @Test
    fun postKinds() {
        val img = Post.from(j("""{"id":"a","name":"t3_a","title":"T","url":"https://i.redd.it/x.jpg","domain":"i.redd.it","post_hint":"image","preview":{"images":[{"source":{"url":"https://preview.redd.it/x.jpg?a=1&amp;b=2","width":1000,"height":500},"resolutions":[{"url":"https://p/108","width":108},{"url":"https://p/640","width":640}]}]}}"""))
        assertEquals(Kind.IMAGE, img.kind)
        val pv = img.preview!!
        assertEquals("https://preview.redd.it/x.jpg?a=1&b=2", pv.url)
        assertEquals("https://p/640", pv.forWidth(300))
        assertEquals(pv.url, pv.forWidth(2000))
        val vid = Post.from(j("""{"id":"b","is_video":true,"secure_media":{"reddit_video":{"hls_url":"https://v.redd.it/x/HLSPlaylist.m3u8","width":720,"height":1280,"duration":12}}}"""))
        assertEquals(Kind.VIDEO, vid.kind)
        assertEquals("https://v.redd.it/x/HLSPlaylist.m3u8", vid.video!!.hls)
        val gal = Post.from(j("""{"id":"c","is_gallery":true,"gallery_data":{"items":[{"media_id":"m2","caption":"two"},{"media_id":"m1"}]},"media_metadata":{"m1":{"status":"valid","s":{"u":"https://i/1","x":10,"y":10}},"m2":{"status":"valid","s":{"u":"https://i/2","x":10,"y":20},"p":[{"u":"https://i/2s","x":5,"y":10}]}}}"""))
        assertEquals(Kind.GALLERY, gal.kind)
        assertEquals("https://i/2", gal.gallery[0].url)
        assertEquals("two", gal.gallery[0].caption)
        val txt = Post.from(j("""{"id":"d","is_self":true,"selftext":"hi","likes":true,"score":10}"""))
        assertEquals(Kind.TEXT, txt.kind)
        assertEquals(true, txt.likes)
        assertEquals(10L, shownScore(txt.score, true, true))
        assertEquals(9L, shownScore(txt.score, true, null))
        assertTrue(Post.from(j("""{"id":"e","promoted":true}""")).promoted)
        val poll = Post.from(j("""{"id":"f","is_self":true,"poll_data":{"options":[{"id":"1","text":"Yes","vote_count":3},{"id":"2","text":"No"}],"total_vote_count":3,"voting_end_timestamp":1700000000000}}"""))
        val pl = poll.poll!!
        assertEquals(2, pl.options.size)
        assertEquals(3L, pl.options[0].votes)
        assertNull(pl.options[1].votes)
        assertEquals(1700000000L, pl.endsAt)
        val own = Post.from(j("""{"id":"i","domain":"self.x","url":"https://www.reddit.com/r/x/comments/i/t/","permalink":"/r/x/comments/i/t/"}"""))
        assertEquals(Kind.TEXT, own.kind)
        assertNull(own.ownLink)
        val xp = Post.from(j("""{"id":"g","crosspost_parent_list":[{"id":"h","title":"orig","subreddit":"pics"}]}"""))
        assertEquals("pics", xp.crosspost!!.subreddit)
        assertFalse(Post.from(j("""{"id":"k","edited":false}""")).edited)
        assertTrue(Post.from(j("""{"id":"k","edited":1700000000.0}""")).edited)
    }

    @Test
    fun commentTree() {
        val v = j("""[
            {"kind":"t1","data":{"id":"c1","name":"t1_c1","parent_id":"t3_p","body":"top","replies":{"kind":"Listing","data":{"children":[
                {"kind":"t1","data":{"id":"c2","name":"t1_c2","parent_id":"t1_c1","body":"reply","replies":""}},
                {"kind":"more","data":{"id":"m","parent_id":"t1_c1","count":5,"children":["x","y"]}}
            ]}}}}
        ]""")
        val n = nodes(v.arr()!!)
        val c = (n[0] as Node.C).comment
        assertEquals(2, c.replies.size)
        val m = (c.replies[1] as Node.M).more
        assertEquals(2, m.children.size)
        assertEquals(5L, m.count)
        assertFalse(m.continueThread)
        assertEquals(6L, countReplies(c.replies) + 0)
    }

    @Test
    fun flatToTree() {
        val flat = j("""[
            {"kind":"t1","data":{"id":"a","name":"t1_a","parent_id":"t1_root"}},
            {"kind":"t1","data":{"id":"b","name":"t1_b","parent_id":"t1_a"}},
            {"kind":"t1","data":{"id":"c","name":"t1_c","parent_id":"t1_b"}},
            {"kind":"t1","data":{"id":"d","name":"t1_d","parent_id":"t1_root"}},
            {"kind":"more","data":{"id":"e","parent_id":"t1_c","count":1,"children":["z"]}}
        ]""")
        val t = treeFromFlat(flat.arr()!!)
        assertEquals(2, t.size)
        val a = (t[0] as Node.C).comment
        val b = (a.replies[0] as Node.C).comment
        val c = (b.replies[0] as Node.C).comment
        assertTrue(c.replies[0] is Node.M)
    }

    @Test
    fun listingMixed() {
        val l = listing(j("""{"kind":"Listing","data":{"after":"t3_x","children":[{"kind":"t3","data":{"id":"1"}},{"kind":"t1","data":{"id":"2"}},{"kind":"t5","data":{"display_name":"rust"}},{"kind":"t2","data":{"name":"alex","id":"9"}}]}}"""))
        assertEquals(4, l.items.size)
        assertEquals("t3_x", l.after)
        assertEquals("t2_9", (l.items[3] as Thing.U).user.fullname)
        assertNull(listing(j("""{"data":{"after":"","children":[]}}""")).after)
    }

    @Test
    fun messages() {
        val m = Message.from(j("""{"id":"1","name":"t1_1","was_comment":true,"subject":"username mention","new":true,"author":"alex","body":"hi"}"""))
        assertEquals("username_mention", m.kind)
        assertTrue(m.unread)
        assertEquals("", Message.from(j("""{"id":"2","name":"t4_2","was_comment":false,"subject":"Hello"}""")).kind)
    }

    @Test
    fun recordedFeed() {
        val l = listing(fixture("feed.json"))
        val posts = l.items.filterIsInstance<Thing.P>().map { it.post }
        assertEquals(12, posts.size)
        assertEquals("t3_p11", l.after)
        val byId = posts.associateBy { it.id }
        assertEquals(Kind.TEXT, byId.getValue("p1").kind)
        assertEquals(Kind.IMAGE, byId.getValue("p2").kind)
        assertEquals(Kind.GALLERY, byId.getValue("p3").kind)
        assertEquals(Kind.VIDEO, byId.getValue("p4").kind)
        assertTrue(byId.getValue("p4").video!!.playUrl.endsWith("master.m3u8"))
        assertEquals(Kind.LINK, byId.getValue("p5").kind)
        assertNotNull(byId.getValue("p6").poll)
        assertNotNull(byId.getValue("p7").crosspost)
        assertTrue(byId.getValue("p8").spoiler)
        assertTrue(byId.getValue("p9").nsfw)
        assertTrue(byId.getValue("p10").promoted)
        assertTrue(byId.getValue("p0").stickied)
        // The Markdown post parses to every block kind.
        val blocks = Html.parse(byId.getValue("p1").selftextHtml)
        assertTrue(blocks.any { it is Block.Heading } && blocks.any { it is Block.Quote } && blocks.any { it is Block.ListBlock })
        assertTrue(blocks.any { it is Block.Code } && blocks.any { it is Block.Table } && blocks.contains(Block.Rule))
    }

    @Test
    fun recordedComments() {
        val v = fixture("comments.json").arr()!!
        val post = Post.from(v[0].at("/data/children/0/data"))
        assertEquals("p1", post.id)
        val tree = nodes(v[1].at("/data/children").arr()!!)
        val top = tree.filterIsInstance<Node.C>().map { it.comment }
        assertEquals(listOf("c0", "c1", "c2", "c3"), top.map { it.id })
        assertEquals("moderator", top[0].distinguished)
        assertTrue(top[1].isOp)
        var depth = 0
        var c: Comment? = top[1]
        while (c != null) {
            depth++
            c = c.replies.filterIsInstance<Node.C>().firstOrNull()?.comment
        }
        assertEquals(6, depth)
        val more = tree.last() as Node.M
        assertEquals(listOf("y1", "y2", "y3"), more.more.children)
        val loaded = treeFromFlat(fixture("morechildren.json").at("/json/data/things").arr()!!)
        assertEquals(2, loaded.size)
    }

    @Test
    fun recordedOthers() {
        val s = Subreddit.from(fixture("about.json")["data"])
        assertEquals("gtkdev", s.name)
        assertTrue(s.subscribers > 0)
        assertNotNull(s.icon)
        val (r, site) = rules(fixture("rules.json"))
        assertEquals(2, r.size)
        assertEquals("Not kind", r[0].reason)
        assertEquals(3, site.size)
        val inbox = listing(fixture("inbox.json")).items
        assertEquals(3, inbox.size)
        val mention = (inbox[2] as? Thing.C)?.comment ?: error("t1 expected")
        assertTrue(mention.body.isNotEmpty())
        val multis = fixture("multis.json").arr()!!.map { Multi.from(it["data"]) }
        assertEquals("/user/alex_test/m/phones", multis[0].path)
        assertEquals(listOf("gtkdev", "pinephones"), multis[0].subreddits)
        val overview = listing(fixture("overview.json")).items
        assertTrue(overview.any { it is Thing.C } && overview.any { it is Thing.P })
    }
}
