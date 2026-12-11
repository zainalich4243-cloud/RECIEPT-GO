package com.zaod.receipt.go.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.zaod.receipt.go.data.local.entity.ReceiptEntity
import com.zaod.receipt.go.data.local.entity.ShopProfile
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset

object ThermalEscPosHelper {

    private val CHARSET: Charset = Charset.forName("CP437")

    private val ESC: Byte = 0x1B
    private val GS: Byte = 0x1D

    val CMD_INIT = byteArrayOf(ESC, 0x40)
    val CMD_ALIGN_LEFT = byteArrayOf(ESC, 0x61, 0x00)
    val CMD_ALIGN_CENTER = byteArrayOf(ESC, 0x61, 0x01)
    val CMD_BOLD_ON = byteArrayOf(ESC, 0x45, 0x01)
    val CMD_BOLD_OFF = byteArrayOf(ESC, 0x45, 0x00)
    val CMD_DOUBLE_SIZE = byteArrayOf(GS, 0x21, 0x11)
    val CMD_DOUBLE_HEIGHT = byteArrayOf(GS, 0x21, 0x01)
    val CMD_NORMAL_SIZE = byteArrayOf(GS, 0x21, 0x00)
    val CMD_FEED_CUT = byteArrayOf(0x0A, 0x0A, 0x0A, 0x0A, GS, 0x56, 0x42, 0x00)

    fun generateTestSlip(paperSize: String = "58mm"): ByteArray {
        val maxCols = if (paperSize == "80mm") 48 else 32
        val stream = ByteArrayOutputStream()

        stream.write(CMD_INIT)
        stream.write(CMD_ALIGN_CENTER)
        stream.write(CMD_BOLD_ON)
        stream.write(CMD_DOUBLE_SIZE)
        stream.write("RECEIPT GO\n".toByteArray(CHARSET))
        stream.write(CMD_NORMAL_SIZE)
        stream.write(CMD_BOLD_OFF)
        stream.write("POWERED BY ZAOD\n".toByteArray(CHARSET))
        stream.write("${"-".repeat(maxCols)}\n".toByteArray(CHARSET))

        stream.write(CMD_ALIGN_LEFT)
        stream.write(formatTwoColumns("Status:", "Connected OK", maxCols).toByteArray(CHARSET))
        stream.write(formatTwoColumns("Paper Width:", paperSize, maxCols).toByteArray(CHARSET))
        stream.write(formatTwoColumns("Columns:", "$maxCols chars", maxCols).toByteArray(CHARSET))
        stream.write(formatTwoColumns("Mode:", "ESC/POS + Bitmap", maxCols).toByteArray(CHARSET))

        stream.write(CMD_ALIGN_CENTER)
        stream.write("${"-".repeat(maxCols)}\n".toByteArray(CHARSET))
        stream.write(CMD_BOLD_ON)
        stream.write("Test Print Successful!\n".toByteArray(CHARSET))
        stream.write(CMD_BOLD_OFF)
        stream.write("Ready to print receipts\n".toByteArray(CHARSET))
        stream.write(CMD_FEED_CUT)

        return stream.toByteArray()
    }

    fun generateReceiptBytes(
        receipt: ReceiptEntity,
        shopProfile: ShopProfile?,
        paperSize: String = "58mm",
        autoCut: Boolean = true
    ): ByteArray {
        val needsBitmapForUrdu = shopProfile?.receiptLanguage == "UR" || containsArabicOrUrdu(receipt)
        if (needsBitmapForUrdu) {
            return generateUrduBitmapEscPos(receipt, shopProfile, paperSize, autoCut)
        }
        return generateEnglishTextEscPos(receipt, shopProfile, paperSize, autoCut)
    }

    private fun containsArabicOrUrdu(receipt: ReceiptEntity): Boolean {
        val sample = buildString {
            append(receipt.shopNameSnapshot)
            append(receipt.customerName)
            append(receipt.notes)
            receipt.getItems().forEach { append(it.name) }
        }
        return sample.any { ch -> ch in '\u0600'..'\u06FF' || ch in '\uFB50'..'\uFDFF' || ch in '\uFE70'..'\uFEFF' }
    }

    private fun generateEnglishTextEscPos(
        receipt: ReceiptEntity,
        shopProfile: ShopProfile?,
        paperSize: String,
        autoCut: Boolean
    ): ByteArray {
        val maxCols = if (paperSize == "80mm") 48 else 32
        val stream = ByteArrayOutputStream()
        val items = receipt.getItems()
        val currency = receipt.currency

        stream.write(CMD_INIT)
        stream.write(CMD_ALIGN_CENTER)

        if (receipt.documentType == "INVOICE") {
            stream.write(CMD_BOLD_ON)
            stream.write("INVOICE [${receipt.invoiceStatus}]\n".toByteArray(CHARSET))
            stream.write(CMD_BOLD_OFF)
        }

        stream.write(CMD_BOLD_ON)
        stream.write(CMD_DOUBLE_HEIGHT)
        val shopName = receipt.shopNameSnapshot.ifBlank { shopProfile?.shopName ?: "Receipt Go Shop" }
        stream.write("$shopName\n".toByteArray(CHARSET))
        stream.write(CMD_NORMAL_SIZE)
        stream.write(CMD_BOLD_OFF)

        val phone = receipt.shopPhoneSnapshot.ifBlank { shopProfile?.phone ?: "" }
        if (phone.isNotBlank()) stream.write("Phone: $phone\n".toByteArray(CHARSET))

        val address = receipt.shopAddressSnapshot.ifBlank { shopProfile?.address ?: "" }
        if (address.isNotBlank()) stream.write("$address\n".toByteArray(CHARSET))

        stream.write("${"=".repeat(maxCols)}\n".toByteArray(CHARSET))

        stream.write(CMD_ALIGN_LEFT)
        val docLabel = if (receipt.documentType == "INVOICE") "Invoice No:" else "Receipt No:"
        stream.write(formatTwoColumns(docLabel, receipt.receiptNumber, maxCols).toByteArray(CHARSET))
        stream.write(formatTwoColumns("Date:", receipt.formattedDateTime, maxCols).toByteArray(CHARSET))
        if (receipt.documentType == "INVOICE" && receipt.dueDate.isNotBlank()) {
            stream.write(formatTwoColumns("Due Date:", receipt.dueDate, maxCols).toByteArray(CHARSET))
        }
        if (receipt.customerName.isNotBlank()) {
            stream.write(formatTwoColumns("Customer:", receipt.customerName, maxCols).toByteArray(CHARSET))
        }
        stream.write(formatTwoColumns("Payment:", receipt.paymentMethod, maxCols).toByteArray(CHARSET))

        stream.write("${"-".repeat(maxCols)}\n".toByteArray(CHARSET))

        stream.write(CMD_BOLD_ON)
        val header = if (maxCols >= 48) {
            formatFourColumns("Item", "Qty", "Price", "Total", maxCols)
        } else {
            formatThreeColumns("Item", "Qty", "Total", maxCols)
        }
        stream.write("$header\n".toByteArray(CHARSET))
        stream.write(CMD_BOLD_OFF)
        stream.write("${"-".repeat(maxCols)}\n".toByteArray(CHARSET))

        for (item in items) {
            val qtyStr = if (item.quantity % 1.0 == 0.0) "${item.quantity.toInt()} ${item.unit}" else "${item.quantity} ${item.unit}"
            val priceStr = formatAmount(item.unitPrice)
            val totalStr = formatAmount(item.totalPrice)
            val line = if (maxCols >= 48) {
                formatFourColumns(item.name, qtyStr, priceStr, totalStr, maxCols)
            } else {
                formatThreeColumns(item.name, qtyStr, totalStr, maxCols)
            }
            stream.write("$line\n".toByteArray(CHARSET))
        }

        stream.write("${"-".repeat(maxCols)}\n".toByteArray(CHARSET))
        stream.write(CMD_ALIGN_LEFT)
        stream.write(formatTwoColumns("Subtotal:", "$currency ${formatAmount(receipt.subtotal)}", maxCols).toByteArray(CHARSET))

        if (receipt.discountCalculated > 0) {
            val discLabel = if (receipt.discountType == "PERCENT") "Discount (${receipt.discountValue.toInt()}%):" else "Discount:"
            stream.write(formatTwoColumns(discLabel, "- $currency ${formatAmount(receipt.discountCalculated)}", maxCols).toByteArray(CHARSET))
        }
        if (receipt.taxCalculated > 0) {
            val taxLabel = if (receipt.taxType == "PERCENT") "Tax/GST (${receipt.taxValue.toInt()}%):" else "Tax:"
            stream.write(formatTwoColumns(taxLabel, "+ $currency ${formatAmount(receipt.taxCalculated)}", maxCols).toByteArray(CHARSET))
        }

        stream.write("${"=".repeat(maxCols)}\n".toByteArray(CHARSET))
        stream.write(CMD_BOLD_ON)
        stream.write(CMD_DOUBLE_HEIGHT)
        stream.write(formatTwoColumns("TOTAL:", "$currency ${formatAmount(receipt.totalAmount)}", maxCols).toByteArray(CHARSET))
        stream.write(CMD_NORMAL_SIZE)
        stream.write(CMD_BOLD_OFF)
        stream.write("${"=".repeat(maxCols)}\n".toByteArray(CHARSET))

        stream.write(CMD_ALIGN_CENTER)
        val note = receipt.notes.ifBlank { "Thank You! Please Visit Again." }
        stream.write("$note\n".toByteArray(CHARSET))

        val showBrandFooter = shopProfile?.showReceiptBrandingFooter ?: true
        val brandFooter = shopProfile?.receiptBrandingFooter?.ifBlank { "Made with Receipt Go by ZAOD" }
            ?: "Made with Receipt Go by ZAOD"
        if (showBrandFooter) {
            stream.write("$brandFooter\n".toByteArray(CHARSET))
        }

        if (autoCut) {
            stream.write(CMD_FEED_CUT)
        } else {
            stream.write("\n\n\n\n".toByteArray(CHARSET))
        }
        return stream.toByteArray()
    }

    /**
     * Renders Urdu/RTL receipts into a crisp monochrome Bitmap using Android StaticLayout
     * so Arabic/Urdu ligatures shape properly, then encodes as ESC/POS GS v 0 raster slices.
     */
    private fun generateUrduBitmapEscPos(
        receipt: ReceiptEntity,
        shopProfile: ShopProfile?,
        paperSize: String,
        autoCut: Boolean
    ): ByteArray {
        val widthPx = if (paperSize == "80mm") 576 else 384
        val bitmap = renderUrduReceiptBitmap(receipt, shopProfile, widthPx)

        val stream = ByteArrayOutputStream()
        stream.write(CMD_INIT)
        stream.write(CMD_ALIGN_CENTER)
        writeBitmapAsEscPosRaster(bitmap, stream)
        bitmap.recycle()

        if (autoCut) {
            stream.write(CMD_FEED_CUT)
        } else {
            stream.write("\n\n\n\n".toByteArray(CHARSET))
        }
        return stream.toByteArray()
    }

    private fun renderUrduReceiptBitmap(
        receipt: ReceiptEntity,
        shopProfile: ShopProfile?,
        widthPx: Int
    ): Bitmap {
        val items = receipt.getItems()
        val currency = receipt.currency
        val shopName = receipt.shopNameSnapshot.ifBlank { shopProfile?.shopName ?: "Receipt Go" }
        val phone = receipt.shopPhoneSnapshot.ifBlank { shopProfile?.phone ?: "" }
        val address = receipt.shopAddressSnapshot.ifBlank { shopProfile?.address ?: "" }

        val sb = StringBuilder()
        if (receipt.documentType == "INVOICE") {
            sb.append("انوائس (${receipt.invoiceStatus})\n")
        }
        sb.append("$shopName\n")
        if (phone.isNotBlank()) sb.append("فون: $phone\n")
        if (address.isNotBlank()) sb.append("$address\n")
        sb.append("------------------------------\n")
        sb.append("نمبر: ${receipt.receiptNumber}\n")
        sb.append("تاریخ: ${receipt.formattedDateTime}\n")
        if (receipt.documentType == "INVOICE" && receipt.dueDate.isNotBlank()) {
            sb.append("آخری تاریخ: ${receipt.dueDate}\n")
        }
        if (receipt.customerName.isNotBlank()) sb.append("گاہک: ${receipt.customerName}\n")
        sb.append("ادائیگی: ${receipt.paymentMethod}\n")
        sb.append("------------------------------\n")

        for (item in items) {
            val qtyStr = if (item.quantity % 1.0 == 0.0) "${item.quantity.toInt()} ${item.unit}" else "${item.quantity} ${item.unit}"
            sb.append("${item.name}  ×  $qtyStr  =  $currency ${formatAmount(item.totalPrice)}\n")
        }

        sb.append("------------------------------\n")
        sb.append("ذیلی کل: $currency ${formatAmount(receipt.subtotal)}\n")
        if (receipt.discountCalculated > 0) {
            sb.append("رعایت: - $currency ${formatAmount(receipt.discountCalculated)}\n")
        }
        if (receipt.taxCalculated > 0) {
            sb.append("ٹیکس: + $currency ${formatAmount(receipt.taxCalculated)}\n")
        }
        sb.append("==============================\n")
        sb.append("کل رقم: $currency ${formatAmount(receipt.totalAmount)}\n")
        sb.append("==============================\n")

        val note = receipt.notes.ifBlank { "شکریہ! دوبارہ تشریف لائیں۔" }
        sb.append("$note\n")
        val showBrandFooter = shopProfile?.showReceiptBrandingFooter ?: true
        val brandFooter = shopProfile?.receiptBrandingFooter?.ifBlank { "Made with Receipt Go by ZAOD" }
            ?: "Made with Receipt Go by ZAOD"
        if (showBrandFooter) {
            sb.append("$brandFooter\n")
        }

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (widthPx >= 576) 26f else 21f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val padding = 12
        val textWidth = widthPx - padding * 2
        val staticLayout = StaticLayout.Builder.obtain(sb.toString(), 0, sb.length, textPaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(6f, 1.05f)
            .setIncludePad(true)
            .build()

        val bitmapHeight = (staticLayout.height + padding * 2).coerceAtLeast(64)
        val bitmap = Bitmap.createBitmap(widthPx, bitmapHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        canvas.save()
        canvas.translate(padding.toFloat(), padding.toFloat())
        staticLayout.draw(canvas)
        canvas.restore()
        return bitmap
    }

    private fun writeBitmapAsEscPosRaster(bitmap: Bitmap, stream: ByteArrayOutputStream) {
        val width = bitmap.width
        val height = bitmap.height
        val bytesPerRow = (width + 7) / 8
        val sliceHeight = 160

        var startY = 0
        while (startY < height) {
            val currentSlice = minOf(sliceHeight, height - startY)
            // GS v 0 m xL xH yL yH
            stream.write(
                byteArrayOf(
                    GS, 0x76, 0x30, 0x00,
                    (bytesPerRow and 0xFF).toByte(),
                    ((bytesPerRow shr 8) and 0xFF).toByte(),
                    (currentSlice and 0xFF).toByte(),
                    ((currentSlice shr 8) and 0xFF).toByte()
                )
            )

            for (y in startY until (startY + currentSlice)) {
                for (byteIdx in 0 until bytesPerRow) {
                    var b = 0
                    for (bit in 0 until 8) {
                        val x = byteIdx * 8 + bit
                        if (x < width) {
                            val pixel = bitmap.getPixel(x, y)
                            val r = Color.red(pixel)
                            val g = Color.green(pixel)
                            val bl = Color.blue(pixel)
                            val luminance = (r * 299 + g * 587 + bl * 114) / 1000
                            if (luminance < 160) {
                                b = b or (1 shl (7 - bit))
                            }
                        }
                    }
                    stream.write(b)
                }
            }
            startY += currentSlice
        }
    }

    private fun formatAmount(amount: Double): String {
        return if (amount % 1.0 == 0.0) String.format("%,d", amount.toLong()) else String.format("%,.2f", amount)
    }

    private fun formatTwoColumns(left: String, right: String, totalWidth: Int): String {
        val spaces = totalWidth - left.length - right.length
        return if (spaces >= 0) {
            left + " ".repeat(spaces) + right + "\n"
        } else {
            val maxLeft = totalWidth - right.length - 1
            if (maxLeft > 0) left.take(maxLeft) + " " + right + "\n" else "$left\n$right\n"
        }
    }

    private fun formatThreeColumns(col1: String, col2: String, col3: String, totalWidth: Int): String {
        val c2Width = 8
        val c3Width = 10
        val c1Width = totalWidth - c2Width - c3Width
        val safeC1 = if (col1.length > c1Width) col1.take(c1Width - 1) + " " else col1.padEnd(c1Width)
        return safeC1 + col2.padStart(c2Width) + col3.padStart(c3Width)
    }

    private fun formatFourColumns(col1: String, col2: String, col3: String, col4: String, totalWidth: Int): String {
        val c2Width = 8
        val c3Width = 10
        val c4Width = 11
        val c1Width = totalWidth - c2Width - c3Width - c4Width
        val safeC1 = if (col1.length > c1Width) col1.take(c1Width - 1) + " " else col1.padEnd(c1Width)
        return safeC1 + col2.padStart(c2Width) + col3.padStart(c3Width) + col4.padStart(c4Width)
    }
}
