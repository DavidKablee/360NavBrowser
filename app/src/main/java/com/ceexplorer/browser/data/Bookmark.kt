package com.ceexplorer.browser.data

const val DefaultBookmarkFolder = "General"
const val BookmarksBarFolder = "Bookmarks bar"
const val ReadingListFolder = "Reading list"

/** The default folder is stored as "General" for backwards compatibility but shown as Chrome's "Mobile bookmarks". */
fun bookmarkFolderLabel(folder: String): String = if (folder == DefaultBookmarkFolder) "Mobile bookmarks" else folder

enum class BookmarkSort(val label: String) {
    MANUAL("Sort by manual order"),
    NEWEST("Sort by newest"),
    OLDEST("Sort by oldest"),
    LAST_OPENED("Sort by last opened"),
    A_TO_Z("Sort by A to Z"),
    Z_TO_A("Sort by Z to A")
}

data class Bookmark(
    val id: Long,
    val url: String,
    val title: String,
    val createdAt: Long,
    val folder: String = DefaultBookmarkFolder,
    val lastOpenedAt: Long = 0L
)
