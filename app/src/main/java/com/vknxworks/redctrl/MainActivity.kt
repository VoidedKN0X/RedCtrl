package com.vknxworks.redctrl

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vknxworks.redctrl.notify.InboxChecks
import com.vknxworks.redctrl.ui.lock.AppLock
import com.vknxworks.redctrl.ui.lock.AppLockGate
import com.vknxworks.redctrl.ui.lock.GuardWindow
import com.vknxworks.redctrl.ui.lock.lockCovering
import com.vknxworks.redctrl.ui.nav.AppRoot
import com.vknxworks.redctrl.ui.nav.OpenRequests
import com.vknxworks.redctrl.ui.theme.RedCtrlTheme
import kotlinx.coroutines.launch

private const val KEY_HANDLED = "handled_intents"

class MainActivity : ComponentActivity() {

    override fun onResume() {
        super.onResume()
        // The lock's time-away check (side trips such as a file picker end here).
        val c = container
        AppLock.onMainScreenShown(c.vault.enabled, c.settings.settings.value.lockTimeout.millis)
        c.refreshUnread()
    }

    /**
     * The intents already taken, kept across process death: Android brings back a task whose process was killed
     * with the intent that reopened it (a link tapped in another app, a notification) as the activity's own, so it
     * must open, while an intent already taken, handed back again after a restart, must not open twice.
     */
    private var handled: List<String> = emptyList()

    private fun intentKey(i: Intent): String = listOf(
        i.action, i.dataString, i.type, i.getStringExtra(Intent.EXTRA_TEXT), i.getStringExtra(InboxChecks.EXTRA_OPEN),
    ).joinToString("|")

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList(KEY_HANDLED, ArrayList(handled))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        take(intent)
    }

    /**
     * What another app or a notification asked to open: a Reddit link (reddit: links, and reddit.com and redd.it
     * ones when Android's "Open by default" lets RedCtrl have them), or the inbox. Debug builds also take a local
     * mock's address for testing (`--es redctrl_api http://10.0.2.2:<port>`).
     */
    private fun take(intent: Intent?) {
        if (intent == null) return
        handled = (handled - intentKey(intent) + intentKey(intent)).takeLast(10)
        if (BuildConfig.DEBUG) {
            intent.getStringExtra("redctrl_api")?.let { api ->
                val c = container
                c.appScope.launch { c.settings.update { it.copy(testApi = api) } }
            }
        }
        intent.getStringExtra(InboxChecks.EXTRA_OPEN)?.let {
            intent.removeExtra(InboxChecks.EXTRA_OPEN)
            OpenRequests.pending.value = it
            return
        }
        if (intent.action == Intent.ACTION_VIEW) {
            val uri = intent.data ?: return
            // The sign-in answer page bringing RedCtrl back to the front: nothing to open.
            if (uri.scheme == "redctrl") {
                intent.action = null
                return
            }
            // Once only, also after the activity is recreated.
            intent.action = null
            OpenRequests.pending.value = uri.toString()
        } else if (intent.action == Intent.ACTION_SEND) {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim() ?: return
            intent.action = null
            Regex("https?://\\S+").find(text)?.value?.let { OpenRequests.pending.value = it }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handled = savedInstanceState?.getStringArrayList(KEY_HANDLED).orEmpty()
        if (savedInstanceState == null || intentKey(intent) !in handled) take(intent)
        enableEdgeToEdge()
        val c = container
        c.applyBackground()
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val firstFrame = FirstFrameGate(this)
        setContent {
            val dark = isSystemInDarkTheme()
            DisposableEffect(dark) {
                val bars = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT) else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
                onDispose { }
            }
            val loaded by c.settings.loaded.collectAsStateWithLifecycle()
            val settings by c.settings.settings.collectAsStateWithLifecycle()
            SideEffect { if (loaded) firstFrame.ready = true }
            LaunchedEffect(settings.playbackDiagnostics) {
                c.players.diagnostics = settings.playbackDiagnostics
                c.players.userAgent = { c.reddit.userAgent() }
            }
            // "Hide in screenshots": FLAG_SECURE. Always on while the lock screen or a PIN screen shows.
            val secure = !loaded || settings.hideScreenshots || lockCovering(c.vault)
            // "Hide in recent apps": a blank Recents card. Always with the app lock on.
            val blankRecents = settings.hideRecents || c.vault.enabled
            GuardWindow(lockCovering(c.vault), sensitive = true)
            LaunchedEffect(secure, blankRecents) {
                if (secure) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                setRecentsScreenshotEnabled(!blankRecents)
            }
            RedCtrlTheme(dark) {
                AppLockGate { AppRoot() }
            }
        }
    }
}

/**
 * Holds back the window's first frame until the saved settings have been applied to what is drawn, so the app
 * doesn't flash its default settings first. After [MAX_WAIT_MS] the frame is drawn regardless.
 */
internal class FirstFrameGate(activity: ComponentActivity) {
    @Volatile
    var ready = false

    init {
        val content: View = activity.findViewById(android.R.id.content)
        val started = SystemClock.uptimeMillis()
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!ready && SystemClock.uptimeMillis() - started < MAX_WAIT_MS) return false
                content.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
    }

    private companion object {
        const val MAX_WAIT_MS = 500L
    }
}
