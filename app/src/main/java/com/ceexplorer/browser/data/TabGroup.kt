package com.ceexplorer.browser.data

data class TabGroup(val name: String, val colorIndex: Int = 0)

/** Chrome's tab-group palette: grey, blue, red, yellow, green, pink, purple, cyan, orange. */
val TabGroupColors: List<Long> = listOf(
    0xFFDADCE0, 0xFF8AB4F8, 0xFFF28B82, 0xFFFDD663, 0xFF81C995,
    0xFFFF8BCB, 0xFFD7AEFB, 0xFF78D9EC, 0xFFFCAD70
)
