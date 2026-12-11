package com.zaod.receipt.go.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zaod.receipt.go.R
import com.zaod.receipt.go.data.local.entity.ProductEntity
import com.zaod.receipt.go.ui.components.BarcodeScannerOverlay
import com.zaod.receipt.go.ui.components.CrispCard
import com.zaod.receipt.go.ui.components.CrispTopBar
import com.zaod.receipt.go.ui.components.EmptyStateCard
import com.zaod.receipt.go.ui.components.formatMoney
import com.zaod.receipt.go.ui.theme.BgLight
import com.zaod.receipt.go.ui.theme.BorderHairline
import com.zaod.receipt.go.ui.theme.BrandTeal
import com.zaod.receipt.go.ui.theme.BrandTealSoft
import com.zaod.receipt.go.ui.theme.InkPrimary
import com.zaod.receipt.go.ui.theme.InkSecondary
import com.zaod.receipt.go.ui.theme.JetBrainsMono
import com.zaod.receipt.go.ui.theme.StatusDanger
import com.zaod.receipt.go.ui.theme.SurfaceSubtle
import com.zaod.receipt.go.ui.theme.SurfaceWhite
import kotlinx.coroutines.launch

@Composable
fun ProductsScreen(
    products: List<ProductEntity>,
    searchQuery: String,
    currency: String,
    onSearchChange: (String) -> Unit,
    onFindByBarcode: suspend (String) -> ProductEntity?,
    onSaveProduct: (id: String?, name: String, price: Double, unit: String, barcode: String?) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onBack: () -> Unit
) {
    var showScanner by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var prefillBarcode by remember { mutableStateOf<String?>(null) }
    var showProductDialog by remember { mutableStateOf(false) }
    var deletingProduct by remember { mutableStateOf<ProductEntity?>(null) }

    val scope = rememberCoroutineScope()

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
                title = stringResource(R.string.products_title),
                subtitle = "${products.size} items saved",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { showScanner = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("products_scan_to_add_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = stringResource(R.string.scan_to_add),
                            tint = BrandTeal
                        )
                    }
                    IconButton(
                        onClick = {
                            editingProduct = null
                            prefillBarcode = null
                            showProductDialog = true
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("products_add_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add Product",
                            tint = InkPrimary
                        )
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
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            placeholder = { Text(stringResource(R.string.search_products_hint)) },
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = null, tint = InkSecondary)
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear", tint = InkSecondary)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = SurfaceWhite,
                                unfocusedContainerColor = SurfaceWhite,
                                focusedBorderColor = BrandTeal,
                                unfocusedBorderColor = BorderHairline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("products_search_input")
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showScanner = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("products_scan_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = SurfaceWhite)
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = BrandTeal, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.scan_to_add), color = InkPrimary)
                            }
                            Button(
                                onClick = {
                                    editingProduct = null
                                    prefillBarcode = null
                                    showProductDialog = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("products_new_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Product")
                            }
                        }
                    }

                    if (products.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.Inventory2,
                                title = stringResource(R.string.empty_products_title),
                                subtitle = stringResource(R.string.empty_products_subtitle),
                                actionLabel = stringResource(R.string.scan_to_add),
                                onAction = { showScanner = true }
                            )
                        }
                    } else {
                        items(products, key = { it.id }) { product ->
                            CrispCard(
                                onClick = {
                                    editingProduct = product
                                    prefillBarcode = product.barcode
                                    showProductDialog = true
                                },
                                modifier = Modifier.testTag("product_card_${product.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = product.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = InkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                color = SurfaceSubtle,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = product.unit,
                                                    fontSize = 11.sp,
                                                    color = InkSecondary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            if (!product.barcode.isNullOrBlank()) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Default.QrCode2,
                                                        contentDescription = null,
                                                        tint = BrandTeal,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(3.dp))
                                                    Text(
                                                        text = product.barcode,
                                                        fontSize = 11.sp,
                                                        fontFamily = JetBrainsMono,
                                                        color = InkSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Text(
                                        text = "$currency ${formatMoney(product.price)}",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = BrandTeal
                                    )

                                    Spacer(modifier = Modifier.width(4.dp))

                                    IconButton(
                                        onClick = {
                                            editingProduct = product
                                            prefillBarcode = product.barcode
                                            showProductDialog = true
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Product", tint = InkSecondary, modifier = Modifier.size(18.dp))
                                    }

                                    IconButton(
                                        onClick = { deletingProduct = product },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Product", tint = StatusDanger, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showScanner) {
            BarcodeScannerOverlay(
                continuousMode = false,
                statusBanner = "Scan product barcode to add or edit",
                onBarcodeDetected = { code ->
                    showScanner = false
                    scope.launch {
                        val existing = onFindByBarcode(code)
                        if (existing != null) {
                            editingProduct = existing
                            prefillBarcode = existing.barcode
                        } else {
                            editingProduct = null
                            prefillBarcode = code
                        }
                        showProductDialog = true
                    }
                },
                onClose = { showScanner = false }
            )
        }
    }

    if (showProductDialog) {
        ProductEditorDialog(
            existing = editingProduct,
            initialBarcode = prefillBarcode,
            currency = currency,
            onDismiss = { showProductDialog = false },
            onSave = { name, price, unit, barcode ->
                onSaveProduct(editingProduct?.id, name, price, unit, barcode)
                showProductDialog = false
            }
        )
    }

    deletingProduct?.let { prod ->
        AlertDialog(
            onDismissRequest = { deletingProduct = null },
            containerColor = SurfaceWhite,
            title = { Text("Delete Product?") },
            text = { Text("Remove \"${prod.name}\" from your saved catalog? Past receipts remain unchanged.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteProduct(prod.id)
                        deletingProduct = null
                    }
                ) {
                    Text("Delete", color = StatusDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingProduct = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun ProductEditorDialog(
    existing: ProductEntity?,
    initialBarcode: String?,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (name: String, price: Double, unit: String, barcode: String?) -> Unit
) {
    var name by remember(existing, initialBarcode) { mutableStateOf(existing?.name ?: "") }
    var priceText by remember(existing, initialBarcode) {
        mutableStateOf(
            existing?.price?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: ""
        )
    }
    var unit by remember(existing, initialBarcode) { mutableStateOf(existing?.unit ?: "Pcs") }
    var barcode by remember(existing, initialBarcode) { mutableStateOf(initialBarcode ?: existing?.barcode ?: "") }
    var nameError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceWhite,
        title = {
            Text(
                text = if (existing != null) "Edit Product" else "New Product",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (it.isNotBlank()) nameError = false
                    },
                    label = { Text("Product Name *") },
                    isError = nameError,
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("product_dialog_name_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Price ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("product_dialog_price_input")
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Unit") },
                        placeholder = { Text("Pcs, KG, L") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("product_dialog_unit_input")
                    )
                }

                OutlinedTextField(
                    value = barcode,
                    onValueChange = { barcode = it },
                    label = { Text("Barcode (Optional)") },
                    leadingIcon = { Icon(Icons.Default.QrCode2, contentDescription = null, tint = BrandTeal) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("product_dialog_barcode_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Pcs", "KG", "G", "L", "Box", "Pack").forEach { preset ->
                        Surface(
                            color = if (unit == preset) BrandTealSoft else SurfaceSubtle,
                            shape = RoundedCornerShape(8.dp),
                            onClick = { unit = preset }
                        ) {
                            Text(
                                text = preset,
                                fontSize = 11.sp,
                                color = if (unit == preset) BrandTeal else InkSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isBlank()) {
                        nameError = true
                    } else {
                        val parsedPrice = priceText.trim().toDoubleOrNull() ?: 0.0
                        onSave(name.trim(), parsedPrice, unit.trim().ifBlank { "Pcs" }, barcode.trim().ifBlank { null })
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary),
                modifier = Modifier.testTag("product_dialog_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
