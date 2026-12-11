package com.zaod.receipt.go.ui.screens

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.zaod.receipt.go.R
import com.zaod.receipt.go.data.local.entity.ReceiptEntity
import com.zaod.receipt.go.data.local.entity.ShopProfile
import com.zaod.receipt.go.ui.components.CrispCard
import com.zaod.receipt.go.ui.components.EmptyStateCard
import com.zaod.receipt.go.ui.components.StatTile
import com.zaod.receipt.go.ui.components.WorkspaceTile
import com.zaod.receipt.go.ui.components.formatMoney
import com.zaod.receipt.go.ui.theme.BgLight
import com.zaod.receipt.go.ui.theme.BorderHairline
import com.zaod.receipt.go.ui.theme.BrandBlue
import com.zaod.receipt.go.ui.theme.BrandBlueSoft
import com.zaod.receipt.go.ui.theme.BrandTeal
import com.zaod.receipt.go.ui.theme.BrandTealSoft
import com.zaod.receipt.go.ui.theme.InkPrimary
import com.zaod.receipt.go.ui.theme.InkSecondary
import com.zaod.receipt.go.ui.theme.InkTertiary
import com.zaod.receipt.go.ui.theme.JetBrainsMono
import com.zaod.receipt.go.ui.theme.StatusDanger
import com.zaod.receipt.go.ui.theme.StatusDangerSoft
import com.zaod.receipt.go.ui.theme.StatusSuccess
import com.zaod.receipt.go.ui.theme.StatusSuccessSoft
import com.zaod.receipt.go.ui.theme.StatusWarning
import com.zaod.receipt.go.ui.theme.StatusWarningSoft
import com.zaod.receipt.go.ui.theme.SurfaceSubtle
import com.zaod.receipt.go.ui.theme.SurfaceWhite
import java.io.File

@Composable
fun HomeScreen(
    shopProfile: ShopProfile?,
    todayReceiptsCount: Int,
    todayTotalSales: Double,
    totalReceiptsCount: Int,
    recentReceipts: List<ReceiptEntity>,
    onCreateReceipt: () -> Unit,
    onCreateInvoice: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenProducts: () -> Unit,
    onOpenPrinter: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenShopProfile: () -> Unit,
    onOpenAbout: () -> Unit,
    onSelectReceipt: (ReceiptEntity) -> Unit
) {
    val currency = shopProfile?.currency?.ifBlank { "PKR" } ?: "PKR"
    val shopName = shopProfile?.shopName?.ifBlank { stringResource(R.string.app_name) }
        ?: stringResource(R.string.app_name)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgLight)
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Bar Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenShopProfile)
                            .testTag("home_shop_header")
                    ) {
                        val logoPath = shopProfile?.logoUri
                        Surface(
                            modifier = Modifier.size(44.dp),
                            shape = CircleShape,
                            color = InkPrimary,
                            border = BorderStroke(1.dp, BorderHairline)
                        ) {
                            if (!logoPath.isNullOrBlank()) {
                                val model = if (logoPath.startsWith("/")) File(logoPath) else Uri.parse(logoPath)
                                Image(
                                    painter = rememberAsyncImagePainter(model),
                                    contentDescription = "Shop Logo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_zaod_logo),
                                    contentDescription = stringResource(R.string.app_name),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                color = InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = shopName,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenShopProfile,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("home_shop_profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Storefront,
                                contentDescription = stringResource(R.string.nav_shop_profile),
                                tint = InkPrimary
                            )
                        }
                        IconButton(
                            onClick = onOpenAbout,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("home_about_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = stringResource(R.string.nav_about),
                                tint = InkSecondary
                            )
                        }
                    }
                }
            }

            // Primary Action Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onCreateReceipt,
                        modifier = Modifier
                            .weight(1.5f)
                            .height(54.dp)
                            .testTag("home_create_receipt_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = InkPrimary)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.create_receipt).removePrefix("+ "),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = onCreateInvoice,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("home_create_invoice_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, BorderHairline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = SurfaceWhite,
                            contentColor = BrandTeal
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.doc_type_invoice),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // Stats Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        label = stringResource(R.string.todays_sales),
                        value = "$currency ${formatMoney(todayTotalSales)}",
                        accentColor = BrandTeal,
                        modifier = Modifier.weight(1.3f)
                    )
                    StatTile(
                        label = stringResource(R.string.todays_receipts),
                        value = "$todayReceiptsCount",
                        accentColor = BrandBlue,
                        modifier = Modifier.weight(0.85f)
                    )
                    StatTile(
                        label = stringResource(R.string.total_all_time),
                        value = "$totalReceiptsCount",
                        accentColor = InkPrimary,
                        modifier = Modifier.weight(0.85f)
                    )
                }
            }

            // Workspace Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.quick_actions),
                        style = MaterialTheme.typography.titleSmall,
                        color = InkSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        WorkspaceTile(
                            title = stringResource(R.string.nav_history),
                            subtitle = stringResource(R.string.nav_history_sub),
                            icon = Icons.Default.History,
                            iconTint = BrandTeal,
                            iconBg = BrandTealSoft,
                            testTag = "home_history_tile",
                            onClick = onOpenHistory,
                            modifier = Modifier.weight(1f)
                        )
                        WorkspaceTile(
                            title = stringResource(R.string.nav_products),
                            subtitle = stringResource(R.string.nav_products_sub),
                            icon = Icons.Default.Inventory2,
                            iconTint = BrandBlue,
                            iconBg = BrandBlueSoft,
                            testTag = "home_products_tile",
                            onClick = onOpenProducts,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        WorkspaceTile(
                            title = stringResource(R.string.nav_printer),
                            subtitle = stringResource(R.string.nav_printer_sub),
                            icon = Icons.Default.Print,
                            iconTint = InkPrimary,
                            iconBg = SurfaceSubtle,
                            testTag = "home_printer_tile",
                            onClick = onOpenPrinter,
                            modifier = Modifier.weight(1f)
                        )
                        WorkspaceTile(
                            title = stringResource(R.string.nav_backup),
                            subtitle = stringResource(R.string.nav_backup_sub),
                            icon = Icons.Default.CloudDone,
                            iconTint = BrandTeal,
                            iconBg = BrandTealSoft,
                            testTag = "home_backup_tile",
                            onClick = onOpenBackup,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Recent Activity Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.recent_receipts),
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                    if (recentReceipts.isNotEmpty()) {
                        TextButton(
                            onClick = onOpenHistory,
                            modifier = Modifier.testTag("home_view_all_button")
                        ) {
                            Text(
                                text = stringResource(R.string.view_all),
                                color = BrandTeal
                            )
                        }
                    }
                }
            }

            if (recentReceipts.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        title = stringResource(R.string.empty_recent_title),
                        subtitle = stringResource(R.string.empty_recent_subtitle),
                        actionLabel = stringResource(R.string.create_receipt),
                        onAction = onCreateReceipt
                    )
                }
            } else {
                items(recentReceipts, key = { it.id }) { receipt ->
                    ReceiptSummaryRowCard(
                        receipt = receipt,
                        onClick = { onSelectReceipt(receipt) }
                    )
                }
            }

            // POWERED BY ZAOD Footer
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenAbout)
                        .padding(vertical = 16.dp)
                        .testTag("home_zaod_footer"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.powered_by_zaod),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp,
                        color = InkTertiary
                    )
                }
            }
        }
    }
}

@Composable
fun ReceiptSummaryRowCard(
    receipt: ReceiptEntity,
    onClick: () -> Unit
) {
    val isInvoice = receipt.documentType == "INVOICE"
    CrispCard(
        onClick = onClick,
        modifier = Modifier.testTag("receipt_card_${receipt.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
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
                    if (isInvoice) {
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
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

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
                    text = receipt.paymentMethod,
                    style = MaterialTheme.typography.labelSmall,
                    color = BrandTeal
                )
            }
        }
    }
}
