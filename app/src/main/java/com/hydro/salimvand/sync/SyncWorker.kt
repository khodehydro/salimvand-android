package com.hydro.salimvand.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hydro.salimvand.data.ServiceLocator

/**
 * اجرای همگام‌سازی در پس‌زمینه.
 *
 * ترتیب اجرا مطابق بخش ۱۳ نقشهٔ راه:
 *   Pull تغییرات ← ارسال عملیات‌های آماده ← Pull دوباره ← دریافت تضادها
 */
class SyncWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!ServiceLocator.isReady()) return Result.success()
        val repository = ServiceLocator.repository()
        return try {
            repository.syncOnce()
            Result.success()
        } catch (e: Exception) {
            Log.w(TAG, "همگام‌سازی ناموفق بود", e)
            if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val TAG = "SyncWorker"
        private const val MAX_ATTEMPTS = 3
    }
}
