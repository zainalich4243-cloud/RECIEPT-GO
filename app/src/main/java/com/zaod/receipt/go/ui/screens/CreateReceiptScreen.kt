package com.zaod.receipt.go.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zaod.receipt.go.R
import com.zaod.receipt.go.data.local.entity.ProductEntity
import com.zaod.receipt.go.data.model.ReceiptItem
import com.zaod.receipt.go.ui.components.BarcodeScannerOverlay
import com.zaod.receipt.go.ui.components.CrispCard
import com.zaod.receipt.go.ui.components.CrispTopBar
import com.zaod.receipt.go.ui.components.VoiceConsentDialog
import com.zaod.receipt.go.ui.components.VoiceReceiptDialog
import com.zaod.receipt.go.ui.components.formatMoney
import com.zaod.receipt.go.ui.theme.BgLight
import com.zaod.receipt.go.ui.theme.BorderHairline
import com.zaod.receipt.go.ui.theme.BrandBlue
import com.zaod.receipt.go.ui.theme.BrandBlueSoft
import com.zaod.receipt.go.ui.theme.BrandTeal
import com.zaod.receipt.go.ui.theme.BrandTealSoft
import com.zaod.receipt.go.ui.theme.InkPrimary
import com.zaod.receipt.go.ui.theme.InkSecondary
import com.zaod.receipt.go.ui.theme.JetBrainsMono
import com.zaod.receipt.go.ui.theme.StatusDanger
import com.zaod.receipt.go.ui.theme.StatusWarning
import com.zaod.receipt.go.ui.theme.StatusWarningSoft
import com.zaod.receipt.go.ui.theme.SurfaceSubtle
import com.zaod.receipt.go.ui.theme.SurfaceWhite
import com.zaod.receipt.go.util.FeatureGate
import com.zaod.receipt.go.util.UserPreferencesState
import com.zaod.receipt.go.viewmodel.ReceiptDraft
import com.zaod.receipt.go.viewmodel.VoiceParseUiState
import kotlinx.coroutines.launch

@Composable
fun CreateReceiptScreen(
    draft: ReceiptDraft,
    currency: String,
    products: List<ProductEntity>,
    preferencesState: UserPreferencesState,
    voiceUiState: VoiceParseUiState,
    onSwitchDocType: (String) -> Unit,
    onUpdateCustomer: (String, String) -> Unit,
    onUpdateDateTime: (String) -> Unit,
    onUpdateDueDate: (String) -> Unit,
    onUpdateInvoiceStatus: (String) -> Unit,
    onUpdatePaymentMethod: (String) -> Unit,
    onUpdateDiscount: (String, Double) -> Unit,
    onUpdateTax: (String, Double) -> Unit,
    onUpdateNotes: (String) -> Unit,
    onEditItem: (Int, ReceiptItem) -> Unit,
    onAddItem: (name: String, qty: Double, unit: String, price: Double, productId: String?, barcode: String?, needsPrice: Boolean) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onFindProductByBarcode: suspend (String) -> ProductEntity?,
    onAddScannedProduct: (ProductEntity) -> Unit,
    onSaveNewProduct: (name: String, price: Double, unit: String, barcode: String?, onSaved: (ProductEntity) -> Unit) -> Unit,
    onAcceptVoiceConsent: () -> Unit,
    onChangeVoiceLocale: (String) -> Unit,
    onSubmitVoiceTranscript: (String) -> Unit,
    onResetVoiceState: () -> Unit,
    onSaveAndPreview: () -> Unit,
    onBack: () -> Unit
) {
    var showScanner by remember { mutableStateOf(false) }
    var continuousScan by remember { mutableStateOf(true) }
    var scannerBanner by remember { mutableStateOf<String?>(null) }
    var unknownScannedBarcode by remember { mutableStateOf<String?>(null) }

    var showVoiceConsent by remember { mutableStateOf(false) }
    var showVoiceDialog by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val isInvoice = draft.documentType == "INVOICE"

    BackHandler {
        if (showScanner) showScanner = false else onBack()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgLight)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            CrispTopBar(
                title = if (isInvoice) stringResource(R.string.new_invoice) else stringResource(R.string.new_receipt),
                subtitle = draft.receiptNumber,
                onBack = onBack,
                actions = {
                    Row(
                        modifier = Modifier
                            .background(SurfaceSubtle, RoundedCornerShape(10.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        listOf(
                            "RECEIPT" to stringResource(R.string.doc_type_receipt),
                            "INVOICE" to stringResource(R.string.doc_type_invoice)
                        ).forEach { (type, label) ->
                            val active = draft.documentType == type
                            Surface(
                                onClick = { onSwitchDocType(type) },
                                shape = RoundedCornerShape(8.dp),
                                color = if (active) SurfaceWhite else Color.Transparent,
                                modifier = Modifier.testTag("toggle_doc_$type")
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) InkPrimary else InkSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxSize()
                        .align(Alignment.TopCenter),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Fast Scan & Voice Strip
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    scannerBanner = null
                                    showScanner = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("create_scan_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, BorderHairline),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = SurfaceWhite)
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = BrandTeal, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.scan_barcode), color = InkPrimary)
                            }

                            if (FeatureGate.isVoiceReceiptEnabled()) {
                                OutlinedButton(
                                    onClick = {
                                        onResetVoiceState()
                                        if (preferencesState.voiceConsentAccepted) {
                                            showVoiceDialog = true
                                        } else {
                                            showVoiceConsent = true
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("create_voice_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, BorderHairline),
                                    colors = ButtonDefaults.outlinedButtonColors(containerColor = SurfaceWhite)
                                ) {
                                    Icon(Icons.Default.Mic, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.voice_receipt), color = InkPrimary)
                                }
                            }
                        }
                    }

                    // Customer & Date/Invoice Meta Card
                    item {
                        CrispCard {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = draft.customerName,
                                    onValueChange = { onUpdateCustomer(it, draft.customerPhone) },
                                    label = { Text(stringResource(R.string.customer_name_optional)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = BrandTeal,
                                        unfocusedBorderColor = BorderHairline
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("create_customer_input")
                                )

                                OutlinedTextField(
                                    value = draft.dateTime,
                                    onValueChange = onUpdateDateTime,
                                    label = { Text("Date & Time") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = BrandTeal,
                                        unfocusedBorderColor = BorderHairline
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("create_datetime_input")
                                )

                                if (isInvoice) {
                                    OutlinedTextField(
                                        value = draft.dueDate,
                                        onValueChange = onUpdateDueDate,
                                        label = { Text(stringResource(R.string.due_date)) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = BrandTeal,
                                            unfocusedBorderColor = BorderHairline
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(stringResource(R.string.invoice_status), style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                                        listOf("PAID", "UNPAID", "PARTIAL").forEach { st ->
                                            FilterChip(
                                                selected = draft.invoiceStatus == st,
                                                onClick = { onUpdateInvoiceStatus(st) },
                                                label = { Text(st) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = BrandTealSoft,
                                                    selectedLabelColor = BrandTeal
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Quick Catalog Chips
                    item {
                        val quickPicks = remember(products) { products.take(10) }
                        if (quickPicks.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Quick Add from Catalog", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    quickPicks.forEach { prod ->
                                        Surface(
                                            onClick = { onAddScannedProduct(prod) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = SurfaceWhite,
                                            border = BorderStroke(1.dp, BorderHairline)
                                        ) {
                                            Text(
                                                text = "+ ${prod.name} (${formatMoney(prod.price)})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = InkPrimary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Line Items
                    itemsIndexed(draft.items) { index, item ->
                        LineItemCard(
                            index = index,
                            item = item,
                            currency = currency,
                            onChange = { updated -> onEditItem(index, updated) },
                            onRemove = { onRemoveItem(index) }
                        )
                    }

                    // Add Item Row
                    item {
                        OutlinedButton(
                            onClick = { onAddItem("", 1.0, "Pcs", 0.0, null, null, false) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("create_add_item_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, BrandTeal),
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = SurfaceWhite)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = BrandTeal)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.add_item), color = BrandTeal)
                        }
                    }

                    // Discount, Tax, Payment Method, Notes
                    item {
                        var discountText by remember(draft.discountValue) {
                            mutableStateOf(
                                if (draft.discountValue > 0) {
                                    if (draft.discountValue % 1.0 == 0.0) draft.discountValue.toLong().toString()
                                    else draft.discountValue.toString()
                                } else ""
                            )
                        }
                        var taxText by remember(draft.taxValue) {
                            mutableStateOf(
                                if (draft.taxValue > 0) {
                                    if (draft.taxValue % 1.0 == 0.0) draft.taxValue.toLong().toString()
                                    else draft.taxValue.toString()
                                } else ""
                            )
                        }

                        CrispCard {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = discountText,
                                        onValueChange = {
                                            discountText = it
                                            onUpdateDiscount(draft.discountType, it.toDoubleOrNull() ?: 0.0)
                                        },
                                        label = {
                                            Text(if (draft.discountType == "PERCENT") "Discount %" else "Discount ($currency)")
                                        },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        trailingIcon = {
                                            Surface(
                                                onClick = {
                                                    val next = if (draft.discountType == "AMOUNT") "PERCENT" else "AMOUNT"
                                                    onUpdateDiscount(next, draft.discountValue)
                                                },
                                                color = SurfaceSubtle,
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier.padding(end = 6.dp)
                                            ) {
                                                Text(
                                                    text = if (draft.discountType == "PERCENT") "%" else currency,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = InkPrimary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )

                                    OutlinedTextField(
                                        value = taxText,
                                        onValueChange = {
                                            taxText = it
                                            onUpdateTax(draft.taxType, it.toDoubleOrNull() ?: 0.0)
                                        },
                                        label = {
                                            Text(if (draft.taxType == "PERCENT") "Tax %" else "Tax ($currency)")
                                        },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        trailingIcon = {
                                            Surface(
                                                onClick = {
                                                    val next = if (draft.taxType == "PERCENT") "AMOUNT" else "PERCENT"
                                                    onUpdateTax(next, draft.taxValue)
                                                },
                                                color = SurfaceSubtle,
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier.padding(end = 6.dp)
                                            ) {
                                                Text(
                                                    text = if (draft.taxType == "PERCENT") "%" else currency,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = InkPrimary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Text(stringResource(R.string.payment_method), style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf("Cash", "JazzCash", "Easypaisa", "Bank", "Card").forEach { method ->
                                        FilterChip(
                                            selected = draft.paymentMethod == method,
                                            onClick = { onUpdatePaymentMethod(method) },
                                            label = { Text(method) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = BrandTealSoft,
                                                selectedLabelColor = BrandTeal
                                            )
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = draft.notes,
                                    onValueChange = onUpdateNotes,
                                    label = { Text("Footer Note") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // Breakdown Card
                    item {
                        CrispCard {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SummaryRow(stringResource(R.string.subtotal), "$currency ${formatMoney(draft.subtotal)}")
                                if (draft.discountCalculated > 0) {
                                    SummaryRow(stringResource(R.string.discount), "- $currency ${formatMoney(draft.discountCalculated)}", StatusDanger)
                                }
                                if (draft.taxCalculated > 0) {
                                    SummaryRow(stringResource(R.string.tax_gst), "+ $currency ${formatMoney(draft.taxCalculated)}")
                                }
                                HorizontalDivider(color = BorderHairline)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(stringResource(R.string.net_total), style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                    Text(
                                        text = "$currency ${formatMoney(draft.totalAmount)}",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = BrandTeal
                                    )
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(6.dp)) }
                }
            }

            // Bottom Save Bar
            Surface(color = SurfaceWhite, modifier = Modifier.fillMaxWidth()) {
                Column {
                    HorizontalDivider(color = BorderHairline)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("TOTAL", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                            Text(
                                text = "$currency ${formatMoney(draft.totalAmount)}",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = InkPrimary
                            )
                        }
                        Button(
                            onClick = onSaveAndPreview,
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("create_save_preview_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = InkPrimary)
                        ) {
                            Text(stringResource(R.string.save_and_preview))
                        }
                    }
                }
            }
        }

        if (showScanner) {
            BarcodeScannerOverlay(
                continuousMode = continuousScan,
                onContinuousModeChange = { continuousScan = it },
                statusBanner = scannerBanner,
                onBarcodeDetected = { code ->
                    scope.launch {
                        val match = onFindProductByBarcode(code)
                        if (match != null) {
                            onAddScannedProduct(match)
                            scannerBanner = "Added: ${match.name} ($currency ${formatMoney(match.price)})"
                            if (!continuousScan) showScanner = false
                        } else {
                            showScanner = false
                            unknownScannedBarcode = code
                        }
                    }
                },
                onClose = { showScanner = false }
            )
        }
    }

    unknownScannedBarcode?.let { code ->
        ProductEditorDialog(
            existing = null,
            initialBarcode = code,
            currency = currency,
            onDismiss = { unknownScannedBarcode = null },
            onSave = { name, price, unit, barcode ->
                unknownScannedBarcode = null
                onSaveNewProduct(name, price, unit, barcode) { saved ->
                    onAddScannedProduct(saved)
                }
            }
        )
    }

    if (showVoiceConsent) {
        VoiceConsentDialog(
            onAccept = {
                onAcceptVoiceConsent()
                showVoiceConsent = false
                showVoiceDialog = true
            },
            onDecline = { showVoiceConsent = false }
        )
    }

    if (showVoiceDialog) {
        VoiceReceiptDialog(
            selectedLocale = preferencesState.preferredVoiceLanguage,
            requestsUsedToday = preferencesState.voiceRequestsToday,
            voiceUiState = voiceUiState,
            onLocaleChange = onChangeVoiceLocale,
            onSubmitTranscript = onSubmitVoiceTranscript,
            onDismiss = { showVoiceDialog = false }
        )
    }
}

@Composable
private fun LineItemCard(
    index: Int,
    item: ReceiptItem,
    currency: String,
    onChange: (ReceiptItem) -> Unit,
    onRemove: () -> Unit
) {
    var name by remember(item.name, index) { mutableStateOf(item.name) }
    var qtyText by remember(item.quantity, index) {
        mutableStateOf(
            if (item.quantity % 1.0 == 0.0) item.quantity.toLong().toString() else item.quantity.toString()
        )
    }
    var unit by remember(item.unit, index) { mutableStateOf(item.unit) }
    var priceText by remember(item.unitPrice, index) {
        mutableStateOf(
            if (item.unitPrice > 0) {
                if (item.unitPrice % 1.0 == 0.0) item.unitPrice.toLong().toString() else item.unitPrice.toString()
            } else ""
        )
    }

    val borderColor = if (item.needsPrice && item.unitPrice <= 0.0) StatusWarning else BorderHairline

    CrispCard(borderColor = borderColor) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (item.needsPrice && item.unitPrice <= 0.0) {
                Surface(color = StatusWarningSoft, shape = RoundedCornerShape(8.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.WarningAmber, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Enter price for this item", fontSize = 11.sp, color = StatusWarning, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        onChange(item.copy(name = it))
                    },
                    label = { Text("Item #${index + 1}") },
                    placeholder = { Text("e.g., Sugar, Milk") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("item_name_$index")
                )
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("item_remove_$index")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remove Item", tint = StatusDanger)
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = {
                        qtyText = it
                        onChange(item.copy(quantity = it.toDoubleOrNull() ?: 1.0))
                    },
                    label = { Text("Qty") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(0.8f)
                        .testTag("item_qty_$index")
                )

                OutlinedTextField(
                    value = unit,
                    onValueChange = {
                        unit = it
                        onChange(item.copy(unit = it))
                    },
                    label = { Text("Unit") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(0.85f)
                        .testTag("item_unit_$index")
                )

                OutlinedTextField(
                    value = priceText,
                    onValueChange = {
                        priceText = it
                        val p = it.toDoubleOrNull() ?: 0.0
                        onChange(item.copy(unitPrice = p, needsPrice = p <= 0.0 && item.needsPrice))
                    },
                    label = { Text("Price ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .testTag("item_price_$index")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = "Line Total: $currency ${formatMoney(item.totalPrice)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                    color = InkSecondary
                )
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, color: Color = InkPrimary) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Medium), color = color)
    }
}
