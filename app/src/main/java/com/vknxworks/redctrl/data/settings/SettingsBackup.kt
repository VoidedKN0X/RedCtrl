package com.vknxworks.redctrl.data.settings

import com.vknxworks.redctrl.data.reddit.Reddit
import com.vknxworks.redctrl.data.reddit.RedditApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

class BackupFormatException(val newer: Boolean) : Exception()

/**
 * A RedCtrl settings file, the same format as RedCtrl for Linux (src/ui/backup.rs), so a file from either
 * restores on the other:
 *
 *     {"format": "redctrl-settings", "version": 1, "appVersion": …, "createdAt": …, "settings": {snake_case …}}
 *
 * Never the sign-in, the app lock or its PIN, the device id or the history. Unknown or odd values are left as
 * they are. Privacy settings only get stricter on restore: the file can turn the history off and the hide
 * switches on, never the other way round.
 */
object SettingsBackups {
    const val FORMAT = "redctrl-settings"
    const val VERSION = 1
    const val MAX_BYTES = 128 * 1024

    private val json = Json { prettyPrint = true }

    /** The settings file's text. [wallpaperColour] and [reduceTransparency] live outside [AppSettings]. */
    fun write(s: AppSettings, wallpaperColour: Boolean, reduceTransparency: Boolean, appVersion: String, createdAt: String): String {
        val settings = buildJsonObject {
            put("run_in_background", s.runInBackground)
            put("playback_diagnostics", s.playbackDiagnostics)
            put("theme", s.theme)
            put("wallpaper_colour", wallpaperColour)
            put("reduce_transparency", reduceTransparency)
            put("client_id", s.clientId)
            put("start_feed", s.startFeed)
            put("sort", s.sort)
            put("sort_time", s.sortTime)
            put("comment_sort", s.commentSort)
            put("layout", s.layout)
            put("dim_read", s.dimRead)
            put("filtered_subs", JsonArray(s.filteredSubs.map { JsonPrimitive(it) }))
            put("filtered_words", JsonArray(s.filteredWords.map { JsonPrimitive(it) }))
            put("show_nsfw", s.showNsfw)
            put("blur_nsfw", s.blurNsfw)
            put("blur_spoilers", s.blurSpoilers)
            put("data_saver", s.dataSaver)
            put("mute_videos", s.muteVideos)
            put("loop_videos", s.loopVideos)
            put("notify_inbox", s.notifyInbox)
            put("check_minutes", s.checkMinutes)
            put("history_enabled", s.historyEnabled)
            put("search_history", s.searchHistory)
            // Android only (RedCtrl for Linux ignores keys it doesn't have).
            put("hide_screenshots", s.hideScreenshots)
            put("hide_recents", s.hideRecents)
        }
        val root = buildJsonObject {
            put("format", FORMAT)
            put("version", VERSION)
            put("appVersion", appVersion)
            put("createdAt", createdAt)
            put("settings", settings)
        }
        return json.encodeToString(JsonElement.serializer(), root)
    }

    /** What a file restores: the new settings and the two look switches (null: not in the file). */
    data class Restored(val settings: AppSettings, val wallpaperColour: Boolean?, val reduceTransparency: Boolean?, val createdAt: String?)

    /** [cur] with the file's settings; throws [BackupFormatException]. */
    fun read(text: String, cur: AppSettings): Restored {
        val root = runCatching { Json.parseToJsonElement(text) }.getOrNull() as? JsonObject ?: throw BackupFormatException(false)
        if ((root["format"] as? JsonPrimitive)?.takeIf { it.isString }?.content != FORMAT) throw BackupFormatException(false)
        val version = (root["version"] as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull ?: throw BackupFormatException(false)
        if (version > VERSION) throw BackupFormatException(true)
        if (version < 1) throw BackupFormatException(false)
        val s = root["settings"] as? JsonObject ?: throw BackupFormatException(false)

        fun str(k: String): String? = (s[k] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
        fun bool(k: String): Boolean? = (s[k] as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull
        fun int(k: String): Int? = (s[k] as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
        fun list(k: String): List<String>? = (s[k] as? JsonArray)?.let { a -> a.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content } }
        fun pick(k: String, allowed: Collection<String>, current: String): String = str(k)?.takeIf { it in allowed } ?: current

        val clientId = str("client_id")?.let { if (it.isEmpty() || Reddit.validClientId(it)) it.trim() else null } ?: cur.clientId
        val next = cur.copy(
            runInBackground = bool("run_in_background") ?: cur.runInBackground,
            playbackDiagnostics = bool("playback_diagnostics") ?: cur.playbackDiagnostics,
            theme = pick("theme", Choices.THEMES, cur.theme),
            clientId = clientId,
            startFeed = pick("start_feed", Choices.START_FEEDS, cur.startFeed),
            sort = pick("sort", RedditApi.SORTS, cur.sort),
            sortTime = pick("sort_time", RedditApi.TIMES, cur.sortTime),
            commentSort = pick("comment_sort", RedditApi.COMMENT_SORTS, cur.commentSort),
            layout = pick("layout", Choices.LAYOUTS, cur.layout),
            dimRead = bool("dim_read") ?: cur.dimRead,
            filteredSubs = list("filtered_subs")?.map { it.trim().removePrefix("r/").lowercase() }?.filter { it.isNotEmpty() }?.distinct() ?: cur.filteredSubs,
            filteredWords = list("filtered_words")?.map { it.trim().lowercase() }?.filter { it.isNotEmpty() }?.distinct() ?: cur.filteredWords,
            showNsfw = bool("show_nsfw") ?: cur.showNsfw,
            blurNsfw = bool("blur_nsfw") ?: cur.blurNsfw,
            blurSpoilers = bool("blur_spoilers") ?: cur.blurSpoilers,
            dataSaver = pick("data_saver", Choices.DATA_SAVER, cur.dataSaver),
            muteVideos = bool("mute_videos") ?: cur.muteVideos,
            loopVideos = bool("loop_videos") ?: cur.loopVideos,
            notifyInbox = bool("notify_inbox") ?: cur.notifyInbox,
            checkMinutes = int("check_minutes")?.takeIf { it in Choices.CHECK_MINUTES } ?: cur.checkMinutes,
            historyEnabled = cur.historyEnabled && bool("history_enabled") != false,
            searchHistory = cur.searchHistory && bool("search_history") != false,
            hideScreenshots = cur.hideScreenshots || bool("hide_screenshots") == true,
            hideRecents = cur.hideRecents || bool("hide_recents") == true,
        )
        return Restored(next, bool("wallpaper_colour"), bool("reduce_transparency"), (root["createdAt"] as? JsonPrimitive)?.takeIf { it.isString }?.content)
    }
}
