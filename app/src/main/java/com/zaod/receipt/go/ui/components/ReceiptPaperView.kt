package com.zaod.receipt.go.ui.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.zaod.receipt.go.data.local.entity.ReceiptEntity
import com.zaod.receipt.go.data.local.entity.ShopProfile
import com.zaod.receipt.go.ui.theme.BorderHairline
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
import com.zaod.receipt.go.ui.theme.SurfaceWhite
import java.io.File

@Composable
fun ReceiptPaperView(
    receipt: ReceiptEntity,
    shopProfile: ShopProfile?,
    paperSize: String = "80mm",
    modifier: Modifier = Modifier
) {
    val isUrdu = shopProfile?.receiptLanguage == "UR"
    val maxWidth = if (paperSize == "58mm") 320.dp else 440.dp
    val shopName = receipt.shopNameSnapshot.ifBlank { shopProfile?.shopName ?: "Receipt Go Store" }
    val phone = receipt.shopPhoneSnapshot.ifBlank { shopProfile?.phone ?: "" }
    val address = receipt.shopAddressSnapshot.ifBlank { shopProfile?.address ?: "" }
    val logoPath = receipt.shopLogoUriSnapshot ?: shopProfile?.logoUri
    val currency = receipt.currency.ifBlank { "PKR" }
    val items = receipt.getItems()

    val showBrandFooter = shopProfile?.showReceiptBrandingFooter ?: true
    val brandFooterText = shopProfile?.receiptBrandingFooter?.ifBlank { "Made with Receipt Go by ZAOD" }
        ?: "Made with Receipt Go by ZAOD"

    Surface(
        modifier = modifier
            .widthIn(max = maxWidth)
            .fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = SurfaceWhite,
        border = BorderStroke(1.dp, BorderHairline),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (receipt.documentType == "INVOICE") {
                val (badgeBg, badgeFg) = when (receipt.invoiceStatus) {
                    "PAID" -> StatusSuccessSoft to StatusSuccess
                    "PARTIAL" -> StatusWarningSoft to StatusWarning
                    else -> StatusDangerSoft to StatusDanger
                }
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.padding(bottom = 10.dp)
                ) {
                    Text(
                        text = if (isUrdu) "انوائس • ${receipt.invoiceStatus}" else "INVOICE • ${receipt.invoiceStatus}",
                        color = badgeFg,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            if (!logoPath.isNullOrBlank()) {
                val model = if (logoPath.startsWith("/")) File(logoPath) else Uri.parse(logoPath)
                Image(
                    painter = rememberAsyncImagePainter(model = model),
                    contentDescription = "Shop Logo",
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            Text(
                text = shopName,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = InkPrimary,
                textAlign = TextAlign.Center
            )
            if (phone.isNotBlank()) {
                Text(
                    text = if (isUrdu) "فون: $phone" else "Tel: $phone",
                    fontSize = 12.sp,
                    color = InkSecondary
                )
            }
            if (address.isNotBlank()) {
                Text(
                    text = address,
                    fontSize = 12.sp,
                    color = InkSecondary,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = BorderHairline)
            Spacer(modifier = Modifier.height(12.dp))

            MetaRow(
                label = if (isUrdu) (if (receipt.documentType == "INVOICE") "انوائس نمبر:" else "رسید نمبر:")
                else (if (receipt.documentType == "INVOICE") "Invoice No:" else "Receipt No:"),
                value = receipt.receiptNumber,
                bold = true
            )
            MetaRow(
                label = if (isUrdu) "تاریخ:" else "Date:",
                value = receipt.formattedDateTime
            )
            if (receipt.documentType == "INVOICE" && receipt.dueDate.isNotBlank()) {
                MetaRow(
                    label = if (isUrdu) "آخری تاریخ:" else "Due Date:",
                    value = receipt.dueDate
                )
            }
            if (receipt.customerName.isNotBlank()) {
                MetaRow(
                    label = if (isUrdu) "گاہک:" else "Customer:",
                    value = receipt.customerName
                )
            }
            MetaRow(
                label = if (isUrdu) "ادائیگی:" else "Payment:",
                value = receipt.paymentMethod,
                valueColor = BrandTeal,
                bold = true
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = BorderHairline)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isUrdu) "آئٹم" else "ITEM",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkSecondary,
                    modifier = Modifier.weight(1.6f)
                )
                Text(
                    text = if (isUrdu) "تعداد" else "QTY",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.9f)
                )
                Text(
                    text = if (isUrdu) "کل" else "TOTAL",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkSecondary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1.1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = BorderHairline)
            Spacer(modifier = Modifier.height(8.dp))

            items.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.name,
                        fontSize = 13.sp,
                        color = InkPrimary,
                        modifier = Modifier.weight(1.6f)
                    )
                    val qtyText = if (item.quantity % 1.0 == 0.0) {
                        "${item.quantity.toInt()} ${item.unit}"
                    } else {
                        "${item.quantity} ${item.unit}"
                    }
                    Text(
                        text = qtyText,
                        fontSize = 12.sp,
                        color = InkSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(0.9f)
                    )
                    Text(
                        text = formatMoney(item.totalPrice),
                        fontSize = 13.sp,
                        fontFamily = JetBrainsMono,
                        color = InkPrimary,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1.1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = BorderHairline)
            Spacer(modifier = Modifier.height(10.dp))

            MetaRow(
                label = if (isUrdu) "ذیلی کل:" else "Subtotal:",
                value = "$currency ${formatMoney(receipt.subtotal)}"
            )
            if (receipt.discountCalculated > 0) {
                val discLabel = if (isUrdu) "رعایت:" else if (receipt.discountType == "PERCENT") {
                    "Discount (${receipt.discountValue.toInt()}%):"
                } else {
                    "Discount:"
                }
                MetaRow(
                    label = discLabel,
                    value = "- $currency ${formatMoney(receipt.discountCalculated)}",
                    valueColor = StatusDanger
                )
            }
            if (receipt.taxCalculated > 0) {
                val taxLabel = if (isUrdu) "ٹیکس:" else if (receipt.taxType == "PERCENT") {
                    "Tax (${receipt.taxValue.toInt()}%):"
                } else {
                    "Tax:"
                }
                MetaRow(
                    label = taxLabel,
                    value = "+ $currency ${formatMoney(receipt.taxCalculated)}"
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = InkPrimary, thickness = 1.5.dp)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isUrdu) "کل رقم" else "TOTAL",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = InkPrimary
                )
                Text(
                    text = "$currency ${formatMoney(receipt.totalAmount)}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = JetBrainsMono,
                    color = InkPrimary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = receipt.notes.ifBlank {
                    if (isUrdu) "شکریہ! دوبارہ تشریف لائیں۔" else "Thank You! Please Visit Again."
                },
                fontSize = 12.sp,
                color = InkSecondary,
                textAlign = TextAlign.Center
            )

            if (showBrandFooter) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(BrandTealSoft.copy(alpha = 0.45f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = brandFooterText,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = InkTertiary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun MetaRow(
    label: String,
    value: String,
    bold: Boolean = false,
    valueColor: Color = InkPrimary
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.5.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = InkSecondary
        )
        Text(
            text = value,
            fontSize = 12.5.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = valueColor
        )
    }
}
