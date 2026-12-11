package com.zaod.receipt.go

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zaod.receipt.go.ui.components.ZaodSplashOverlay
import com.zaod.receipt.go.ui.screens.AboutScreen
import com.zaod.receipt.go.ui.screens.BackupScreen
import com.zaod.receipt.go.ui.screens.CreateReceiptScreen
import com.zaod.receipt.go.ui.screens.FirstTimeSetupScreen
import com.zaod.receipt.go.ui.screens.HomeScreen
import com.zaod.receipt.go.ui.screens.LegalScreen
import com.zaod.receipt.go.ui.screens.OnboardingScreen
import com.zaod.receipt.go.ui.screens.PrinterScreen
import com.zaod.receipt.go.ui.screens.ProductsScreen
import com.zaod.receipt.go.ui.screens.ReceiptDetailScreen
import com.zaod.receipt.go.ui.screens.ReceiptHistoryScreen
import com.zaod.receipt.go.ui.screens.ShopProfileScreen
import com.zaod.receipt.go.ui.screens.ZaodBackupGlobalDialogs
import com.zaod.receipt.go.ui.theme.BgLight
import com.zaod.receipt.go.ui.theme.ReceiptGoTheme
import com.zaod.receipt.go.util.configureAppCheck
import com.zaod.receipt.go.viewmodel.ReceiptViewModel
import com.zaod.receipt.go.viewmodel.Screen
import kotlinx.coroutines.delay
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val viewModel: ReceiptViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must initialize App Check immediately after super.onCreate before AI/UI usage
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        handleIncomingIntent(intent)

        setContent {
            ReceiptGoTheme {
                ReceiptGoRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val uri: Uri? = intent.data
            if (uri != null) {
                viewModel.inspectIncomingZaodBackup(uri)
            }
        }
    }
}

@Composable
private fun ReceiptGoRoot(viewModel: ReceiptViewModel) {
    val context = LocalContext.current
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val isAppReady by viewModel.isAppReady.collectAsStateWithLifecycle()
    val preferencesState by viewModel.preferencesState.collectAsStateWithLifecycle()
    val shopProfile by viewModel.shopProfile.collectAsStateWithLifecycle()
    val printerSettings by viewModel.printerSettings.collectAsStateWithLifecycle()
    val todayReceiptsCount by viewModel.todayReceiptsCount.collectAsStateWithLifecycle()
    val todayTotalSales by viewModel.todayTotalSales.collectAsStateWithLifecycle()
    val totalReceiptsCount by viewModel.totalReceiptsCount.collectAsStateWithLifecycle()
    val recentReceipts by viewModel.recentReceipts.collectAsStateWithLifecycle()
    val filteredReceipts by viewModel.filteredReceipts.collectAsStateWithLifecycle()
    val historyFilter by viewModel.historyFilter.collectAsStateWithLifecycle()
    val productsList by viewModel.productsList.collectAsStateWithLifecycle()
    val productQuery by viewModel.productSearchQuery.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val selectedReceipt by viewModel.selectedReceipt.collectAsStateWithLifecycle()
    val voiceUiState by viewModel.voiceUiState.collectAsStateWithLifecycle()
    val backupDialogState by viewModel.backupDialogState.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    val connectionStatus by viewModel.bluetoothPrinterManager.connectionStatus.collectAsStateWithLifecycle()
    val connectedPrinterName by viewModel.bluetoothPrinterManager.connectedDeviceName.collectAsStateWithLifecycle()
    val printerError by viewModel.bluetoothPrinterManager.errorMessage.collectAsStateWithLifecycle()

    var minSplashDone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(650L)
        minSplashDone = true
    }

    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearToast()
        }
    }

    val uiLocale = remember(preferencesState.uiLanguage) {
        if (preferencesState.uiLanguage == "ur") Locale("ur") else Locale("en")
    }
    val localizedContext: Context = remember(context, uiLocale) {
        val config = Configuration(context.resources.configuration).apply {
            setLocale(uiLocale)
            setLayoutDirection(uiLocale)
        }
        context.createConfigurationContext(config)
    }
    val localizedConfig = remember(localizedContext) {
        localizedContext.resources.configuration
    }
    val layoutDirection = remember(preferencesState.uiLanguage) {
        if (preferencesState.uiLanguage == "ur") LayoutDirection.Rtl else LayoutDirection.Ltr
    }

    val currency = shopProfile?.currency?.ifBlank { "PKR" } ?: "PKR"

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfig,
        LocalLayoutDirection provides layoutDirection
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            color = BgLight
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                when (currentScreen) {
                    Screen.ONBOARDING -> OnboardingScreen(
                        onComplete = { viewModel.completeOnboarding() }
                    )

                    Screen.SETUP -> FirstTimeSetupScreen(
                        onCompleteSetup = { name, logo, phone, address ->
                            viewModel.saveShopSetup(
                                shopName = name,
                                logoUri = logo,
                                phone = phone,
                                address = address
                            )
                        }
                    )

                    Screen.HOME -> HomeScreen(
                        shopProfile = shopProfile,
                        todayReceiptsCount = todayReceiptsCount,
                        todayTotalSales = todayTotalSales,
                        totalReceiptsCount = totalReceiptsCount,
                        recentReceipts = recentReceipts,
                        onCreateReceipt = { viewModel.startNewReceipt("RECEIPT") },
                        onCreateInvoice = { viewModel.startNewReceipt("INVOICE") },
                        onOpenHistory = { viewModel.navigateTo(Screen.RECEIPT_HISTORY) },
                        onOpenProducts = { viewModel.navigateTo(Screen.PRODUCTS) },
                        onOpenPrinter = { viewModel.navigateTo(Screen.PRINTER) },
                        onOpenBackup = { viewModel.navigateTo(Screen.BACKUP) },
                        onOpenShopProfile = { viewModel.navigateTo(Screen.SHOP_PROFILE) },
                        onOpenAbout = { viewModel.navigateTo(Screen.ABOUT) },
                        onSelectReceipt = { viewModel.selectReceiptForView(it) }
                    )

                    Screen.CREATE_RECEIPT -> CreateReceiptScreen(
                        draft = draft,
                        currency = currency,
                        products = productsList,
                        preferencesState = preferencesState,
                        voiceUiState = voiceUiState,
                        onSwitchDocType = { viewModel.switchDraftDocumentType(it) },
                        onUpdateCustomer = { name, phone -> viewModel.updateDraftCustomer(name, phone) },
                        onUpdateDateTime = { viewModel.updateDraftDateTime(it) },
                        onUpdateDueDate = { viewModel.updateDraftDueDate(it) },
                        onUpdateInvoiceStatus = { viewModel.updateDraftInvoiceStatus(it) },
                        onUpdatePaymentMethod = { viewModel.updateDraftPaymentMethod(it) },
                        onUpdateDiscount = { type, value -> viewModel.updateDraftDiscount(type, value) },
                        onUpdateTax = { type, value -> viewModel.updateDraftTax(type, value) },
                        onUpdateNotes = { viewModel.updateDraftNotes(it) },
                        onEditItem = { idx, item -> viewModel.editDraftItem(idx, item) },
                        onAddItem = { n, q, u, p, pid, bc, np ->
                            viewModel.addDraftItem(n, q, u, p, pid, bc, np)
                        },
                        onRemoveItem = { idx -> viewModel.removeDraftItem(idx) },
                        onFindProductByBarcode = { code -> viewModel.findProductByBarcode(code) },
                        onAddScannedProduct = { prod -> viewModel.addOrIncrementScannedProduct(prod) },
                        onSaveNewProduct = { n, p, u, bc, cb ->
                            viewModel.saveProduct(null, n, p, u, bc, cb)
                        },
                        onAcceptVoiceConsent = { viewModel.acceptVoiceConsent() },
                        onChangeVoiceLocale = { viewModel.setPreferredVoiceLanguage(it) },
                        onSubmitVoiceTranscript = { viewModel.parseVoiceTranscriptIntoDraft(it) },
                        onResetVoiceState = { viewModel.resetVoiceUiState() },
                        onSaveAndPreview = {
                            viewModel.saveAndPreviewReceipt {
                                viewModel.navigateTo(Screen.RECEIPT_DETAIL)
                            }
                        },
                        onBack = { viewModel.navigateBack() }
                    )

                    Screen.PRODUCTS -> ProductsScreen(
                        products = productsList,
                        searchQuery = productQuery,
                        currency = currency,
                        onSearchChange = { viewModel.setProductSearchQuery(it) },
                        onFindByBarcode = { code -> viewModel.findProductByBarcode(code) },
                        onSaveProduct = { id, n, p, u, bc ->
                            viewModel.saveProduct(id, n, p, u, bc)
                        },
                        onDeleteProduct = { viewModel.deleteProduct(it) },
                        onBack = { viewModel.navigateBack() }
                    )

                    Screen.RECEIPT_HISTORY -> ReceiptHistoryScreen(
                        receipts = filteredReceipts,
                        filterState = historyFilter,
                        onQueryChange = { viewModel.updateHistoryQuery(it) },
                        onDateFilterChange = { f, s, e -> viewModel.updateHistoryDateFilter(f, s, e) },
                        onAmountFilterChange = { f, min, max -> viewModel.updateHistoryAmountFilter(f, min, max) },
                        onDocTypeFilterChange = { viewModel.updateHistoryDocTypeFilter(it) },
                        onResetFilters = { viewModel.resetHistoryFilters() },
                        onSelectReceipt = { viewModel.selectReceiptForView(it) },
                        onDeleteReceipt = { viewModel.deleteReceipt(it) },
                        onBack = { viewModel.navigateBack() }
                    )

                    Screen.RECEIPT_DETAIL -> {
                        val rec = selectedReceipt
                        if (rec != null) {
                            ReceiptDetailScreen(
                                receipt = rec,
                                shopProfile = shopProfile,
                                defaultPaperSize = printerSettings.paperSize,
                                onPrint = { viewModel.printThermalReceipt(it) },
                                onShareWhatsApp = { r, asImg ->
                                    viewModel.shareReceiptFile(context, r, asImage = asImg, preferWhatsApp = true)
                                },
                                onShareSystem = { r, asImg ->
                                    viewModel.shareReceiptFile(context, r, asImage = asImg, preferWhatsApp = false)
                                },
                                onExportPdf = { r -> viewModel.exportReceiptAsPdf(context, r) {} },
                                onExportImage = { r -> viewModel.exportReceiptAsImage(context, r) {} },
                                onUpdateInvoiceStatus = { r, st -> viewModel.updateInvoiceStatus(r, st) },
                                onDelete = { id ->
                                    viewModel.deleteReceipt(id) {
                                        viewModel.navigateBack()
                                    }
                                },
                                onBack = { viewModel.navigateBack() }
                            )
                        } else {
                            LaunchedEffect(Unit) { viewModel.navigateBack() }
                        }
                    }

                    Screen.SHOP_PROFILE -> ShopProfileScreen(
                        shopProfile = shopProfile,
                        uiLanguage = preferencesState.uiLanguage,
                        onUiLanguageChange = { viewModel.setUiLanguage(it) },
                        onOpenBackup = { viewModel.navigateTo(Screen.BACKUP) },
                        onOpenAbout = { viewModel.navigateTo(Screen.ABOUT) },
                        onSave = { name, logo, phone, addr, curr, tax, footer, rPref, iPref, rLang, bFooter, showBF ->
                            viewModel.saveShopSetup(
                                shopName = name,
                                logoUri = logo,
                                phone = phone,
                                address = addr,
                                currency = curr,
                                defaultTax = tax,
                                defaultFooter = footer,
                                receiptPrefix = rPref,
                                invoicePrefix = iPref,
                                receiptLanguage = rLang,
                                receiptBrandingFooter = bFooter,
                                showReceiptBrandingFooter = showBF
                            )
                        },
                        onBack = { viewModel.navigateBack() }
                    )

                    Screen.PRINTER -> PrinterScreen(
                        settings = printerSettings,
                        connectionStatus = connectionStatus,
                        connectedName = connectedPrinterName,
                        errorMessage = printerError,
                        printerManager = viewModel.bluetoothPrinterManager,
                        onConnectPrinter = { viewModel.connectPrinter(it) },
                        onDisconnectPrinter = { viewModel.disconnectPrinter() },
                        onTestPrint = { viewModel.testPrint() },
                        onSaveSettings = { size, cut, copies, logo, bc ->
                            viewModel.savePrinterSettings(size, cut, copies, logo, bc)
                        },
                        onBack = { viewModel.navigateBack() }
                    )

                    Screen.BACKUP -> BackupScreen(
                        onCreateBackup = { uri, pwd -> viewModel.createZaodBackup(uri, pwd) },
                        onInspectBackup = { uri -> viewModel.inspectIncomingZaodBackup(uri) },
                        onBack = { viewModel.navigateBack() }
                    )

                    Screen.ABOUT -> AboutScreen(
                        onOpenPrivacy = { viewModel.navigateTo(Screen.LEGAL_PRIVACY) },
                        onOpenTerms = { viewModel.navigateTo(Screen.LEGAL_TERMS) },
                        onBack = { viewModel.navigateBack() }
                    )

                    Screen.LEGAL_PRIVACY -> LegalScreen(
                        isPrivacyPolicy = true,
                        onBack = { viewModel.navigateBack() }
                    )

                    Screen.LEGAL_TERMS -> LegalScreen(
                        isPrivacyPolicy = false,
                        onBack = { viewModel.navigateBack() }
                    )
                }

                // Global .zaod restore/merge/password/summary dialogs (handles ACTION_VIEW from anywhere)
                ZaodBackupGlobalDialogs(
                    state = backupDialogState,
                    onConfirmRestore = { uri, pwd, mode ->
                        viewModel.restoreZaodBackup(uri, pwd, mode)
                    },
                    onDismiss = { viewModel.dismissBackupDialog() }
                )

                // Branded ZAOD Splash Screen
                AnimatedVisibility(
                    visible = !(isAppReady && minSplashDone),
                    exit = fadeOut()
                ) {
                    ZaodSplashOverlay()
                }
            }
        }
    }
}
