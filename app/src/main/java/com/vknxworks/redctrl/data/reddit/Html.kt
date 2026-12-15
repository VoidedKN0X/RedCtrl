package com.vknxworks.redctrl.data.reddit

/*
 * Reddit's markdown, as the HTML Reddit renders it (body_html, selftext_html, description_html), turned into
 * blocks the app draws: paragraphs as a small markup (<b>, <i>, <s>, <sup>, <sub>, <tt>, <a href>, spoilers as
 * <a href="spoiler:N"><span class="spoiler">), headings, quotes, lists, code blocks, tables and rules. Only the
 * tags Reddit's renderer makes are understood; anything else is shown as its text. The same parser as RedCtrl
 * for Linux (src/reddit/html.rs); [Markup] turns the paragraph markup into styled runs.
 */

sealed interface Block {
    data class Para(val markup: String) : Block
    data class Heading(val level: Int, val markup: String) : Block
    data class Quote(val blocks: List<Block>) : Block
    data class ListBlock(val ordered: Boolean, val start: Int, val items: List<List<Block>>) : Block
    data class Code(val text: String) : Block
    /** Rows of cells (markup); the first row is the header. */
    data class Table(val rows: List<List<String>>) : Block
    data object Rule : Block
}

private sealed interface Tok {
    data class Open(val name: String, val attrs: List<Pair<String, String>>) : Tok
    data class Close(val name: String) : Tok
    data class Text(val text: String) : Tok
}

object Html {
    /** Decodes &amp; &lt; &gt; &quot; &#39; &#x..; &nbsp; … */
    fun unescape(s: String): String {
        if (!s.contains('&')) return s
        val out = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c != '&') {
                out.append(c); i++; continue
            }
            val semi = s.indexOf(';', i)
            if (semi < 0 || semi - i > 10) {
                out.append('&'); i++; continue
            }
            val ent = s.substring(i + 1, semi)
            val cp: Int? = when {
                ent == "amp" -> '&'.code
                ent == "lt" -> '<'.code
                ent == "gt" -> '>'.code
                ent == "quot" -> '"'.code
                ent == "apos" || ent == "#39" -> '\''.code
                ent == "nbsp" -> 0xA0
                ent.startsWith("#x") || ent.startsWith("#X") -> ent.substring(2).toIntOrNull(16)
                ent.startsWith("#") -> ent.substring(1).toIntOrNull()
                else -> null
            }
            if (cp != null && cp in 0..0x10FFFF && cp !in 0xD800..0xDFFF) {
                out.appendCodePoint(cp)
                i = semi + 1
            } else {
                out.append('&'); i++
            }
        }
        return out.toString()
    }

    private fun tokenize(html: String): List<Tok> {
        val out = mutableListOf<Tok>()
        var rest = html
        while (rest.isNotEmpty()) {
            if (rest.startsWith("<!--")) {
                val e = rest.indexOf("-->", 4)
                rest = if (e < 0) "" else rest.substring(e + 3)
                continue
            }
            if (rest.startsWith("<")) {
                val end = rest.indexOf('>')
                if (end < 0) {
                    out += Tok.Text(rest); break
                }
                val inner = rest.substring(1, end)
                rest = rest.substring(end + 1)
                if (inner.startsWith("/")) {
                    out += Tok.Close(inner.substring(1).trim().lowercase()); continue
                }
                val trimmed = inner.trimEnd('/')
                val ws = trimmed.indexOfFirst { it.isWhitespace() }
                val name = if (ws < 0) trimmed else trimmed.substring(0, ws)
                val attrs = if (ws < 0) "" else trimmed.substring(ws + 1)
                out += Tok.Open(name.lowercase(), parseAttrs(attrs))
                continue
            }
            val end = rest.indexOf('<').let { if (it < 0) rest.length else it }
            out += Tok.Text(unescape(rest.substring(0, end)))
            rest = rest.substring(end)
        }
        return out
    }

    private fun parseAttrs(s: String): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        var rest = s.trim()
        while (rest.isNotEmpty()) {
            val eq = rest.indexOf('=')
            val sp = rest.indexOfFirst { it.isWhitespace() }
            if (eq >= 0 && (sp < 0 || eq < sp)) {
                val key = rest.substring(0, eq).trim().lowercase()
                val after = rest.substring(eq + 1).trimStart()
                val q = after.firstOrNull()
                val value: String
                val next: String
                if (q == '"' || q == '\'') {
                    val body = after.substring(1)
                    val close = body.indexOf(q).let { if (it < 0) body.length else it }
                    value = body.substring(0, close)
                    next = if (close + 1 <= body.length) body.substring(minOf(close + 1, body.length)) else ""
                } else {
                    val close = after.indexOfFirst { it.isWhitespace() }.let { if (it < 0) after.length else it }
                    value = after.substring(0, close)
                    next = after.substring(close)
                }
                out += key to unescape(value)
                rest = next.trimStart()
            } else if (sp >= 0) {
                out += rest.substring(0, sp).lowercase() to ""
                rest = rest.substring(sp).trimStart()
            } else {
                out += rest.lowercase() to ""
                break
            }
        }
        return out
    }

    private fun attr(attrs: List<Pair<String, String>>, k: String): String? = attrs.firstOrNull { it.first == k }?.second

    /** Escapes text for the markup. */
    fun esc(s: String): String = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    /** Makes relative Reddit links whole (/r/x, /u/y, r/x). */
    fun absolute(href: String): String = when {
        href.startsWith("/") -> "https://www.reddit.com$href"
        href.startsWith("r/") || href.startsWith("u/") -> "https://www.reddit.com/$href"
        else -> href
    }

    private val BLOCK_TAGS = setOf("p", "h1", "h2", "h3", "h4", "h5", "h6", "blockquote", "ul", "ol", "pre", "table", "hr", "div", "li")

    private class Parser(val toks: List<Tok>) {
        var pos = 0
        var spoilers = 0

        fun peek(): Tok? = toks.getOrNull(pos)

        /** Blocks until `</stop>` (consumed) or the end. */
        fun blocks(stop: String?): List<Block> {
            val out = mutableListOf<Block>()
            val loose = StringBuilder()
            fun flush() {
                val t = loose.toString().trim()
                if (t.isNotEmpty()) out += Block.Para(t)
                loose.setLength(0)
            }
            while (true) {
                val tok = peek() ?: break
                when {
                    tok is Tok.Close -> {
                        pos++
                        if (tok.name == stop) break
                    }
                    tok is Tok.Open && tok.name in BLOCK_TAGS -> {
                        flush()
                        pos++
                        when (val name = tok.name) {
                            "p" -> {
                                val m = inline("p")
                                if (m.isNotBlank()) out += Block.Para(m.trim())
                            }
                            "h1", "h2", "h3", "h4", "h5", "h6" -> out += Block.Heading(name.substring(1).toIntOrNull() ?: 1, inline(name).trim())
                            "blockquote" -> out += Block.Quote(blocks("blockquote"))
                            "ul", "ol" -> {
                                val start = attr(tok.attrs, "start")?.toIntOrNull() ?: 1
                                out += Block.ListBlock(name == "ol", start, items(name))
                            }
                            "pre" -> out += Block.Code(raw("pre"))
                            "table" -> out += Block.Table(table())
                            "hr" -> out += Block.Rule
                            "div" -> out += blocks("div")
                            else -> out += blocks("li")
                        }
                    }
                    else -> loose.append(inlineUntilBlock(stop))
                }
            }
            flush()
            return out
        }

        fun items(list: String): List<List<Block>> {
            val items = mutableListOf<List<Block>>()
            while (true) {
                val tok = peek() ?: break
                when {
                    tok is Tok.Open && tok.name == "li" -> {
                        pos++
                        items += blocks("li")
                    }
                    tok is Tok.Close && tok.name == list -> {
                        pos++
                        break
                    }
                    else -> pos++
                }
            }
            return items
        }

        fun table(): List<List<String>> {
            val rows = mutableListOf<MutableList<String>>()
            while (true) {
                val tok = peek() ?: break
                pos++
                when {
                    tok is Tok.Open && tok.name == "tr" -> rows += mutableListOf<String>()
                    tok is Tok.Open && (tok.name == "td" || tok.name == "th") -> {
                        val m = inline(tok.name)
                        val cell = if (tok.name == "th") "<b>${m.trim()}</b>" else m.trim()
                        rows.lastOrNull()?.add(cell)
                    }
                    tok is Tok.Close && tok.name == "table" -> break
                }
            }
            return rows
        }

        /** The text inside `<pre>` as is (code blocks). */
        fun raw(stop: String): String {
            val s = StringBuilder()
            while (true) {
                val tok = peek() ?: break
                pos++
                if (tok is Tok.Text) s.append(tok.text)
                if (tok is Tok.Close && tok.name == stop) break
            }
            return s.toString().trimEnd('\n')
        }

        /** Inline markup until `</stop>` (consumed). */
        fun inline(stop: String): String {
            val out = StringBuilder()
            while (true) {
                val tok = peek() ?: break
                if (tok is Tok.Close && tok.name == stop) {
                    pos++
                    break
                }
                if (tok is Tok.Open) {
                    if (tok.name in BLOCK_TAGS && tok.name != "p") break
                    if (tok.name == "p") {
                        pos++
                        if (out.isNotEmpty()) out.append("\n\n")
                        continue
                    }
                }
                pos++
                inlineTok(tok, out)
            }
            return out.toString()
        }

        /** Inline markup until a block tag or `</stop>` (not consumed). */
        fun inlineUntilBlock(stop: String?): String {
            val out = StringBuilder()
            while (true) {
                val tok = peek() ?: break
                if (tok is Tok.Open && tok.name in BLOCK_TAGS) break
                if (tok is Tok.Close && (tok.name == stop || tok.name in BLOCK_TAGS)) break
                pos++
                inlineTok(tok, out)
            }
            return out.toString()
        }

        fun inlineTok(tok: Tok, out: StringBuilder) {
            when (tok) {
                is Tok.Text -> out.append(esc(tok.text))
                is Tok.Open -> when (tok.name) {
                    "strong", "b" -> out.append("<b>")
                    "em", "i" -> out.append("<i>")
                    "del", "s", "strike" -> out.append("<s>")
                    "sup" -> out.append("<sup>")
                    "sub" -> out.append("<sub>")
                    "code" -> out.append("<tt>")
                    "br" -> out.append('\n')
                    "img" -> attr(tok.attrs, "src")?.let { src ->
                        val alt = attr(tok.attrs, "alt")?.takeIf { it.isNotEmpty() } ?: "image"
                        out.append("<a href=\"${esc(absolute(src))}\">[${esc(alt)}]</a>")
                    }
                    "a" -> {
                        val href = attr(tok.attrs, "href") ?: ""
                        out.append("<a href=\"${esc(absolute(href)).replace("\"", "&quot;")}\">")
                    }
                    "span" -> if (attr(tok.attrs, "class")?.contains("md-spoiler-text") == true) {
                        spoilers++
                        out.append("<a href=\"spoiler:$spoilers\"><span class=\"spoiler\">")
                        out.append(inline("span"))
                        out.append("</span></a>")
                    }
                    else -> {}
                }
                is Tok.Close -> when (tok.name) {
                    "strong", "b" -> out.append("</b>")
                    "em", "i" -> out.append("</i>")
                    "del", "s", "strike" -> out.append("</s>")
                    "sup" -> out.append("</sup>")
                    "sub" -> out.append("</sub>")
                    "code" -> out.append("</tt>")
                    "a" -> out.append("</a>")
                    else -> {}
                }
            }
        }
    }

    /** Reddit's rendered HTML as blocks. */
    fun parse(html: String): List<Block> = Parser(tokenize(html.trim())).blocks(null)

    /** Plain markdown text as blocks, for when there is no HTML (an edit just sent, a reply). */
    fun fromPlain(md: String): List<Block> = md.split("\n\n").map { it.trim() }.filter { it.isNotEmpty() }.map { Block.Para(esc(it)) }

    /** Blocks from [html], or from the plain [md] when there's no HTML. */
    fun blocks(html: String, md: String): List<Block> = if (html.isNotBlank()) parse(html) else fromPlain(md)

    /** The plain text of markup or HTML (notifications and previews). */
    fun plain(markup: String): String = tokenize(markup).filterIsInstance<Tok.Text>().joinToString("") { it.text }
}
