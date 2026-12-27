package com.hydro.salimvand.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.hydro.salimvand.data.FastDemo
import java.util.concurrent.TimeUnit

/** زمان‌بندی اجرای همگام‌سازی */
object SyncScheduler {

    private const val UNIQUE_ONCE = "salimvand-sync-once"
    private const val UNIQUE_PERIODIC = "salimvand-sync-periodic"

    private val constraints: Constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    /** بلافاصله بعد از ثبت یک عملیات جدید صدا زده می‌شود */
    fun enqueueImmediate(context: Context) {
        if (FastDemo.isEnabled(context)) return
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(UNIQUE_ONCE, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    /** همگام‌سازی دوره‌ای (هر ۱۵ دقیقه در صورت اتصال به اینترنت) */
    fun enqueuePeriodic(context: Context) {
        if (FastDemo.isEnabled(context)) return
        val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(UNIQUE_PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** خروج/تعویض حساب: Worker قبلی نباید با نشست بعدی به صف قدیمی دست بزند. */
    fun cancelForAccountChange(context: Context) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        workManager.cancelUniqueWork(UNIQUE_ONCE)
        // Periodic work is also enqueued under a unique work name; WorkManager
        // exposes cancellation through cancelUniqueWork for both request types.
        workManager.cancelUniqueWork(UNIQUE_PERIODIC)
    }
}
