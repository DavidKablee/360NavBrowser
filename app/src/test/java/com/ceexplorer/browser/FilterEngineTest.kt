package com.ceexplorer.browser

import com.ceexplorer.browser.data.filter.FilterEngine
import com.ceexplorer.browser.data.filter.ResourceType
import com.ceexplorer.browser.data.filter.registrableDomain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FilterEngineTest {

    private fun engine(vararg rules: String) = FilterEngine.Builder().addAll(rules.asSequence()).build()

    private fun FilterEngine.blocks(url: String, top: String = "news.example", type: Int = ResourceType.SCRIPT): Boolean {
        val host = java.net.URI(url).host
        return shouldBlock(url, host, top, type)
    }

    @Test fun domainAnchorBlocksHostAndSubdomains() {
        val e = engine("||ads.example.com^")
        assertTrue(e.blocks("https://ads.example.com/x.js"))
        assertTrue(e.blocks("https://cdn.ads.example.com/x.js"))
        assertFalse(e.blocks("https://notads.example.com/x.js"))
        assertFalse(e.blocks("https://ads.example.com.evil.net/x.js"))
    }

    @Test fun separatorMatchesPathQueryAndEnd() {
        val e = engine("||tracker.net^")
        assertTrue(e.blocks("https://tracker.net"))
        assertTrue(e.blocks("https://tracker.net:8080/a"))
        assertTrue(e.blocks("https://tracker.net?x=1"))
    }

    @Test fun plainSubstringAndWildcards() {
        val e = engine("/banner/ads/*", "&adunit=")
        assertTrue(e.blocks("https://site.com/banner/ads/300x250.png", type = ResourceType.IMAGE))
        assertTrue(e.blocks("https://site.com/x?a=1&adunit=top"))
        assertFalse(e.blocks("https://site.com/banner/news/1.png", type = ResourceType.IMAGE))
    }

    @Test fun tokenIndexedRulesDoNotMissSubstrings() {
        // "ad" inside a larger word must not satisfy a rule for the token "adserver" and vice versa.
        val e = engine("/adserver.")
        assertTrue(e.blocks("https://x.com/adserver.js"))
        assertFalse(e.blocks("https://x.com/myadserver.js"))
    }

    @Test fun thirdPartyOption() {
        val e = engine("||cdn.widgets.com^\$third-party")
        assertTrue(e.blocks("https://cdn.widgets.com/w.js", top = "news.example"))
        assertFalse(e.blocks("https://cdn.widgets.com/w.js", top = "widgets.com"))
    }

    @Test fun typeOptions() {
        val e = engine("||img.example.com^\$image")
        assertTrue(e.blocks("https://img.example.com/a.png", type = ResourceType.IMAGE))
        assertFalse(e.blocks("https://img.example.com/a.js", type = ResourceType.SCRIPT))
    }

    @Test fun domainOption() {
        val e = engine("/promo.js\$domain=a.com|~b.a.com")
        assertTrue(e.blocks("https://cdn.x/promo.js", top = "a.com"))
        assertTrue(e.blocks("https://cdn.x/promo.js", top = "www.a.com"))
        assertFalse(e.blocks("https://cdn.x/promo.js", top = "b.a.com"))
        assertFalse(e.blocks("https://cdn.x/promo.js", top = "other.com"))
    }

    @Test fun exceptionsOverrideBlocks() {
        val e = engine("||ads.example.com^", "@@||ads.example.com/allowed/")
        assertTrue(e.blocks("https://ads.example.com/x.js"))
        assertFalse(e.blocks("https://ads.example.com/allowed/x.js"))
    }

    @Test fun importantBeatsExceptions() {
        val e = engine("||ads.example.com^\$important", "@@||ads.example.com^")
        assertTrue(e.blocks("https://ads.example.com/x.js"))
    }

    @Test fun documentExceptionDisablesBlockingOnThatPage() {
        val e = engine("||ads.example.com^", "@@||news.example^\$document")
        assertFalse(e.blocks("https://ads.example.com/x.js", top = "news.example"))
        assertTrue(e.blocks("https://ads.example.com/x.js", top = "other.example"))
    }

    @Test fun mainFrameIsNeverBlockedByDefaultRules() {
        val e = engine("||example.com^")
        assertFalse(e.shouldBlock("https://example.com/", "example.com", "example.com", ResourceType.DOCUMENT))
    }

    @Test fun popupRules() {
        val e = engine("||popads.example^\$popup")
        assertTrue(e.shouldBlockPopup("https://popads.example/go", "site.com"))
        assertFalse(e.shouldBlockPopup("https://fine.example/go", "site.com"))
        assertFalse(e.blocks("https://popads.example/x.js"))
    }

    @Test fun unsupportedOptionsSkipTheRule() {
        val e = engine("||a.example^\$csp=script-src 'none'", "||b.example^\$removeparam=x")
        assertFalse(e.blocks("https://a.example/x.js"))
        assertFalse(e.blocks("https://b.example/x.js"))
    }

    @Test fun cosmeticRules() {
        val e = engine("##.ad-banner", "example.com##.promo", "example.com#@#.ad-banner", "~other.com##.sticky")
        assertEquals(listOf(".ad-banner", ".sticky"), e.genericSelectors())
        assertEquals(listOf(".promo"), e.selectorsFor("www.example.com"))
        assertEquals(listOf(".ad-banner"), e.genericExemptions("example.com"))
        assertTrue(e.cosmeticEnabled("example.com"))
    }

    @Test fun proceduralCosmeticRulesAreIgnored() {
        val e = engine("##.a:has-text(Sponsored)", "##+js(aopr, x)", "example.com##.ok")
        assertEquals(emptyList<String>(), e.genericSelectors())
        assertEquals(listOf(".ok"), e.selectorsFor("example.com"))
    }

    @Test fun registrableDomain() {
        assertEquals("example.com", registrableDomain("a.b.example.com"))
        assertEquals("example.co.uk", registrableDomain("www.shop.example.co.uk"))
        assertEquals("jiji.com.ng", registrableDomain("m.jiji.com.ng"))
        assertEquals("127.0.0.1", registrableDomain("127.0.0.1"))
    }

    @Test fun builtInRulesCatchSelfSoldBanners() {
        val e = java.io.File("src/main/assets/filters/builtin.txt").useLines { FilterEngine.Builder().addAll(it).build() }
        val blog = "www.lindaikejisblog.com"
        assertTrue(e.blocks("https://$blog/advertss/1770392924.jpeg", top = blog, type = ResourceType.IMAGE))
        assertFalse(e.blocks("https://$blog/photos/shares/story.jpg", top = blog, type = ResourceType.IMAGE))
        assertTrue(e.blocks("https://www.nairaland.com/vertipics/a.jpg", top = "www.nairaland.com", type = ResourceType.IMAGE))
        assertTrue(e.selectorsFor(blog).contains(".lib-direct-ad"))
        assertTrue(e.genericSelectors().contains("a[rel~=\"sponsored\"]:has(img)"))
    }

    @Test fun commentsAndHeadersAreIgnored() {
        val e = engine("[Adblock Plus 2.0]", "! comment", "", "||x.example^")
        assertEquals(1, e.networkRuleCount)
    }
}
