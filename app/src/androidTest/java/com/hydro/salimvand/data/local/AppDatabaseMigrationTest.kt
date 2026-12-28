package com.hydro.salimvand.data.local

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Smoke-test the complete legacy 1→18 migration chain against a real Android SQLite DB.
 * The v1 schema is reconstructed from the repository's original Room entities; no schema
 * is guessed for a released version. Run with `connectedDebugAndroidTest` on an emulator.
 */
@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationTest {

    @Test
    fun migratesVersionOneAndKeepsOfflineWork() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-v1-test.db"
        context.deleteDatabase(name)
        createVersionOneDatabase(context, name)

        val db = AppDatabase.buildForMigrationTest(context, name)
        try {
            val sqlite = db.openHelper.writableDatabase
            assertEquals(18, sqlite.version)

            val categoryInfo = sqlite.query("PRAGMA table_info(categories)")
            try {
                val columns = mutableSetOf<String>()
                while (categoryInfo.moveToNext()) {
                    columns += categoryInfo.getString(
                        categoryInfo.getColumnIndexOrThrow("name")
                    )
                }
                assertTrue(columns.containsAll(listOf("code", "parentId", "sort")))
            } finally {
                categoryInfo.close()
            }

            val queueItem = db.syncDao().byOperationId("legacy-operation")
            assertNotNull(queueItem)
            assertEquals("legacy payload", queueItem?.payloadJson)
            assertEquals("", queueItem?.relatedId)

            val product = db.catalogDao().product("legacy-product")
            assertNotNull(product)
            assertEquals("Legacy product", product?.name)
            assertEquals(3, product?.stock)
            assertEquals("", product?.description)
            assertEquals("", product?.warehouse)
            assertEquals("", product?.supplierId)

            val draft = db.catalogDao().draft("legacy-draft")
            assertNotNull(draft)
            assertEquals("LOCAL-1", draft?.localNumber)
            assertEquals(250L, draft?.total)
            assertEquals(250L, draft?.subtotal)
            assertEquals(0L, draft?.discount)

            val tables = sqlite.query(
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'inventory_suppliers'"
            )
            try {
                assertTrue(tables.moveToFirst())
            } finally {
                tables.close()
            }
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }

    private fun createVersionOneDatabase(context: android.content.Context, name: String) {
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        val sqlite = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            listOf(
                "CREATE TABLE sync_state (stateKey TEXT NOT NULL, stateValue TEXT NOT NULL, updatedAt INTEGER NOT NULL, PRIMARY KEY(stateKey))",
                "CREATE TABLE sync_queue (id TEXT NOT NULL, operationId TEXT NOT NULL, deviceId TEXT NOT NULL, type TEXT NOT NULL, payloadJson TEXT NOT NULL, title TEXT NOT NULL, status TEXT NOT NULL, attempts INTEGER NOT NULL, nextRetryAt INTEGER NOT NULL, lastError TEXT, resultJson TEXT, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, PRIMARY KEY(id))",
                "CREATE UNIQUE INDEX index_sync_queue_operationId ON sync_queue(operationId)",
                "CREATE TABLE sync_conflicts (id TEXT NOT NULL, operationId TEXT NOT NULL, type TEXT, code TEXT, title TEXT NOT NULL, payloadJson TEXT, serverStateJson TEXT, status TEXT NOT NULL, resolutionJson TEXT, createdAt INTEGER NOT NULL, PRIMARY KEY(id))",
                "CREATE TABLE products (id TEXT NOT NULL, name TEXT NOT NULL, code TEXT NOT NULL, partNumber TEXT NOT NULL, barcode TEXT NOT NULL, categoryId TEXT NOT NULL, brand TEXT NOT NULL, shelf TEXT NOT NULL, buyPrice INTEGER NOT NULL, sellPrice INTEGER NOT NULL, stock INTEGER NOT NULL, minStock INTEGER NOT NULL, unit TEXT NOT NULL, status TEXT NOT NULL, itemId TEXT NOT NULL, locationId TEXT NOT NULL, imageUrl TEXT NOT NULL, updatedAt INTEGER NOT NULL, deletedAt INTEGER, isLocalDraft INTEGER NOT NULL, pendingOperationId TEXT, PRIMARY KEY(id))",
                "CREATE TABLE categories (id TEXT NOT NULL, name TEXT NOT NULL, icon TEXT NOT NULL, updatedAt INTEGER NOT NULL, deletedAt INTEGER, PRIMARY KEY(id))",
                "CREATE TABLE shelves (id TEXT NOT NULL, name TEXT NOT NULL, code TEXT NOT NULL, updatedAt INTEGER NOT NULL, deletedAt INTEGER, PRIMARY KEY(id))",
                "CREATE TABLE customers (id TEXT NOT NULL, name TEXT NOT NULL, phone TEXT NOT NULL, balance INTEGER NOT NULL, updatedAt INTEGER NOT NULL, deletedAt INTEGER, PRIMARY KEY(id))",
                "CREATE TABLE draft_invoices (id TEXT NOT NULL, localNumber TEXT NOT NULL, customerId TEXT NOT NULL, customerName TEXT NOT NULL, itemsJson TEXT NOT NULL, total INTEGER NOT NULL, notes TEXT NOT NULL, paymentMethod TEXT NOT NULL, status TEXT NOT NULL, operationId TEXT, serverInvoiceId TEXT, officialNumber TEXT, createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, PRIMARY KEY(id))"
            ).forEach(sqlite::execSQL)

            sqlite.execSQL(
                "INSERT INTO sync_state(stateKey, stateValue, updatedAt) VALUES('cursor', '10', 1)"
            )
            sqlite.execSQL(
                "INSERT INTO sync_queue(id, operationId, deviceId, type, payloadJson, title, status, attempts, nextRetryAt, lastError, resultJson, createdAt, updatedAt) " +
                    "VALUES('legacy-row', 'legacy-operation', 'legacy-device', 'inventory.receive', 'legacy payload', 'legacy title', 'pending', 0, 0, NULL, NULL, 1, 1)"
            )
            sqlite.execSQL(
                "INSERT INTO products(id, name, code, partNumber, barcode, categoryId, brand, shelf, buyPrice, sellPrice, stock, minStock, unit, status, itemId, locationId, imageUrl, updatedAt, deletedAt, isLocalDraft, pendingOperationId) " +
                    "VALUES('legacy-product', 'Legacy product', 'P-1', '', '', '', '', '', 100, 200, 3, 1, 'عدد', 'active', 'legacy-item', '', '', 1, NULL, 0, NULL)"
            )
            sqlite.execSQL(
                "INSERT INTO draft_invoices(id, localNumber, customerId, customerName, itemsJson, total, notes, paymentMethod, status, operationId, serverInvoiceId, officialNumber, createdAt, updatedAt) " +
                    "VALUES('legacy-draft', 'LOCAL-1', '', '', '[]', 250, '', 'cash', 'draft', NULL, NULL, NULL, 1, 1)"
            )
            sqlite.version = 1
        } finally {
            sqlite.close()
        }
    }
}
