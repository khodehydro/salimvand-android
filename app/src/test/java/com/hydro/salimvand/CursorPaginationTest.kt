package com.hydro.salimvand

import com.hydro.salimvand.data.remote.CursorPage
import com.hydro.salimvand.data.remote.forEachCursorPage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CursorPaginationTest {

    @Test
    fun `دو صفحه با cursor دنبال می‌شوند و upsert هر صفحه جدا است`() = runBlocking {
        val requests = mutableListOf<Map<String, String>>()
        val upsertedPages = mutableListOf<List<String>>()

        forEachCursorPage(
            query = mapOf("q" to "test"),
            pageSize = 500,
            fetchPage = { params ->
                requests += params
                when (params["cursor"]) {
                    null -> CursorPage(rows = listOf("p1", "p2"), hasMore = true, nextCursor = "cursor-2")
                    "cursor-2" -> CursorPage(rows = listOf("p3"), hasMore = false)
                    else -> error("Unexpected cursor")
                }
            },
            onPage = { page -> upsertedPages += page }
        )

        assertEquals(2, requests.size)
        assertEquals("500", requests[0]["limit"])
        assertNull(requests[0]["cursor"])
        assertEquals("cursor-2", requests[1]["cursor"])
        assertEquals(listOf(listOf("p1", "p2"), listOf("p3")), upsertedPages)
    }

    @Test
    fun `خطای صفحه دوم completion را تأیید نمی‌کند`() = runBlocking {
        val upsertedPages = mutableListOf<List<String>>()
        var completed = false

        try {
            forEachCursorPage(
                fetchPage = { params ->
                    if (params["cursor"] == null) {
                        CursorPage(rows = listOf("p1"), hasMore = true, nextCursor = "next")
                    } else {
                        error("second page failed")
                    }
                },
                onPage = { page -> upsertedPages += page }
            )
            completed = true
        } catch (_: IllegalStateException) {
            // خطای mock صفحه دوم؛ completion نباید تنظیم شود.
        }

        assertFalse(completed)
        assertEquals(listOf(listOf("p1")), upsertedPages)
    }

    @Test
    fun `cursor تکراری متوقف می‌شود`() = runBlocking {
        var pages = 0
        var failed = false
        try {
            forEachCursorPage(
                fetchPage = { CursorPage(rows = listOf("p"), hasMore = true, nextCursor = "same") },
                onPage = { pages++ }
            )
        } catch (_: IllegalStateException) {
            failed = true
        }
        assertTrue(failed)
        assertEquals(2, pages)
    }
}
