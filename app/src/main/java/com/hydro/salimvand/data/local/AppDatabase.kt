package com.hydro.salimvand.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
    version = 7,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun syncDao(): SyncDao
    abstract fun catalogDao(): CatalogDao

    companion object {
        private const val DB_NAME = "salimvand.db"

        /**
         * فقط یک ستون cache اضافه می‌شود؛ نباید با ارتقای برنامه صف آفلاین و
         * پیش‌نویس‌های کاربر حذف شوند. مقدار خالی تا نخستین sync کاملاً معتبر است.
         */
        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE products ADD COLUMN priceUpdatedAtJalali TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, DB_NAME)
                .addMigrations(MIGRATION_6_7)
                .fallbackToDestructiveMigration()
                .build()
    }
}
