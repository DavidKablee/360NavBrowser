package com.ceexplorer.browser

import com.ceexplorer.browser.data.UserScriptRunAt
import com.ceexplorer.browser.data.parseUserScript
import com.ceexplorer.browser.data.userScriptPatternToRegex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserScriptTest {
    private fun matches(pattern: String, url: String) = Regex(userScriptPatternToRegex(pattern)).containsMatchIn(url)

    @Test fun parsesHeader() {
        val s = parseUserScript(
            "// ==UserScript==\n// @name  Dark Fix\n// @description  Fixes things\n// @version 1.2\n" +
                "// @match https://*.example.com/*\n// @exclude https://example.com/private/*\n// @run-at document-start\n" +
                "// ==/UserScript==\nconsole.log(1)",
            "https://x.test/dark.user.js", 7, 0
        )
        assertNotNull(s)
        assertEquals("Dark Fix", s!!.name)
        assertEquals("1.2", s.version)
        assertEquals(listOf("https://*.example.com/*"), s.matches)
        assertEquals(1, s.excludes.size)
        assertEquals(UserScriptRunAt.START, s.runAt)
    }

    @Test fun headerlessScriptRunsEverywhere() {
        val s = parseUserScript("document.title='x'", null, 1, 0)!!
        assertTrue(s.matches.isEmpty())
        assertEquals("Untitled script", s.name)
    }

    @Test fun blankIsRejected() = assertNull(parseUserScript("   \n", null, 1, 0))

    @Test fun nameFallsBackToFileName() {
        assertEquals("cool", parseUserScript("x()", "https://a.b/scripts/cool.user.js?v=2", 1, 0)!!.name)
    }

    @Test fun matchPatterns() {
        assertTrue(matches("https://*.example.com/*", "https://www.example.com/a/b"))
        assertTrue(matches("https://*.example.com/*", "https://example.com/"))
        assertFalse(matches("https://*.example.com/*", "https://evil-example.com/"))
        assertFalse(matches("https://*.example.com/*", "http://www.example.com/"))
        assertTrue(matches("*://example.com/path*", "http://example.com/path/1"))
        assertTrue(matches("<all_urls>", "https://anything.org/x"))
    }

    @Test fun globAndRegexIncludes() {
        assertTrue(matches("http://localhost:8000/us.html", "http://localhost:8000/us.html"))
        assertFalse(matches("http://localhost:8000/us.html", "http://localhost:8000/us.html.bak"))
        assertTrue(matches("https://example.com/*", "https://example.com/x?y=1"))
        assertTrue(matches("/^https:\\/\\/a\\.com\\/\\d+$/", "https://a.com/123"))
        assertFalse(matches("/^https:\\/\\/a\\.com\\/\\d+$/", "https://a.com/abc"))
    }
}
