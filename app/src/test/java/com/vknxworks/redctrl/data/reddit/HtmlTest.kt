package com.vknxworks.redctrl.data.reddit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** RedCtrl for Linux's html.rs tests, and the markup turned into styled runs. */
class HtmlTest {
    @Test
    fun paragraphsAndInline() {
        val b = Html.parse("<!-- SC_OFF --><div class=\"md\"><p>Hello <strong>bold</strong> &amp; <em>it</em> <a href=\"/r/rust\">r/rust</a> <code>x&lt;y</code></p>\n<p>Two<br/>lines</p></div><!-- SC_ON -->")
        assertEquals(2, b.size)
        assertEquals(Block.Para("Hello <b>bold</b> &amp; <i>it</i> <a href=\"https://www.reddit.com/r/rust\">r/rust</a> <tt>x&lt;y</tt>"), b[0])
        assertEquals(Block.Para("Two\nlines"), b[1])
    }

    @Test
    fun spoilerAndLists() {
        val b = Html.parse("<div class=\"md\"><p>a <span class=\"md-spoiler-text\">secret</span> b</p><ul><li>one</li><li><p>two</p><ol start=\"3\"><li>x</li></ol></li></ul></div>")
        val p = (b[0] as Block.Para).markup
        assertTrue(p.contains("spoiler:1"))
        val runs = Markup.runs(p)
        assertEquals("secret", runs.single { it.spoiler == 1 }.text)
        assertEquals("a secret b", runs.joinToString("") { it.text })
        val l = b[1] as Block.ListBlock
        assertEquals(false, l.ordered)
        assertEquals(2, l.items.size)
        assertEquals(listOf(Block.Para("one")), l.items[0])
        val inner = l.items[1][1] as Block.ListBlock
        assertTrue(inner.ordered && inner.start == 3)
    }

    @Test
    fun codeQuoteTable() {
        val b = Html.parse("<div class=\"md\"><pre><code>fn main() {\n  1 &lt; 2\n}\n</code></pre><blockquote><p>quoted</p></blockquote><table><thead><tr><th>A</th><th>B</th></tr></thead><tbody><tr><td>1</td><td><em>2</em></td></tr></tbody></table><hr/><h2>Title</h2></div>")
        assertEquals(Block.Code("fn main() {\n  1 < 2\n}"), b[0])
        assertEquals(Block.Quote(listOf(Block.Para("quoted"))), b[1])
        assertEquals(Block.Table(listOf(listOf("<b>A</b>", "<b>B</b>"), listOf("1", "<i>2</i>"))), b[2])
        assertEquals(Block.Rule, b[3])
        assertEquals(Block.Heading(2, "Title"), b[4])
    }

    @Test
    fun entities() {
        assertEquals("a & b 'c' > &bogus; &", Html.unescape("a &amp; b &#39;c&#x27; &gt; &bogus; &"))
        assertEquals("x & y", Html.plain("<b>x</b> &amp; y"))
        assertEquals("😀", Html.unescape("&#128512;"))
    }

    @Test
    fun runsCarryStylesAndLinks() {
        val r = Markup.runs("plain <b>bold <i>both</i></b> <s>gone</s> <sup>up</sup> <tt>a&lt;b</tt> <a href=\"https://www.reddit.com/r/x\">r/x</a>")
        assertEquals("plain bold both gone up a<b r/x", r.joinToString("") { it.text })
        assertTrue(r.first { it.text == "both" }.let { it.bold && it.italic })
        assertTrue(r.first { it.text == "gone" }.strike)
        assertTrue(r.first { it.text == "up" }.sup)
        assertTrue(r.first { it.text == "a<b" }.code)
        assertEquals("https://www.reddit.com/r/x", r.first { it.text == "r/x" }.link)
    }

    @Test
    fun plainFallbackAndImages() {
        assertEquals(listOf(Block.Para("a &lt;b&gt;"), Block.Para("c")), Html.blocks("", "a <b>\n\nc"))
        val b = Html.parse("<p><img src=\"/x.png\" alt=\"\"/></p>")
        assertEquals(Block.Para("<a href=\"https://www.reddit.com/x.png\">[image]</a>"), b[0])
    }
}
