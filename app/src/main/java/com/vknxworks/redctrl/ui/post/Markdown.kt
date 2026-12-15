package com.vknxworks.redctrl.ui.post

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.vknxworks.redctrl.data.reddit.Block
import com.vknxworks.redctrl.data.reddit.Markup
import com.vknxworks.redctrl.ui.nav.LocalNavigator
import com.vknxworks.redctrl.ui.openLink
import com.vknxworks.redctrl.ui.theme.CtrlColors

/**
 * Reddit markdown as Reddit renders it: bold, italics, strike-through, superscript, inline code, code blocks,
 * quotes, lists, tables, headings and links (Reddit links open in the app), and spoilers that show when tapped.
 */
@Composable
fun Markdown(blocks: List<Block>, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.bodyMedium, maxLines: Int = Int.MAX_VALUE) {
    val revealed = remember(blocks) { mutableStateListOf<Int>() }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { BlockView(it, revealed, style, maxLines) }
    }
}

@Composable
private fun BlockView(b: Block, revealed: MutableList<Int>, style: TextStyle, maxLines: Int) {
    when (b) {
        is Block.Para -> MarkupText(b.markup, revealed, style, maxLines = maxLines)
        is Block.Heading -> MarkupText(
            b.markup, revealed,
            when (b.level) {
                1 -> MaterialTheme.typography.titleLarge
                2 -> MaterialTheme.typography.titleMedium
                else -> MaterialTheme.typography.titleSmall
            }.copy(fontWeight = FontWeight.SemiBold),
        )
        is Block.Quote -> Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
            Box(Modifier.width(3.dp).padding(vertical = 2.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(CtrlColors.AccentText.copy(alpha = 0.6f)))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                b.blocks.forEach { BlockView(it, revealed, style.copy(color = CtrlColors.Muted), maxLines) }
            }
        }
        is Block.ListBlock -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            b.items.forEachIndexed { i, item ->
                Row {
                    Text(if (b.ordered) "${b.start + i}." else "•", style = style, color = CtrlColors.Muted, modifier = Modifier.widthIn(min = 18.dp))
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        item.forEach { BlockView(it, revealed, style, maxLines) }
                    }
                }
            }
        }
        is Block.Code -> Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CtrlColors.Raised).horizontalScroll(rememberScrollState()).padding(12.dp),
        ) {
            Text(b.text, style = style.copy(fontFamily = FontFamily.Monospace, fontSize = style.fontSize * 0.92f), color = CtrlColors.Text, softWrap = false)
        }
        is Block.Table -> Row(Modifier.horizontalScroll(rememberScrollState())) {
            Column(Modifier.clip(RoundedCornerShape(10.dp)).border(1.dp, CtrlColors.ControlOutline, RoundedCornerShape(10.dp))) {
                b.rows.forEachIndexed { r, row ->
                    Row(Modifier.background(if (r == 0) CtrlColors.Raised else Color.Transparent)) {
                        row.forEach { cell ->
                            Box(Modifier.width(140.dp).padding(horizontal = 10.dp, vertical = 6.dp)) { MarkupText(cell, revealed, style) }
                        }
                    }
                }
            }
        }
        Block.Rule -> Box(Modifier.fillMaxWidth().height(1.dp).background(CtrlColors.ControlOutline))
    }
}

/** One paragraph's markup as styled text; links open (Reddit's in the app), spoilers show when tapped. */
@Composable
fun MarkupText(markup: String, revealed: MutableList<Int>, style: TextStyle, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) {
    val context = LocalContext.current
    val nav = LocalNavigator.current
    val accent = CtrlColors.AccentText
    val hidden = CtrlColors.Muted
    val runs = remember(markup) { Markup.runs(markup) }
    val text: AnnotatedString = buildAnnotatedString {
        for (r in runs) {
            var s = SpanStyle()
            if (r.bold) s = s.merge(SpanStyle(fontWeight = FontWeight.Bold))
            if (r.italic) s = s.merge(SpanStyle(fontStyle = FontStyle.Italic))
            if (r.strike) s = s.merge(SpanStyle(textDecoration = TextDecoration.LineThrough))
            if (r.sup) s = s.merge(SpanStyle(baselineShift = BaselineShift.Superscript, fontSize = 0.8.em))
            if (r.sub) s = s.merge(SpanStyle(baselineShift = BaselineShift.Subscript, fontSize = 0.8.em))
            if (r.code) s = s.merge(SpanStyle(fontFamily = FontFamily.Monospace, background = CtrlColors.Raised))
            val sp = r.spoiler
            when {
                sp != null && sp !in revealed -> withLink(
                    LinkAnnotation.Clickable("spoiler:$sp", TextLinkStyles(SpanStyle(color = hidden, background = hidden))) { revealed.add(sp) },
                ) { withStyle(s) { append(r.text) } }
                r.link != null -> withLink(
                    LinkAnnotation.Clickable(r.link, TextLinkStyles(SpanStyle(color = accent, textDecoration = TextDecoration.Underline))) { openLink(context, nav, r.link) },
                ) { withStyle(s) { append(r.text) } }
                sp != null -> withStyle(s.merge(SpanStyle(textDecoration = TextDecoration.Underline))) { append(r.text) }
                else -> withStyle(s) { append(r.text) }
            }
        }
    }
    Text(text, style = style, color = if (style.color == Color.Unspecified) CtrlColors.Text else style.color, modifier = modifier, maxLines = maxLines, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
}
