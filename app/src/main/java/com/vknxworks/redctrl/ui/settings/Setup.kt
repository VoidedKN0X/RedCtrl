package com.vknxworks.redctrl.ui.settings

import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vknxworks.redctrl.AppContainer
import com.vknxworks.redctrl.R
import com.vknxworks.redctrl.container
import com.vknxworks.redctrl.data.reddit.Problem
import com.vknxworks.redctrl.data.reddit.Reddit
import com.vknxworks.redctrl.data.reddit.RedirectListener
import com.vknxworks.redctrl.notify.InboxChecks
import com.vknxworks.redctrl.ui.components.CtrlButton
import com.vknxworks.redctrl.ui.components.CtrlCard
import com.vknxworks.redctrl.ui.components.CtrlSquareButton
import com.vknxworks.redctrl.ui.components.CtrlTextField
import com.vknxworks.redctrl.ui.components.Group
import com.vknxworks.redctrl.ui.components.ScreenTopBar
import com.vknxworks.redctrl.ui.copy
import com.vknxworks.redctrl.ui.humanize
import com.vknxworks.redctrl.ui.nav.LocalNavigator
import com.vknxworks.redctrl.ui.nav.SignInRoute
import com.vknxworks.redctrl.ui.openUrl
import com.vknxworks.redctrl.ui.theme.CtrlColors
import com.vknxworks.redctrl.ui.theme.Gutter
import com.vknxworks.redctrl.ui.toast
import kotlinx.coroutines.Job
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch

private const val APPS_URL = "https://www.reddit.com/prefs/apps"

@Composable
private fun Step(n: Int, text: String, bold: String? = null) {
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.size(28.dp).clip(CircleShape).background(CtrlColors.Accent), contentAlignment = Alignment.Center) {
            Text(n.toString(), style = MaterialTheme.typography.labelLarge, color = CtrlColors.OnAccent)
        }
        Spacer(Modifier.width(12.dp))
        val shown = androidx.compose.ui.text.buildAnnotatedString {
            val at = if (bold.isNullOrEmpty()) -1 else text.indexOf(bold)
            if (at < 0) {
                append(text)
            } else {
                append(text.substring(0, at))
                pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold))
                append(bold)
                pop()
                append(text.substring(at + bold!!.length))
            }
        }
        Text(shown, style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Text, modifier = Modifier.weight(1f).padding(top = 4.dp))
    }
}

/**
 * Your own Reddit app id, the first screen: Reddit lets third-party apps in only with one. Five steps on
 * reddit.com, then Sign in or just read without an account (RedCtrl for Linux's setup.rs).
 */
@Composable
fun SetupScreen(first: Boolean = false) {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    var id by rememberSaveable { mutableStateOf(c.reddit.clientId()) }
    fun save(): Boolean {
        val v = id.trim()
        if (!Reddit.validClientId(v)) {
            toast(context, R.string.client_id_invalid)
            return false
        }
        c.appScope.launch { c.settings.update { it.copy(clientId = v) } }
        c.reddit.clientChanged()
        return true
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenTopBar(stringResource(R.string.set_up), showBack = !first)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 32.dp)) {
            Column(Modifier.padding(horizontal = Gutter, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.welcome_to, "RedCtrl"), style = MaterialTheme.typography.headlineSmall, color = CtrlColors.Text)
                Text(stringResource(R.string.setup_intro), style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Muted)
            }
            CtrlCard(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 8.dp), padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Step(1, stringResource(R.string.setup_step1))
                    TextButton(onClick = { openUrl(context, APPS_URL) }, modifier = Modifier.padding(start = 32.dp)) {
                        androidx.compose.material3.Icon(Icons.Outlined.Language, null, tint = CtrlColors.AccentText)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.open_prefs_apps), color = CtrlColors.AccentText)
                    }
                    Step(2, stringResource(R.string.setup_step2))
                    Step(3, stringResource(R.string.setup_step3, stringResource(R.string.installed_app)), stringResource(R.string.installed_app))
                    Step(4, stringResource(R.string.setup_step4))
                    Row(Modifier.padding(start = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(Reddit.REDIRECT_URI, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = CtrlColors.Text, modifier = Modifier.weight(1f))
                        CtrlSquareButton(Icons.Outlined.ContentCopy, stringResource(R.string.copy), onClick = { copy(context, Reddit.REDIRECT_URI) }, size = 36.dp)
                    }
                    Step(5, stringResource(R.string.setup_step5))
                }
            }
            Group(stringResource(R.string.your_reddit_app), footer = stringResource(R.string.client_id_footer)) {
                CtrlTextField(
                    id, { id = it.trim() }, singleLine = true,
                    label = { Text(stringResource(R.string.client_id)) },
                    trailingIcon = {
                        CtrlSquareButton(Icons.Outlined.ContentPaste, stringResource(R.string.paste), onClick = {
                            context.getSystemService(ClipboardManager::class.java)?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()?.let { id = it }
                        }, size = 36.dp, tint = CtrlColors.Muted)
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                )
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = Gutter, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CtrlButton(stringResource(R.string.sign_in_with_reddit), icon = Icons.AutoMirrored.Outlined.Login, modifier = Modifier.fillMaxWidth(), onClick = { if (save()) nav.navigate(SignInRoute) })
                TextButton(onClick = { if (save()) { if (first) nav.home() else nav.back() } }) { Text(stringResource(R.string.just_read), color = CtrlColors.AccentText) }
                Text(stringResource(R.string.not_affiliated), style = MaterialTheme.typography.bodySmall, color = CtrlColors.Muted)
            }
        }
    }
}

/**
 * Signing in: Reddit's own page in the browser, the answer comes back to 127.0.0.1:65010 on this phone. The
 * answer arrives while the browser is in front, and Android 15+ (and many phone makers) block the network of
 * apps in the background, so the code is kept and swapped for tokens only once RedCtrl is in front again (the
 * answer page brings it there); a network failure is tried once more.
 */
class SignInModel(private val c: AppContainer, private val app: String, private val done: String, private val back: String) : ViewModel() {
    val state = Reddit.newState()
    val clientId = c.reddit.clientId()
    val url = c.reddit.authorizeUrl(clientId, state)
    var status by mutableStateOf<String?>(null)
    var waiting by mutableStateOf(true)
    var signedIn by mutableStateOf<String?>(null)
    var busy by mutableStateOf(false)
    /** The code Reddit sent, waiting for the app to be in front. */
    var pendingCode by mutableStateOf<String?>(null)
        private set
    private var finishing = false
    private var listener: Job? = null

    fun listen(onProblem: (Throwable) -> Unit) {
        if (listener != null) return
        listener = viewModelScope.launch {
            runCatching { RedirectListener.await(app, done, back = back) }
                .onSuccess { take(it, onProblem) }
                .onFailure {
                    waiting = false
                    if (it is Problem) onProblem(it)
                }
        }
    }

    /** Keeps the code from [addr] (the redirect, or an address pasted by hand). */
    fun take(addr: String, onProblem: (Throwable) -> Unit) {
        if (finishing) return
        try {
            pendingCode = Reddit.parseRedirect(addr, state)
            listener?.cancel()
            waiting = false
        } catch (e: Throwable) {
            onProblem(e)
        }
    }

    /** Swaps the kept code for tokens; only called while the app is in front. */
    fun exchange(onProblem: (Throwable) -> Unit) {
        val code = pendingCode ?: return
        if (finishing) return
        finishing = true
        busy = true
        viewModelScope.launch {
            var r = runCatching { c.reddit.finishSignIn(clientId, code) }
            if (r.exceptionOrNull() is Problem.Network) {
                kotlinx.coroutines.delay(1500)
                r = runCatching { c.reddit.finishSignIn(clientId, code) }
            }
            busy = false
            r.onSuccess { a ->
                pendingCode = null
                c.appScope.launch { c.settings.update { it.copy(clientId = a.clientId) } }
                InboxChecks.apply(c.context, c)
                c.refreshUnread(true)
                signedIn = a.username
            }.onFailure {
                finishing = false
                // A network failure keeps the code: "Try again" uses it (Reddit's codes last a few minutes).
                if (it !is Problem.Network) pendingCode = null
                onProblem(it)
            }
        }
    }
}

@Composable
fun SignInScreen() {
    val context = LocalContext.current
    val c = context.container
    val nav = LocalNavigator.current
    if (c.reddit.clientId().isEmpty()) {
        SetupScreen()
        return
    }
    val back = "intent://signin#Intent;scheme=redctrl;package=${context.packageName};end"
    val m: SignInModel = viewModel { SignInModel(c, "RedCtrl", context.getString(R.string.go_back_to_app, "RedCtrl"), back) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    // The code is swapped for tokens only while RedCtrl is in front (Android blocks background network).
    LaunchedEffect(m.pendingCode) {
        if (m.pendingCode != null) lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) { m.exchange { e -> m.status = humanize(context, e) } }
    }
    var paste by rememberSaveable { mutableStateOf("") }
    val onProblem: (Throwable) -> Unit = { m.status = humanize(context, it) }
    LaunchedEffect(Unit) {
        m.listen(onProblem)
        openUrl(context, m.url)
    }
    LaunchedEffect(m.signedIn) {
        m.signedIn?.let {
            toast(context, context.getString(R.string.signed_in_as, it))
            nav.home()
        }
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenTopBar(stringResource(R.string.sign_in))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 32.dp)) {
            Column(Modifier.padding(horizontal = Gutter, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (m.waiting) CircularProgressIndicator(Modifier.size(32.dp), color = CtrlColors.AccentText, strokeWidth = 3.dp)
                Text(stringResource(R.string.sign_in_on_reddit), style = MaterialTheme.typography.headlineSmall, color = CtrlColors.Text)
                Text(m.status ?: stringResource(R.string.sign_in_browser_note), style = MaterialTheme.typography.bodyMedium, color = if (m.status != null) CtrlColors.Error else CtrlColors.Muted)
                if (m.busy) Text(stringResource(R.string.signing_in), style = MaterialTheme.typography.bodyMedium, color = CtrlColors.Text)
                if (m.pendingCode != null && !m.busy) {
                    CtrlButton(stringResource(R.string.retry), onClick = { m.exchange(onProblem) })
                    if (com.vknxworks.redctrl.ui.networkBlocked(context)) {
                        TextButton(onClick = { com.vknxworks.redctrl.ui.openAppSettings(context) }) { Text(stringResource(R.string.app_settings), color = CtrlColors.AccentText) }
                    }
                } else {
                    CtrlButton(stringResource(R.string.open_page_again), icon = Icons.Outlined.Language, onClick = { openUrl(context, m.url) })
                }
            }
            Group(stringResource(R.string.didnt_come_back), footer = stringResource(R.string.paste_address_note)) {
                CtrlTextField(
                    paste, { paste = it }, singleLine = true,
                    label = { Text(stringResource(R.string.address_sent_to)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { m.take(paste.trim(), onProblem) }),
                    trailingIcon = { TextButton(onClick = { m.take(paste.trim(), onProblem) }) { Text(stringResource(R.string.sign_in), color = CtrlColors.AccentText) } },
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                )
            }
        }
    }
}
