package com.zaod.receipt.go.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.zaod.receipt.go.data.model.ReceiptItem
import java.util.UUID

@Entity(
    tableName = "receipts",
    indices = [
        Index(value = ["uuid"], unique = true),
        Index(value = ["createdAt"]),
        Index(value = ["customerName"]),
        Index(value = ["totalAmount"]),
        Index(value = ["documentType"])
    ]
)
data class ReceiptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = UUID.randomUUID().toString(),
    val receiptNumber: String, // e.g. RC-000001 or INV-000001
    val sequenceNumber: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val formattedDateTime: String,
    val customerName: String = "",
    val customerPhone: String = "",
    val paymentMethod: String = "Cash",
    val subtotal: Double = 0.0,
    val discountType: String = "AMOUNT", // AMOUNT or PERCENT
    val discountValue: Double = 0.0,
    val discountCalculated: Double = 0.0,
    val taxType: String = "PERCENT", // AMOUNT or PERCENT
    val taxValue: Double = 0.0,
    val taxCalculated: Double = 0.0,
    val totalAmount: Double = 0.0,
    val currency: String = "PKR",
    val notes: String = "Thank You! Please Visit Again.",
    val itemsJson: String = "[]",
    val shopNameSnapshot: String = "",
    val shopPhoneSnapshot: String = "",
    val shopAddressSnapshot: String = "",
    val shopLogoUriSnapshot: String? = null,
    val status: String = "COMPLETED", // COMPLETED, VOID
    val documentType: String = "RECEIPT", // RECEIPT or INVOICE
    val dueDate: String = "",
    val invoiceStatus: String = "PAID" // PAID, UNPAID, PARTIAL
) {
    fun getItems(): List<ReceiptItem> {
        return ReceiptItem.listFromJsonString(itemsJson)
    }
}
