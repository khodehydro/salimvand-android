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
        SupplierEntity::class,
        InventorySupplierEntity::class,
        ShelfEntity::class,
        CustomerEntity::class,
        DraftInvoiceEntity::class,
        ServerInvoiceEntity::class
    ],
    version = 18,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun syncDao(): SyncDao
    abstract fun catalogDao(): CatalogDao

    companion object {
        private const val DB_NAME = "salimvand.db"

        /** v1→v2: شناسهٔ موجودیت مرتبط به صف آفلاین افزوده شد. */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sync_queue ADD COLUMN relatedId TEXT NOT NULL DEFAULT ''")
            }
        }

        /** v2→v3 فقط شمارهٔ schema را جلو برد؛ جدول‌ها تغییری نداشتند. */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) = Unit
        }

        /** v3→v4: توضیح محصول، برندها و cache فاکتورهای صادرشده. */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN description TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS brands (" +
                        "id TEXT NOT NULL, name TEXT NOT NULL, updatedAt INTEGER NOT NULL, " +
                        "deletedAt INTEGER, PRIMARY KEY(id))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS server_invoices (" +
                        "id TEXT NOT NULL, number TEXT NOT NULL, customerId TEXT NOT NULL, " +
                        "customerName TEXT NOT NULL, itemsJson TEXT NOT NULL, itemCount INTEGER NOT NULL, " +
                        "total INTEGER NOT NULL, paidAmount INTEGER NOT NULL, status TEXT NOT NULL, " +
                        "createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, PRIMARY KEY(id))"
                )
            }
        }

        /** v4→v5: جایگاه والد و مسیر تصویر در انتظار آپلود روی محصول. */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN warehouse TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE products ADD COLUMN pendingImagePath TEXT NOT NULL DEFAULT ''")
            }
        }

        /** v5→v6: درخت مکان انبار با شناسهٔ والد و نوع مکان. */
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shelves ADD COLUMN parentId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE shelves ADD COLUMN type TEXT NOT NULL DEFAULT ''")
            }
        }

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

        /**
         * اندیس‌های عملکرد برای جدول‌های پرتکرار — لازم برای کار روان با هزاران
         * محصول/فاکتور/مشتری بدون اسکن کامل جدول در هر فیلتر محلی.
         */
        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // products
                db.execSQL("CREATE INDEX IF NOT EXISTS index_products_deletedAt ON products(deletedAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_products_categoryId_deletedAt ON products(categoryId, deletedAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_products_barcode ON products(barcode)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_products_code ON products(code)")
                // customers
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_customers_phone ON customers(phone)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_customers_name ON customers(name)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_customers_deletedAt ON customers(deletedAt)")
                // server_invoices
                db.execSQL("CREATE INDEX IF NOT EXISTS index_server_invoices_createdAt ON server_invoices(createdAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_server_invoices_customerName ON server_invoices(customerName)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_server_invoices_customerPhone ON server_invoices(customerPhone)")
                // categories
                db.execSQL("CREATE INDEX IF NOT EXISTS index_categories_deletedAt ON categories(deletedAt)")
                // sync_queue
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sync_queue_status_nextRetryAt ON sync_queue(status, nextRetryAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_sync_queue_relatedId_type ON sync_queue(relatedId, type)")
                // draft_invoices
                db.execSQL("CREATE INDEX IF NOT EXISTS index_draft_invoices_operationId ON draft_invoices(operationId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_draft_invoices_status_createdAt ON draft_invoices(status, createdAt)")
            }
        }

        /**
         * فاز ۳ سرور (da76fb2): ستون thumbUrl — نسخهٔ ۴۰۰px تصویر محصول برای
         * فهرست/گرید. مقدار اولیه خالی است و با اولین bootstrap/pull پر می‌شود.
         */
        private val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN thumbUrl TEXT NOT NULL DEFAULT ''")
                // Backfill کش قدیمی با همان قاعدهٔ productThumbUrl سرور:
                // مدیا کنار هر large.webp یک small.webp (۴۰۰px) دارد؛
                // URLهای دیگر (خارجی/legacy) همان imageUrl می‌مانند.
                db.execSQL(
                    "UPDATE products SET thumbUrl = CASE " +
                        "WHEN imageUrl LIKE '%/large.webp' " +
                        "THEN substr(imageUrl, 1, length(imageUrl) - length('large.webp')) || 'small.webp' " +
                        "ELSE imageUrl END " +
                        "WHERE imageUrl != ''"
                )
            }
        }

        /**
         * تخفیف کل فاکتور: ستون subtotal و discount روی فاکتورهای صادرشده و
         * پیش‌نویس‌های محلی اضافه می‌شوند تا مبلغ تخفیف و جمع اقلام به‌صورت مجزا
         * نمایش داده شود (و نه اینکه در total ادغام شوند). مقادیر قدیمی
         * با total (برای subtotal) و صفر (برای discount) مقداردهی می‌شوند تا
         * cache های قبلی ناسازگار نباشند.
         */
        private val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE server_invoices ADD COLUMN subtotal INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE server_invoices ADD COLUMN discount INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "UPDATE server_invoices SET subtotal = total WHERE subtotal = 0"
                )
                db.execSQL("ALTER TABLE draft_invoices ADD COLUMN subtotal INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE draft_invoices ADD COLUMN discount INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "UPDATE draft_invoices SET subtotal = total WHERE subtotal = 0"
                )
            }
        }

        /**
         * سبدهای انبار: به ازای هر قلم موجودی، ستون‌های basket (برچسب نمایش)
         * و basketId (شناسهٔ سبد سرور) اضافه می‌شوند. مقدار اولیه خالی است و با
         * اولین bootstrap/pull از سرور پر می‌شود — cache و صف آفلاین حفظ می‌شوند.
         */
        private val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN basket TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE products ADD COLUMN basketId TEXT NOT NULL DEFAULT ''")
            }
        }

        /** تأمین‌کنندهٔ محصول و فهرست گزینه‌های آن؛ صف و کش آفلاین موجود حفظ می‌شوند. */
        private val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN supplierId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE products ADD COLUMN supplierName TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS suppliers (id TEXT NOT NULL, name TEXT NOT NULL, PRIMARY KEY(id))"
                )
            }
        }

        /**
         * v15→v16: نگاشت جداگانهٔ تأمین‌کننده برای هر ردیف موجودی؛ دادهٔ تک‌تأمین‌کنندهٔ
         * قدیمی به ردیف فعلی محصول منتقل می‌شود تا تا زمان refresh چیزی از بین نرود.
         */
        private val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS inventory_suppliers (" +
                        "itemId TEXT NOT NULL, productId TEXT NOT NULL, supplierId TEXT NOT NULL, " +
                        "supplierName TEXT NOT NULL, PRIMARY KEY(itemId))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_inventory_suppliers_productId " +
                        "ON inventory_suppliers(productId)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_inventory_suppliers_supplierId " +
                        "ON inventory_suppliers(supplierId)"
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO inventory_suppliers(itemId, productId, supplierId, supplierName) " +
                        "SELECT itemId, id, supplierId, supplierName FROM products " +
                        "WHERE itemId != '' AND supplierId != ''"
                )
            }
        }

        /**
         * v16→v17: بدون تغییر فیزیکی اسکیما.
         *
         * نصب‌های قدیمی‌تر ستون‌هایی مثل sync_queue.relatedId را «بدون DEFAULT»
         * ساخته بودند؛ نسخهٔ ۱۶ با اناتیشن @ColumnInfo(defaultValue=…) انتظار
         * پیش‌فرض SQL را داشت و اعتبارسنجی Room («Migration didn't properly
         * handle: sync_queue») در اولین اجرای نسخهٔ جدید کرش می‌داد. حالا
         * اناتیشن‌ها حذف شده‌اند و اعتبارسنجی هر دو شکل را می‌پذیرد؛ این
         * مهاجرت صرفاً شمارهٔ نسخهٔ دیتابیس‌های از قبل ۱۶ را جلو می‌برد.
         */
        private val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) = Unit
        }

        /** v17→v18: حفظ کد، والد و ترتیب دسته در کش بدون حذف دادهٔ موجود. */
        private val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE categories ADD COLUMN code TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE categories ADD COLUMN parentId TEXT")
                db.execSQL("ALTER TABLE categories ADD COLUMN sort INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
            MIGRATION_12_13,
            MIGRATION_13_14,
            MIGRATION_14_15,
            MIGRATION_15_16,
            MIGRATION_16_17,
            MIGRATION_17_18
        )

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, DB_NAME)
                .addMigrations(*ALL_MIGRATIONS)
                // از fallback مخرب هنگام ارتقا استفاده نمی‌کنیم: اگر مسیر مهاجرت
                // جا افتاده باشد، خطا باید آشکار شود نه اینکه صف/پیش‌نویس کاربر پاک شود.
                // فقط downgrade صریح (نصب نسخهٔ قدیمی‌تر) اجازهٔ ساخت DB تازه دارد.
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()

        internal fun buildForMigrationTest(context: Context, name: String): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, name)
                .addMigrations(*ALL_MIGRATIONS)
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()
    }
}
