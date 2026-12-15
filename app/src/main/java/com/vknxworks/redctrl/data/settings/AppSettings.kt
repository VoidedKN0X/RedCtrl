package com.vknxworks.redctrl.data.settings

import android.content.Context
import androidx.annotation.StringRes
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vknxworks.redctrl.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.IOException

val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "redctrl")

/** How long RedCtrl can be in the background before the app lock asks again (-1: only after a restart). */
enum class LockTimeout(@StringRes val label: Int, val millis: Long) {
    IMMEDIATELY(R.string.lock_again_immediately, 0L),
    MINUTE_1(R.string.lock_again_1m, 60_000L),
    MINUTES_5(R.string.lock_again_5m, 5 * 60_000L),
    MINUTES_15(R.string.lock_again_15m, 15 * 60_000L),
    HOUR_1(R.string.lock_again_1h, 60 * 60_000L),
    RESTART(R.string.lock_again_restart, -1L),
}

/** Allowed values, the same as RedCtrl for Linux (src/ui/backup.rs). */
object Choices {
    val THEMES = listOf("system", "light", "dark", "black")
    val START_FEEDS = listOf("home", "popular", "all")
    val LAYOUTS = listOf("card", "compact")
    val DATA_SAVER = listOf("mobile", "always", "off")
    val CHECK_MINUTES = listOf(15, 30, 60, 180)
}

/**
 * RedCtrl's settings; the names and defaults are RedCtrl for Linux's (src/data/prefs.rs), so a settings file
 * moves between the two. Nothing secret is in here: the sign-in is kept encrypted on its own.
 */
data class AppSettings(
    /** Inbox checks while the app is closed (Android's job scheduler). */
    val runInBackground: Boolean = true,
    /** A small technical playback log (for bug reports). Off unless you turn it on. */
    val playbackDiagnostics: Boolean = false,
    /** RedCtrl for Linux's theme choice, kept for its settings file; on Android the app follows the phone. */
    val theme: String = "system",
    /** Your Reddit app's client id (reddit.com/prefs/apps, type "installed app"). Not secret. */
    val clientId: String = "",
    /** A random id for application-only tokens (Reddit asks for one per device). Never in a settings file. */
    val deviceId: String = "",
    /** "home", "popular" or "all". */
    val startFeed: String = "home",
    val sort: String = "best",
    val sortTime: String = "day",
    /** Comments: "confidence" (best), "top", "new", "controversial", "old", "qa", "random". */
    val commentSort: String = "confidence",
    /** "card" (big pictures) or "compact" (small picture on the side). */
    val layout: String = "card",
    /** Posts you opened look dimmer. */
    val dimRead: Boolean = true,
    /** Subreddits you never want to see in Popular, All and search (names, lower case). */
    val filteredSubs: List<String> = emptyList(),
    /** Words that hide a post when its title has one (lower case). */
    val filteredWords: List<String> = emptyList(),
    val showNsfw: Boolean = false,
    val blurNsfw: Boolean = true,
    val blurSpoilers: Boolean = true,
    /** "mobile" (on metered networks), "always" or "off": smaller pictures, videos at about 480p. */
    val dataSaver: String = "mobile",
    /** Videos start without sound. */
    val muteVideos: Boolean = false,
    val loopVideos: Boolean = true,
    /** New messages, replies and mentions while the app is closed. */
    val notifyInbox: Boolean = true,
    val checkMinutes: Int = 30,
    val historyEnabled: Boolean = true,
    val searchHistory: Boolean = true,
    /** App lock: when it asks again after RedCtrl was in the background. */
    val lockTimeout: LockTimeout = LockTimeout.IMMEDIATELY,
    /** "Hide in screenshots": FLAG_SECURE on the app's windows (screenshots, recordings and the Recents preview). */
    val hideScreenshots: Boolean = false,
    /** "Hide in recent apps": the Recents view shows a blank card. Screenshots still work. */
    val hideRecents: Boolean = false,
    /** Debug builds only: a local mock of Reddit's API instead of Reddit (never used by release builds). */
    val testApi: String = "",
)

class SettingsRepository(private val context: Context, scope: CoroutineScope) {
    private object K {
        val runInBackground = booleanPreferencesKey("run_in_background")
        val playbackDiagnostics = booleanPreferencesKey("playback_diagnostics")
        val theme = stringPreferencesKey("theme")
        val clientId = stringPreferencesKey("client_id")
        val deviceId = stringPreferencesKey("device_id")
        val startFeed = stringPreferencesKey("start_feed")
        val sort = stringPreferencesKey("sort")
        val sortTime = stringPreferencesKey("sort_time")
        val commentSort = stringPreferencesKey("comment_sort")
        val layout = stringPreferencesKey("layout")
        val dimRead = booleanPreferencesKey("dim_read")
        val filteredSubs = stringPreferencesKey("filtered_subs")
        val filteredWords = stringPreferencesKey("filtered_words")
        val showNsfw = booleanPreferencesKey("show_nsfw")
        val blurNsfw = booleanPreferencesKey("blur_nsfw")
        val blurSpoilers = booleanPreferencesKey("blur_spoilers")
        val dataSaver = stringPreferencesKey("data_saver")
        val muteVideos = booleanPreferencesKey("mute_videos")
        val loopVideos = booleanPreferencesKey("loop_videos")
        val notifyInbox = booleanPreferencesKey("notify_inbox")
        val checkMinutes = intPreferencesKey("check_minutes")
        val historyEnabled = booleanPreferencesKey("history_enabled")
        val searchHistory = booleanPreferencesKey("search_history")
        val lockTimeout = stringPreferencesKey("lock_timeout")
        val hideScreenshots = booleanPreferencesKey("hide_screenshots")
        val hideRecents = booleanPreferencesKey("hide_recents")
        val testApi = stringPreferencesKey("test_api")
    }

    /** The saved settings; if the settings file can't be read, the defaults instead of a crash. */
    private val prefs: Flow<Preferences> = context.appDataStore.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    private val current = MutableStateFlow(AppSettings())
    private val read = MutableStateFlow(false)

    /** The settings; the defaults until the saved ones have been read (see [loaded]). */
    val settings: StateFlow<AppSettings> = current

    /** True once the saved settings have been read from storage. */
    val loaded: StateFlow<Boolean> = read

    init {
        scope.launch {
            prefs.map { it.toSettings() }.collect { s ->
                current.value = s
                read.value = true
            }
        }
    }

    private fun list(s: String?): List<String> = s?.split('\n')?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            runInBackground = this[K.runInBackground] ?: d.runInBackground,
            playbackDiagnostics = this[K.playbackDiagnostics] ?: d.playbackDiagnostics,
            theme = this[K.theme]?.takeIf { it in Choices.THEMES } ?: d.theme,
            clientId = this[K.clientId] ?: d.clientId,
            deviceId = this[K.deviceId] ?: d.deviceId,
            startFeed = this[K.startFeed]?.takeIf { it in Choices.START_FEEDS } ?: d.startFeed,
            sort = this[K.sort] ?: d.sort,
            sortTime = this[K.sortTime] ?: d.sortTime,
            commentSort = this[K.commentSort] ?: d.commentSort,
            layout = this[K.layout]?.takeIf { it in Choices.LAYOUTS } ?: d.layout,
            dimRead = this[K.dimRead] ?: d.dimRead,
            filteredSubs = list(this[K.filteredSubs]),
            filteredWords = list(this[K.filteredWords]),
            showNsfw = this[K.showNsfw] ?: d.showNsfw,
            blurNsfw = this[K.blurNsfw] ?: d.blurNsfw,
            blurSpoilers = this[K.blurSpoilers] ?: d.blurSpoilers,
            dataSaver = this[K.dataSaver]?.takeIf { it in Choices.DATA_SAVER } ?: d.dataSaver,
            muteVideos = this[K.muteVideos] ?: d.muteVideos,
            loopVideos = this[K.loopVideos] ?: d.loopVideos,
            notifyInbox = this[K.notifyInbox] ?: d.notifyInbox,
            checkMinutes = this[K.checkMinutes]?.takeIf { it in Choices.CHECK_MINUTES } ?: d.checkMinutes,
            historyEnabled = this[K.historyEnabled] ?: d.historyEnabled,
            searchHistory = this[K.searchHistory] ?: d.searchHistory,
            lockTimeout = enumOr(this[K.lockTimeout], LockTimeout.IMMEDIATELY),
            hideScreenshots = this[K.hideScreenshots] ?: d.hideScreenshots,
            hideRecents = this[K.hideRecents] ?: d.hideRecents,
            testApi = this[K.testApi] ?: "",
        )
    }

    /** Saves a change. If the phone's storage fails, the change is dropped instead of closing the app. */
    suspend fun update(transform: (AppSettings) -> AppSettings) {
        try {
            context.appDataStore.edit { p ->
                val s = transform(p.toSettings())
                p[K.runInBackground] = s.runInBackground
                p[K.playbackDiagnostics] = s.playbackDiagnostics
                p[K.theme] = s.theme
                p[K.clientId] = s.clientId
                p[K.deviceId] = s.deviceId
                p[K.startFeed] = s.startFeed
                p[K.sort] = s.sort
                p[K.sortTime] = s.sortTime
                p[K.commentSort] = s.commentSort
                p[K.layout] = s.layout
                p[K.dimRead] = s.dimRead
                p[K.filteredSubs] = s.filteredSubs.joinToString("\n")
                p[K.filteredWords] = s.filteredWords.joinToString("\n")
                p[K.showNsfw] = s.showNsfw
                p[K.blurNsfw] = s.blurNsfw
                p[K.blurSpoilers] = s.blurSpoilers
                p[K.dataSaver] = s.dataSaver
                p[K.muteVideos] = s.muteVideos
                p[K.loopVideos] = s.loopVideos
                p[K.notifyInbox] = s.notifyInbox
                p[K.checkMinutes] = s.checkMinutes
                p[K.historyEnabled] = s.historyEnabled
                p[K.searchHistory] = s.searchHistory
                p[K.lockTimeout] = s.lockTimeout.name
                p[K.hideScreenshots] = s.hideScreenshots
                p[K.hideRecents] = s.hideRecents
                p[K.testApi] = s.testApi
            }
        } catch (e: IOException) {
            // Nothing to do: the settings stay as they were.
        }
    }
}

private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
    name?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: default
