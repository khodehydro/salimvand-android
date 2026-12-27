package com.hydro.salimvand.data

import android.content.Context
import com.hydro.salimvand.data.local.AppDatabase
import com.hydro.salimvand.data.remote.ApiService
import com.hydro.salimvand.sync.SyncScheduler

/**
 * نگه‌دارندهٔ سادهٔ وابستگی‌ها (بدون نیاز به کتابخانهٔ تزریق وابستگی).
 * یک بار در MainActivity صدا زده می‌شود.
 */
object ServiceLocator {

    private var database: AppDatabase? = null
    private var secureStore: SecureStore? = null
    private var apiService: ApiService? = null
    private var repository: SyncRepository? = null

    fun init(context: Context) {
        if (FastDemo.isEnabled(context)) return
        if (repository != null) return
        val appContext = context.applicationContext
        val store = SecureStore(appContext)
        val db = AppDatabase.build(appContext)
        val api = ApiService(store)
        secureStore = store
        database = db
        apiService = api
        repository = SyncRepository(appContext, db, api, store)
        SyncScheduler.enqueuePeriodic(appContext)
    }

    fun isReady(): Boolean = repository != null

    fun repository(): SyncRepository =
        requireNotNull(repository) { "ServiceLocator هنوز مقداردهی نشده است" }

    fun store(): SecureStore =
        requireNotNull(secureStore) { "ServiceLocator هنوز مقداردهی نشده است" }

    fun database(): AppDatabase =
        requireNotNull(database) { "ServiceLocator هنوز مقداردهی نشده است" }

    fun api(): ApiService =
        requireNotNull(apiService) { "ServiceLocator هنوز مقداردهی نشده است" }
}
