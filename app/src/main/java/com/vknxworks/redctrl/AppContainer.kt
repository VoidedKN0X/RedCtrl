package com.vknxworks.redctrl

import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.runtime.mutableStateMapOf
import com.vknxworks.redctrl.data.HistoryStore
import com.vknxworks.redctrl.data.SealedAccountStore
import com.vknxworks.redctrl.data.crypto.DataKeyStore
import com.vknxworks.redctrl.data.crypto.KeystoreWrapper
import com.vknxworks.redctrl.data.lock.LockVault
import com.vknxworks.redctrl.data.reddit.Endpoints
import com.vknxworks.redctrl.data.reddit.HttpTransport
import com.vknxworks.redctrl.data.reddit.Image
import com.vknxworks.redctrl.data.reddit.Multi
import com.vknxworks.redctrl.data.reddit.Post
import com.vknxworks.redctrl.data.reddit.Reddit
import com.vknxworks.redctrl.data.reddit.RedditApi
import com.vknxworks.redctrl.data.reddit.Subreddit
import com.vknxworks.redctrl.data.reddit.Video
import com.vknxworks.redctrl.data.settings.AppSettings
import com.vknxworks.redctrl.data.settings.SettingsRepository
import com.vknxworks.redctrl.notify.InboxChecks
import com.vknxworks.redctrl.ui.lock.AppLock
import com.vknxworks.redctrl.ui.media.Images
import com.vknxworks.redctrl.ui.media.PlayerHub
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Manual dependency container; one per process. */
class AppContainer(val context: Context) {
    /**
     * Background work that outlives a screen (saving settings, votes). A failure there (for example a full disk)
     * must never close the app, so it's dropped here instead of crashing.
     */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ -> })

    val settings = SettingsRepository(context, appScope)

    /** The key the sign-in and the history are encrypted with at rest. */
    private val dataKeys = DataKeyStore(context.filesDir, KeystoreWrapper("redctrl_data_at_rest"))

    val history = HistoryStore(context.filesDir, dataKeys)

    /** The connection to Reddit (tokens, the request window, the User-Agent). */
    val reddit = Reddit(
        transport = HttpTransport(),
        store = SealedAccountStore(context.filesDir, dataKeys),
        settingsClientId = { settings.settings.value.clientId },
        deviceId = { deviceId() },
        version = BuildConfig.VERSION_NAME,
    )
    val api = RedditApi(reddit)

    /** The app lock's PIN and fingerprint key (the shared Ctrl series lock). */
    val vault = LockVault(context, "redctrl")

    /** Things changed in this run, so every list and page shows the same: votes (1, -1, 0), saved, gone, joined. */
    val votes = mutableStateMapOf<String, Int>()
    val saved = mutableStateMapOf<String, Boolean>()
    val gone = mutableStateMapOf<String, Boolean>()
    val joined = mutableStateMapOf<String, Boolean>()
    /** Replies you sent to inbox items in this run (shown under them). */
    val sentReplies = mutableStateMapOf<String, List<String>>()

    /** Posts already loaded, so a post page shows at once (by id). */
    private val posts = object : LinkedHashMap<String, Post>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Post>?) = size > 200
    }

    fun remember(p: Post) = synchronized(posts) { posts[p.id] = p }
    fun knownPost(id: String): Post? = synchronized(posts) { posts[id] }

    /** Pictures and videos handed to the full-screen viewers (by key). */
    val galleries = HashMap<String, Pair<List<Image>, Int>>()
    val videos = HashMap<String, Video>()

    /** Your communities and custom feeds (for the pickers), once loaded. */
    val mySubs = MutableStateFlow<List<Subreddit>>(emptyList())
    val myMultis = MutableStateFlow<List<Multi>>(emptyList())

    /** Communities tab: load again (after joining, leaving or changing a custom feed). */
    val communitiesChanged = MutableStateFlow(0)

    /** The inbox's unread count (the badge on the Inbox tab). */
    val unread = MutableStateFlow(0)
    @Volatile private var unreadAt = 0L

    /** Callbacks for the reply and edit screens (by key): what to do with the result. */
    val pending = HashMap<String, (Any) -> Unit>()

    val images = Images(context, { reddit.userAgent() })
    val players = PlayerHub(context)

    init {
        AppLock.onLocked = { onLocked() }
        appScope.launch {
            // Debug builds only: a local mock of Reddit's API on this computer (never in release builds).
            settings.settings.collect { s ->
                val api = s.testApi
                val want = if (BuildConfig.DEBUG && (api.startsWith("http://127.0.0.1:") || api.startsWith("http://10.0.2.2:"))) {
                    Endpoints(api.trimEnd('/'), api.trimEnd('/'))
                } else {
                    Endpoints()
                }
                if (want != reddit.endpoints) {
                    reddit.endpoints = want
                    reddit.clientChanged()
                }
            }
        }
    }

    /** The random device id for application-only tokens, made once. */
    private fun deviceId(): String {
        val id = settings.settings.value.deviceId
        if (id.length >= 20) return id
        val made = Reddit.randomId(25)
        appScope.launch { settings.update { if (it.deviceId.length >= 20) it else it.copy(deviceId = made) } }
        return made
    }

    /** Saving data now (the setting and the network). */
    fun savingData(s: AppSettings = settings.settings.value): Boolean = when (s.dataSaver) {
        "always" -> true
        "off" -> false
        else -> runCatching { context.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered }.getOrDefault(false)
    }

    /** The unread count, at most once a minute unless [force]. */
    fun refreshUnread(force: Boolean = false) {
        if (!reddit.signedIn) {
            unread.value = 0
            return
        }
        val now = System.currentTimeMillis()
        if (!force && now - unreadAt < 60_000) return
        unreadAt = now
        appScope.launch { runCatching { api.unread() }.onSuccess { unread.value = it.size } }
    }

    /** Applies the background settings (inbox checks with Android's job scheduler). */
    fun applyBackground() {
        appScope.launch {
            settings.loaded.first { it }
            InboxChecks.apply(context, this@AppContainer)
        }
    }

    /** Turns the app lock on with [pin]. */
    suspend fun enableLock(pin: String) {
        AppLock.markUnlocked()
        withContext(Dispatchers.Default) { vault.setUp(pin) }
    }

    fun disableLock() {
        vault.disable()
    }

    /**
     * "Forgot PIN?": the PIN can't be recovered, and skipping it would make the lock pointless, so what the lock
     * protects goes with it, as in RedCtrl for Linux: the history and cached pictures are deleted and you're signed
     * out of Reddit (on this phone). The settings and your app id stay.
     */
    suspend fun forgetEverything() {
        withContext(Dispatchers.Main) { players.stopAll() }
        history.wipe()
        reddit.forget()
        withContext(Dispatchers.IO) { images.clear() }
        InboxChecks.apply(context, this)
        unread.value = 0
        vault.disable()
        AppLock.markUnlocked()
    }

    fun onLocked() {
        players.stopAll()
        vault.close()
    }

    fun onUnlocked() {
        AppLock.markUnlocked()
    }
}

val Context.container: AppContainer
    get() = (applicationContext as RedCtrlApp).container
