package com.zaod.receipt.go.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(
    tableName = "products",
    indices = [
        Index(value = ["barcode"], unique = true),
        Index(value = ["normalizedName"])
    ]
)
data class ProductEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val barcode: String? = null,
    val name: String,
    val normalizedName: String,
    val price: Double,
    val unit: String = "Pcs",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastUsedAt: Long = System.currentTimeMillis()
) {
    companion object {
        fun normalizeName(raw: String): String {
            return raw.trim()
                .lowercase()
                .replace(Regex("\\s+"), " ")
        }
    }
}
