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

    @Query("SELECT * FROM sync_queue WHERE operationId = :operationId LIMIT 1")
    suspend fun byOperationId(operationId: String): SyncQueueEntity?

    /** عملیاتی که هنگام بستن برنامه در وضعیت sending مانده‌اند (بازیابی پس از Crash) */
    @Query("SELECT * FROM sync_queue WHERE status = 'sending' ORDER BY updatedAt ASC")
    suspend fun stuckOperations(): List<SyncQueueEntity>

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
}

/** دسترسی به داده‌های کش‌شده (محصولات، دسته‌ها، قفسه‌ها، مشتریان، پیش‌نویس‌ها) */
@Dao
interface CatalogDao {

    @Query("SELECT * FROM products WHERE deletedAt IS NULL ORDER BY name ASC")
    fun observeProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun product(id: String): ProductEntity?

    @Upsert
    suspend fun upsertProducts(items: List<ProductEntity>)

    @Query("UPDATE products SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun softDeleteProduct(id: String, deletedAt: Long)

    // ---- دسته‌بندی ----

    @Query("SELECT * FROM categories WHERE deletedAt IS NULL ORDER BY name ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Upsert
    suspend fun upsertCategories(items: List<CategoryEntity>)

    @Query("UPDATE categories SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun softDeleteCategory(id: String, deletedAt: Long)

    // ---- قفسه‌ها / مکان‌ها ----

    @Query("SELECT * FROM shelves WHERE deletedAt IS NULL ORDER BY name ASC")
    @Query("SELECT * FROM shelves WHERE deletedAt IS NULL")
    suspend fun shelvesOnce(): List<ShelfEntity>

    fun observeShelves(): Flow<List<ShelfEntity>>

    @Upsert
    suspend fun upsertShelves(items: List<ShelfEntity>)

    // ---- مشتریان ----

    @Query("SELECT * FROM customers WHERE deletedAt IS NULL ORDER BY name ASC")
    fun observeCustomers(): Flow<List<CustomerEntity>>

    @Upsert
    suspend fun upsertCustomers(items: List<CustomerEntity>)

    // ---- پیش‌نویس فاکتور ----

    @Query("SELECT * FROM draft_invoices ORDER BY createdAt DESC LIMIT 100")
    fun observeDrafts(): Flow<List<DraftInvoiceEntity>>

    @Query("SELECT * FROM draft_invoices WHERE id = :id LIMIT 1")
    suspend fun draft(id: String): DraftInvoiceEntity?

    @Query("SELECT * FROM draft_invoices WHERE operationId = :operationId LIMIT 1")
    suspend fun draftByOperationId(operationId: String): DraftInvoiceEntity?

    @Upsert
    suspend fun upsertDraft(entity: DraftInvoiceEntity)

    @Query("DELETE FROM draft_invoices WHERE id = :id")
    suspend fun deleteDraft(id: String)
}
