package com.hydro.salimvand

import com.hydro.salimvand.data.SyncMetrics
import com.hydro.salimvand.data.SyncStageMetric
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class SyncMetricsTest {

    @Test
    fun `metrics child به مرحله والد هم aggregate می‌شود`() = runBlocking {
        var outer: SyncStageMetric? = null

        SyncMetrics.track("outer", onComplete = { outer = it }) {
            SyncMetrics.track("inner") {
                SyncMetrics.current()?.recordRows(3)
                SyncMetrics.current()?.recordRequest(100, 20)
            }
        }

        assertEquals(3, outer?.rows)
        assertEquals(120L, outer?.bytes)
        assertEquals(1, outer?.requests)
    }

    @Test
    fun `response attempt بدون request اضافی فقط بایت اضافه می‌کند`() = runBlocking {
        var metric: SyncStageMetric? = null

        SyncMetrics.track("response", onComplete = { metric = it }) {
            SyncMetrics.current()?.recordRequest(10)
            SyncMetrics.current()?.recordResponse(20)
            SyncMetrics.current()?.recordResponse(-5)
        }

        assertEquals(1, metric?.requests)
        assertEquals(30L, metric?.bytes)
    }
}
