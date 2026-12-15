package com.vknxworks.redctrl.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vknxworks.redctrl.R
import com.vknxworks.redctrl.container
import com.vknxworks.redctrl.ui.components.ChoiceSheet
import com.vknxworks.redctrl.ui.components.CtrlAlertDialog
import com.vknxworks.redctrl.ui.components.CtrlBottomSheet
import com.vknxworks.redctrl.ui.components.CtrlTextField
import com.vknxworks.redctrl.ui.components.Group
import com.vknxworks.redctrl.ui.components.GroupRow
import com.vknxworks.redctrl.ui.nav.LocalNavigator
import com.vknxworks.redctrl.ui.nav.SignInRoute
import com.vknxworks.redctrl.ui.theme.CtrlColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One row of an action sheet. */
data class SheetAction(val icon: ImageVector, val label: String, val run: () -> Unit)

/**
 * The menus and questions every screen uses, shown by one host at the root (RedCtrl for Linux's menus.sheet,
 * widgets.confirm, choose and prompt): action sheets, confirmations, choices and a short text question.
 */
class Overlays {
    internal sealed interface Shown {
        data class Sheet(val title: String, val actions: List<SheetAction>) : Shown
        data class Confirm(val title: String, val body: String?, val confirm: String, val destructive: Boolean, val onConfirm: () -> Unit) : Shown
        data class Choose(val title: String, val note: String?, val options: List<Pair<Any?, String>>, val selected: Any?, val onPick: (Any?) -> Unit) : Shown
        data class Prompt(val title: String, val body: String?, val initial: String, val label: String, val confirm: String, val onDone: (String) -> Unit) : Shown
    }

    internal var shown by mutableStateOf<Shown?>(null)

    fun sheet(title: String, actions: List<SheetAction>) { shown = Shown.Sheet(title, actions) }

    fun confirm(title: String, body: String?, confirm: String, destructive: Boolean = true, onConfirm: () -> Unit) {
        shown = Shown.Confirm(title, body, confirm, destructive, onConfirm)
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> choose(title: String, options: List<Pair<T, String>>, selected: T?, note: String? = null, onPick: (T) -> Unit) {
        shown = Shown.Choose(title, note, options as List<Pair<Any?, String>>, selected) { onPick(it as T) }
    }

    fun prompt(title: String, body: String?, label: String, confirm: String, initial: String = "", onDone: (String) -> Unit) {
        shown = Shown.Prompt(title, body, initial, label, confirm, onDone)
    }
}

val LocalOverlays = staticCompositionLocalOf<Overlays> { error("No overlays") }

/** The easter egg (confetti), fired from anywhere. */
val LocalEgg = staticCompositionLocalOf<com.vknxworks.redctrl.ui.theme.Egg?> { null }

/** Provides [LocalOverlays] to [content] and shows what's asked. */
@Composable
fun OverlayHost(content: @Composable () -> Unit) {
    val o = remember { Overlays() }
    CompositionLocalProvider(LocalOverlays provides o) {
        content()
        when (val s = o.shown) {
            null -> {}
            is Overlays.Shown.Sheet -> CtrlBottomSheet(onDismissRequest = { o.shown = null }) {
                Text(s.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
                Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 12.dp)) {
                    Group {
                        s.actions.forEach { a ->
                            GroupRow(a.label, icon = a.icon, onClick = {
                                o.shown = null
                                a.run()
                            })
                        }
                    }
                }
            }
            is Overlays.Shown.Confirm -> CtrlAlertDialog(
                onDismissRequest = { o.shown = null },
                title = { Text(s.title, style = MaterialTheme.typography.titleLarge) },
                text = s.body?.let { { Text(it, style = MaterialTheme.typography.bodyMedium) } },
                confirmButton = {
                    TextButton(onClick = {
                        o.shown = null
                        s.onConfirm()
                    }) { Text(s.confirm, color = if (s.destructive) CtrlColors.Error else CtrlColors.AccentText) }
                },
                dismissButton = { TextButton(onClick = { o.shown = null }) { Text(stringResource(R.string.cancel), color = CtrlColors.Text) } },
            )
            is Overlays.Shown.Choose -> if (s.note == null) {
                ChoiceSheet(s.title, s.options, s.selected, onDismiss = { o.shown = null }) {
                    o.shown = null
                    s.onPick(it)
                }
            } else {
                CtrlBottomSheet(onDismissRequest = { o.shown = null }) {
                    Text(s.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
                    Text(s.note, style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted, modifier = Modifier.padding(horizontal = 24.dp))
                    Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 12.dp)) {
                        Group {
                            s.options.forEach { (v, label) ->
                                GroupRow(label, onClick = {
                                    o.shown = null
                                    s.onPick(v)
                                })
                            }
                        }
                    }
                }
            }
            is Overlays.Shown.Prompt -> {
                var text by remember(s) { mutableStateOf(s.initial) }
                CtrlAlertDialog(
                    onDismissRequest = { o.shown = null },
                    title = { Text(s.title, style = MaterialTheme.typography.titleLarge) },
                    text = {
                        Column {
                            s.body?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 10.dp)) }
                            CtrlTextField(
                                value = text,
                                onValueChange = { text = it.take(100) },
                                label = { Text(s.label) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(enabled = text.isNotBlank(), onClick = {
                            o.shown = null
                            s.onDone(text.trim())
                        }) { Text(s.confirm) }
                    },
                    dismissButton = { TextButton(onClick = { o.shown = null }) { Text(stringResource(R.string.cancel), color = CtrlColors.Text) } },
                )
            }
        }
    }
}

/** What screens use to act: Reddit calls with a toast after, sign-in checks. */
class Actions(private val context: android.content.Context, private val overlays: Overlays, private val nav: com.vknxworks.redctrl.ui.nav.Navigator, private val scope: CoroutineScope) {
    val c = context.container

    /** False (and offers to sign in) when there's no account. */
    fun needAccount(): Boolean {
        if (c.reddit.signedIn) return false
        overlays.confirm(context.getString(R.string.sign_in_first), context.getString(R.string.sign_in_first_body), context.getString(R.string.sign_in), destructive = false) {
            nav.navigate(SignInRoute)
        }
        return true
    }

    /** Runs [work]; says [ok] (if any) when it worked, the problem when not; then [then]. */
    fun act(ok: Int?, work: suspend () -> Unit, then: () -> Unit = {}, failed: () -> Unit = {}) {
        scope.launch {
            val r = runCatching { withContext(Dispatchers.IO) { work() } }
            r.onSuccess {
                if (ok != null) toast(context, ok)
                then()
            }.onFailure {
                toast(context, humanize(context, it))
                failed()
            }
        }
    }
}

@Composable
fun rememberActions(): Actions {
    val context = LocalContext.current
    val overlays = LocalOverlays.current
    val nav = LocalNavigator.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    return remember(nav) { Actions(context, overlays, nav, scope) }
}
