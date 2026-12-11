package com.zaod.receipt.go.data.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class ReceiptItem(
    val id: String = UUID.randomUUID().toString(),
    val productId: String? = null,
    val barcode: String? = null,
    val name: String = "",
    val quantity: Double = 1.0,
    val unit: String = "Pcs",
    val unitPrice: Double = 0.0,
    val needsPrice: Boolean = false
) {
    val totalPrice: Double
        get() = quantity * unitPrice

    fun toJson(): JSONObject {
        return JSONObject().apply {
            put("id", id)
            if (productId != null) put("productId", productId)
            if (barcode != null) put("barcode", barcode)
            put("name", name)
            put("quantity", quantity)
            put("unit", unit)
            put("unitPrice", unitPrice)
            put("needsPrice", needsPrice)
        }
    }

    companion object {
        fun fromJson(obj: JSONObject): ReceiptItem {
            return ReceiptItem(
                id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                productId = obj.optString("productId").ifBlank { null },
                barcode = obj.optString("barcode").ifBlank { null },
                name = obj.optString("name", ""),
                quantity = obj.optDouble("quantity", 1.0),
                unit = obj.optString("unit", "Pcs"),
                unitPrice = obj.optDouble("unitPrice", 0.0),
                needsPrice = obj.optBoolean("needsPrice", false)
            )
        }

        fun listToJsonString(items: List<ReceiptItem>): String {
            val jsonArray = JSONArray()
            items.forEach { jsonArray.put(it.toJson()) }
            return jsonArray.toString()
        }

        fun listFromJsonString(jsonStr: String): List<ReceiptItem> {
            val list = mutableListOf<ReceiptItem>()
            if (jsonStr.isBlank()) return list
            try {
                val array = JSONArray(jsonStr)
                for (i in 0 until array.length()) {
                    list.add(fromJson(array.getJSONObject(i)))
                }
            } catch (_: Exception) {}
            return list
        }
    }
}
