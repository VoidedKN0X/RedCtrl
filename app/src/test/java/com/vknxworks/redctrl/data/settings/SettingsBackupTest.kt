package com.vknxworks.redctrl.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** RedCtrl for Linux's backup.rs test, and files moving between Linux and Android. */
class SettingsBackupTest {
    private fun fails(text: String, cur: AppSettings = AppSettings()): BackupFormatException =
        try {
            SettingsBackups.read(text, cur)
            fail("accepted")
            error("")
        } catch (e: BackupFormatException) {
            e
        }

    @Test
    fun roundTripAndRules() {
        val p = AppSettings(layout = "compact", lockTimeout = LockTimeout.MINUTE_1, deviceId = "secretish", filteredSubs = listOf("x"), clientId = "abcdefghij1234")
        val text = SettingsBackups.write(p, wallpaperColour = false, reduceTransparency = true, appVersion = "0.1.0", createdAt = "2026-12-13T10:00:00+01:00")
        assertFalse(text.contains("lock_timeout"))
        assertFalse(text.contains("secretish"))
        assertFalse(text.contains("test_api"))
        val cur = AppSettings(lockTimeout = LockTimeout.HOUR_1, deviceId = "mine")
        val after = SettingsBackups.read(text, cur)
        assertEquals("compact", after.settings.layout)
        assertEquals(listOf("x"), after.settings.filteredSubs)
        assertEquals(LockTimeout.HOUR_1, after.settings.lockTimeout)
        assertEquals("mine", after.settings.deviceId)
        assertEquals("abcdefghij1234", after.settings.clientId)
        assertEquals(false, after.wallpaperColour)
        assertEquals(true, after.reduceTransparency)
        assertEquals("2026-12-13T10:00:00+01:00", after.createdAt)
        val bad = SettingsBackups.read("""{"format":"redctrl-settings","version":1,"settings":{"layout":"weird","check_minutes":7,"client_id":"no spaces allowed here","sort":5}}""", cur)
        assertEquals("card", bad.settings.layout)
        assertEquals(30, bad.settings.checkMinutes)
        assertEquals("", bad.settings.clientId)
        assertEquals("best", bad.settings.sort)
        assertTrue(fails("""{"format":"redctrl-settings","version":9,"settings":{}}""").newer)
        assertFalse(fails("{}").newer)
        assertFalse(fails("""{"version":1,"settings":{}}""").newer)
        assertFalse(fails("""{"format":"docctrl-settings","version":1,"settings":{}}""").newer)
        assertFalse(fails("not json").newer)
    }

    @Test
    fun linuxFileRestores() {
        // What RedCtrl for Linux 1.0 writes (src/ui/backup.rs: Prefs without lock_timeout, browser_id, device_id).
        val linux = """
            {
              "format": "redctrl-settings",
              "version": 1,
              "appVersion": "1.0.1",
              "createdAt": "2026-12-14T21:00:00+01:00",
              "settings": {
                "run_in_background": false,
                "playback_diagnostics": false,
                "theme": "black",
                "wallpaper_colour": false,
                "reduce_transparency": false,
                "client_id": "aB3dE5fG7hI9jK",
                "start_feed": "popular",
                "sort": "top",
                "sort_time": "week",
                "comment_sort": "new",
                "layout": "compact",
                "dim_read": false,
                "filtered_subs": ["spam", "noise"],
                "filtered_words": ["giveaway"],
                "show_nsfw": true,
                "blur_nsfw": false,
                "blur_spoilers": false,
                "data_saver": "always",
                "mute_videos": true,
                "loop_videos": false,
                "notify_inbox": false,
                "check_minutes": 60,
                "history_enabled": true,
                "search_history": false
              }
            }
        """.trimIndent()
        val r = SettingsBackups.read(linux, AppSettings(hideScreenshots = true))
        val s = r.settings
        assertEquals("black", s.theme)
        assertEquals("aB3dE5fG7hI9jK", s.clientId)
        assertEquals("popular", s.startFeed)
        assertEquals("top" to "week", s.sort to s.sortTime)
        assertEquals("new", s.commentSort)
        assertEquals(listOf("spam", "noise"), s.filteredSubs)
        assertEquals(listOf("giveaway"), s.filteredWords)
        assertTrue(s.showNsfw && !s.blurNsfw && !s.blurSpoilers && s.muteVideos && !s.loopVideos)
        assertEquals("always", s.dataSaver)
        assertEquals(60, s.checkMinutes)
        assertFalse(s.runInBackground)
        assertFalse(s.searchHistory)
        // Privacy only gets stricter: a file without the Android switches leaves them on.
        assertTrue(s.hideScreenshots)
        assertEquals(false, r.wallpaperColour)
    }

    @Test
    fun privacyOnlyStricter() {
        val text = SettingsBackups.write(AppSettings(historyEnabled = true, hideRecents = false), true, false, "0.1.0", "x")
        val r = SettingsBackups.read(text, AppSettings(historyEnabled = false, hideRecents = true))
        assertFalse(r.settings.historyEnabled)
        assertTrue(r.settings.hideRecents)
        val off = SettingsBackups.write(AppSettings(historyEnabled = false, hideScreenshots = true), true, false, "0.1.0", "x")
        val r2 = SettingsBackups.read(off, AppSettings())
        assertFalse(r2.settings.historyEnabled)
        assertTrue(r2.settings.hideScreenshots)
    }
}
