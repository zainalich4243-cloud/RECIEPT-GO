package com.zaod.receipt.go.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.zaod.receipt.go.data.local.dao.PrinterSettingsDao
import com.zaod.receipt.go.data.local.dao.ProductDao
import com.zaod.receipt.go.data.local.dao.ReceiptDao
import com.zaod.receipt.go.data.local.dao.ShopProfileDao
import com.zaod.receipt.go.data.local.entity.PrinterSettingsEntity
import com.zaod.receipt.go.data.local.entity.ProductEntity
import com.zaod.receipt.go.data.local.entity.ReceiptEntity
import com.zaod.receipt.go.data.local.entity.ShopProfile

@Database(
    entities = [
        ShopProfile::class,
        ReceiptEntity::class,
        PrinterSettingsEntity::class,
        ProductEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun shopProfileDao(): ShopProfileDao
    abstract fun receiptDao(): ReceiptDao
    abstract fun printerSettingsDao(): PrinterSettingsDao
    abstract fun productDao(): ProductDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE shop_profile ADD COLUMN receiptBrandingFooter TEXT NOT NULL DEFAULT 'Made with Receipt Go by ZAOD'"
                )
                db.execSQL(
                    "ALTER TABLE shop_profile ADD COLUMN showReceiptBrandingFooter INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE shop_profile ADD COLUMN receiptLanguage TEXT NOT NULL DEFAULT 'EN'"
                )
                db.execSQL(
                    "ALTER TABLE shop_profile ADD COLUMN invoicePrefix TEXT NOT NULL DEFAULT 'INV-'"
                )
                db.execSQL(
                    "ALTER TABLE shop_profile ADD COLUMN nextInvoiceSequence INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE shop_profile ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0"
                )

                db.execSQL(
                    "ALTER TABLE printer_settings ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0"
                )

                db.execSQL(
                    "ALTER TABLE receipts ADD COLUMN uuid TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE receipts ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE receipts ADD COLUMN documentType TEXT NOT NULL DEFAULT 'RECEIPT'"
                )
                db.execSQL(
                    "ALTER TABLE receipts ADD COLUMN dueDate TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE receipts ADD COLUMN invoiceStatus TEXT NOT NULL DEFAULT 'PAID'"
                )
                db.execSQL(
                    """
                    UPDATE receipts
                    SET uuid = (
                        lower(hex(randomblob(4))) || '-' ||
                        lower(hex(randomblob(2))) || '-4' ||
                        substr(lower(hex(randomblob(2))), 2) || '-' ||
                        substr('89ab', abs(random()) % 4 + 1, 1) ||
                        substr(lower(hex(randomblob(2))), 2) || '-' ||
                        lower(hex(randomblob(6)))
                    ),
                    updatedAt = createdAt
                    WHERE uuid = ''
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_receipts_uuid ON receipts (uuid)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_receipts_createdAt ON receipts (createdAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_receipts_customerName ON receipts (customerName)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_receipts_totalAmount ON receipts (totalAmount)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_receipts_documentType ON receipts (documentType)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS products (
                        id TEXT NOT NULL PRIMARY KEY,
                        barcode TEXT,
                        name TEXT NOT NULL,
                        normalizedName TEXT NOT NULL,
                        price REAL NOT NULL,
                        unit TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        lastUsedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_products_barcode ON products (barcode)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_products_normalizedName ON products (normalizedName)")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "receipt_go_database"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
