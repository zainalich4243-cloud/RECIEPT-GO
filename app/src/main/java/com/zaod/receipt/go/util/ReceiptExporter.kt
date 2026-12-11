package com.zaod.receipt.go.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.widget.Toast
import androidx.core.content.FileProvider
import com.zaod.receipt.go.data.local.entity.ReceiptEntity
import com.zaod.receipt.go.data.local.entity.ShopProfile
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object ReceiptExporter {

    private const val FILE_PROVIDER_AUTHORITY = "com.zaod.receipt.go.fileprovider"

    fun generateReceiptPdf(
        context: Context,
        receipt: ReceiptEntity,
        shopProfile: ShopProfile?,
        paperWidthType: String = "80mm"
    ): File? {
        return try {
            val pageWidth = when (paperWidthType) {
                "58mm" -> 280
                "80mm" -> 380
                else -> 595
            }
            val items = receipt.getItems()
            val extraInvoiceHeight = if (receipt.documentType == "INVOICE") 42 else 0
            val baseHeight = 470 + extraInvoiceHeight
            val itemHeight = items.size * 30
            val pageHeight = baseHeight + itemHeight

            val pdfDocument = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
            val page = pdfDocument.startPage(pageInfo)

            drawReceiptOnCanvas(page.canvas, pageWidth.toFloat(), receipt, shopProfile)

            pdfDocument.finishPage(page)

            val receiptsDir = File(context.cacheDir, "receipts")
            if (!receiptsDir.exists()) receiptsDir.mkdirs()

            val pdfFile = File(receiptsDir, "${receipt.receiptNumber}.pdf")
            FileOutputStream(pdfFile).use { outputStream ->
                pdfDocument.writeTo(outputStream)
                outputStream.flush()
            }
            pdfDocument.close()
            pdfFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun generateReceiptImage(
        context: Context,
        receipt: ReceiptEntity,
        shopProfile: ShopProfile?,
        paperWidthType: String = "80mm"
    ): File? {
        return try {
            val scale = 2f
            val baseWidth = if (paperWidthType == "58mm") 320 else 440
            val items = receipt.getItems()
            val extraInvoiceHeight = if (receipt.documentType == "INVOICE") 44 else 0
            val pageWidth = baseWidth * scale.toInt()
            val pageHeight = (510 + extraInvoiceHeight + items.size * 34) * scale.toInt()

            val bitmap = Bitmap.createBitmap(pageWidth, pageHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            canvas.save()
            canvas.scale(scale, scale)
            drawReceiptOnCanvas(canvas, baseWidth.toFloat(), receipt, shopProfile)
            canvas.restore()

            val receiptsDir = File(context.cacheDir, "receipts")
            if (!receiptsDir.exists()) receiptsDir.mkdirs()

            val imageFile = File(receiptsDir, "${receipt.receiptNumber}.png")
            FileOutputStream(imageFile).use { outputStream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
                outputStream.flush()
            }
            imageFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun drawReceiptOnCanvas(
        canvas: Canvas,
        pageWidth: Float,
        receipt: ReceiptEntity,
        shopProfile: ShopProfile?
    ) {
        val isUrdu = shopProfile?.receiptLanguage == "UR"
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textDark = Color.rgb(15, 23, 42)
        val textMuted = Color.rgb(100, 116, 139)
        val lineColor = Color.rgb(226, 232, 240)
        val accentTeal = Color.rgb(13, 148, 136)

        var currentY = 34f
        val margin = 20f

        // Document Badge for Invoice
        if (receipt.documentType == "INVOICE") {
            paint.color = accentTeal
            paint.textSize = 11f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            val badge = if (isUrdu) "انوائس (${receipt.invoiceStatus})" else "INVOICE • ${receipt.invoiceStatus}"
            val w = paint.measureText(badge)
            canvas.drawText(badge, (pageWidth - w) / 2f, currentY, paint)
            currentY += 18f
        }

        // Shop Name
        paint.color = textDark
        paint.textSize = 19f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val shopName = receipt.shopNameSnapshot.ifBlank { shopProfile?.shopName ?: "Receipt Go Store" }
        var textWidth = paint.measureText(shopName)
        canvas.drawText(shopName, (pageWidth - textWidth) / 2f, currentY, paint)
        currentY += 18f

        paint.textSize = 10.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.color = textMuted

        val phone = receipt.shopPhoneSnapshot.ifBlank { shopProfile?.phone ?: "" }
        if (phone.isNotBlank()) {
            val phoneText = if (isUrdu) "فون: $phone" else "Tel: $phone"
            textWidth = paint.measureText(phoneText)
            canvas.drawText(phoneText, (pageWidth - textWidth) / 2f, currentY, paint)
            currentY += 14f
        }

        val address = receipt.shopAddressSnapshot.ifBlank { shopProfile?.address ?: "" }
        if (address.isNotBlank()) {
            textWidth = paint.measureText(address)
            canvas.drawText(address, (pageWidth - textWidth) / 2f, currentY, paint)
            currentY += 14f
        }

        currentY += 8f
        paint.color = lineColor
        paint.strokeWidth = 1.5f
        canvas.drawLine(margin, currentY, pageWidth - margin, currentY, paint)
        currentY += 16f

        fun drawMetaRow(label: String, value: String, bold: Boolean = false, color: Int = textDark) {
            paint.textSize = 10.5f
            paint.color = textMuted
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText(label, margin, currentY, paint)
            paint.color = color
            paint.typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
            val rw = paint.measureText(value)
            canvas.drawText(value, pageWidth - margin - rw, currentY, paint)
            currentY += 15f
        }

        drawMetaRow(
            if (isUrdu) (if (receipt.documentType == "INVOICE") "انوائس نمبر:" else "رسید نمبر:")
            else (if (receipt.documentType == "INVOICE") "Invoice No:" else "Receipt No:"),
            receipt.receiptNumber,
            bold = true
        )
        drawMetaRow(if (isUrdu) "تاریخ:" else "Date & Time:", receipt.formattedDateTime)
        if (receipt.documentType == "INVOICE" && receipt.dueDate.isNotBlank()) {
            drawMetaRow(if (isUrdu) "آخری تاریخ:" else "Due Date:", receipt.dueDate)
        }
        if (receipt.customerName.isNotBlank()) {
            drawMetaRow(if (isUrdu) "گاہک:" else "Customer:", receipt.customerName)
        }
        drawMetaRow(if (isUrdu) "ادائیگی:" else "Payment:", receipt.paymentMethod, bold = true, color = accentTeal)

        paint.color = lineColor
        paint.strokeWidth = 1f
        canvas.drawLine(margin, currentY, pageWidth - margin, currentY, paint)
        currentY += 16f

        // Table Header
        paint.color = textDark
        paint.textSize = 10.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(if (isUrdu) "آئٹم" else "ITEM", margin, currentY, paint)

        val qtyHeader = if (isUrdu) "تعداد" else "QTY"
        val totalHeader = if (isUrdu) "کل" else "TOTAL"
        val totalHeadWidth = paint.measureText(totalHeader)
        canvas.drawText(qtyHeader, pageWidth - margin - totalHeadWidth - 55f, currentY, paint)
        canvas.drawText(totalHeader, pageWidth - margin - totalHeadWidth, currentY, paint)
        currentY += 9f

        paint.color = lineColor
        canvas.drawLine(margin, currentY, pageWidth - margin, currentY, paint)
        currentY += 16f

        val items = receipt.getItems()
        val currency = receipt.currency
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.textSize = 10.5f

        for (item in items) {
            paint.color = textDark
            val itemName = if (item.name.length > 22) item.name.take(21) + "…" else item.name
            canvas.drawText(itemName, margin, currentY, paint)

            val qtyStr = if (item.quantity % 1.0 == 0.0) {
                "${item.quantity.toInt()} ${item.unit}"
            } else {
                "${item.quantity} ${item.unit}"
            }
            paint.color = textMuted
            canvas.drawText(qtyStr, pageWidth - margin - totalHeadWidth - 55f, currentY, paint)

            paint.color = textDark
            val itemTotalStr = formatCurrency(item.totalPrice)
            val itemTotalW = paint.measureText(itemTotalStr)
            canvas.drawText(itemTotalStr, pageWidth - margin - itemTotalW, currentY, paint)
            currentY += 22f
        }

        paint.color = lineColor
        canvas.drawLine(margin, currentY, pageWidth - margin, currentY, paint)
        currentY += 16f

        drawMetaRow(if (isUrdu) "ذیلی کل:" else "Subtotal:", "$currency ${formatCurrency(receipt.subtotal)}")
        if (receipt.discountCalculated > 0) {
            val discLabel = if (isUrdu) "رعایت:" else if (receipt.discountType == "PERCENT") "Discount (${receipt.discountValue.toInt()}%):" else "Discount:"
            drawMetaRow(discLabel, "- $currency ${formatCurrency(receipt.discountCalculated)}", color = Color.rgb(225, 29, 72))
        }
        if (receipt.taxCalculated > 0) {
            val taxLabel = if (isUrdu) "ٹیکس:" else if (receipt.taxType == "PERCENT") "Tax / GST (${receipt.taxValue.toInt()}%):" else "Tax:"
            drawMetaRow(taxLabel, "+ $currency ${formatCurrency(receipt.taxCalculated)}")
        }

        paint.color = textDark
        paint.strokeWidth = 1.5f
        canvas.drawLine(margin, currentY, pageWidth - margin, currentY, paint)
        currentY += 20f

        paint.color = textDark
        paint.textSize = 15.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(if (isUrdu) "کل رقم" else "TOTAL", margin, currentY, paint)

        val totalStr = "$currency ${formatCurrency(receipt.totalAmount)}"
        textWidth = paint.measureText(totalStr)
        canvas.drawText(totalStr, pageWidth - margin - textWidth, currentY, paint)
        currentY += 24f

        paint.color = textMuted
        paint.textSize = 10f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        val note = receipt.notes.ifBlank { if (isUrdu) "شکریہ! دوبارہ تشریف لائیں۔" else "Thank You! Please Visit Again." }
        textWidth = paint.measureText(note)
        canvas.drawText(note, (pageWidth - textWidth) / 2f, currentY, paint)
        currentY += 15f

        val showBrandFooter = shopProfile?.showReceiptBrandingFooter ?: true
        val brandFooter = shopProfile?.receiptBrandingFooter?.ifBlank { "Made with Receipt Go by ZAOD" }
            ?: "Made with Receipt Go by ZAOD"
        if (showBrandFooter) {
            paint.textSize = 9.5f
            textWidth = paint.measureText(brandFooter)
            canvas.drawText(brandFooter, (pageWidth - textWidth) / 2f, currentY, paint)
        }
    }

    private fun formatCurrency(amount: Double): String {
        return if (amount % 1.0 == 0.0) {
            String.format("%,d", amount.toLong())
        } else {
            String.format("%,.2f", amount)
        }
    }

    fun shareReceipt(context: Context, file: File, mimeType: String, title: String = "Share Receipt") {
        try {
            val uri: Uri = FileProvider.getUriForFile(context, FILE_PROVIDER_AUTHORITY, file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, "Receipt ${file.nameWithoutExtension} from Receipt Go")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, title))
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Could not open share dialog", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareReceiptToWhatsApp(context: Context, file: File, mimeType: String, title: String = "Receipt") {
        try {
            val uri: Uri = FileProvider.getUriForFile(context, FILE_PROVIDER_AUTHORITY, file)
            val pm = context.packageManager
            val targetPackage = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { pkg ->
                try {
                    pm.getPackageInfo(pkg, 0)
                    true
                } catch (_: Exception) {
                    false
                }
            }

            if (targetPackage != null) {
                val waIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    setPackage(targetPackage)
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, "Receipt ${file.nameWithoutExtension}")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(waIntent)
            } else {
                shareReceipt(context, file, mimeType, title)
            }
        } catch (e: Exception) {
            shareReceipt(context, file, mimeType, title)
        }
    }

    fun printViaSystemManager(context: Context, pdfFile: File) {
        try {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            val jobName = "Receipt_${pdfFile.nameWithoutExtension}"

            printManager?.print(
                jobName,
                object : PrintDocumentAdapter() {
                    override fun onLayout(
                        oldAttributes: PrintAttributes?,
                        newAttributes: PrintAttributes?,
                        cancellationSignal: CancellationSignal?,
                        callback: LayoutResultCallback?,
                        extras: Bundle?
                    ) {
                        if (cancellationSignal?.isCanceled == true) {
                            callback?.onLayoutCancelled()
                            return
                        }
                        val info = PrintDocumentInfo.Builder(pdfFile.name)
                            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                            .setPageCount(1)
                            .build()
                        callback?.onLayoutFinished(info, true)
                    }

                    override fun onWrite(
                        pages: Array<out PageRange>?,
                        destination: ParcelFileDescriptor?,
                        cancellationSignal: CancellationSignal?,
                        callback: WriteResultCallback?
                    ) {
                        try {
                            FileInputStream(pdfFile).use { input ->
                                FileOutputStream(destination?.fileDescriptor).use { output ->
                                    input.copyTo(output)
                                }
                            }
                            callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                        } catch (e: Exception) {
                            callback?.onWriteFailed(e.message)
                        }
                    }
                },
                PrintAttributes.Builder().build()
            )
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "System print failed: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}
