package com.ceexplorer.browser

import com.ceexplorer.browser.data.BookmarksBarFolder
import com.ceexplorer.browser.data.DefaultBookmarkFolder
import com.ceexplorer.browser.data.parseBookmarksHtml
import org.junit.Assert.assertEquals
import org.junit.Test

class BookmarkHtmlTest {
    private val sample = """
        <!DOCTYPE NETSCAPE-Bookmark-file-1>
        <DL><p>
          <DT><H3 PERSONAL_TOOLBAR_FOLDER="true">Bookmarks bar</H3>
          <DL><p>
            <DT><A HREF="https://a.com/?x=1&amp;y=2" ADD_DATE="1">A &amp; B</A>
            <DT><H3>Work</H3>
            <DL><p>
              <DT><A HREF="https://work.example/">Work site</A>
            </DL><p>
            <DT><A HREF="https://back.example/">After folder</A>
          </DL><p>
          <DT><H3>Other bookmarks</H3>
          <DL><p>
            <DT><A HREF="javascript:alert(1)">bad</A>
            <DT><A HREF="http://plain.example">Plain</A>
          </DL><p>
        </DL>
    """.trimIndent()

    @Test fun parsesFoldersAndEntities() {
        val b = parseBookmarksHtml(sample, 100)
        assertEquals(4, b.size)
        assertEquals("https://a.com/?x=1&y=2", b[0].url)
        assertEquals("A & B", b[0].title)
        assertEquals(BookmarksBarFolder, b[0].folder)
        assertEquals("Work", b[1].folder)
        assertEquals(BookmarksBarFolder, b[2].folder)
        assertEquals(DefaultBookmarkFolder, b[3].folder)
    }

    @Test fun ignoresNonWebLinksAndGivesUniqueIds() {
        val b = parseBookmarksHtml(sample, 100)
        assertEquals(b.size, b.map { it.id }.toSet().size)
        assertEquals(false, b.any { it.url.startsWith("javascript") })
    }

    @Test fun emptyInput() = assertEquals(0, parseBookmarksHtml("", 0).size)
}
