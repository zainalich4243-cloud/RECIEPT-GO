package com.zaod.receipt.go

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.zaod.receipt.go.data.local.AppDatabase
import com.zaod.receipt.go.data.local.entity.ProductEntity
import com.zaod.receipt.go.data.local.entity.ReceiptEntity
import com.zaod.receipt.go.data.local.entity.ShopProfile
import com.zaod.receipt.go.data.model.ReceiptItem
import com.zaod.receipt.go.data.repository.PrinterRepository
import com.zaod.receipt.go.data.repository.ProductRepository
import com.zaod.receipt.go.data.repository.ReceiptRepository
import com.zaod.receipt.go.data.repository.ShopRepository
import com.zaod.receipt.go.util.AppPreferences
import com.zaod.receipt.go.util.BackupInspectionResult
import com.zaod.receipt.go.util.BackupMergeMode
import com.zaod.receipt.go.util.BackupRestoreResult
import com.zaod.receipt.go.util.ZaodBackupManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupAndMigrationTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var shopRepo: ShopRepository
    private lateinit var receiptRepo: ReceiptRepository
    private lateinit var productRepo: ProductRepository
    private lateinit var printerRepo: PrinterRepository
    private lateinit var prefs: AppPreferences

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        shopRepo = ShopRepository(db.shopProfileDao())
        receiptRepo = ReceiptRepository(db.receiptDao())
        productRepo = ProductRepository(db.productDao())
        printerRepo = PrinterRepository(db.printerSettingsDao())
        prefs = AppPreferences(context)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun encryptedZaodExportAndRestoreRoundTripSucceedsAndWrongPasswordFailsSafely() = runBlocking {
        shopRepo.saveShopProfile(
            ShopProfile(shopName = "ZAOD Mart", phone = "03001112223", isSetupCompleted = true)
        )
        productRepo.saveProduct(
            ProductEntity(id = "prod-1", barcode = "8961001", name = "Tea Pack", normalizedName = "tea pack", price = 450.0, unit = "Box")
        )
        receiptRepo.insertReceipt(
            ReceiptEntity(
                uuid = "rec-uuid-1",
                receiptNumber = "RC-000001",
                sequenceNumber = 1,
                createdAt = 100_000L,
                updatedAt = 100_000L,
                formattedDateTime = "10 Dec 2026, 10:00 AM",
                totalAmount = 450.0,
                itemsJson = ReceiptItem.listToJsonString(listOf(ReceiptItem(name = "Tea Pack", quantity = 1.0, unit = "Box", unitPrice = 450.0)))
            )
        )

        val out = ByteArrayOutputStream()
        ZaodBackupManager.exportToStream(
            context = context,
            outputStream = out,
            password = "secret-password",
            shopRepository = shopRepo,
            receiptRepository = receiptRepo,
            productRepository = productRepo,
            printerRepository = printerRepo,
            appPreferences = prefs,
            appVersion = "1.0.0"
        )
        val archiveBytes = out.toByteArray()

        val inspectRes = ZaodBackupManager.inspectBackupStream(ByteArrayInputStream(archiveBytes))
        assertTrue(inspectRes is BackupInspectionResult.Valid)
        assertTrue((inspectRes as BackupInspectionResult.Valid).manifest.encrypted)

        // Attempt restore with wrong password while existing data exists -> must fail without touching DB
        val badRestore = ZaodBackupManager.restoreFromStream(
            context = context,
            inputStream = ByteArrayInputStream(archiveBytes),
            password = "wrong-password",
            mode = BackupMergeMode.REPLACE_ALL,
            shopRepository = shopRepo,
            receiptRepository = receiptRepo,
            productRepository = productRepo,
            printerRepository = printerRepo,
            appPreferences = prefs
        )
        assertTrue(badRestore is BackupRestoreResult.Failure)
        assertEquals(1, receiptRepo.getAllReceiptsDirect().size)
        assertEquals(1, productRepo.getAllProductsDirect().size)

        // Wipe DB and restore with correct password
        receiptRepo.clearAllReceipts()
        productRepo.clearAllProducts()
        assertEquals(0, receiptRepo.getAllReceiptsDirect().size)

        val goodRestore = ZaodBackupManager.restoreFromStream(
            context = context,
            inputStream = ByteArrayInputStream(archiveBytes),
            password = "secret-password",
            mode = BackupMergeMode.REPLACE_ALL,
            shopRepository = shopRepo,
            receiptRepository = receiptRepo,
            productRepository = productRepo,
            printerRepository = printerRepo,
            appPreferences = prefs
        )
        assertTrue(goodRestore is BackupRestoreResult.Success)
        val restoredReceipts = receiptRepo.getAllReceiptsDirect()
        val restoredProducts = productRepo.getAllProductsDirect()
        assertEquals(1, restoredReceipts.size)
        assertEquals("rec-uuid-1", restoredReceipts[0].uuid)
        assertEquals(1, restoredProducts.size)
        assertEquals("Tea Pack", restoredProducts[0].name)
    }

    @Test
    fun mergeModeDeduplicatesByUuidAndNewerTimestampWins() = runBlocking {
        // Export archive containing rec-uuid-merge with updatedAt = 5000
        receiptRepo.insertReceipt(
            ReceiptEntity(
                uuid = "rec-uuid-merge",
                receiptNumber = "RC-000010",
                sequenceNumber = 10,
                createdAt = 1000L,
                updatedAt = 5000L,
                formattedDateTime = "10 Dec 2026",
                customerName = "Updated Customer",
                totalAmount = 900.0
            )
        )
        val out = ByteArrayOutputStream()
        ZaodBackupManager.exportToStream(
            context = context,
            outputStream = out,
            password = null,
            shopRepository = shopRepo,
            receiptRepository = receiptRepo,
            productRepository = productRepo,
            printerRepository = printerRepo,
            appPreferences = prefs,
            appVersion = "1.0.0"
        )
        val archiveBytes = out.toByteArray()

        // Replace local row with older version (updatedAt = 2000) + add an extra local receipt
        receiptRepo.clearAllReceipts()
        receiptRepo.insertReceipt(
            ReceiptEntity(
                uuid = "rec-uuid-merge",
                receiptNumber = "RC-000010",
                sequenceNumber = 10,
                createdAt = 1000L,
                updatedAt = 2000L,
                formattedDateTime = "10 Dec 2026",
                customerName = "Older Customer",
                totalAmount = 700.0
            )
        )
        receiptRepo.insertReceipt(
            ReceiptEntity(
                uuid = "rec-uuid-local-only",
                receiptNumber = "RC-000011",
                sequenceNumber = 11,
                createdAt = 3000L,
                updatedAt = 3000L,
                formattedDateTime = "11 Dec 2026",
                customerName = "Local Customer",
                totalAmount = 300.0
            )
        )

        val mergeRes = ZaodBackupManager.restoreFromStream(
            context = context,
            inputStream = ByteArrayInputStream(archiveBytes),
            password = null,
            mode = BackupMergeMode.MERGE,
            shopRepository = shopRepo,
            receiptRepository = receiptRepo,
            productRepository = productRepo,
            printerRepository = printerRepo,
            appPreferences = prefs
        )
        assertTrue(mergeRes is BackupRestoreResult.Success)
        val all = receiptRepo.getAllReceiptsDirect()
        assertEquals(2, all.size)
        val merged = receiptRepo.getReceiptByUuid("rec-uuid-merge")
        assertEquals("Updated Customer", merged?.customerName)
        assertEquals(900.0, merged?.totalAmount ?: 0.0, 0.01)
    }

    @Test
    fun corruptBackupFailsWithoutTouchingDatabase() = runBlocking {
        receiptRepo.insertReceipt(
            ReceiptEntity(
                uuid = "stay-safe",
                receiptNumber = "RC-000001",
                sequenceNumber = 1,
                formattedDateTime = "Today",
                totalAmount = 100.0
            )
        )
        val corruptBytes = "not-a-zip-file".toByteArray()
        val res = ZaodBackupManager.restoreFromStream(
            context = context,
            inputStream = ByteArrayInputStream(corruptBytes),
            password = null,
            mode = BackupMergeMode.REPLACE_ALL,
            shopRepository = shopRepo,
            receiptRepository = receiptRepo,
            productRepository = productRepo,
            printerRepository = printerRepo,
            appPreferences = prefs
        )
        assertTrue(res is BackupRestoreResult.Failure)
        assertEquals(1, receiptRepo.getAllReceiptsDirect().size)
    }

    @Test
    fun migrationFromV1ToV2PreservesExistingReceiptsAndAssignsUuids() {
        val dbFile = File(context.cacheDir, "migration_test_v1.db")
        if (dbFile.exists()) dbFile.delete()

        // Create authentic v1 schema and seed data
        val sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        sqlite.execSQL(
            """
            CREATE TABLE shop_profile (
                id INTEGER NOT NULL PRIMARY KEY,
                shopName TEXT NOT NULL,
                logoUri TEXT,
                phone TEXT NOT NULL,
                address TEXT NOT NULL,
                tagline TEXT NOT NULL,
                currency TEXT NOT NULL,
                currencySymbol TEXT NOT NULL,
                defaultTaxPercent REAL NOT NULL,
                defaultFooter TEXT NOT NULL,
                receiptPrefix TEXT NOT NULL,
                nextReceiptSequence INTEGER NOT NULL,
                isSetupCompleted INTEGER NOT NULL
            )
            """.trimIndent()
        )
        sqlite.execSQL(
            """
            INSERT INTO shop_profile VALUES (1, 'Legacy Shop', NULL, '0300', 'Lahore', 'Create. Print. Share.', 'PKR', '₨', 0.0, 'Thanks', 'RC-', 2, 1)
            """.trimIndent()
        )
        sqlite.execSQL(
            """
            CREATE TABLE printer_settings (
                id INTEGER NOT NULL PRIMARY KEY,
                connectedPrinterName TEXT,
                connectedPrinterAddress TEXT,
                paperSize TEXT NOT NULL,
                autoCut INTEGER NOT NULL,
                printCopies INTEGER NOT NULL,
                includeLogo INTEGER NOT NULL,
                includeBarcode INTEGER NOT NULL,
                customHeaderNote TEXT NOT NULL,
                customFooterNote TEXT NOT NULL
            )
            """.trimIndent()
        )
        sqlite.execSQL(
            """
            CREATE TABLE receipts (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                receiptNumber TEXT NOT NULL,
                sequenceNumber INTEGER NOT NULL,
                createdAt INTEGER NOT NULL,
                formattedDateTime TEXT NOT NULL,
                customerName TEXT NOT NULL,
                customerPhone TEXT NOT NULL,
                paymentMethod TEXT NOT NULL,
                subtotal REAL NOT NULL,
                discountType TEXT NOT NULL,
                discountValue REAL NOT NULL,
                discountCalculated REAL NOT NULL,
                taxType TEXT NOT NULL,
                taxValue REAL NOT NULL,
                taxCalculated REAL NOT NULL,
                totalAmount REAL NOT NULL,
                currency TEXT NOT NULL,
                notes TEXT NOT NULL,
                itemsJson TEXT NOT NULL,
                shopNameSnapshot TEXT NOT NULL,
                shopPhoneSnapshot TEXT NOT NULL,
                shopAddressSnapshot TEXT NOT NULL,
                shopLogoUriSnapshot TEXT,
                status TEXT NOT NULL
            )
            """.trimIndent()
        )
        sqlite.execSQL(
            """
            INSERT INTO receipts (receiptNumber, sequenceNumber, createdAt, formattedDateTime, customerName, customerPhone, paymentMethod, subtotal, discountType, discountValue, discountCalculated, taxType, taxValue, taxCalculated, totalAmount, currency, notes, itemsJson, shopNameSnapshot, shopPhoneSnapshot, shopAddressSnapshot, shopLogoUriSnapshot, status)
            VALUES ('RC-000001', 1, 1700000000, '01 Jan 2025', 'Hamza', '', 'Cash', 250.0, 'AMOUNT', 0.0, 0.0, 'PERCENT', 0.0, 0.0, 250.0, 'PKR', 'Thanks', '[]', 'Legacy Shop', '0300', 'Lahore', NULL, 'COMPLETED')
            """.trimIndent()
        )
        sqlite.version = 1
        sqlite.close()

        // Open with Room v2 using MIGRATION_1_2
        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        runBlocking {
            val profile = migratedDb.shopProfileDao().getShopProfileDirect()
            assertEquals("Legacy Shop", profile?.shopName)
            assertEquals("Made with Receipt Go by ZAOD", profile?.receiptBrandingFooter)
            assertEquals("INV-", profile?.invoicePrefix)

            val receipts = migratedDb.receiptDao().getAllReceiptsDirect()
            assertEquals(1, receipts.size)
            assertEquals("RC-000001", receipts[0].receiptNumber)
            assertTrue(receipts[0].uuid.isNotBlank())
            assertEquals("RECEIPT", receipts[0].documentType)
        }
        migratedDb.close()
        dbFile.delete()
    }
}
