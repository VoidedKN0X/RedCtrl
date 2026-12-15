package com.vknxworks.redctrl.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.vknxworks.redctrl.R
import com.vknxworks.redctrl.container
import com.vknxworks.redctrl.data.reddit.Comment
import com.vknxworks.redctrl.data.reddit.obj
import com.vknxworks.redctrl.data.reddit.str
import com.vknxworks.redctrl.data.reddit.Flair
import com.vknxworks.redctrl.data.reddit.Links
import com.vknxworks.redctrl.data.reddit.RedditApi
import com.vknxworks.redctrl.data.reddit.Subreddit
import com.vknxworks.redctrl.data.reddit.Target
import com.vknxworks.redctrl.ui.Fmt
import com.vknxworks.redctrl.ui.LocalOverlays
import com.vknxworks.redctrl.ui.components.CtrlBottomSheet
import com.vknxworks.redctrl.ui.components.CtrlButton
import com.vknxworks.redctrl.ui.components.CtrlTextField
import com.vknxworks.redctrl.ui.components.Group
import com.vknxworks.redctrl.ui.components.GroupRow
import com.vknxworks.redctrl.ui.components.GroupSwitch
import com.vknxworks.redctrl.ui.components.ScreenTopBar
import com.vknxworks.redctrl.ui.components.ctrlFieldColors
import com.vknxworks.redctrl.ui.feed.Avatar
import com.vknxworks.redctrl.ui.feed.Chips
import com.vknxworks.redctrl.ui.feed.SmallIcon
import com.vknxworks.redctrl.ui.humanize
import com.vknxworks.redctrl.ui.lock.AppLock
import com.vknxworks.redctrl.ui.nav.LocalNavigator
import com.vknxworks.redctrl.ui.openLink
import com.vknxworks.redctrl.ui.theme.CtrlColors
import com.vknxworks.redctrl.ui.theme.CtrlShapes
import com.vknxworks.redctrl.ui.theme.Gutter
import com.vknxworks.redctrl.ui.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** [v] with [before]/[after] around the selection (or the cursor between them). */
fun wrap(v: TextFieldValue, before: String, after: String): TextFieldValue {
    val s = v.selection.min
    val e = v.selection.max
    val sel = v.text.substring(s, e)
    val text = v.text.substring(0, s) + before + sel + after + v.text.substring(e)
    val cursor = if (sel.isEmpty()) s + before.length else s + before.length + sel.length + after.length
    return TextFieldValue(text, TextRange(cursor))
}

/** [v] with [prefix] at the start of the cursor's line. */
fun prefixLine(v: TextFieldValue, prefix: String): TextFieldValue {
    val start = v.text.lastIndexOf('\n', (v.selection.min - 1).coerceAtLeast(0)).let { if (it < 0 || v.selection.min == 0) 0 else it + 1 }
    val text = v.text.substring(0, start) + prefix + v.text.substring(start)
    return TextFieldValue(text, TextRange(v.selection.min + prefix.length))
}

/** A Markdown editor with a toolbar for bold, italics, strike-through, code, spoiler, link, quote and list. */
@Composable
fun MarkdownEditor(value: TextFieldValue, onChange: (TextFieldValue) -> Unit, placeholder: String, modifier: Modifier = Modifier, minHeight: Int = 220, focus: FocusRequester? = null) {
    val tools: List<Triple<ImageVector, Int, (TextFieldValue) -> TextFieldValue>> = listOf(
        Triple(Icons.Outlined.FormatBold, R.string.md_bold) { v -> wrap(v, "**", "**") },
        Triple(Icons.Outlined.FormatItalic, R.string.md_italics) { v -> wrap(v, "*", "*") },
        Triple(Icons.Outlined.FormatStrikethrough, R.string.md_strike) { v -> wrap(v, "~~", "~~") },
        Triple(Icons.Outlined.Code, R.string.md_code) { v -> wrap(v, "`", "`") },
        Triple(Icons.Outlined.VisibilityOff, R.string.spoiler) { v -> wrap(v, ">!", "!<") },
        Triple(Icons.Outlined.Link, R.string.md_link) { v -> wrap(v, "[", "](https://)") },
        Triple(Icons.Outlined.FormatQuote, R.string.md_quote) { v -> prefixLine(v, "> ") },
        Triple(Icons.AutoMirrored.Outlined.FormatListBulleted, R.string.md_list) { v -> prefixLine(v, "* ") },
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            tools.forEach { (icon, label, f) -> SmallIcon(icon, stringResource(label), CtrlColors.Text) { onChange(f(value)) } }
        }
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            placeholder = { Text(placeholder) },
            modifier = Modifier.fillMaxWidth().heightIn(min = minHeight.dp).then(if (focus != null) Modifier.focusRequester(focus) else Modifier),
            shape = CtrlShapes.Field,
            colors = ctrlFieldColors(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            textStyle = MaterialTheme.typography.bodyLarge,
        )
    }
}

/** A writing page: an optional top, the editor and a send button. */
@Composable
private fun WritePage(title: String, sendLabel: String, initial: String, top: (@Composable () -> Unit)? = null, send: suspend (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var v by remember { mutableStateOf(TextFieldValue(initial, TextRange(initial.length))) }
    var busy by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenTopBar(title) {
            CtrlButton(sendLabel, onClick = {
                if (v.text.isBlank() || busy) return@CtrlButton
                busy = true
                scope.launch {
                    runCatching { send(v.text) }.onFailure { toast(context, humanize(context, it)) }
                    busy = false
                }
            }, enabled = !busy)
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gutter).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            top?.invoke()
            MarkdownEditor(v, { v = it }, stringResource(R.string.write_markdown), focus = if (top == null) focus else null)
        }
    }
}

/** Replying to a post, comment or message. */
@Composable
fun ReplyScreen(parent: String, key: String) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    WritePage(stringResource(R.string.reply), stringResource(R.string.send), "") { text ->
        val made = withContext(Dispatchers.IO) { c.api.reply(parent, text) }
        val cm = made ?: Comment(body = text, author = c.reddit.username ?: "", created = System.currentTimeMillis() / 1000, likes = true, score = 1)
        toast(context, R.string.sent)
        c.pending.remove(key)?.invoke(cm)
        nav.back()
    }
}

/** Editing your own post or comment. */
@Composable
fun EditScreen(fullname: String, text: String, key: String) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    WritePage(stringResource(R.string.edit), stringResource(R.string.save), text) { new ->
        val v = withContext(Dispatchers.IO) { c.api.edit(fullname, new) }
        val html = (v.obj()?.get("body_html") ?: v.obj()?.get("selftext_html")).str() ?: ""
        c.pending.remove(key)?.invoke(new to html)
        nav.back()
    }
}

/** A new private message (to a person, or r/community for its moderators). */
@Composable
fun MessageScreen(to: String?) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    var who by rememberSaveable { mutableStateOf(to ?: "") }
    var subject by rememberSaveable { mutableStateOf("") }
    WritePage(stringResource(R.string.new_message), stringResource(R.string.send), "", top = {
        CtrlTextField(who, { who = it }, label = { Text(stringResource(R.string.message_to)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        CtrlTextField(subject, { subject = it }, label = { Text(stringResource(R.string.subject)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
    }) { text ->
        var t = who.trim().removePrefix("/u/").removePrefix("u/")
        if (t.startsWith("r/")) t = "/$t"
        if (t.isEmpty() || subject.isBlank()) {
            toast(context, R.string.fill_in_to_subject)
            return@WritePage
        }
        withContext(Dispatchers.IO) { c.api.compose(t, subject.trim(), text) }
        toast(context, R.string.sent)
        nav.back()
    }
}

private fun mimeFor(name: String, given: String?): String? {
    val g = given?.lowercase()
    if (g in setOf("image/jpeg", "image/png", "image/gif", "image/webp")) return g
    val n = name.lowercase()
    return when {
        n.endsWith(".jpg") || n.endsWith(".jpeg") -> "image/jpeg"
        n.endsWith(".png") -> "image/png"
        n.endsWith(".gif") -> "image/gif"
        n.endsWith(".webp") -> "image/webp"
        else -> null
    }
}

/** Create a post: text (Markdown), link or picture; flair, NSFW, spoiler, inbox replies; the community's rules on top. */
@Composable
fun SubmitScreen(subIn: String?) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    val o = LocalOverlays.current
    val scope = rememberCoroutineScope()
    var sub by rememberSaveable { mutableStateOf(subIn?.removePrefix("r/") ?: "") }
    var kind by rememberSaveable { mutableStateOf("self") }
    var title by rememberSaveable { mutableStateOf("") }
    var body by remember { mutableStateOf(TextFieldValue("")) }
    var url by rememberSaveable { mutableStateOf("") }
    var nsfw by rememberSaveable { mutableStateOf(false) }
    var spoiler by rememberSaveable { mutableStateOf(false) }
    var replies by rememberSaveable { mutableStateOf(true) }
    var rules by remember { mutableStateOf("") }
    var flairs by remember { mutableStateOf<List<Flair>>(emptyList()) }
    var flair by remember { mutableStateOf<Flair?>(null) }
    var image by remember { mutableStateOf<Triple<String, String, ByteArray>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    LaunchedEffect(sub) {
        flair = null
        flairs = emptyList()
        rules = ""
        if (sub.isNotEmpty()) {
            runCatching { c.api.about(sub) }.onSuccess { rules = it.submitText.trim() }
            flairs = runCatching { c.api.linkFlairs(sub) }.getOrDefault(emptyList())
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val cr = context.contentResolver
                    var name = "picture.jpg"
                    cr.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cur -> if (cur.moveToFirst()) name = cur.getString(0) ?: name }
                    val mime = mimeFor(name, cr.getType(uri))
                    val bytes = cr.openInputStream(uri)?.use { input ->
                        val out = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            if (out.size() > 20 * 1024 * 1024) return@runCatching Triple(name, "", ByteArray(0)) to "big"
                        }
                        out.toByteArray()
                    } ?: ByteArray(0)
                    Triple(name, mime ?: "", bytes) to (if (mime == null) "type" else "")
                }.getOrNull()
            }
            when (r?.second) {
                null -> toast(context, R.string.couldnt_read_file)
                "big" -> toast(context, R.string.picture_too_big)
                "type" -> toast(context, R.string.picture_types)
                else -> image = r.first
            }
        }
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenTopBar(stringResource(R.string.create_post)) {
            CtrlButton(stringResource(if (busy) R.string.posting else R.string.post), enabled = !busy, onClick = {
                val problem = when {
                    sub.isEmpty() -> R.string.choose_community_first
                    title.isBlank() -> R.string.give_title
                    kind == "link" && !(url.trim().startsWith("http://") || url.trim().startsWith("https://")) -> R.string.enter_https
                    kind == "image" && image == null -> R.string.choose_picture
                    else -> null
                }
                if (problem != null) {
                    toast(context, problem)
                    return@CtrlButton
                }
                busy = true
                scope.launch {
                    val res = runCatching {
                        withContext(Dispatchers.IO) {
                            var u = url.trim()
                            if (kind == "image") image?.let { (n, m, b) -> u = c.api.uploadImage(n, m, b) }
                            c.api.submit(RedditApi.Submission(sub, title.trim(), kind, body.text, u, nsfw, spoiler, flair?.id ?: "", flair?.text ?: "", replies))
                        }
                    }
                    busy = false
                    res.onSuccess { link ->
                        toast(context, R.string.posted)
                        nav.back()
                        if (link != null && Links.parse(link) is Target.Post) openLink(context, nav, link)
                    }.onFailure { toast(context, humanize(context, it)) }
                }
            })
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Gutter).navigationBarsPadding().padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(CtrlColors.Raised).clickable { picking = true }.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Groups, null, Modifier.size(20.dp), tint = CtrlColors.Text)
                Spacer(Modifier.width(10.dp))
                Text(if (sub.isEmpty()) stringResource(R.string.choose_community) else "r/$sub", style = MaterialTheme.typography.titleSmall, color = CtrlColors.Text)
            }
            if (rules.isNotEmpty()) Text(rules, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
            CtrlTextField(title, { title = it.take(300) }, label = { Text(stringResource(R.string.title)) }, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            Chips(listOf("self" to stringResource(R.string.text), "link" to stringResource(R.string.link), "image" to stringResource(R.string.picture)), kind, padding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { kind = it }
            when (kind) {
                "self" -> MarkdownEditor(body, { body = it }, stringResource(R.string.text_optional))
                "link" -> CtrlTextField(url, { url = it }, placeholder = { Text("https://") }, singleLine = true, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                else -> {
                    image?.let { (_, _, b) ->
                        val bmp = remember(b) { runCatching { android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = 4 }) }.getOrNull() }
                        if (bmp != null) Image(bmp.asImageBitmap(), null, Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Fit)
                    }
                    CtrlButton(stringResource(R.string.choose_picture), icon = Icons.Outlined.AddPhotoAlternate, onClick = {
                        AppLock.expectReturn()
                        pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    })
                }
            }
            Group(modifier = Modifier.padding(horizontal = 0.dp)) {
                if (flairs.isNotEmpty()) {
                    GroupRow(stringResource(R.string.flair), flair?.text ?: stringResource(R.string.none), icon = Icons.Outlined.LocalOffer, showChevron = true, onClick = {
                        o.choose(context.getString(R.string.flair), listOf("" to context.getString(R.string.none)) + flairs.map { it.id to it.text }, flair?.id ?: "") { id -> flair = flairs.firstOrNull { it.id == id } }
                    })
                }
                GroupSwitch("NSFW", checked = nsfw, icon = Icons.Outlined.Warning) { nsfw = it }
                GroupSwitch(stringResource(R.string.spoiler), checked = spoiler, icon = Icons.Outlined.VisibilityOff) { spoiler = it }
                GroupSwitch(stringResource(R.string.replies_in_inbox), checked = replies, icon = Icons.Outlined.Inbox) { replies = it }
            }
        }
    }
    if (picking) CommunityPicker(onDismiss = { picking = false }) { sub = it; picking = false }
}

/** Choose a community: yours, or any by name (Reddit's suggestions as you type). */
@Composable
fun CommunityPicker(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val context = LocalContext.current
    val c = context.container
    var q by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<List<Subreddit>?>(null) }
    LaunchedEffect(Unit) {
        if (c.reddit.signedIn && c.mySubs.value.isEmpty()) runCatching { c.mySubs.value = c.api.subscriptions() }
    }
    LaunchedEffect(q) {
        val t = q.trim().removePrefix("r/")
        if (t.length < 2) {
            found = null
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(250)
        found = runCatching { c.api.autocomplete(t, c.settings.settings.value.showNsfw) }.getOrNull()
    }
    CtrlBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding()) {
            Text(stringResource(R.string.choose_community), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 8.dp))
            CtrlTextField(
                q, { q = it }, singleLine = true, placeholder = { Text(stringResource(R.string.community_name)) }, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { q.trim().removePrefix("r/").takeIf { it.isNotEmpty() }?.let(onPick) }),
            )
            val list = found ?: c.mySubs.value
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 460.dp).padding(top = 8.dp)) {
                items(list, key = { it.name }) { s ->
                    Row(Modifier.fillMaxWidth().clickable { onPick(s.name) }.padding(vertical = 10.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Avatar(s.icon, s.name, 32)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("r/${s.name}", style = MaterialTheme.typography.bodyLarge, color = CtrlColors.Text)
                            Text(Fmt.members(context, s.subscribers), style = MaterialTheme.typography.labelMedium, color = CtrlColors.Muted)
                        }
                    }
                }
            }
        }
    }
}
