package com.hydro.salimvand.data.remote

/** یک صفحهٔ کرسوری؛ rows فقط همان صفحه را در حافظه نگه می‌دارد. */
data class CursorPage<T>(
    val rows: List<T> = emptyList(),
    val hasMore: Boolean = false,
    val nextCursor: String? = null
)

/**
 * اجرای متوالی صفحات کرسوری و تحویل هر صفحه به callback.
 *
 * این تابع شبکه یا Room نیست؛ بنابراین می‌توان با mock دوصفحه‌ای آن را روی JVM تست کرد.
 * اگر صفحه‌ای خطا بدهد یا cursor تکراری/خالی باشد، تابع با استثنا برمی‌گردد و فراخوان
 * نباید snapshot را به‌عنوان کامل finalize کند.
 */
suspend fun <T> forEachCursorPage(
    query: Map<String, String> = emptyMap(),
    pageSize: Int = 500,
    fetchPage: suspend (Map<String, String>) -> CursorPage<T>,
    onPage: suspend (List<T>) -> Unit
) {
    require(pageSize in 1..500) { "Cursor page size must be between 1 and 500" }
    val params = query.toMutableMap()
    params["limit"] = pageSize.toString()
    params.remove("cursor")
    val seenCursors = mutableSetOf<String>()

    while (true) {
        val page = fetchPage(params.toMap())
        onPage(page.rows)
        if (!page.hasMore) return

        val next = page.nextCursor?.trim().orEmpty()
        require(next.isNotBlank()) { "A cursor page with hasMore=true must include nextCursor" }
        check(seenCursors.add(next)) { "Server repeated inventory cursor: $next" }
        params["cursor"] = next
    }
}
