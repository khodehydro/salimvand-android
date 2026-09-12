package com.hydro.salimvand.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SyncStateEntity::class,
        SyncQueueEntity::class,
        SyncConflictEntity::class,
        ProductEntity::class,
        CategoryEntity::class,
        BrandEntity::class,
        ShelfEntity::class,
        CustomerEntity::class,
        DraftInvoiceEntity::class,
        ServerInvoiceEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun syncDao(): SyncDao
    abstract fun catalogDao(): CatalogDao

    companion object {
        private const val DB_NAME = "salimvand.db"

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, DB_NAME)
                // تغییر نسخه باعث بازسازی کش محلی می‌شود؛ دادهٔ معتبر دوباره از سرور گرفته خواهد شد
                .fallbackToDestructiveMigration()
                .build()
    }
}
