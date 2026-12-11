package com.zaod.receipt.go.util

import android.content.Context
import android.net.Uri
import com.zaod.receipt.go.data.local.entity.PrinterSettingsEntity
import com.zaod.receipt.go.data.local.entity.ProductEntity
import com.zaod.receipt.go.data.local.entity.ReceiptEntity
import com.zaod.receipt.go.data.local.entity.ShopProfile
import com.zaod.receipt.go.data.repository.PrinterRepository
import com.zaod.receipt.go.data.repository.ProductRepository
import com.zaod.receipt.go.data.repository.ReceiptRepository
import com.zaod.receipt.go.data.repository.ShopRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class ZaodManifest(
    val app: String,
    val formatVersion: Int,
    val appVersion: String,
    val createdAt: Long,
    val encrypted: Boolean
)

data class ZaodRestoreSummary(
    val receiptsCount: Int,
    val productsCount: Int,
    val replacedAll: Boolean
)

enum class BackupMergeMode {
    MERGE,
    REPLACE_ALL
}

sealed class BackupInspectionResult {
    data class Valid(val manifest: ZaodManifest) : BackupInspectionResult()
    data class Invalid(val errorMessage: String) : BackupInspectionResult()
}

sealed class BackupRestoreResult {
    data class Success(val summary: ZaodRestoreSummary) : BackupRestoreResult()
    data class Failure(val errorMessage: String) : BackupRestoreResult()
}

object ZaodBackupManager {

    const val APP_IDENTIFIER = "Receipt Go"
    const val CURRENT_FORMAT_VERSION = 1
    private const val PBKDF2_ALGO = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 600_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    suspend fun exportToUri(
        context: Context,
        targetUri: Uri,
        password: String?,
        shopRepository: ShopRepository,
        receiptRepository: ReceiptRepository,
        productRepository: ProductRepository,
        printerRepository: PrinterRepository,
        appPreferences: AppPreferences,
        appVersion: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val out = context.contentResolver.openOutputStream(targetUri)
                ?: return@withContext Result.failure(IllegalStateException("Unable to open backup destination"))
            out.use { stream ->
                exportToStream(
                    context = context,
                    outputStream = stream,
                    password = password,
                    shopRepository = shopRepository,
                    receiptRepository = receiptRepository,
                    productRepository = productRepository,
                    printerRepository = printerRepository,
                    appPreferences = appPreferences,
                    appVersion = appVersion
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportToStream(
        context: Context,
        outputStream: OutputStream,
        password: String?,
        shopRepository: ShopRepository,
        receiptRepository: ReceiptRepository,
        productRepository: ProductRepository,
        printerRepository: PrinterRepository,
        appPreferences: AppPreferences,
        appVersion: String
    ) = withContext(Dispatchers.IO) {
        val useEncryption = FeatureGate.isEncryptedBackupEnabled() && !password.isNullOrEmpty()
        val shopProfile = shopRepository.getProfileDirect()
        val receipts = receiptRepository.getAllReceiptsDirect()
        val products = productRepository.getAllProductsDirect()
        val printerSettings = printerRepository.getSettingsDirect()
        val preferencesJson = appPreferences.exportSafePreferencesJson()

        val logoAssetName = "shop_logo.jpg"
        var logoBytes: ByteArray? = null
        val rawLogoPath = shopProfile?.logoUri
        if (!rawLogoPath.isNullOrBlank()) {
            val f = File(rawLogoPath)
            if (f.exists() && f.isFile) {
                logoBytes = f.readBytes()
            } else {
                try {
                    val uri = Uri.parse(rawLogoPath)
                    context.contentResolver.openInputStream(uri)?.use { logoBytes = it.readBytes() }
                } catch (_: Exception) {}
            }
        }

        val dataJson = buildDataJson(
            shopProfile = shopProfile,
            receipts = receipts,
            products = products,
            printerSettings = printerSettings,
            preferencesJson = preferencesJson,
            logoAssetName = if (logoBytes != null) logoAssetName else null
        ).toString(2).toByteArray(Charsets.UTF_8)

        val manifestJson = JSONObject().apply {
            put("app", APP_IDENTIFIER)
            put("formatVersion", CURRENT_FORMAT_VERSION)
            put("appVersion", appVersion)
            put("createdAt", System.currentTimeMillis())
            put("encrypted", useEncryption)
        }.toString(2).toByteArray(Charsets.UTF_8)

        val payloadDataBytes = if (useEncryption) {
            encryptBytes(dataJson, password!!)
        } else {
            dataJson
        }

        val payloadLogoBytes = if (logoBytes != null && useEncryption) {
            encryptBytes(logoBytes!!, password!!)
        } else {
            logoBytes
        }

        ZipOutputStream(outputStream).use { zip ->
            zip.putNextEntry(ZipEntry("manifest.json"))
            zip.write(manifestJson)
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("data.json"))
            zip.write(payloadDataBytes)
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("assets/"))
            zip.closeEntry()

            if (payloadLogoBytes != null) {
                zip.putNextEntry(ZipEntry("assets/$logoAssetName"))
                zip.write(payloadLogoBytes)
                zip.closeEntry()
            }
        }
    }

    suspend fun inspectBackupUri(context: Context, uri: Uri): BackupInspectionResult =
        withContext(Dispatchers.IO) {
            try {
                val input = context.contentResolver.openInputStream(uri)
                    ?: return@withContext BackupInspectionResult.Invalid("Could not open selected backup file.")
                input.use { inspectBackupStream(it) }
            } catch (e: Exception) {
                BackupInspectionResult.Invalid("Invalid or unreadable .zaod file.")
            }
        }

    suspend fun inspectBackupStream(inputStream: InputStream): BackupInspectionResult =
        withContext(Dispatchers.IO) {
            try {
                val entries = readZipEntries(inputStream)
                val manifestBytes = entries["manifest.json"]
                    ?: return@withContext BackupInspectionResult.Invalid("Corrupt backup: missing manifest.json.")
                if (!entries.containsKey("data.json")) {
                    return@withContext BackupInspectionResult.Invalid("Corrupt backup: missing data.json.")
                }

                val json = JSONObject(manifestBytes.toString(Charsets.UTF_8))
                val app = json.optString("app", "")
                if (app != APP_IDENTIFIER) {
                    return@withContext BackupInspectionResult.Invalid("Unrecognized backup file (not created by Receipt Go).")
                }
                val formatVersion = json.optInt("formatVersion", -1)
                if (formatVersion <= 0) {
                    return@withContext BackupInspectionResult.Invalid("Invalid backup format version.")
                }
                if (formatVersion > CURRENT_FORMAT_VERSION) {
                    return@withContext BackupInspectionResult.Invalid(
                        "This backup requires a newer version of Receipt Go (format v$formatVersion)."
                    )
                }

                val manifest = ZaodManifest(
                    app = app,
                    formatVersion = formatVersion,
                    appVersion = json.optString("appVersion", "1.0.0"),
                    createdAt = json.optLong("createdAt", 0L),
                    encrypted = json.optBoolean("encrypted", false)
                )
                BackupInspectionResult.Valid(manifest)
            } catch (e: Exception) {
                BackupInspectionResult.Invalid("Corrupt or unsupported .zaod archive.")
            }
        }

    suspend fun restoreFromUri(
        context: Context,
        sourceUri: Uri,
        password: String?,
        mode: BackupMergeMode,
        shopRepository: ShopRepository,
        receiptRepository: ReceiptRepository,
        productRepository: ProductRepository,
        printerRepository: PrinterRepository,
        appPreferences: AppPreferences
    ): BackupRestoreResult = withContext(Dispatchers.IO) {
        try {
            val input = context.contentResolver.openInputStream(sourceUri)
                ?: return@withContext BackupRestoreResult.Failure("Unable to read backup file.")
            input.use { stream ->
                restoreFromStream(
                    context = context,
                    inputStream = stream,
                    password = password,
                    mode = mode,
                    shopRepository = shopRepository,
                    receiptRepository = receiptRepository,
                    productRepository = productRepository,
                    printerRepository = printerRepository,
                    appPreferences = appPreferences
                )
            }
        } catch (e: Exception) {
            BackupRestoreResult.Failure(e.localizedMessage ?: "Restore failed.")
        }
    }

    suspend fun restoreFromStream(
        context: Context,
        inputStream: InputStream,
        password: String?,
        mode: BackupMergeMode,
        shopRepository: ShopRepository,
        receiptRepository: ReceiptRepository,
        productRepository: ProductRepository,
        printerRepository: PrinterRepository,
        appPreferences: AppPreferences
    ): BackupRestoreResult = withContext(Dispatchers.IO) {
        try {
            val entries = readZipEntries(inputStream)
            val manifestBytes = entries["manifest.json"]
                ?: return@withContext BackupRestoreResult.Failure("Corrupt backup: missing manifest.json.")
            val dataBytesRaw = entries["data.json"]
                ?: return@withContext BackupRestoreResult.Failure("Corrupt backup: missing data.json.")

            val manifestJson = JSONObject(manifestBytes.toString(Charsets.UTF_8))
            val app = manifestJson.optString("app", "")
            val formatVersion = manifestJson.optInt("formatVersion", -1)
            val encrypted = manifestJson.optBoolean("encrypted", false)

            if (app != APP_IDENTIFIER || formatVersion <= 0 || formatVersion > CURRENT_FORMAT_VERSION) {
                return@withContext BackupRestoreResult.Failure("Unsupported or invalid .zaod backup format.")
            }

            val decryptedDataBytes = if (encrypted) {
                if (password.isNullOrEmpty()) {
                    return@withContext BackupRestoreResult.Failure("Password is required to decrypt this backup.")
                }
                try {
                    decryptBytes(dataBytesRaw, password)
                } catch (_: Exception) {
                    return@withContext BackupRestoreResult.Failure("Incorrect backup password or corrupt encrypted data.")
                }
            } else {
                dataBytesRaw
            }

            // Parse & validate ENTIRE JSON payload BEFORE modifying database!
            val root = JSONObject(decryptedDataBytes.toString(Charsets.UTF_8))
            val incomingShop = root.optJSONObject("shopProfile")?.let { parseShopProfile(it) }
            val incomingPrinter = root.optJSONObject("printerSettings")?.let { parsePrinterSettings(it) }
            val incomingPrefs = root.optJSONObject("preferences")
            val incomingProducts = parseProducts(root.optJSONArray("products"))
            val incomingReceipts = parseReceipts(root.optJSONArray("receipts"))
            val logoAssetName = root.optString("logoAssetName", "").ifBlank { null }

            // Restore logo image if present
            var restoredLogoPath: String? = null
            if (logoAssetName != null) {
                val rawAsset = entries["assets/$logoAssetName"]
                if (rawAsset != null) {
                    val assetBytes = if (encrypted) {
                        decryptBytes(rawAsset, password!!)
                    } else {
                        rawAsset
                    }
                    restoredLogoPath = LogoStorageHelper.persistLogoBytes(context, assetBytes, logoAssetName)
                }
            }

            // Apply changes safely after complete validation & decryption
            if (mode == BackupMergeMode.REPLACE_ALL) {
                receiptRepository.clearAllReceipts()
                productRepository.clearAllProducts()
            }

            if (incomingShop != null) {
                val existingShop = shopRepository.getProfileDirect()
                val shouldWriteShop = mode == BackupMergeMode.REPLACE_ALL ||
                    existingShop == null ||
                    incomingShop.updatedAt >= existingShop.updatedAt

                if (shouldWriteShop) {
                    val finalLogoUri = restoredLogoPath ?: incomingShop.logoUri
                    shopRepository.saveShopProfileExact(incomingShop.copy(logoUri = finalLogoUri))
                }
            }

            if (incomingPrinter != null) {
                val existingPrinter = printerRepository.getSettingsDirect()
                if (mode == BackupMergeMode.REPLACE_ALL || incomingPrinter.updatedAt >= existingPrinter.updatedAt) {
                    printerRepository.savePrinterSettings(incomingPrinter)
                }
            }

            if (incomingPrefs != null && mode == BackupMergeMode.REPLACE_ALL) {
                appPreferences.importSafePreferencesJson(incomingPrefs)
            } else if (incomingPrefs != null) {
                appPreferences.importSafePreferencesJson(incomingPrefs)
            }

            var appliedProductsCount = 0
            for (product in incomingProducts) {
                if (mode == BackupMergeMode.REPLACE_ALL) {
                    productRepository.upsertProductExact(product)
                    appliedProductsCount++
                } else {
                    val existingById = productRepository.getProductById(product.id)
                    val existingByBarcode = if (!product.barcode.isNullOrBlank()) {
                        productRepository.getProductByBarcode(product.barcode)
                    } else null
                    val existing = existingById ?: existingByBarcode

                    if (existing == null || product.updatedAt > existing.updatedAt) {
                        val merged = if (existing != null && existing.id != product.id) {
                            product.copy(id = existing.id)
                        } else {
                            product
                        }
                        productRepository.upsertProductExact(merged)
                        appliedProductsCount++
                    }
                }
            }

            var appliedReceiptsCount = 0
            for (receipt in incomingReceipts) {
                val fixedLogoReceipt = if (restoredLogoPath != null && !receipt.shopLogoUriSnapshot.isNullOrBlank()) {
                    receipt.copy(shopLogoUriSnapshot = restoredLogoPath)
                } else {
                    receipt
                }

                if (mode == BackupMergeMode.REPLACE_ALL) {
                    receiptRepository.insertReceipt(fixedLogoReceipt.copy(id = 0))
                    appliedReceiptsCount++
                } else {
                    val existing = receiptRepository.getReceiptByUuid(fixedLogoReceipt.uuid)
                    if (existing == null) {
                        receiptRepository.insertReceipt(fixedLogoReceipt.copy(id = 0))
                        appliedReceiptsCount++
                    } else if (fixedLogoReceipt.updatedAt > existing.updatedAt) {
                        receiptRepository.insertReceipt(fixedLogoReceipt.copy(id = existing.id))
                        appliedReceiptsCount++
                    }
                }
            }

            BackupRestoreResult.Success(
                ZaodRestoreSummary(
                    receiptsCount = appliedReceiptsCount,
                    productsCount = appliedProductsCount,
                    replacedAll = mode == BackupMergeMode.REPLACE_ALL
                )
            )
        } catch (e: Exception) {
            BackupRestoreResult.Failure("Failed to restore backup: ${e.localizedMessage ?: "Corrupt archive"}")
        }
    }

    internal fun encryptBytes(plainBytes: ByteArray, password: String): ByteArray {
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }

        val key = deriveAesKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plainBytes)

        return ByteArray(SALT_BYTES + IV_BYTES + ciphertext.size).apply {
            System.arraycopy(salt, 0, this, 0, SALT_BYTES)
            System.arraycopy(iv, 0, this, SALT_BYTES, IV_BYTES)
            System.arraycopy(ciphertext, 0, this, SALT_BYTES + IV_BYTES, ciphertext.size)
        }
    }

    internal fun decryptBytes(encryptedPayload: ByteArray, password: String): ByteArray {
        require(encryptedPayload.size > SALT_BYTES + IV_BYTES) { "Invalid encrypted payload" }
        val salt = encryptedPayload.copyOfRange(0, SALT_BYTES)
        val iv = encryptedPayload.copyOfRange(SALT_BYTES, SALT_BYTES + IV_BYTES)
        val ciphertext = encryptedPayload.copyOfRange(SALT_BYTES + IV_BYTES, encryptedPayload.size)

        val key = deriveAesKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun deriveAesKey(password: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance(PBKDF2_ALGO)
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val keyBytes = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(keyBytes, "AES")
    }

    private fun readZipEntries(inputStream: InputStream): Map<String, ByteArray> {
        val map = mutableMapOf<String, ByteArray>()
        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val buffer = ByteArrayOutputStream()
                    val temp = ByteArray(4096)
                    var count: Int
                    while (zip.read(temp).also { count = it } != -1) {
                        buffer.write(temp, 0, count)
                    }
                    map[entry.name] = buffer.toByteArray()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return map
    }

    private fun buildDataJson(
        shopProfile: ShopProfile?,
        receipts: List<ReceiptEntity>,
        products: List<ProductEntity>,
        printerSettings: PrinterSettingsEntity,
        preferencesJson: JSONObject,
        logoAssetName: String?
    ): JSONObject {
        val root = JSONObject()
        if (logoAssetName != null) {
            root.put("logoAssetName", logoAssetName)
        }
        if (shopProfile != null) {
            root.put("shopProfile", JSONObject().apply {
                put("shopName", shopProfile.shopName)
                put("logoUri", shopProfile.logoUri ?: "")
                put("phone", shopProfile.phone)
                put("address", shopProfile.address)
                put("tagline", shopProfile.tagline)
                put("currency", shopProfile.currency)
                put("currencySymbol", shopProfile.currencySymbol)
                put("defaultTaxPercent", shopProfile.defaultTaxPercent)
                put("defaultFooter", shopProfile.defaultFooter)
                put("receiptPrefix", shopProfile.receiptPrefix)
                put("nextReceiptSequence", shopProfile.nextReceiptSequence)
                put("isSetupCompleted", shopProfile.isSetupCompleted)
                put("receiptBrandingFooter", shopProfile.receiptBrandingFooter)
                put("showReceiptBrandingFooter", shopProfile.showReceiptBrandingFooter)
                put("receiptLanguage", shopProfile.receiptLanguage)
                put("invoicePrefix", shopProfile.invoicePrefix)
                put("nextInvoiceSequence", shopProfile.nextInvoiceSequence)
                put("updatedAt", shopProfile.updatedAt)
            })
        }

        root.put("printerSettings", JSONObject().apply {
            put("connectedPrinterName", printerSettings.connectedPrinterName ?: "")
            put("connectedPrinterAddress", printerSettings.connectedPrinterAddress ?: "")
            put("paperSize", printerSettings.paperSize)
            put("autoCut", printerSettings.autoCut)
            put("printCopies", printerSettings.printCopies)
            put("includeLogo", printerSettings.includeLogo)
            put("includeBarcode", printerSettings.includeBarcode)
            put("customHeaderNote", printerSettings.customHeaderNote)
            put("customFooterNote", printerSettings.customFooterNote)
            put("updatedAt", printerSettings.updatedAt)
        })

        root.put("preferences", preferencesJson)

        val productsArr = JSONArray()
        for (p in products) {
            productsArr.put(JSONObject().apply {
                put("id", p.id)
                put("barcode", p.barcode ?: "")
                put("name", p.name)
                put("normalizedName", p.normalizedName)
                put("price", p.price)
                put("unit", p.unit)
                put("createdAt", p.createdAt)
                put("updatedAt", p.updatedAt)
                put("lastUsedAt", p.lastUsedAt)
            })
        }
        root.put("products", productsArr)

        val receiptsArr = JSONArray()
        for (r in receipts) {
            receiptsArr.put(JSONObject().apply {
                put("uuid", r.uuid)
                put("receiptNumber", r.receiptNumber)
                put("sequenceNumber", r.sequenceNumber)
                put("createdAt", r.createdAt)
                put("updatedAt", r.updatedAt)
                put("formattedDateTime", r.formattedDateTime)
                put("customerName", r.customerName)
                put("customerPhone", r.customerPhone)
                put("paymentMethod", r.paymentMethod)
                put("subtotal", r.subtotal)
                put("discountType", r.discountType)
                put("discountValue", r.discountValue)
                put("discountCalculated", r.discountCalculated)
                put("taxType", r.taxType)
                put("taxValue", r.taxValue)
                put("taxCalculated", r.taxCalculated)
                put("totalAmount", r.totalAmount)
                put("currency", r.currency)
                put("notes", r.notes)
                put("itemsJson", r.itemsJson)
                put("shopNameSnapshot", r.shopNameSnapshot)
                put("shopPhoneSnapshot", r.shopPhoneSnapshot)
                put("shopAddressSnapshot", r.shopAddressSnapshot)
                put("shopLogoUriSnapshot", r.shopLogoUriSnapshot ?: "")
                put("status", r.status)
                put("documentType", r.documentType)
                put("dueDate", r.dueDate)
                put("invoiceStatus", r.invoiceStatus)
            })
        }
        root.put("receipts", receiptsArr)
        return root
    }

    private fun parseShopProfile(obj: JSONObject): ShopProfile {
        return ShopProfile(
            id = 1,
            shopName = obj.optString("shopName", ""),
            logoUri = obj.optString("logoUri", "").ifBlank { null },
            phone = obj.optString("phone", ""),
            address = obj.optString("address", ""),
            tagline = obj.optString("tagline", "Create. Print. Share."),
            currency = obj.optString("currency", "PKR"),
            currencySymbol = obj.optString("currencySymbol", "₨"),
            defaultTaxPercent = obj.optDouble("defaultTaxPercent", 0.0),
            defaultFooter = obj.optString("defaultFooter", "Thank you for your business! Please visit again."),
            receiptPrefix = obj.optString("receiptPrefix", "RC-"),
            nextReceiptSequence = obj.optLong("nextReceiptSequence", 1L),
            isSetupCompleted = obj.optBoolean("isSetupCompleted", true),
            receiptBrandingFooter = obj.optString("receiptBrandingFooter", "Made with Receipt Go by ZAOD"),
            showReceiptBrandingFooter = obj.optBoolean("showReceiptBrandingFooter", true),
            receiptLanguage = obj.optString("receiptLanguage", "EN"),
            invoicePrefix = obj.optString("invoicePrefix", "INV-"),
            nextInvoiceSequence = obj.optLong("nextInvoiceSequence", 1L),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
        )
    }

    private fun parsePrinterSettings(obj: JSONObject): PrinterSettingsEntity {
        return PrinterSettingsEntity(
            id = 1,
            connectedPrinterName = obj.optString("connectedPrinterName", "").ifBlank { null },
            connectedPrinterAddress = obj.optString("connectedPrinterAddress", "").ifBlank { null },
            paperSize = obj.optString("paperSize", "58mm"),
            autoCut = obj.optBoolean("autoCut", true),
            printCopies = obj.optInt("printCopies", 1),
            includeLogo = obj.optBoolean("includeLogo", true),
            includeBarcode = obj.optBoolean("includeBarcode", true),
            customHeaderNote = obj.optString("customHeaderNote", ""),
            customFooterNote = obj.optString("customFooterNote", "Thank You!"),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
        )
    }

    private fun parseProducts(arr: JSONArray?): List<ProductEntity> {
        if (arr == null) return emptyList()
        val list = mutableListOf<ProductEntity>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val name = obj.optString("name", "").trim()
            if (name.isBlank()) continue
            list.add(
                ProductEntity(
                    id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() },
                    barcode = obj.optString("barcode", "").trim().ifBlank { null },
                    name = name,
                    normalizedName = obj.optString("normalizedName", "").ifBlank { ProductEntity.normalizeName(name) },
                    price = obj.optDouble("price", 0.0),
                    unit = obj.optString("unit", "Pcs").ifBlank { "Pcs" },
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    lastUsedAt = obj.optLong("lastUsedAt", System.currentTimeMillis())
                )
            )
        }
        return list
    }

    private fun parseReceipts(arr: JSONArray?): List<ReceiptEntity> {
        if (arr == null) return emptyList()
        val list = mutableListOf<ReceiptEntity>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            list.add(
                ReceiptEntity(
                    id = 0,
                    uuid = obj.optString("uuid", "").ifBlank { UUID.randomUUID().toString() },
                    receiptNumber = obj.optString("receiptNumber", "RC-000001"),
                    sequenceNumber = obj.optLong("sequenceNumber", 1L),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    formattedDateTime = obj.optString("formattedDateTime", ""),
                    customerName = obj.optString("customerName", ""),
                    customerPhone = obj.optString("customerPhone", ""),
                    paymentMethod = obj.optString("paymentMethod", "Cash"),
                    subtotal = obj.optDouble("subtotal", 0.0),
                    discountType = obj.optString("discountType", "AMOUNT"),
                    discountValue = obj.optDouble("discountValue", 0.0),
                    discountCalculated = obj.optDouble("discountCalculated", 0.0),
                    taxType = obj.optString("taxType", "PERCENT"),
                    taxValue = obj.optDouble("taxValue", 0.0),
                    taxCalculated = obj.optDouble("taxCalculated", 0.0),
                    totalAmount = obj.optDouble("totalAmount", 0.0),
                    currency = obj.optString("currency", "PKR"),
                    notes = obj.optString("notes", "Thank You! Please Visit Again."),
                    itemsJson = obj.optString("itemsJson", "[]"),
                    shopNameSnapshot = obj.optString("shopNameSnapshot", ""),
                    shopPhoneSnapshot = obj.optString("shopPhoneSnapshot", ""),
                    shopAddressSnapshot = obj.optString("shopAddressSnapshot", ""),
                    shopLogoUriSnapshot = obj.optString("shopLogoUriSnapshot", "").ifBlank { null },
                    status = obj.optString("status", "COMPLETED"),
                    documentType = obj.optString("documentType", "RECEIPT"),
                    dueDate = obj.optString("dueDate", ""),
                    invoiceStatus = obj.optString("invoiceStatus", "PAID")
                )
            )
        }
        return list
    }
}
