package com.zaod.receipt.go.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zaod.receipt.go.R
import com.zaod.receipt.go.data.local.entity.ReceiptEntity
import com.zaod.receipt.go.data.local.entity.ShopProfile
import com.zaod.receipt.go.ui.components.CrispTopBar
import com.zaod.receipt.go.ui.components.ReceiptPaperView
import com.zaod.receipt.go.ui.theme.BgLight
import com.zaod.receipt.go.ui.theme.BorderHairline
import com.zaod.receipt.go.ui.theme.BrandTeal
import com.zaod.receipt.go.ui.theme.BrandTealSoft
import com.zaod.receipt.go.ui.theme.InkPrimary
import com.zaod.receipt.go.ui.theme.InkSecondary
import com.zaod.receipt.go.ui.theme.StatusDanger
import com.zaod.receipt.go.ui.theme.SurfaceSubtle
import com.zaod.receipt.go.ui.theme.SurfaceWhite

@Composable
fun ReceiptDetailScreen(
    receipt: ReceiptEntity,
    shopProfile: ShopProfile?,
    defaultPaperSize: String,
    onPrint: (ReceiptEntity) -> Unit,
    onShareWhatsApp: (ReceiptEntity, Boolean) -> Unit,
    onShareSystem: (ReceiptEntity, Boolean) -> Unit,
    onExportPdf: (ReceiptEntity) -> Unit,
    onExportImage: (ReceiptEntity) -> Unit,
    onUpdateInvoiceStatus: (ReceiptEntity, String) -> Unit,
    onDelete: (Long) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var previewWidth by remember(defaultPaperSize) { mutableStateOf(defaultPaperSize) }
    var showWhatsAppChoice by remember { mutableStateOf(false) }
    var showShareChoice by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgLight)
    ) {
        CrispTopBar(
            title = receipt.receiptNumber,
            subtitle = if (receipt.documentType == "INVOICE") "Invoice Preview" else "Receipt Preview",
            onBack = onBack,
            actions = {
                Row(
                    modifier = Modifier
                        .background(SurfaceSubtle, RoundedCornerShape(10.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf("58mm", "80mm").forEach { size ->
                        val active = previewWidth == size
                        Surface(
                            onClick = { previewWidth = size },
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) SurfaceWhite else Color.Transparent,
                            modifier = Modifier.testTag("detail_size_$size")
                        ) {
                            Text(
                                text = size,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) InkPrimary else InkSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                IconButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("detail_delete_button")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = StatusDanger)
                }
            }
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .align(Alignment.TopCenter)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (receipt.documentType == "INVOICE") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.invoice_status),
                            style = MaterialTheme.typography.labelLarge,
                            color = InkSecondary
                        )
                        listOf("PAID", "UNPAID", "PARTIAL").forEach { status ->
                            val active = receipt.invoiceStatus == status
                            Surface(
                                onClick = { onUpdateInvoiceStatus(receipt, status) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) BrandTealSoft else SurfaceWhite,
                                border = BorderStroke(1.dp, if (active) BrandTeal else BorderHairline),
                                modifier = Modifier.testTag("invoice_status_$status")
                            ) {
                                Text(
                                    text = status,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) BrandTeal else InkSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                ReceiptPaperView(
                    receipt = receipt,
                    shopProfile = shopProfile,
                    paperSize = previewWidth
                )
            }
        }

        // Direct Action Bar (Zero Ads / Paywalls)
        Surface(
            color = SurfaceWhite,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                HorizontalDivider(color = BorderHairline)
                Column(
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onPrint(receipt) },
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                                .testTag("detail_print_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = InkPrimary)
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.print_receipt))
                        }

                        Button(
                            onClick = { showWhatsAppChoice = true },
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                                .testTag("detail_whatsapp_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandTeal)
                        ) {
                            Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.share_whatsapp))
                        }

                        OutlinedButton(
                            onClick = { showShareChoice = true },
                            modifier = Modifier
                                .weight(0.9f)
                                .height(48.dp)
                                .testTag("detail_share_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onExportPdf(receipt) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("detail_export_pdf_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = StatusDanger, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.export_pdf), color = InkPrimary)
                        }
                        OutlinedButton(
                            onClick = { onExportImage(receipt) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("detail_export_image_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, tint = BrandTeal, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.export_image), color = InkPrimary)
                        }
                    }
                }
            }
        }
    }

    if (showWhatsAppChoice) {
        AlertDialog(
            onDismissRequest = { showWhatsAppChoice = false },
            containerColor = SurfaceWhite,
            title = { Text("Send on WhatsApp") },
            text = { Text("Choose format to share directly via WhatsApp:") },
            confirmButton = {
                Button(
                    onClick = {
                        showWhatsAppChoice = false
                        onShareWhatsApp(receipt, true)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandTeal)
                ) { Text("Image (PNG)") }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        showWhatsAppChoice = false
                        onShareWhatsApp(receipt, false)
                    }
                ) { Text("Document (PDF)") }
            }
        )
    }

    if (showShareChoice) {
        AlertDialog(
            onDismissRequest = { showShareChoice = false },
            containerColor = SurfaceWhite,
            title = { Text("Share Receipt") },
            text = { Text("Select file format to share:") },
            confirmButton = {
                Button(
                    onClick = {
                        showShareChoice = false
                        onShareSystem(receipt, false)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary)
                ) { Text("PDF") }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        showShareChoice = false
                        onShareSystem(receipt, true)
                    }
                ) { Text("Image") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = SurfaceWhite,
            title = { Text("Delete ${receipt.receiptNumber}?") },
            text = { Text("This document will be permanently removed from your device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(receipt.id)
                    }
                ) { Text("Delete", color = StatusDanger) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
