package com.hydro.salimvand

import com.hydro.salimvand.data.local.SyncQueueEntity
import com.hydro.salimvand.data.recoverStuckOperationEntity
import com.hydro.salimvand.data.remote.ApiConfig
import com.hydro.salimvand.data.remote.OperationStatusDto
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class SyncRecoveryTest {
    private fun stuckOperation() = SyncQueueEntity(
        id = "queue-1",
        operationId = "operation-1",
        deviceId = "device-1",
        type = "inventory.update",
        payloadJson = "{}",
        status = ApiConfig.STATUS_SENDING,
        nextRetryAt = 123_456L,
        resultJson = "old-result",
        updatedAt = 10L
    )

    @Test
    fun `stuck sending operation بر اساس وضعیت سرور applied می‌شود`() {
        val recovered = recoverStuckOperationEntity(
            operation = stuckOperation(),
            remote = OperationStatusDto(
                operationId = "operation-1",
                status = "APPLIED",
                result = JsonPrimitive("server-result")
            ),
            now = 20_000L
        )

        assertEquals(ApiConfig.STATUS_APPLIED, recovered.status)
        assertEquals("\"server-result\"", recovered.resultJson)
        assertEquals(0L, recovered.nextRetryAt)
        assertEquals(20_000L, recovered.updatedAt)
    }

    @Test
    fun `استعلام ناموفق یا وضعیت ناشناخته عملیات stuck را pending می‌کند`() {
        val unknown = recoverStuckOperationEntity(
            operation = stuckOperation(),
            remote = OperationStatusDto(operationId = "operation-1", status = "sending"),
            now = 20_000L
        )
        val unavailable = recoverStuckOperationEntity(
            operation = stuckOperation(),
            remote = null,
            now = 20_000L
        )

        assertEquals(ApiConfig.STATUS_PENDING, unknown.status)
        assertEquals(ApiConfig.STATUS_PENDING, unavailable.status)
        assertEquals(0L, unknown.nextRetryAt)
        assertEquals(0L, unavailable.nextRetryAt)
        assertEquals("old-result", unavailable.resultJson)
    }
}
