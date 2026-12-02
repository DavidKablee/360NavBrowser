package com.ceexplorer.browser.data

/**
 * A small static set of common ad/tracker domains. Not a dynamically updated
 * list (no EasyList/hosts-file fetching) — scoped as a basic blocker rather
 * than a full content-blocking engine.
 */
val AdBlockDomains = setOf(
    "doubleclick.net",
    "googlesyndication.com",
    "googleadservices.com",
    "adservice.google.com",
    "googletagmanager.com",
    "googletagservices.com",
    "google-analytics.com",
    "analytics.google.com",
    "adnxs.com",
    "advertising.com",
    "adsrvr.org",
    "adsafeprotected.com",
    "taboola.com",
    "outbrain.com",
    "criteo.com",
    "criteo.net",
    "scorecardresearch.com",
    "moatads.com",
    "pubmatic.com",
    "rubiconproject.com",
    "openx.net",
    "casalemedia.com",
    "bidswitch.net",
    "amazon-adsystem.com",
    "media.net",
    "mathtag.com",
    "serving-sys.com",
    "adform.net",
    "adroll.com",
    "quantserve.com",
    "zedo.com",
    "yieldmo.com",
    "smartadserver.com",
    "indexexchange.com",
    "contextweb.com",
    "sharethrough.com",
    "triplelift.com",
    "appnexus.com",
    "bluekai.com",
    "exelator.com",
    "demdex.net",
    "chartbeat.com",
    "newrelic.com",
    "hotjar.com",
    "mixpanel.com",
    "segment.io",
    "branch.io",
    "facebook.net",
    "connect.facebook.net",
    "ads-twitter.com",
    "analytics.twitter.com",
    "popads.net",
    "propellerads.com",
    "adcolony.com",
    "vungle.com",
    "unityads.unity3d.com",
    "applovin.com",
    "inmobi.com",
    "mopub.com",
    "flurry.com",
    "crashlytics.com",
    "adjust.com",
    "appsflyer.com",
    "kochava.com",
    "tapjoy.com",
    "chartboost.com",
    "ironsrc.com",
    "smaato.net",
    "adtech.de",
    "turn.com",
    "lijit.com",
    "sitescout.com",
    "yieldlab.net",
    "bidtellect.com",
    "spotxchange.com",
    "springserve.com",
    "teads.tv",
    "undertone.com",
    "yahoo-adx.com",
    "advertising.com",
    "revcontent.com",
    "mgid.com",
    "adsystem.com",
    // Pop-under / push / redirect ad networks
    "exoclick.com", "exosrv.com", "juicyads.com", "trafficjunky.com", "trafficfactory.com",
    "adsterra.com", "hilltopads.net", "clickadu.com", "richpush.co", "pushhouse.io",
    "onclickads.net", "onclasrv.com", "popcash.net", "popmyads.com", "adcash.com",
    "ad-maven.com", "admaven.com", "revenuehits.com", "a-ads.com", "bidvertiser.com",
    "monetag.com", "profitableratecpm.com", "highperformanceformat.com", "effectivegatecpm.com",
    "displayvertising.com", "tsyndicate.com", "adskeeper.com", "yllix.com", "adspyglass.com",
    "adxpansion.com", "propellerclick.com", "go2affise.com", "clickaine.com", "trafficstars.com",
    "ero-advertising.com", "plugrush.com", "adtng.com", "realsrv.com"
)

/** URL fragments that are almost only ever ad or pop-under scripts, whatever host serves them. */
private val AdUrlFragments = listOf("/popunder", "popads", "/pagead/", "adsbygoogle.js", "/pop.js", "/popup.js", "/ads/banner")

fun isAdBlockedUrl(url: String): Boolean {
    val lower = url.lowercase()
    return AdUrlFragments.any { lower.contains(it) }
}

/** Fast host-suffix match against [AdBlockDomains]. */
fun isAdBlockedHost(host: String?): Boolean {
    if (host.isNullOrBlank()) return false
    val normalized = host.removePrefix("www.")
    return AdBlockDomains.any { blocked -> normalized == blocked || normalized.endsWith(".$blocked") }
}
