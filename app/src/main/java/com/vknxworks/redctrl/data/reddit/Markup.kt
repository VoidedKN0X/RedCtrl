package com.vknxworks.redctrl.data.reddit

/** A piece of text with one style: what a paragraph's markup ([Html]) is drawn from. */
data class Run(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val strike: Boolean = false,
    val sup: Boolean = false,
    val sub: Boolean = false,
    val code: Boolean = false,
    /** A link's address (made whole by [Html.absolute]). */
    val link: String? = null,
    /** The spoiler this text belongs to (shown hidden until tapped). */
    val spoiler: Int? = null,
)

/** The paragraph markup [Html] makes, as styled runs. Unknown tags are dropped, their text kept. */
object Markup {
    fun runs(markup: String): List<Run> {
        val out = mutableListOf<Run>()
        var bold = 0
        var italic = 0
        var strike = 0
        var sup = 0
        var sub = 0
        var code = 0
        val links = ArrayDeque<String?>()
        var spoiler: Int? = null
        var i = 0
        val text = StringBuilder()
        fun flush() {
            if (text.isEmpty()) return
            val link = links.lastOrNull { it != null && !it.startsWith("spoiler:") }
            out += Run(Html.unescape(text.toString()), bold > 0, italic > 0, strike > 0, sup > 0, sub > 0, code > 0, link, spoiler)
            text.setLength(0)
        }
        while (i < markup.length) {
            val c = markup[i]
            if (c != '<') {
                text.append(c); i++; continue
            }
            val end = markup.indexOf('>', i)
            if (end < 0) {
                text.append(markup, i, markup.length); break
            }
            val tag = markup.substring(i + 1, end)
            i = end + 1
            flush()
            val closing = tag.startsWith("/")
            val name = tag.removePrefix("/").substringBefore(' ').lowercase()
            val d = if (closing) -1 else 1
            when (name) {
                "b" -> bold += d
                "i" -> italic += d
                "s" -> strike += d
                "sup" -> sup += d
                "sub" -> sub += d
                "tt" -> code += d
                "a" -> if (closing) {
                    val gone = links.removeLastOrNull()
                    if (gone?.startsWith("spoiler:") == true) spoiler = null
                } else {
                    val href = Regex("href=\"([^\"]*)\"").find(tag)?.groupValues?.get(1)?.let { Html.unescape(it) }
                    links.addLast(href)
                    if (href != null && href.startsWith("spoiler:")) spoiler = href.removePrefix("spoiler:").toIntOrNull()
                }
                else -> {}
            }
            bold = bold.coerceAtLeast(0); italic = italic.coerceAtLeast(0); strike = strike.coerceAtLeast(0)
            sup = sup.coerceAtLeast(0); sub = sub.coerceAtLeast(0); code = code.coerceAtLeast(0)
        }
        flush()
        return out
    }

    /** The text without styles. */
    fun plain(markup: String): String = runs(markup).joinToString("") { it.text }
}
