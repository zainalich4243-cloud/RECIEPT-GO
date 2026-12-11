package com.zaod.receipt.go.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zaod.receipt.go.R
import com.zaod.receipt.go.data.local.entity.ReceiptEntity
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
import com.zaod.receipt.go.ui.theme.StatusDangerSoft
import com.zaod.receipt.go.ui.theme.StatusSuccess
import com.zaod.receipt.go.ui.theme.StatusSuccessSoft
import com.zaod.receipt.go.ui.theme.StatusWarning
import com.zaod.receipt.go.ui.theme.StatusWarningSoft
import com.zaod.receipt.go.ui.theme.SurfaceWhite
import com.zaod.receipt.go.viewmodel.AmountFilter
import com.zaod.receipt.go.viewmodel.DateFilter
import com.zaod.receipt.go.viewmodel.HistoryFilterState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptHistoryScreen(
    receipts: List<ReceiptEntity>,
    filterState: HistoryFilterState,
    onQueryChange: (String) -> Unit,
    onDateFilterChange: (DateFilter, Long?, Long?) -> Unit,
    onAmountFilterChange: (AmountFilter, Double?, Double?) -> Unit,
    onDocTypeFilterChange: (String?) -> Unit,
    onResetFilters: () -> Unit,
    onSelectReceipt: (ReceiptEntity) -> Unit,
    onDeleteReceipt: (Long) -> Unit,
    onBack: () -> Unit
) {
    var showDateRangePicker by remember { mutableStateOf(false) }
    var showCustomAmountDialog by remember { mutableStateOf(false) }
    var deletingReceipt by remember { mutableStateOf<ReceiptEntity?>(null) }

    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgLight)
    ) {
        CrispTopBar(
            title = stringResource(R.string.history_title),
            subtitle = "${receipts.size} records",
            onBack = onBack,
            actions = {
                if (filterState != HistoryFilterState()) {
                    TextButton(
                        onClick = onResetFilters,
                        modifier = Modifier.testTag("history_reset_filters_button")
                    ) {
                        Text("Reset", color = BrandTeal)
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Search Bar
                item {
                    OutlinedTextField(
                        value = filterState.query,
                        onValueChange = onQueryChange,
                        placeholder = { Text(stringResource(R.string.search_history_hint)) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = InkSecondary) },
                        trailingIcon = {
                            if (filterState.query.isNotEmpty()) {
                                IconButton(onClick = { onQueryChange("") }) {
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
                            .testTag("history_search_input")
                    )
                }

                // Doc Type & Date Filters
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                null to "All Docs",
                                "RECEIPT" to "Receipts",
                                "INVOICE" to "Invoices"
                            ).forEach { (type, label) ->
                                val selected = filterState.docType == type
                                FilterChip(
                                    selected = selected,
                                    onClick = { onDocTypeFilterChange(type) },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = InkPrimary,
                                        selectedLabelColor = SurfaceWhite
                                    )
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                DateFilter.ALL to "Any Time",
                                DateFilter.TODAY to "Today",
                                DateFilter.YESTERDAY to "Yesterday",
                                DateFilter.THIS_WEEK to "This Week",
                                DateFilter.THIS_MONTH to "This Month",
                                DateFilter.CUSTOM to "Custom Date"
                            ).forEach { (df, label) ->
                                val selected = filterState.dateFilter == df
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        if (df == DateFilter.CUSTOM) {
                                            showDateRangePicker = true
                                        } else {
                                            onDateFilterChange(df, null, null)
                                        }
                                    },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BrandTealSoft,
                                        selectedLabelColor = BrandTeal
                                    )
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                AmountFilter.ALL to "Any Amount",
                                AmountFilter.UNDER_1000 to "< 1,000",
                                AmountFilter.BETWEEN_1000_5000 to "1k - 5k",
                                AmountFilter.OVER_5000 to "> 5,000",
                                AmountFilter.CUSTOM to "Custom Amount"
                            ).forEach { (af, label) ->
                                val selected = filterState.amountFilter == af
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        if (af == AmountFilter.CUSTOM) {
                                            showCustomAmountDialog = true
                                        } else {
                                            onAmountFilterChange(af, null, null)
                                        }
                                    },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BrandTealSoft,
                                        selectedLabelColor = BrandTeal
                                    )
                                )
                            }
                        }
                    }
                }

                if (receipts.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.History,
                            title = "No matching records",
                            subtitle = if (filterState == HistoryFilterState()) {
                                "Create your first receipt or invoice to see it here."
                            } else {
                                "Try clearing search or date/amount filters."
                            }
                        )
                    }
                } else {
                    items(receipts, key = { it.id }) { receipt ->
                        CrispCard(
                            onClick = { onSelectReceipt(receipt) },
                            modifier = Modifier.testTag("history_item_${receipt.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = receipt.receiptNumber,
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                            color = InkPrimary
                                        )
                                        if (receipt.documentType == "INVOICE") {
                                            val (bg, fg) = when (receipt.invoiceStatus) {
                                                "PAID" -> StatusSuccessSoft to StatusSuccess
                                                "PARTIAL" -> StatusWarningSoft to StatusWarning
                                                else -> StatusDangerSoft to StatusDanger
                                            }
                                            Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
                                                Text(
                                                    text = receipt.invoiceStatus,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = fg,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    val cust = receipt.customerName.ifBlank { stringResource(R.string.walk_in_customer) }
                                    Text(
                                        text = "$cust • ${receipt.formattedDateTime}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkSecondary
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${receipt.currency} ${formatMoney(receipt.totalAmount)}",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = InkPrimary
                                    )
                                    Text(
                                        text = "${receipt.getItems().size} items • ${receipt.paymentMethod}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrandTeal
                                    )
                                }

                                IconButton(
                                    onClick = { deletingReceipt = receipt },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete Receipt",
                                        tint = StatusDanger,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDateRangePicker) {
        val state = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDateRangePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val start = state.selectedStartDateMillis
                        val end = state.selectedEndDateMillis?.let { it + 86_399_999L }
                        if (start != null) {
                            onDateFilterChange(DateFilter.CUSTOM, start, end)
                        }
                        showDateRangePicker = false
                    }
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangePicker = false }) { Text("Cancel") }
            }
        ) {
            DateRangePicker(state = state, modifier = Modifier.height(420.dp))
        }
    }

    if (showCustomAmountDialog) {
        var minText by remember { mutableStateOf(filterState.minAmount?.toLong()?.toString() ?: "") }
        var maxText by remember { mutableStateOf(filterState.maxAmount?.toLong()?.toString() ?: "") }
        AlertDialog(
            onDismissRequest = { showCustomAmountDialog = false },
            containerColor = SurfaceWhite,
            title = { Text("Custom Amount Range") },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minText,
                        onValueChange = { minText = it },
                        label = { Text("Min") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxText,
                        onValueChange = { maxText = it },
                        label = { Text("Max") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAmountFilterChange(
                            AmountFilter.CUSTOM,
                            minText.toDoubleOrNull(),
                            maxText.toDoubleOrNull()
                        )
                        showCustomAmountDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary)
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomAmountDialog = false }) { Text("Cancel") }
            }
        )
    }

    deletingReceipt?.let { rec ->
        AlertDialog(
            onDismissRequest = { deletingReceipt = null },
            containerColor = SurfaceWhite,
            title = { Text("Delete ${rec.receiptNumber}?") },
            text = { Text("This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteReceipt(rec.id)
                        deletingReceipt = null
                    }
                ) { Text("Delete", color = StatusDanger) }
            },
            dismissButton = {
                TextButton(onClick = { deletingReceipt = null }) { Text("Cancel") }
            }
        )
    }
}
