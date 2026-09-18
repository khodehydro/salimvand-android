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
    version = 10,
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

        /** مرجوعی‌ها به cache فاکتور افزوده می‌شوند، بدون حذف صف یا پیش‌نویس‌ها. */
        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE server_invoices ADD COLUMN returnedTotal INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE server_invoices ADD COLUMN returnsJson TEXT NOT NULL DEFAULT '[]'"
                )
            }
        }

        /** شمارهٔ مشتری برای جست‌وجوی آفلاین فاکتورها، بدون پاک کردن cache موجود. */
        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE server_invoices ADD COLUMN customerPhone TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        /**
         * آدرس و توضیحات مشتری + آدرس snapshot روی پیش‌نویس فاکتور.
         * cache موجود و صف آفلاین حفظ می‌شود.
         */
        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE customers ADD COLUMN address TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE customers ADD COLUMN notes TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE draft_invoices ADD COLUMN customerAddress TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, DB_NAME)
                .addMigrations(MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
                .fallbackToDestructiveMigration()
                .build()
    }
}
