package com.mesflit.mesanime

import com.mesflit.mesanime.ui.GiscusConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommentsConfigTest {
    @Test
    fun termMatchesWebsiteFormat() {
        // Website (assets/js/izleme.js) uses `${anime.id}/${ep.id}`.
        assertEquals("one-piece/s1e5", GiscusConfig.termFor("one-piece", "s1e5"))
    }

    @Test
    fun htmlUsesSharedGiscusThreadAndEscapesTerm() {
        val html = GiscusConfig.html("a\"b<c>/ep&1")
        assertTrue(html.contains("data-repo=\"mesflit/mes-anime\""))
        assertTrue(html.contains("data-mapping=\"specific\""))
        assertTrue(html.contains("data-term=\"a&quot;b&lt;c&gt;/ep&amp;1\""))
        assertFalse(html.contains("a\"b<c>"))
    }
}
