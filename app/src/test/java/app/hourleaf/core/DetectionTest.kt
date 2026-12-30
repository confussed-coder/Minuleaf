// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectionTest {
    @Test
    fun extractsOnlyTheDomainFromWebAddresses() {
        assertEquals("reddit.com", Domains.normalize("  HTTPS://ReDDit.com.:443/r/test?q=x#top  "))
        assertEquals("a.b.example.org", Domains.normalize("a.b.example.org:8080/path"))
        assertEquals("docs.example.org", Domains.normalize("//docs.example.org?next=https://reddit.com"))
        assertEquals("www.reddit.com", Domains.normalize("www.reddit.com"))
        assertEquals("xn--e1afmkfd.xn--p1ai", Domains.normalize("https://ПРИМЕР.РФ/статья"))
        assertEquals("a.io", Domains.normalize("a.io"))
    }

    @Test
    fun rejectsSearchesCredentialsInvalidPortsAndNonDomainInputs() {
        listOf(
            "", "  ", "https://", "ftp://reddit.com", "chrome://settings", "localhost",
            "https://reddit.com@attacker.org", "user:secret@example.com", "reddit.com:abc",
            "reddit.com:65536", "reddit.com:", "reddit.com:0", "127.0.0.1", "[::1]",
            "a..com", "example.com..", "read reddit.com", "a_.org", "-a.com", "a-.com",
            "*.example.org", "ex%2eample.org", "a".repeat(64) + ".com",
            List(4) { "a".repeat(63) }.joinToString(".")
        ).forEach { assertNull(it, Domains.normalize(it)) }
    }

    @Test
    fun acceptsOnlyTheSelectedHostAndItsRealSubdomains() {
        assertTrue(Domains.matches("reddit.com", "reddit.com"))
        assertTrue(Domains.matches("old.www.Reddit.com.", "reddit.com"))
        assertTrue(Domains.matches("новости.пример.рф", "xn--e1afmkfd.xn--p1ai"))
        assertFalse(Domains.matches("notreddit.com", "reddit.com"))
        assertFalse(Domains.matches("reddit.com.fake.org", "reddit.com"))
        assertFalse(Domains.matches("reddit.com", "www.reddit.com"))
        assertFalse(Domains.matches("www.reddit.com", ""))
        assertFalse(Domains.matches("www.reddit.com", "com"))
        assertFalse(Domains.matches("straße.de", "strasse.de"))
    }

    @Test
    fun noReadDuringTypingOrTabSwitchAndNoRememberedAddress() {
        val unexpected = { error("Do not inspect this field") }
        assertNull(Detection.readDomain(true, false, false, unexpected))
        assertNull(Detection.readDomain(false, true, false, unexpected))
        assertNull(Detection.readDomain(false, false, true, unexpected))
        fun current(value: String?) = Detection.readDomain(false, false, false) { value }
        assertEquals("reddit.com", current("https://reddit.com/path"))
        assertNull(current(null))
        assertNull(current("search query"))
        assertEquals("other.org", current("other.org"))
    }

    @Test
    fun regularVideoSearchShelfAndPartialPlayerAreNotShorts() {
        val otherViews = setOf(
            "Shorts", "shorts_shelf", "shorts_tab", "player_view", "player_container",
            "vertical_video", "watch_player", "live_chat", "thumbnail", "search_results"
        )
        for (oneSignal in listOf("reel_recycler", "reel_player_page_container", "reel_watch_fragment_root")) {
            assertFalse(Detection.isPlayer("21.43.523", (otherViews + oneSignal)::contains))
        }
        assertFalse(Detection.isPlayer("21.43.523") {
            it == "reel_recycler" || Detection.coversPlayer(20, 100)
        })
        assertFalse(Detection.coversPlayer(0, 0))
        assertTrue(Detection.coversPlayer(88, 100))
    }

    @Test
    fun knownLayoutsRequireTwoVisiblePlayerSurfaces() {
        val pager = "reel_recycler"
        val player = "reel_player_page_container"
        val fragment = "reel_watch_fragment_root"
        assertTrue(Detection.isPlayer("21.43.523", setOf(pager, player)::contains))
        assertTrue(Detection.isPlayer("20.40.45", setOf(player, fragment)::contains))
        assertTrue(Detection.isPlayer("21.03.36", setOf(pager, fragment)::contains))
    }

    @Test
    fun unknownVersionsDoNotInspectTheWindow() {
        listOf("", "beta", "19.99.99", "21.x", "22.01.01", "210.11.123").forEach { version ->
            assertFalse(Detection.isPlayer(version) { error("Unexpected probe for $version") })
        }
    }
}
