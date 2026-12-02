package com.ceexplorer.browser.data

enum class SitePermissionResource(val label: String) {
    CAMERA("Camera"),
    MICROPHONE("Microphone"),
    LOCATION("Location"),
    NOTIFICATIONS("Notifications"),
    /** Per-site override for the pop-up and redirect blockers. */
    POPUPS("Pop-ups and redirects")
}

data class SitePermission(
    val origin: String,
    val resource: SitePermissionResource,
    val granted: Boolean
)
