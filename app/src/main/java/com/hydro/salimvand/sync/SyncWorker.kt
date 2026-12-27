package com.hydro.salimvand.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.hydro.salimvand.data.FastDemo
import com.hydro.salimvand.data.ServiceLocator
import com.hydro.salimvand.data.remote.ApiException
import kotlinx.coroutines.CancellationException

/**
 * اجرای همگام‌سازی در پس‌زمینه.
 *
 * ترتیب اجرا مطابق بخش ۱۳ نقشهٔ راه:
 *   Pull تغییرات ← ارسال عملیات‌های آماده ← Pull دوباره ← دریافت تضادها
 */
class SyncWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (FastDemo.isEnabled(applicationContext) || !ServiceLocator.isReady()) {
            return Result.success()
        }
        val repository = ServiceLocator.repository()
        return try {
            repository.syncOnce()
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val reason = if (e is ApiException) "HTTP ${e.statusCode}" else e.javaClass.simpleName
            Log.w(TAG, "همگام‌سازی ناموفق بود: $reason")
            if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val TAG = "SyncWorker"
        private const val MAX_ATTEMPTS = 3
    }
}
