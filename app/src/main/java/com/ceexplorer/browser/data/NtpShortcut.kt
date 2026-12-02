package com.ceexplorer.browser.data

data class NtpShortcut(val label: String, val url: String)

/** Intentionally empty: the home page starts blank and only shows sites the user adds. */
val DefaultNtpShortcuts: List<NtpShortcut> = emptyList()

/** The sites older builds pre-filled; stripped once from existing installs by the repository. */
val LegacyDefaultNtpShortcuts = listOf(
    NtpShortcut("Google", "https://www.google.com"),
    NtpShortcut("YouTube", "https://www.youtube.com"),
    NtpShortcut("Wikipedia", "https://www.wikipedia.org"),
    NtpShortcut("Reddit", "https://www.reddit.com"),
    NtpShortcut("GitHub", "https://www.github.com"),
    NtpShortcut("Maps", "https://maps.google.com"),
    NtpShortcut("Amazon", "https://www.amazon.com"),
    NtpShortcut("X", "https://www.x.com"),
    NtpShortcut("Instagram", "https://www.instagram.com"),
    NtpShortcut("Netflix", "https://www.netflix.com"),
    NtpShortcut("Twitch", "https://www.twitch.tv"),
    NtpShortcut("Spotify", "https://www.spotify.com")
)
