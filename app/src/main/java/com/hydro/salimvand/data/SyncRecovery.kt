package com.hydro.salimvand.data

import com.hydro.salimvand.data.local.SyncQueueEntity
import com.hydro.salimvand.data.remote.ApiConfig
import com.hydro.salimvand.data.remote.OperationStatusDto

/**
 * تبدیل یک عملیات stuck به وضعیت محلی بر اساس پاسخ /operations/status.
 * این تابع خالص است تا آزمون JVM بتواند همان تبدیل واقعی repository را بدون
 * Android/Room اجرا کند؛ side-effectهای applied در repository باقی می‌مانند.
 */
fun recoverStuckOperationEntity(
    operation: SyncQueueEntity,
    remote: OperationStatusDto?,
    now: Long
): SyncQueueEntity {
    val status = remote?.status?.lowercase()
    return operation.copy(
        status = when (status) {
            "applied" -> ApiConfig.STATUS_APPLIED
            "conflict" -> ApiConfig.STATUS_CONFLICT
            "failed" -> ApiConfig.STATUS_FAILED
            else -> ApiConfig.STATUS_PENDING
        },
        resultJson = remote?.result?.toString() ?: operation.resultJson,
        nextRetryAt = 0,
        updatedAt = now
    )
}
