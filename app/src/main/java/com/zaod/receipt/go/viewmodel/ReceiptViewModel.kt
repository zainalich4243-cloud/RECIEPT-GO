package com.zaod.receipt.go.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zaod.receipt.go.BuildConfig
import com.zaod.receipt.go.data.local.AppDatabase
import com.zaod.receipt.go.data.local.entity.PrinterSettingsEntity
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
import com.zaod.receipt.go.util.BluetoothPrinterManager
import com.zaod.receipt.go.util.DiscoveredPrinter
import com.zaod.receipt.go.util.FeatureGate
import com.zaod.receipt.go.util.LogoStorageHelper
import com.zaod.receipt.go.util.PriceResolver
import com.zaod.receipt.go.util.PrinterConnectionStatus
import com.zaod.receipt.go.util.ReceiptExporter
import com.zaod.receipt.go.util.ThermalEscPosHelper
import com.zaod.receipt.go.util.UserPreferencesState
import com.zaod.receipt.go.util.VoiceReceiptParser
import com.zaod.receipt.go.util.ZaodBackupManager
import com.zaod.receipt.go.util.ZaodManifest
import com.zaod.receipt.go.util.ZaodRestoreSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class Screen {
    ONBOARDING,
    SETUP,
    HOME,
    CREATE_RECEIPT,
    PRODUCTS,
    RECEIPT_HISTORY,
    RECEIPT_DETAIL,
    SHOP_PROFILE,
    PRINTER,
    BACKUP,
    ABOUT,
    LEGAL_PRIVACY,
    LEGAL_TERMS
}

enum class DateFilter {
    ALL,
    TODAY,
    YESTERDAY,
    THIS_WEEK,
    THIS_MONTH,
    CUSTOM
}

enum class AmountFilter {
    ALL,
    UNDER_1000,
    BETWEEN_1000_5000,
    OVER_5000,
    CUSTOM
}

sealed interface VoiceParseUiState {
    data object Idle : VoiceParseUiState
    data object Parsing : VoiceParseUiState
    data class Success(val addedItems: Int, val itemsNeedingPrice: Int) : VoiceParseUiState
    data class Error(val message: String) : VoiceParseUiState
}

sealed interface BackupDialogState {
    data object Hidden : BackupDialogState
    data class Working(val message: String) : BackupDialogState
    data class ReadyToRestore(val uri: Uri, val manifest: ZaodManifest) : BackupDialogState
    data class ResultSummary(val summary: ZaodRestoreSummary) : BackupDialogState
    data class Error(val message: String) : BackupDialogState
}

data class HistoryFilterState(
    val query: String = "",
    val dateFilter: DateFilter = DateFilter.ALL,
    val customStartMillis: Long? = null,
    val customEndMillis: Long? = null,
    val amountFilter: AmountFilter = AmountFilter.ALL,
    val minAmount: Double? = null,
    val maxAmount: Double? = null,
    val docType: String? = null // null = all, "RECEIPT", "INVOICE"
)

data class ReceiptDraft(
    val id: Long = 0,
    val uuid: String = UUID.randomUUID().toString(),
    val documentType: String = "RECEIPT", // RECEIPT or INVOICE
    val receiptNumber: String = "",
    val sequenceNumber: Long = 1L,
    val dateTime: String = "",
    val dueDate: String = "",
    val invoiceStatus: String = "PAID", // PAID, UNPAID, PARTIAL
    val customerName: String = "",
    val customerPhone: String = "",
    val paymentMethod: String = "Cash",
    val items: List<ReceiptItem> = listOf(
        ReceiptItem(name = "", quantity = 1.0, unit = "Pcs", unitPrice = 0.0)
    ),
    val discountType: String = "AMOUNT",
    val discountValue: Double = 0.0,
    val taxType: String = "PERCENT",
    val taxValue: Double = 0.0,
    val notes: String = "Thank You! Please Visit Again."
) {
    val subtotal: Double
        get() = items.filter { it.name.isNotBlank() && it.unitPrice > 0 }.sumOf { it.totalPrice }

    val discountCalculated: Double
        get() {
            if (discountValue <= 0) return 0.0
            return if (discountType == "PERCENT") {
                subtotal * (discountValue.coerceIn(0.0, 100.0) / 100.0)
            } else {
                discountValue.coerceAtMost(subtotal)
            }
        }

    val taxCalculated: Double
        get() {
            if (taxValue <= 0) return 0.0
            val taxableBase = (subtotal - discountCalculated).coerceAtLeast(0.0)
            return if (taxType == "PERCENT") {
                taxableBase * (taxValue / 100.0)
            } else {
                taxValue
            }
        }

    val totalAmount: Double
        get() = ((subtotal - discountCalculated) + taxCalculated).coerceAtLeast(0.0)
}

@OptIn(ExperimentalCoroutinesApi::class)
class ReceiptViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    val shopRepository = ShopRepository(db.shopProfileDao())
    val receiptRepository = ReceiptRepository(db.receiptDao())
    val productRepository = ProductRepository(db.productDao())
    val printerRepository = PrinterRepository(db.printerSettingsDao())
    val appPreferences = AppPreferences(application)
    val bluetoothPrinterManager = BluetoothPrinterManager(application)

    private val _currentScreen = MutableStateFlow(Screen.HOME)
    val currentScreen: StateFlow<Screen> = _currentScreen.asStateFlow()

    private val _isAppReady = MutableStateFlow(false)
    val isAppReady: StateFlow<Boolean> = _isAppReady.asStateFlow()

    private val _screenHistory = mutableListOf<Screen>()

    val preferencesState: StateFlow<UserPreferencesState> = appPreferences.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferencesState())

    val shopProfile: StateFlow<ShopProfile?> = shopRepository.shopProfile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val printerSettings: StateFlow<PrinterSettingsEntity> = printerRepository.printerSettings
        .flatMapLatest { flowOf(it ?: PrinterSettingsEntity()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PrinterSettingsEntity())

    private val _productSearchQuery = MutableStateFlow("")
    val productSearchQuery: StateFlow<String> = _productSearchQuery.asStateFlow()

    val productsList: StateFlow<List<ProductEntity>> = _productSearchQuery
        .flatMapLatest { q ->
            if (q.isBlank()) productRepository.allProducts else productRepository.searchProducts(q)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _historyFilter = MutableStateFlow(HistoryFilterState())
    val historyFilter: StateFlow<HistoryFilterState> = _historyFilter.asStateFlow()

    val filteredReceipts: StateFlow<List<ReceiptEntity>> = _historyFilter
        .flatMapLatest { filter ->
            val (startTs, endTs) = resolveDateRange(filter)
            val (minAmt, maxAmt) = resolveAmountRange(filter)
            receiptRepository.filterReceipts(
                query = filter.query,
                startTimestamp = startTs,
                endTimestamp = endTs,
                minAmount = minAmt,
                maxAmount = maxAmt,
                docType = filter.docType
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentReceipts: StateFlow<List<ReceiptEntity>> = receiptRepository.getRecentReceipts(5)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayReceiptsCount: StateFlow<Int> = receiptRepository.getTodayReceiptsCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val todayTotalSales: StateFlow<Double> = receiptRepository.getTodayTotalSales()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val totalReceiptsCount: StateFlow<Int> = receiptRepository.totalReceiptsCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _draft = MutableStateFlow(ReceiptDraft())
    val draft: StateFlow<ReceiptDraft> = _draft.asStateFlow()

    private val _selectedReceipt = MutableStateFlow<ReceiptEntity?>(null)
    val selectedReceipt: StateFlow<ReceiptEntity?> = _selectedReceipt.asStateFlow()

    private val _voiceUiState = MutableStateFlow<VoiceParseUiState>(VoiceParseUiState.Idle)
    val voiceUiState: StateFlow<VoiceParseUiState> = _voiceUiState.asStateFlow()

    private val _backupDialogState = MutableStateFlow<BackupDialogState>(BackupDialogState.Hidden)
    val backupDialogState: StateFlow<BackupDialogState> = _backupDialogState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    init {
        checkInitialSetup()
    }

    private fun checkInitialSetup() {
        viewModelScope.launch {
            val prefs = appPreferences.getSnapshot()
            val profile = shopRepository.getProfileDirect()
            val isProfileDone = profile != null && profile.isSetupCompleted && profile.shopName.isNotBlank()
            _currentScreen.value = when {
                isProfileDone -> Screen.HOME
                !prefs.onboardingCompleted -> Screen.ONBOARDING
                else -> Screen.SETUP
            }
            _isAppReady.value = true
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            appPreferences.setOnboardingCompleted(true)
            val profile = shopRepository.getProfileDirect()
            if (profile != null && profile.isSetupCompleted && profile.shopName.isNotBlank()) {
                _currentScreen.value = Screen.HOME
            } else {
                _currentScreen.value = Screen.SETUP
            }
        }
    }

    fun navigateTo(screen: Screen) {
        if (_currentScreen.value != screen) {
            _screenHistory.add(_currentScreen.value)
            _currentScreen.value = screen
        }
    }

    fun navigateBack(): Boolean {
        return if (_screenHistory.isNotEmpty()) {
            _currentScreen.value = _screenHistory.removeAt(_screenHistory.size - 1)
            true
        } else if (_currentScreen.value != Screen.HOME && _currentScreen.value != Screen.SETUP && _currentScreen.value != Screen.ONBOARDING) {
            _currentScreen.value = Screen.HOME
            true
        } else {
            false
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun setUiLanguage(langCode: String) {
        viewModelScope.launch {
            appPreferences.setUiLanguage(langCode)
        }
    }

    fun setReceiptLanguage(langCode: String) {
        viewModelScope.launch {
            val profile = shopRepository.getProfileDirect() ?: ShopProfile()
            val clean = if (langCode == "UR") "UR" else "EN"
            shopRepository.saveShopProfile(profile.copy(receiptLanguage = clean))
            showToast(if (clean == "UR") "Receipt language set to Urdu" else "Receipt language set to English")
        }
    }

    fun setPreferredVoiceLanguage(localeTag: String) {
        viewModelScope.launch {
            appPreferences.setPreferredVoiceLanguage(localeTag)
        }
    }

    fun acceptVoiceConsent() {
        viewModelScope.launch {
            appPreferences.setVoiceConsentAccepted(true)
        }
    }

    // History Filters
    fun updateHistoryQuery(query: String) {
        _historyFilter.value = _historyFilter.value.copy(query = query)
    }

    fun updateHistoryDateFilter(filter: DateFilter, customStart: Long? = null, customEnd: Long? = null) {
        _historyFilter.value = _historyFilter.value.copy(
            dateFilter = filter,
            customStartMillis = customStart,
            customEndMillis = customEnd
        )
    }

    fun updateHistoryAmountFilter(filter: AmountFilter, min: Double? = null, max: Double? = null) {
        _historyFilter.value = _historyFilter.value.copy(
            amountFilter = filter,
            minAmount = min,
            maxAmount = max
        )
    }

    fun updateHistoryDocTypeFilter(docType: String?) {
        _historyFilter.value = _historyFilter.value.copy(docType = docType)
    }

    fun resetHistoryFilters() {
        _historyFilter.value = HistoryFilterState()
    }

    // Products Catalog
    fun setProductSearchQuery(query: String) {
        _productSearchQuery.value = query
    }

    suspend fun findProductByBarcode(barcode: String): ProductEntity? {
        return productRepository.getProductByBarcode(barcode)
    }

    fun saveProduct(
        id: String? = null,
        name: String,
        price: Double,
        unit: String,
        barcode: String?,
        onSaved: (ProductEntity) -> Unit = {}
    ) {
        if (name.trim().isBlank()) {
            showToast("Product name is required")
            return
        }
        viewModelScope.launch {
            val cleanBarcode = barcode?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanBarcode != null) {
                val existingBarcode = productRepository.getProductByBarcode(cleanBarcode)
                if (existingBarcode != null && existingBarcode.id != id) {
                    showToast("Barcode already assigned to ${existingBarcode.name}")
                    return@launch
                }
            }

            val existing = if (id != null) productRepository.getProductById(id) else null
            val now = System.currentTimeMillis()
            val entity = ProductEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                barcode = cleanBarcode,
                name = name.trim(),
                normalizedName = ProductEntity.normalizeName(name),
                price = price.coerceAtLeast(0.0),
                unit = unit.ifBlank { "Pcs" },
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
                lastUsedAt = now
            )
            productRepository.saveProduct(entity)
            showToast("Product saved")
            onSaved(entity)
        }
    }

    fun deleteProduct(productId: String) {
        viewModelScope.launch {
            productRepository.deleteProductById(productId)
            showToast("Product removed")
        }
    }

    // Create Receipt / Invoice Draft
    fun startNewReceipt(initialDocType: String = "RECEIPT") {
        viewModelScope.launch {
            val profile = shopRepository.getProfileDirect() ?: ShopProfile()
            val docType = if (initialDocType == "INVOICE") "INVOICE" else "RECEIPT"
            val (docNumber, nextSeq) = generateNextDocumentNumber(profile, docType)
            val now = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())

            val defaultDue = if (docType == "INVOICE") {
                val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 7) }
                SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(cal.time)
            } else ""

            _draft.value = ReceiptDraft(
                id = 0,
                uuid = UUID.randomUUID().toString(),
                documentType = docType,
                receiptNumber = docNumber,
                sequenceNumber = nextSeq,
                dateTime = now,
                dueDate = defaultDue,
                invoiceStatus = if (docType == "INVOICE") "UNPAID" else "PAID",
                customerName = "",
                customerPhone = "",
                paymentMethod = "Cash",
                items = listOf(ReceiptItem(name = "", quantity = 1.0, unit = "Pcs", unitPrice = 0.0)),
                discountType = "AMOUNT",
                discountValue = 0.0,
                taxType = "PERCENT",
                taxValue = profile.defaultTaxPercent,
                notes = profile.defaultFooter.ifBlank { "Thank You! Please Visit Again." }
            )
            _selectedReceipt.value = null
            _voiceUiState.value = VoiceParseUiState.Idle
            navigateTo(Screen.CREATE_RECEIPT)
        }
    }

    fun switchDraftDocumentType(newType: String) {
        val cleanType = if (newType == "INVOICE") "INVOICE" else "RECEIPT"
        if (_draft.value.documentType == cleanType) return
        viewModelScope.launch {
            val profile = shopRepository.getProfileDirect() ?: ShopProfile()
            val (docNumber, nextSeq) = generateNextDocumentNumber(profile, cleanType)
            val defaultDue = if (cleanType == "INVOICE" && _draft.value.dueDate.isBlank()) {
                val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 7) }
                SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(cal.time)
            } else if (cleanType == "RECEIPT") "" else _draft.value.dueDate

            _draft.value = _draft.value.copy(
                documentType = cleanType,
                receiptNumber = docNumber,
                sequenceNumber = nextSeq,
                dueDate = defaultDue,
                invoiceStatus = if (cleanType == "INVOICE") "UNPAID" else "PAID"
            )
        }
    }

    private suspend fun generateNextDocumentNumber(profile: ShopProfile, docType: String): Pair<String, Long> {
        val maxSeq = receiptRepository.getMaxSequenceNumberByType(docType)
        return if (docType == "INVOICE") {
            val nextSeq = maxOf(profile.nextInvoiceSequence, maxSeq + 1)
            val prefix = profile.invoicePrefix.ifBlank { "INV-" }
            String.format(Locale.US, "%s%06d", prefix, nextSeq) to nextSeq
        } else {
            val nextSeq = maxOf(profile.nextReceiptSequence, maxSeq + 1)
            val prefix = profile.receiptPrefix.ifBlank { "RC-" }
            String.format(Locale.US, "%s%06d", prefix, nextSeq) to nextSeq
        }
    }

    fun updateDraftDueDate(dueDate: String) {
        _draft.value = _draft.value.copy(dueDate = dueDate)
    }

    fun updateDraftInvoiceStatus(status: String) {
        _draft.value = _draft.value.copy(invoiceStatus = status)
    }

    fun editDraftItem(index: Int, updated: ReceiptItem) {
        val currentItems = _draft.value.items.toMutableList()
        if (index in currentItems.indices) {
            val fixed = updated.copy(needsPrice = updated.needsPrice && updated.unitPrice <= 0.0)
            currentItems[index] = fixed
            _draft.value = _draft.value.copy(items = currentItems)
        }
    }

    fun addDraftItem(
        name: String = "",
        qty: Double = 1.0,
        unit: String = "Pcs",
        price: Double = 0.0,
        productId: String? = null,
        barcode: String? = null,
        needsPrice: Boolean = false
    ) {
        val currentItems = _draft.value.items.toMutableList()
        // If there is a single blank placeholder row, replace it when adding an actual product
        if (currentItems.size == 1 && currentItems[0].name.isBlank() && name.isNotBlank()) {
            currentItems[0] = ReceiptItem(
                productId = productId,
                barcode = barcode,
                name = name,
                quantity = qty,
                unit = unit,
                unitPrice = price,
                needsPrice = needsPrice
            )
        } else {
            currentItems.add(
                ReceiptItem(
                    productId = productId,
                    barcode = barcode,
                    name = name,
                    quantity = qty,
                    unit = unit,
                    unitPrice = price,
                    needsPrice = needsPrice
                )
            )
        }
        _draft.value = _draft.value.copy(items = currentItems)
    }

    fun addOrIncrementScannedProduct(product: ProductEntity) {
        val currentItems = _draft.value.items.toMutableList()
        val matchIdx = currentItems.indexOfFirst {
            (it.barcode != null && it.barcode == product.barcode) ||
                (it.productId != null && it.productId == product.id) ||
                PriceResolver.normalizeItemName(it.name) == product.normalizedName
        }

        if (matchIdx >= 0) {
            val existing = currentItems[matchIdx]
            currentItems[matchIdx] = existing.copy(
                quantity = existing.quantity + 1.0,
                unitPrice = if (existing.unitPrice > 0) existing.unitPrice else product.price,
                needsPrice = false
            )
            _draft.value = _draft.value.copy(items = currentItems)
        } else {
            addDraftItem(
                name = product.name,
                qty = 1.0,
                unit = product.unit,
                price = product.price,
                productId = product.id,
                barcode = product.barcode,
                needsPrice = product.price <= 0.0
            )
        }

        viewModelScope.launch {
            productRepository.touchLastUsed(product.id)
        }
    }

    fun removeDraftItem(index: Int) {
        val currentItems = _draft.value.items.toMutableList()
        if (currentItems.size > 1 && index in currentItems.indices) {
            currentItems.removeAt(index)
            _draft.value = _draft.value.copy(items = currentItems)
        } else if (currentItems.size == 1) {
            currentItems[0] = ReceiptItem(name = "", quantity = 1.0, unit = "Pcs", unitPrice = 0.0)
            _draft.value = _draft.value.copy(items = currentItems)
        }
    }

    fun updateDraftCustomer(name: String, phone: String = "") {
        _draft.value = _draft.value.copy(customerName = name, customerPhone = phone)
    }

    fun updateDraftDateTime(dateTime: String) {
        _draft.value = _draft.value.copy(dateTime = dateTime)
    }

    fun updateDraftPaymentMethod(method: String) {
        _draft.value = _draft.value.copy(paymentMethod = method)
    }

    fun updateDraftDiscount(type: String, value: Double) {
        _draft.value = _draft.value.copy(discountType = type, discountValue = value)
    }

    fun updateDraftTax(type: String, value: Double) {
        _draft.value = _draft.value.copy(taxType = type, taxValue = value)
    }

    fun updateDraftNotes(notes: String) {
        _draft.value = _draft.value.copy(notes = notes)
    }

    fun resetVoiceUiState() {
        _voiceUiState.value = VoiceParseUiState.Idle
    }

    fun parseVoiceTranscriptIntoDraft(rawTranscript: String) {
        if (!FeatureGate.isVoiceReceiptEnabled()) {
            _voiceUiState.value = VoiceParseUiState.Error("Voice receipt is currently disabled.")
            return
        }
        val safeTranscript = rawTranscript.trim().take(FeatureGate.VOICE_MAX_CHARS)
        if (safeTranscript.isBlank()) {
            _voiceUiState.value = VoiceParseUiState.Error("No speech detected. Please try speaking again.")
            return
        }

        viewModelScope.launch {
            if (!appPreferences.canMakeVoiceRequest()) {
                _voiceUiState.value = VoiceParseUiState.Error(
                    "Daily voice limit reached (${FeatureGate.VOICE_DAILY_REQUEST_CAP} requests/day). Please type or scan items."
                )
                return@launch
            }

            _voiceUiState.value = VoiceParseUiState.Parsing
            try {
                val profile = shopRepository.getProfileDirect()
                val targetLang = profile?.receiptLanguage ?: "EN"

                val parsed = VoiceReceiptParser.parseTranscript(
                    transcript = safeTranscript,
                    targetReceiptLanguage = targetLang
                )
                appPreferences.recordVoiceRequest()

                val products = productRepository.getAllProductsDirect()
                val pastReceipts = receiptRepository.getRecentReceiptsDirect(100)

                var needsPriceCount = 0
                val mappedItems = parsed.items.map { item ->
                    val resolved = PriceResolver.resolvePrice(
                        itemName = item.name,
                        explicitPrice = item.price,
                        products = products,
                        pastReceiptsNewestFirst = pastReceipts
                    )
                    val finalPrice = resolved.resolvedPrice ?: 0.0
                    val needsPrice = resolved.resolvedPrice == null
                    if (needsPrice) needsPriceCount++

                    ReceiptItem(
                        productId = resolved.matchedProduct?.id,
                        barcode = resolved.matchedProduct?.barcode,
                        name = resolved.matchedProduct?.name?.takeIf { targetLang == "EN" } ?: item.name,
                        quantity = item.qty,
                        unit = item.unit.ifBlank { resolved.matchedProduct?.unit ?: "Pcs" },
                        unitPrice = finalPrice,
                        needsPrice = needsPrice
                    )
                }

                if (mappedItems.isEmpty()) {
                    _voiceUiState.value = VoiceParseUiState.Error("Could not identify receipt items. Try saying e.g. '2 kilo chawal, 1 dozen eggs'.")
                    return@launch
                }

                // Merge into current draft WITHOUT auto-saving
                val current = _draft.value
                val existingRealItems = current.items.filter { it.name.isNotBlank() }
                val combined = existingRealItems + mappedItems

                _draft.value = current.copy(
                    items = combined,
                    customerName = parsed.customerName ?: current.customerName,
                    discountValue = parsed.discount ?: current.discountValue,
                    discountType = if (parsed.discount != null) "AMOUNT" else current.discountType
                )
                _voiceUiState.value = VoiceParseUiState.Success(
                    addedItems = mappedItems.size,
                    itemsNeedingPrice = needsPriceCount
                )
            } catch (e: TimeoutCancellationException) {
                Log.e("ReceiptViewModel", "Voice parsing timed out", e)
                _voiceUiState.value = VoiceParseUiState.Error("Voice parsing timed out. Check your connection and retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ReceiptViewModel", "Voice parsing failed", e)
                _voiceUiState.value = VoiceParseUiState.Error(
                    e.localizedMessage ?: "Unable to parse voice receipt right now. Please check internet and retry."
                )
            }
        }
    }

    fun saveAndPreviewReceipt(onSuccess: (ReceiptEntity) -> Unit) {
        val draftVal = _draft.value
        val validItems = draftVal.items.filter { it.name.trim().isNotBlank() }

        if (validItems.isEmpty()) {
            showToast("Please add at least one product name")
            return
        }

        viewModelScope.launch {
            val profile = shopRepository.getProfileDirect() ?: ShopProfile()
            val now = System.currentTimeMillis()

            val entity = ReceiptEntity(
                id = draftVal.id,
                uuid = draftVal.uuid,
                receiptNumber = draftVal.receiptNumber,
                sequenceNumber = draftVal.sequenceNumber,
                createdAt = now,
                updatedAt = now,
                formattedDateTime = draftVal.dateTime.ifBlank {
                    SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
                },
                customerName = draftVal.customerName.trim(),
                customerPhone = draftVal.customerPhone.trim(),
                paymentMethod = draftVal.paymentMethod,
                subtotal = draftVal.subtotal,
                discountType = draftVal.discountType,
                discountValue = draftVal.discountValue,
                discountCalculated = draftVal.discountCalculated,
                taxType = draftVal.taxType,
                taxValue = draftVal.taxValue,
                taxCalculated = draftVal.taxCalculated,
                totalAmount = draftVal.totalAmount,
                currency = profile.currency.ifBlank { "PKR" },
                notes = draftVal.notes,
                itemsJson = ReceiptItem.listToJsonString(validItems.map { it.copy(needsPrice = false) }),
                shopNameSnapshot = profile.shopName,
                shopPhoneSnapshot = profile.phone,
                shopAddressSnapshot = profile.address,
                shopLogoUriSnapshot = profile.logoUri,
                status = "COMPLETED",
                documentType = draftVal.documentType,
                dueDate = draftVal.dueDate,
                invoiceStatus = if (draftVal.documentType == "INVOICE") draftVal.invoiceStatus else "PAID"
            )

            val insertedId = receiptRepository.insertReceipt(entity)
            val savedEntity = entity.copy(id = insertedId)

            val updatedProfile = if (draftVal.documentType == "INVOICE") {
                profile.copy(nextInvoiceSequence = maxOf(profile.nextInvoiceSequence, draftVal.sequenceNumber + 1))
            } else {
                profile.copy(nextReceiptSequence = maxOf(profile.nextReceiptSequence, draftVal.sequenceNumber + 1))
            }
            shopRepository.saveShopProfile(updatedProfile)

            _selectedReceipt.value = savedEntity
            showToast("${savedEntity.receiptNumber} saved!")
            onSuccess(savedEntity)
        }
    }

    fun updateInvoiceStatus(receipt: ReceiptEntity, newStatus: String) {
        viewModelScope.launch {
            val updated = receipt.copy(
                invoiceStatus = newStatus,
                updatedAt = System.currentTimeMillis()
            )
            receiptRepository.updateReceipt(updated)
            if (_selectedReceipt.value?.id == receipt.id) {
                _selectedReceipt.value = updated
            }
            showToast("Invoice marked as $newStatus")
        }
    }

    fun selectReceiptForView(receipt: ReceiptEntity) {
        _selectedReceipt.value = receipt
        navigateTo(Screen.RECEIPT_DETAIL)
    }

    fun deleteReceipt(receiptId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            receiptRepository.deleteReceiptById(receiptId)
            showToast("Deleted")
            if (_selectedReceipt.value?.id == receiptId) {
                _selectedReceipt.value = null
            }
            onDeleted()
        }
    }

    fun saveShopSetup(
        shopName: String,
        logoUri: String?,
        phone: String = "",
        address: String = "",
        tagline: String = "Create. Print. Share.",
        currency: String = "PKR",
        defaultTax: Double = 0.0,
        defaultFooter: String = "Thank you for your business! Please visit again.",
        receiptPrefix: String = "RC-",
        invoicePrefix: String = "INV-",
        receiptLanguage: String = "EN",
        receiptBrandingFooter: String = "Made with Receipt Go by ZAOD",
        showReceiptBrandingFooter: Boolean = true
    ) {
        if (shopName.trim().isBlank()) {
            showToast("Shop name is required")
            return
        }

        viewModelScope.launch {
            // Persist picked content:// logo into app-private storage so URI never expires
            val finalLogoPath = when {
                logoUri.isNullOrBlank() -> null
                logoUri.startsWith("content://") -> {
                    withContext(Dispatchers.IO) {
                        LogoStorageHelper.persistLogoUri(getApplication(), Uri.parse(logoUri))
                    } ?: logoUri
                }
                else -> logoUri
            }

            val existing = shopRepository.getProfileDirect() ?: ShopProfile()
            val cleanCurrency = currency.trim().ifBlank { "PKR" }
            val updated = existing.copy(
                shopName = shopName.trim(),
                logoUri = finalLogoPath,
                phone = phone.trim(),
                address = address.trim(),
                tagline = tagline.trim().ifBlank { "Create. Print. Share." },
                currency = cleanCurrency,
                currencySymbol = if (cleanCurrency == "PKR") "₨" else "$",
                defaultTaxPercent = defaultTax,
                defaultFooter = defaultFooter.trim(),
                receiptPrefix = receiptPrefix.trim().ifBlank { "RC-" },
                invoicePrefix = invoicePrefix.trim().ifBlank { "INV-" },
                receiptLanguage = if (receiptLanguage == "UR") "UR" else "EN",
                receiptBrandingFooter = receiptBrandingFooter.trim().ifBlank { "Made with Receipt Go by ZAOD" },
                showReceiptBrandingFooter = showReceiptBrandingFooter,
                isSetupCompleted = true
            )
            shopRepository.saveShopProfile(updated)
            appPreferences.setOnboardingCompleted(true)
            showToast("Shop Profile Saved!")
            _screenHistory.clear()
            _currentScreen.value = Screen.HOME
        }
    }

    fun savePrinterSettings(
        paperSize: String,
        autoCut: Boolean,
        printCopies: Int,
        includeLogo: Boolean,
        includeBarcode: Boolean
    ) {
        viewModelScope.launch {
            val current = printerRepository.getSettingsDirect()
            val updated = current.copy(
                paperSize = paperSize,
                autoCut = autoCut,
                printCopies = printCopies,
                includeLogo = includeLogo,
                includeBarcode = includeBarcode
            )
            printerRepository.savePrinterSettings(updated)
            showToast("Printer settings saved")
        }
    }

    fun connectPrinter(printer: DiscoveredPrinter) {
        viewModelScope.launch {
            val success = bluetoothPrinterManager.connectToPrinter(printer.address, printer.name)
            if (success) {
                val current = printerRepository.getSettingsDirect()
                printerRepository.savePrinterSettings(
                    current.copy(
                        connectedPrinterName = printer.name,
                        connectedPrinterAddress = printer.address
                    )
                )
                showToast("Connected to ${printer.name}")
            } else {
                showToast("Failed to connect to ${printer.name}")
            }
        }
    }

    fun disconnectPrinter() {
        bluetoothPrinterManager.disconnect()
        viewModelScope.launch {
            val current = printerRepository.getSettingsDirect()
            printerRepository.savePrinterSettings(
                current.copy(connectedPrinterName = null, connectedPrinterAddress = null)
            )
            showToast("Printer disconnected")
        }
    }

    fun testPrint() {
        viewModelScope.launch {
            val settings = printerRepository.getSettingsDirect()
            if (bluetoothPrinterManager.connectionStatus.value != PrinterConnectionStatus.CONNECTED) {
                showToast("Please connect a Bluetooth thermal printer first")
                return@launch
            }
            val bytes = ThermalEscPosHelper.generateTestSlip(settings.paperSize)
            val success = bluetoothPrinterManager.sendBytes(bytes)
            if (success) showToast("Test receipt sent to printer!")
            else showToast("Printing failed: Please check printer connection")
        }
    }

    fun printThermalReceipt(receipt: ReceiptEntity) {
        viewModelScope.launch {
            val settings = printerRepository.getSettingsDirect()
            val profile = shopRepository.getProfileDirect()

            if (bluetoothPrinterManager.connectionStatus.value != PrinterConnectionStatus.CONNECTED) {
                showToast("No Bluetooth printer connected. Opening System Print.")
                val pdf = withContext(Dispatchers.IO) {
                    ReceiptExporter.generateReceiptPdf(getApplication(), receipt, profile, settings.paperSize)
                }
                if (pdf != null) {
                    ReceiptExporter.printViaSystemManager(getApplication(), pdf)
                }
                return@launch
            }

            val bytes = withContext(Dispatchers.Default) {
                ThermalEscPosHelper.generateReceiptBytes(
                    receipt = receipt,
                    shopProfile = profile,
                    paperSize = settings.paperSize,
                    autoCut = settings.autoCut
                )
            }
            val success = bluetoothPrinterManager.sendBytes(bytes)
            if (success) showToast("Receipt printed successfully!")
            else showToast("Print error. Please check printer.")
        }
    }

    fun exportReceiptAsPdf(context: Context, receipt: ReceiptEntity, onComplete: (File?) -> Unit) {
        viewModelScope.launch {
            val settings = printerRepository.getSettingsDirect()
            val profile = shopRepository.getProfileDirect()
            val pdfFile = withContext(Dispatchers.IO) {
                ReceiptExporter.generateReceiptPdf(context, receipt, profile, settings.paperSize)
            }
            if (pdfFile != null) {
                showToast("PDF saved: ${pdfFile.name}")
                onComplete(pdfFile)
            } else {
                showToast("Failed to export PDF")
                onComplete(null)
            }
        }
    }

    fun exportReceiptAsImage(context: Context, receipt: ReceiptEntity, onComplete: (File?) -> Unit) {
        viewModelScope.launch {
            val settings = printerRepository.getSettingsDirect()
            val profile = shopRepository.getProfileDirect()
            val imgFile = withContext(Dispatchers.IO) {
                ReceiptExporter.generateReceiptImage(context, receipt, profile, settings.paperSize)
            }
            if (imgFile != null) {
                showToast("Image saved: ${imgFile.name}")
                onComplete(imgFile)
            } else {
                showToast("Failed to export image")
                onComplete(null)
            }
        }
    }

    fun shareReceiptFile(
        context: Context,
        receipt: ReceiptEntity,
        asImage: Boolean = false,
        preferWhatsApp: Boolean = false
    ) {
        viewModelScope.launch {
            val settings = printerRepository.getSettingsDirect()
            val profile = shopRepository.getProfileDirect()
            val file = withContext(Dispatchers.IO) {
                if (asImage) {
                    ReceiptExporter.generateReceiptImage(context, receipt, profile, settings.paperSize)
                } else {
                    ReceiptExporter.generateReceiptPdf(context, receipt, profile, settings.paperSize)
                }
            }
            if (file != null) {
                val mime = if (asImage) "image/png" else "application/pdf"
                val title = "Receipt - ${receipt.receiptNumber}"
                if (preferWhatsApp) {
                    ReceiptExporter.shareReceiptToWhatsApp(context, file, mime, title)
                } else {
                    ReceiptExporter.shareReceipt(context, file, mime, title)
                }
            } else {
                showToast("Failed to prepare receipt for sharing")
            }
        }
    }

    // .zaod Backup & Restore
    fun createZaodBackup(targetUri: Uri, password: String?) {
        viewModelScope.launch {
            _backupDialogState.value = BackupDialogState.Working(
                if (!password.isNullOrEmpty()) "Encrypting & creating .zaod backup..." else "Creating .zaod backup..."
            )
            val result = ZaodBackupManager.exportToUri(
                context = getApplication(),
                targetUri = targetUri,
                password = password,
                shopRepository = shopRepository,
                receiptRepository = receiptRepository,
                productRepository = productRepository,
                printerRepository = printerRepository,
                appPreferences = appPreferences,
                appVersion = BuildConfig.VERSION_NAME
            )
            _backupDialogState.value = BackupDialogState.Hidden
            if (result.isSuccess) {
                showToast(".zaod backup created successfully!")
            } else {
                _backupDialogState.value = BackupDialogState.Error(
                    result.exceptionOrNull()?.localizedMessage ?: "Failed to create .zaod backup"
                )
            }
        }
    }

    fun inspectIncomingZaodBackup(uri: Uri) {
        viewModelScope.launch {
            _backupDialogState.value = BackupDialogState.Working("Reading .zaod backup...")
            when (val res = ZaodBackupManager.inspectBackupUri(getApplication(), uri)) {
                is BackupInspectionResult.Valid -> {
                    _backupDialogState.value = BackupDialogState.ReadyToRestore(uri, res.manifest)
                }
                is BackupInspectionResult.Invalid -> {
                    _backupDialogState.value = BackupDialogState.Error(res.errorMessage)
                }
            }
        }
    }

    fun restoreZaodBackup(uri: Uri, password: String?, mode: BackupMergeMode) {
        viewModelScope.launch {
            _backupDialogState.value = BackupDialogState.Working(
                if (password.isNullOrEmpty()) "Restoring data..." else "Decrypting & restoring data..."
            )
            when (val res = ZaodBackupManager.restoreFromUri(
                context = getApplication(),
                sourceUri = uri,
                password = password,
                mode = mode,
                shopRepository = shopRepository,
                receiptRepository = receiptRepository,
                productRepository = productRepository,
                printerRepository = printerRepository,
                appPreferences = appPreferences
            )) {
                is BackupRestoreResult.Success -> {
                    _backupDialogState.value = BackupDialogState.ResultSummary(res.summary)
                }
                is BackupRestoreResult.Failure -> {
                    _backupDialogState.value = BackupDialogState.Error(res.errorMessage)
                }
            }
        }
    }

    fun dismissBackupDialog() {
        _backupDialogState.value = BackupDialogState.Hidden
    }

    private fun resolveDateRange(filter: HistoryFilterState): Pair<Long?, Long?> {
        return when (filter.dateFilter) {
            DateFilter.ALL -> null to null
            DateFilter.TODAY -> getStartOfDay(0) to null
            DateFilter.YESTERDAY -> getStartOfDay(-1) to (getStartOfDay(0) - 1L)
            DateFilter.THIS_WEEK -> getStartOfWeek() to null
            DateFilter.THIS_MONTH -> getStartOfMonth() to null
            DateFilter.CUSTOM -> filter.customStartMillis to filter.customEndMillis
        }
    }

    private fun resolveAmountRange(filter: HistoryFilterState): Pair<Double?, Double?> {
        return when (filter.amountFilter) {
            AmountFilter.ALL -> null to null
            AmountFilter.UNDER_1000 -> null to 999.99
            AmountFilter.BETWEEN_1000_5000 -> 1000.0 to 5000.0
            AmountFilter.OVER_5000 -> 5000.01 to null
            AmountFilter.CUSTOM -> filter.minAmount to filter.maxAmount
        }
    }

    private fun getStartOfDay(dayOffset: Int): Long {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, dayOffset)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun getStartOfWeek(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun getStartOfMonth(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
