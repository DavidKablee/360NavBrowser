package com.ceexplorer.browser.data

import org.json.JSONArray
import org.json.JSONObject

enum class DarkOverride(val label: String) {
    DEFAULT("Follow app"),
    ON("Always dark"),
    OFF("Never dark")
}

/** Everything the user has customised for a single site; absent from the map means "all defaults". */
data class SiteSettings(
    val host: String,
    val blockingEnabled: Boolean = true,
    val desktopSite: Boolean = false,
    val dark: DarkOverride = DarkOverride.DEFAULT,
    val userScriptsEnabled: Boolean = true,
    val customCss: String = ""
) {
    val isDefault: Boolean
        get() = blockingEnabled && !desktopSite && dark == DarkOverride.DEFAULT && userScriptsEnabled && customCss.isBlank()

    val summary: String
        get() = buildList {
            if (!blockingEnabled) add("Blocking off")
            if (desktopSite) add("Desktop site")
            if (dark != DarkOverride.DEFAULT) add(dark.label)
            if (!userScriptsEnabled) add("Scripts off")
            if (customCss.isNotBlank()) add("Custom CSS")
        }.joinToString(" · ")
}

fun siteSettingsToJson(map: Map<String, SiteSettings>): String {
    val array = JSONArray()
    map.values.forEach { s ->
        array.put(
            JSONObject().put("host", s.host).put("blocking", s.blockingEnabled).put("desktop", s.desktopSite)
                .put("dark", s.dark.name).put("scripts", s.userScriptsEnabled).put("css", s.customCss)
        )
    }
    return array.toString()
}

fun siteSettingsFromJson(raw: String?): Map<String, SiteSettings> {
    if (raw.isNullOrBlank()) return emptyMap()
    return runCatching {
        val array = JSONArray(raw)
        buildMap {
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                val s = SiteSettings(
                    host = o.getString("host"),
                    blockingEnabled = o.optBoolean("blocking", true),
                    desktopSite = o.optBoolean("desktop", false),
                    dark = runCatching { DarkOverride.valueOf(o.optString("dark")) }.getOrDefault(DarkOverride.DEFAULT),
                    userScriptsEnabled = o.optBoolean("scripts", true),
                    customCss = o.optString("css", "")
                )
                put(s.host, s)
            }
        }
    }.getOrDefault(emptyMap())
}
