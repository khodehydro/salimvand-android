package com.hydro.salimvand.data

import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext

data class SyncStageMetric(
    val stage: String,
    val durationMs: Long,
    val rows: Int,
    val bytes: Long,
    val requests: Int
)

/**
 * Metrics scoped به coroutine؛ هیچ داده‌ای در حافظهٔ سراسری یا بین حساب‌ها نمی‌ماند.
 * رکوردهای child به parent هم اضافه می‌شوند تا مرحلهٔ syncOnce مجموع کل را ببیند.
 */
class SyncMetrics private constructor(
    private val stage: String,
    private val parent: SyncMetrics?
) {
    private val lock = Any()
    private var rows = 0
    private var bytes = 0L
    private var requests = 0

    fun recordRows(count: Int) {
        if (count <= 0) return
        synchronized(lock) { rows += count }
        parent?.recordRows(count)
    }

    /** مجموع payload درخواست و response؛ هدر و framing wire در آن حساب نمی‌شود. */
    fun recordRequest(requestBytes: Long, responseBytes: Long = 0L) {
        val transferred = requestBytes.coerceAtLeast(0) + responseBytes.coerceAtLeast(0)
        synchronized(lock) {
            requests += 1
            bytes += transferred
        }
        parent?.recordRequest(requestBytes, responseBytes)
    }

    /** فقط بایتِ response یک attempt را اضافه می‌کند؛ request قبلاً شمارش شده است. */
    fun recordResponse(responseBytes: Long) {
        val transferred = responseBytes.coerceAtLeast(0)
        synchronized(lock) { bytes += transferred }
        parent?.recordResponse(responseBytes)
    }

    private fun snapshot(durationMs: Long): SyncStageMetric = synchronized(lock) {
        SyncStageMetric(stage, durationMs, rows, bytes, requests)
    }

    private data class Context(
        val metrics: SyncMetrics
    ) : AbstractCoroutineContextElement(Key)

    companion object {
        private val Key = object : CoroutineContext.Key<Context> {}

        suspend fun current(): SyncMetrics? = currentCoroutineContext()[Key]?.metrics

        suspend fun <T> track(
            stage: String,
            onComplete: (SyncStageMetric) -> Unit = {},
            block: suspend SyncMetrics.() -> T
        ): T {
            val metrics = SyncMetrics(stage, current())
            return withContext(Context(metrics)) {
                val startedAt = System.nanoTime()
                try {
                    metrics.block()
                } finally {
                    val durationMs = (System.nanoTime() - startedAt) / 1_000_000
                    onComplete(metrics.snapshot(durationMs))
                }
            }
        }
    }
}
