package com.ceexplorer.browser.data

data class HistoryEntry(
    val id: Long,
    val url: String,
    val title: String,
    val visitedAt: Long
)
