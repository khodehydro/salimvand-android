package com.hydro.salimvand

import com.hydro.salimvand.data.InventoryRowIds
import com.hydro.salimvand.data.remote.CursorPage
import com.hydro.salimvand.data.remote.decodeCursorPage
import com.hydro.salimvand.data.remote.forEachCursorPage
import kotlinx.serialization.json.Json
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

    @Test
    fun `cursor ورودی جست‌وجو حفظ می‌شود و nextCursor جایگزین آن می‌شود`() = runBlocking {
        val cursors = mutableListOf<String?>()
        forEachCursorPage(
            query = mapOf("cursor" to "start"),
            fetchPage = { params ->
                cursors += params["cursor"]
                if (params["cursor"] == "start") {
                    CursorPage(rows = listOf("p1"), hasMore = true, nextCursor = "next")
                } else {
                    CursorPage(rows = listOf("p2"), hasMore = false)
                }
            },
            onPage = { }
        )
        assertEquals(listOf("start", "next"), cursors)
    }

    @Test
    fun `پاسخ خالی یا data missing صفحه کامل تهی نمی‌شود`() {
        val json = Json { ignoreUnknownKeys = true }
        listOf("", "{\"ok\":true}", "{\"ok\":true,\"data\":null}").forEach { raw ->
            var rejected = false
            try {
                decodeCursorPage<String>(json, raw)
            } catch (_: Exception) {
                rejected = true
            }
            assertTrue(rejected)
        }

        val page = decodeCursorPage<String>(
            json,
            "{\"ok\":true,\"data\":[\"p1\"],\"hasMore\":false}"
        )
        assertEquals(listOf("p1"), page.rows)
        assertFalse(page.hasMore)
    }

    @Test
    fun `دو صفحه با بیش از ۲۰۰ قلم قبل و بعد از تکمیل snapshot امن می‌مانند`() = runBlocking {
        val allIds = (1..201).map { "product-$it" }
        val snapshot = InventoryRowIds()
        val requests = mutableListOf<Map<String, String>>()

        forEachCursorPage(
            pageSize = 200,
            fetchPage = { params ->
                requests += params
                when (params["cursor"]) {
                    null -> CursorPage(
                        rows = allIds.take(200),
                        hasMore = true,
                        nextCursor = "page-2"
                    )
                    "page-2" -> CursorPage(rows = allIds.drop(200), hasMore = false)
                    else -> error("Unexpected cursor")
                }
            },
            onPage = { page ->
                snapshot.add(
                    InventoryRowIds(
                        productIds = page.toMutableSet(),
                        rowCount = page.size
                    )
                )
            }
        )

        // حتی با ۲۰۰ شناسه، قبل از بازگشت موفق صفحهٔ دوم soft-delete مجاز نیست.
        assertTrue(snapshot.missingProductIds(allIds).isEmpty())
        snapshot.markComplete()
        assertEquals(2, requests.size)
        assertEquals(201, snapshot.rowCount)
        assertTrue(snapshot.canFinalizeSnapshot())
        assertTrue(snapshot.missingProductIds(allIds).isEmpty())
    }

    @Test
    fun `empty snapshot و cursor ناقص soft-delete تولید نمی‌کنند`() {
        val cachedIds = (1..201).map { "product-$it" }
        val empty = InventoryRowIds()
        empty.markComplete()
        assertTrue(empty.missingProductIds(cachedIds).isEmpty())

        val incomplete = InventoryRowIds(
            productIds = cachedIds.take(200).toMutableSet(),
            rowCount = 200
        )
        assertTrue(incomplete.missingProductIds(cachedIds).isEmpty())
        incomplete.markComplete()
        assertEquals(listOf("product-201"), incomplete.missingProductIds(cachedIds))
    }
}
