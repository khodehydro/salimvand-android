package com.hydro.salimvand.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** دسترسی به جدول‌های همگام‌سازی (صف، تضادها، وضعیت) */
@Dao
interface SyncDao {

    // ---- وضعیت و Cursor ----

    @Query("SELECT * FROM sync_state WHERE stateKey = :key LIMIT 1")
    suspend fun state(key: String): SyncStateEntity?

    @Upsert
    suspend fun upsertState(entity: SyncStateEntity)

    // ---- صف عملیات ----

    @Query(
        "SELECT * FROM sync_queue WHERE status = 'pending' AND nextRetryAt <= :now " +
            "ORDER BY createdAt ASC LIMIT :limit"
    )
    suspend fun dueOperations(now: Long, limit: Int): List<SyncQueueEntity>

    @Query("SELECT * FROM sync_queue ORDER BY createdAt DESC LIMIT 200")
    fun observeQueue(): Flow<List<SyncQueueEntity>>

    @Query(
        "SELECT COUNT(*) FROM sync_queue WHERE status IN " +
            "('pending','sending','conflict','failed','waiting_auth')"
    )
    fun observePendingCount(): Flow<Int>

    /** کارهای صف‌شده‌ای که خروج یا تعویض حساب نباید بی‌هشدار پاک کند. */
    @Query("SELECT COUNT(*) FROM sync_queue WHERE status NOT IN ('applied','conflict')")
    suspend fun outstandingOperationCount(): Int

    @Query(
        "SELECT (SELECT COUNT(*) FROM sync_queue) + " +
            "(SELECT COUNT(*) FROM sync_conflicts) + (SELECT COUNT(*) FROM sync_state)"
    )
    suspend fun localSyncDataCount(): Int

    @Query("SELECT * FROM sync_queue WHERE operationId = :operationId LIMIT 1")
    suspend fun byOperationId(operationId: String): SyncQueueEntity?

    /** ویرایش‌هایی که در زمان ایجاد آفلاین محصول با شناسهٔ محلی ساخته شده‌اند. */
    @Query(
        "SELECT * FROM sync_queue WHERE relatedId = :relatedId AND type = :type " +
            "AND status IN ('pending', 'sending', 'failed', 'waiting_auth') ORDER BY createdAt ASC"
    )
    suspend fun relatedOpenOperations(relatedId: String, type: String): List<SyncQueueEntity>

    /** عملیاتی که هنگام بستن برنامه در وضعیت sending مانده‌اند (بازیابی پس از Crash) */
    @Query("SELECT * FROM sync_queue WHERE status = 'sending' ORDER BY updatedAt ASC")
    suspend fun stuckOperations(): List<SyncQueueEntity>

    /** عملیات‌های قابل تطبیق با سرور (برای recover و تطبیق وضعیت) */
    @Query(
        "SELECT * FROM sync_queue WHERE status IN ('pending','sending','waiting_auth') " +
            "ORDER BY createdAt ASC LIMIT 100"
    )
    suspend fun reconcilable(): List<SyncQueueEntity>

    /** عملیات‌های ناموفق (برای تلاش مجدد دستی) */
    @Query("SELECT * FROM sync_queue WHERE status = 'failed' ORDER BY createdAt ASC LIMIT 100")
    suspend fun failedOperations(): List<SyncQueueEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: SyncQueueEntity)

    @Update
    suspend fun update(entity: SyncQueueEntity)

    @Query("DELETE FROM sync_queue WHERE operationId = :operationId")
    suspend fun deleteByOperationId(operationId: String)

    // ---- تضادها ----

    @Query("SELECT * FROM sync_conflicts WHERE status = 'open' ORDER BY createdAt DESC")
    fun observeOpenConflicts(): Flow<List<SyncConflictEntity>>

    @Query("SELECT * FROM sync_conflicts WHERE id = :id LIMIT 1")
    suspend fun conflict(id: String): SyncConflictEntity?

    @Upsert
    suspend fun upsertConflict(entity: SyncConflictEntity)

    @Query("SELECT COUNT(*) FROM sync_conflicts WHERE status IN ('open','resolving')")
    suspend fun outstandingConflictCount(): Int

    /** 409 Sync سرور یک conflict واقعی می‌سازد؛ placeholder محلیِ هم‌عملیات حذف می‌شود. */
    @Query("DELETE FROM sync_conflicts WHERE operationId = :operationId AND id LIKE 'local-%'")
    suspend fun deleteLocalConflictForOperation(operationId: String)
}

/** دسترسی به داده‌های کش‌شده (محصولات، دسته‌ها، قفسه‌ها، مشتریان، پیش‌نویس‌ها) */
@Dao
interface CatalogDao {

    @Query(
        "SELECT (SELECT COUNT(*) FROM products) + (SELECT COUNT(*) FROM categories) + " +
            "(SELECT COUNT(*) FROM brands) + (SELECT COUNT(*) FROM suppliers) + " +
            "(SELECT COUNT(*) FROM inventory_suppliers) + " +
            "(SELECT COUNT(*) FROM shelves) + (SELECT COUNT(*) FROM customers) + " +
            "(SELECT COUNT(*) FROM server_invoices) + (SELECT COUNT(*) FROM draft_invoices)"
    )
    suspend fun localAccountDataCount(): Int

    @Query("SELECT * FROM products WHERE deletedAt IS NULL ORDER BY name ASC")
    fun observeProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun product(id: String): ProductEntity?

    /** خواندن batch برای merge snapshot؛ caller شناسه‌ها را در دسته‌های ۵۰۰ تایی می‌دهد. */
    @Query("SELECT * FROM products WHERE id IN (:productIds)")
    suspend fun productsByIds(productIds: List<String>): List<ProductEntity>

    /** فقط فیلدهای محلی موردنیاز upsert؛ برای کاتالوگ بزرگ N+1 ایجاد نمی‌کند. */
    @Query(
        "SELECT id, pendingImagePath, priceUpdatedAtJalali FROM products " +
            "WHERE id IN (:productIds)"
    )
    suspend fun productCachePreservation(productIds: List<String>): List<ProductCachePreservation>

    /** حالت محلی فقط برای همان batch؛ هرگز query به ازای هر ردیف ندارد. */
    @Query(
        "SELECT id, pendingOperationId, supplierId, supplierName, unit, isLocalDraft FROM products " +
            "WHERE id IN (:productIds)"
    )
    suspend fun productLocalState(productIds: List<String>): List<ProductLocalState>

    /** جست‌وجوی محلی با بارکد (قبل از پرسش از سرور) */
    @Query("SELECT * FROM products WHERE barcode = :barcode AND deletedAt IS NULL LIMIT 1")
    suspend fun productByBarcode(barcode: String): ProductEntity?

    /** نگاشت شناسهٔ آیتم موجودی به محصول (برای ساخت پیش‌نویس از روی عملیات) */
    @Query("SELECT * FROM products WHERE itemId = :itemId AND deletedAt IS NULL LIMIT 1")
    suspend fun productByItemId(itemId: String): ProductEntity?

    /** محصولاتی که فایل تصویرِ در انتظار آپلود دارند */
    @Query("SELECT * FROM products WHERE pendingImagePath != '' AND deletedAt IS NULL")
    suspend fun productsWithPendingImages(): List<ProductEntity>

    @Upsert
    suspend fun upsertProducts(items: List<ProductEntity>)

    /**
     * افزودن نتایج جست‌وجوی موبایل/بارکد بدون بازنویسی: فقط ردیف‌هایی که idشان
     * در کش نیست اضافه می‌شوند. ردیف‌های موجودِ همگام‌شده (با اطلاعات قفسه، سبد و
     * تأمین‌کننده) دست‌نخورده می‌مانند تا با دادهٔ کم‌حفظِ endpoint جست‌وجو از بین نروند.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertProductsIfAbsent(items: List<ProductEntity>)

    @Query("UPDATE products SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun softDeleteProduct(id: String, deletedAt: Long)

    @Query("SELECT COUNT(*) FROM products WHERE isLocalDraft = 1 AND deletedAt IS NULL")
    suspend fun pendingProductDraftCount(): Int

    @Query("SELECT COUNT(*) FROM products WHERE pendingImagePath != ''")
    suspend fun pendingImageCount(): Int

    /**
     * /inventory/items بدون فیلتر snapshot کامل اقلام فعال است. هر محصول
     * سروریِ غایب حذف نرم می‌شود، اما پیش‌نویس‌های محلی هرگز با refresh پاک نمی‌شوند.
     */
    @Query("SELECT id FROM products WHERE isLocalDraft = 0 AND deletedAt IS NULL")
    suspend fun activeServerProductIds(): List<String>

    @Query("UPDATE products SET deletedAt = :deletedAt WHERE isLocalDraft = 0 AND id IN (:productIds)")
    suspend fun softDeleteServerProducts(productIds: List<String>, deletedAt: Long)

    // ---- دسته‌بندی ----

    @Query("SELECT * FROM categories WHERE deletedAt IS NULL ORDER BY name ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Upsert
    suspend fun upsertCategories(items: List<CategoryEntity>)

    @Query("UPDATE categories SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun softDeleteCategory(id: String, deletedAt: Long)

    // ---- برندها ----

    @Query("SELECT * FROM brands WHERE deletedAt IS NULL ORDER BY name ASC")
    fun observeBrands(): Flow<List<BrandEntity>>

    @Upsert
    suspend fun upsertBrands(items: List<BrandEntity>)

    @Query("UPDATE brands SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun softDeleteBrand(id: String, deletedAt: Long)

    // ---- تأمین‌کنندگان ----

    @Query("SELECT * FROM suppliers ORDER BY name ASC")
    fun observeSuppliers(): Flow<List<SupplierEntity>>

    @Query("SELECT * FROM suppliers")
    suspend fun suppliersOnce(): List<SupplierEntity>

    @Query("DELETE FROM suppliers WHERE id = :id")
    suspend fun deleteSupplier(id: String)

    @Upsert
    suspend fun upsertSuppliers(items: List<SupplierEntity>)

    @Query("DELETE FROM suppliers")
    suspend fun clearSuppliers()

    // ---- تأمین‌کنندهٔ هر قلم موجودی ----

    @Query("SELECT * FROM inventory_suppliers")
    suspend fun inventorySuppliersOnce(): List<InventorySupplierEntity>

    @Query("SELECT * FROM inventory_suppliers WHERE itemId = :itemId LIMIT 1")
    suspend fun inventorySupplier(itemId: String): InventorySupplierEntity?

    @Query("SELECT * FROM inventory_suppliers WHERE productId = :productId")
    suspend fun inventorySuppliersForProduct(productId: String): List<InventorySupplierEntity>

    @Query("SELECT * FROM inventory_suppliers WHERE productId IN (:productIds)")
    suspend fun inventorySuppliersForProducts(productIds: List<String>): List<InventorySupplierEntity>

    @Query("SELECT DISTINCT productId FROM inventory_suppliers")
    suspend fun inventorySupplierProductIds(): List<String>

    @Query("SELECT DISTINCT productId FROM inventory_suppliers WHERE supplierId = :supplierId")
    suspend fun productsUsingSupplier(supplierId: String): List<String>

    @Upsert
    suspend fun upsertInventorySupplier(item: InventorySupplierEntity)

    @Upsert
    suspend fun upsertInventorySuppliers(items: List<InventorySupplierEntity>)

    @Query("UPDATE inventory_suppliers SET supplierName = :name WHERE supplierId = :supplierId")
    suspend fun updateInventorySupplierName(supplierId: String, name: String)

    @Query(
        "UPDATE products SET supplierName = :name WHERE supplierId = :supplierId " +
            "AND NOT EXISTS (SELECT 1 FROM inventory_suppliers WHERE inventory_suppliers.productId = products.id)"
    )
    suspend fun updateLegacyProductSupplierName(supplierId: String, name: String)

    @Query(
        "UPDATE products SET supplierName = COALESCE(" +
            "(SELECT name FROM suppliers WHERE suppliers.id = products.supplierId), '') " +
            "WHERE supplierId != '' AND NOT EXISTS " +
            "(SELECT 1 FROM inventory_suppliers WHERE inventory_suppliers.productId = products.id)"
    )
    suspend fun refreshLegacyProductSupplierNames()

    @Query("DELETE FROM inventory_suppliers WHERE itemId = :itemId")
    suspend fun deleteInventorySupplier(itemId: String)

    @Query("DELETE FROM inventory_suppliers WHERE productId = :productId")
    suspend fun deleteInventorySuppliersForProduct(productId: String)

    @Query("DELETE FROM inventory_suppliers WHERE itemId IN (:itemIds)")
    suspend fun deleteInventorySuppliers(itemIds: List<String>)

    @Query("DELETE FROM inventory_suppliers")
    suspend fun clearInventorySuppliers()

    // ---- فاکتورهای صادرشدهٔ سرور ----

    @Query("SELECT * FROM server_invoices ORDER BY createdAt DESC LIMIT 200")
    fun observeServerInvoices(): Flow<List<ServerInvoiceEntity>>

    @Query("SELECT * FROM server_invoices WHERE id = :id LIMIT 1")
    suspend fun serverInvoice(id: String): ServerInvoiceEntity?

    @Upsert
    suspend fun upsertServerInvoices(items: List<ServerInvoiceEntity>)

    @Query("DELETE FROM server_invoices WHERE id = :id")
    suspend fun deleteServerInvoice(id: String)

    // ---- قفسه‌ها / مکان‌ها ----

    @Query("SELECT * FROM shelves WHERE deletedAt IS NULL")
    suspend fun shelvesOnce(): List<ShelfEntity>

    @Query("SELECT * FROM shelves WHERE deletedAt IS NULL ORDER BY name ASC")
    fun observeShelves(): Flow<List<ShelfEntity>>

    @Upsert
    suspend fun upsertShelves(items: List<ShelfEntity>)

    @Query("UPDATE shelves SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun softDeleteShelf(id: String, deletedAt: Long)

    /** پاک‌کردن مکان‌هایی که سرور حذف نرم کرده است (تا در فهرست اپ نمانند) */
    @Query("DELETE FROM shelves WHERE id IN (:ids)")
    suspend fun deleteShelves(ids: List<String>)

    // ---- مشتریان ----

    @Query("SELECT * FROM customers WHERE deletedAt IS NULL ORDER BY name ASC")
    fun observeCustomers(): Flow<List<CustomerEntity>>

    /** جست‌وجوی شناسهٔ مشتری سرور با شماره موبایل — برای عدم تکرار customer.create */
    @Query("SELECT id FROM customers WHERE phone = :phone AND deletedAt IS NULL LIMIT 1")
    suspend fun findCustomerIdByPhone(phone: String): String?

    @Upsert
    suspend fun upsertCustomers(items: List<CustomerEntity>)

    @Query("UPDATE customers SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun softDeleteCustomer(id: String, deletedAt: Long)

    // ---- پیش‌نویس فاکتور ----

    @Query("SELECT * FROM draft_invoices ORDER BY createdAt DESC LIMIT 100")
    fun observeDrafts(): Flow<List<DraftInvoiceEntity>>

    @Query("SELECT * FROM draft_invoices WHERE id = :id LIMIT 1")
    suspend fun draft(id: String): DraftInvoiceEntity?

    @Query("SELECT * FROM draft_invoices WHERE operationId = :operationId LIMIT 1")
    suspend fun draftByOperationId(operationId: String): DraftInvoiceEntity?

    @Upsert
    suspend fun upsertDraft(entity: DraftInvoiceEntity)

    /** پیش‌نویس‌های فاکتور حل‌نشده؛ خروج نباید آن‌ها را بی‌هشدار پاک کند. */
    @Query("SELECT COUNT(*) FROM draft_invoices WHERE status != 'applied'")
    suspend fun outstandingDraftInvoiceCount(): Int

    @Query("DELETE FROM draft_invoices WHERE id = :id")
    suspend fun deleteDraft(id: String)
}
