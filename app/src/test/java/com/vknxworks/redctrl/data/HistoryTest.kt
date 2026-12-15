package com.vknxworks.redctrl.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** The history's rules (RedCtrl for Linux's history.rs): newest first, no repeats, capped. */
class HistoryTest {
    @Test
    fun postsSearchesAndNotified() {
        var h = History()
        h = h.opened(Seen("a", "A")).opened(Seen("b", "B")).opened(Seen("a", "A again"))
        assertEquals(listOf("a", "b"), h.posts.map { it.id })
        assertEquals("A again", h.posts[0].title)
        repeat(1100) { h = h.opened(Seen("p$it")) }
        assertEquals(History.MAX_POSTS, h.posts.size)
        h = h.searched(" gtk ").searched("phosh").searched("gtk").searched("  ")
        assertEquals(listOf("gtk", "phosh"), h.searches)
        repeat(40) { h = h.searched("q$it") }
        assertEquals(History.MAX_SEARCHES, h.searches.size)
        h = h.notifiedNow(listOf("t1_a", "t4_b")).notifiedNow(listOf("t1_a", "t1_c"))
        assertEquals(listOf("t1_a", "t1_c", "t4_b"), h.notified)
    }
}
