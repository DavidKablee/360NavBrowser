package com.ceexplorer.browser

import com.ceexplorer.browser.data.PasswordEntry
import com.ceexplorer.browser.web.Autofill
import com.ceexplorer.browser.web.ProxyManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyRulesTest {

    private fun saved(origin: String) = PasswordEntry(1, origin, "me", "secret", 0)

    private fun offered(page: String, savedFor: String) = Autofill.passwordsFor(page, listOf(saved(savedFor))).isNotEmpty()

    @Test
    fun passwordsAreOfferedOnlyOnTheirOwnSite() {
        assertTrue(offered("https://example.com/login", "example.com"))
        assertTrue(offered("https://www.example.com/a?b=c|d", "https://example.com/signin"))
        assertFalse(offered("https://evil-example.com/", "example.com"))
        assertFalse(offered("https://example.com.evil.net/", "example.com"))
        assertFalse(offered("https://user-pages.example.com/", "example.com"))
        assertFalse(offered("https://evil.net/?next=https://example.com", "example.com"))
        assertFalse(offered("https://example.com@evil.net/", "example.com"))
        assertFalse(offered("file:///sdcard/page.html", "example.com"))
    }

    @Test
    fun passwordsAreNotOfferedOverPlainHttpUnlessLocalOrSavedThatWay() {
        assertFalse(offered("http://example.com/", "example.com"))
        assertFalse(offered("http://example.com/", "https://example.com"))
        assertTrue(offered("http://example.com/", "http://example.com"))
        assertTrue(offered("http://192.168.1.1/", "192.168.1.1"))
        assertFalse(offered("https://example.com:8443/", "example.com:9000"))
        assertTrue(offered("https://example.com:8443/", "example.com:8443"))
    }

    @Test
    fun originMatchesWhatJavaScriptReports() {
        assertEquals("https://example.com", Autofill.origin("https://Example.com:443/x"))
        assertEquals("http://localhost:8765", Autofill.origin("http://localhost:8765/a#b"))
        assertNull(Autofill.origin("about:blank"))
    }

    @Test
    fun onlyThisDeviceAndTheLocalNetworkSkipTheProxy() {
        listOf("localhost", "127.0.0.1", "10.0.0.5", "192.168.1.1", "172.20.0.1", "printer.local").forEach {
            assertTrue(it, ProxyManager.bypasses(it))
        }
        listOf("8.8.8.8", "172.32.0.1", "example.com", "example.test", "10.example.com", "intranet").forEach {
            assertFalse(it, ProxyManager.bypasses(it))
        }
    }

    @Test
    fun anUnfinishedProxyIsNotARule() {
        assertNull(ProxyManager.hostPort("", 8080))
        assertNull(ProxyManager.hostPort("a b", 8080))
        assertNull(ProxyManager.hostPort("proxy", 0))
        assertEquals("proxy:3128", ProxyManager.hostPort(" proxy ", 3128))
    }
}
