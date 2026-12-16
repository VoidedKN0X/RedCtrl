package com.vknxworks.redctrl.ui.feed

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vknxworks.redctrl.R
import com.vknxworks.redctrl.data.reddit.RedditApi
import com.vknxworks.redctrl.data.reddit.Sort
import com.vknxworks.redctrl.ui.LocalOverlays
import com.vknxworks.redctrl.ui.Overlays
import com.vknxworks.redctrl.ui.theme.CtrlColors
import com.vknxworks.redctrl.ui.theme.PulseColors

fun sortName(context: Context, s: String): String = context.getString(
    when (s) {
        "best", "confidence" -> R.string.sort_best
        "hot" -> R.string.sort_hot
        "new" -> R.string.sort_new
        "top" -> R.string.sort_top
        "rising" -> R.string.sort_rising
        "controversial" -> R.string.sort_controversial
        "old" -> R.string.sort_old
        "qa" -> R.string.sort_qa
        "random" -> R.string.sort_random
        "relevance" -> R.string.sort_relevance
        "comments" -> R.string.sort_most_comments
        else -> R.string.sort_hot
    },
)

fun timeName(context: Context, t: String): String = context.getString(
    when (t) {
        "hour" -> R.string.time_hour
        "day" -> R.string.time_day
        "week" -> R.string.time_week
        "month" -> R.string.time_month
        "year" -> R.string.time_year
        else -> R.string.time_all
    },
)

fun sortLabel(context: Context, s: Sort): String =
    if (s.by == "top" || s.by == "controversial") "${sortName(context, s.by)} · ${timeName(context, s.t)}" else sortName(context, s.by)

/** Sort posts by …, then (Top, Controversial) the time. */
fun chooseSort(context: Context, o: Overlays, current: Sort, withBest: Boolean, onPick: (Sort) -> Unit) {
    val opts = RedditApi.SORTS.filter { withBest || it != "best" }.map { it to sortName(context, it) }
    o.choose(context.getString(R.string.sort_posts_by), opts, current.by) { by ->
        if (by == "top" || by == "controversial") {
            o.choose(sortName(context, by), RedditApi.TIMES.map { it to timeName(context, it) }, current.t) { t -> onPick(Sort(by, t)) }
        } else {
            onPick(Sort(by, current.t))
        }
    }
}

/** The sort of a feed, as a small button. */
@Composable
fun SortButton(sort: Sort, withBest: Boolean, onChange: (Sort) -> Unit) {
    val context = LocalContext.current
    val o = LocalOverlays.current
    Pill(sortLabel(context, sort), Icons.AutoMirrored.Outlined.Sort) { chooseSort(context, o, sort, withBest, onChange) }
}

/** A tappable pill with an icon. */
@Composable
fun Pill(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(CtrlColors.Raised).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(16.dp), tint = CtrlColors.Text)
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = CtrlColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A row of choice chips that scrolls sideways (feeds, inbox filters, profile tabs). */
@Composable
fun <T> Chips(options: List<Pair<T, String>>, selected: T, modifier: Modifier = Modifier, padding: PaddingValues = PaddingValues(horizontal = 20.dp), onSelect: (T) -> Unit) {
    Row(modifier.horizontalScroll(rememberScrollState()).padding(padding), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (v, label) ->
            val on = v == selected
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (on) PulseColors.TabInk else CtrlColors.Text,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) PulseColors.TabFill else CtrlColors.Raised)
                    .clickable { onSelect(v) }.padding(horizontal = 14.dp, vertical = 9.dp),
            )
        }
    }
}
