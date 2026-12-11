package com.zaod.receipt.go.util

import com.zaod.receipt.go.data.local.entity.ProductEntity
import com.zaod.receipt.go.data.local.entity.ReceiptEntity
import kotlin.math.min

data class ResolvedItemMatch(
    val resolvedPrice: Double?,
    val matchedProduct: ProductEntity?,
    val source: PriceSource
)

enum class PriceSource {
    EXPLICIT_USER,
    SAVED_PRODUCT,
    PAST_RECEIPT,
    ASK_USER
}

/**
 * Resolves item prices in the exact required priority order:
 * 1) Explicit price spoken or typed by the user now
 * 2) Saved product price (exact normalized or fuzzy match)
 * 3) Last price used for the same item name in past receipts (newest first)
 * 4) Ask the user (returns null)
 */
object PriceResolver {

    fun normalizeItemName(raw: String): String {
        return raw.trim()
            .lowercase()
            .replace(Regex("\\s+"), " ")
    }

    fun resolvePrice(
        itemName: String,
        explicitPrice: Double?,
        products: List<ProductEntity>,
        pastReceiptsNewestFirst: List<ReceiptEntity>
    ): ResolvedItemMatch {
        val matchedProduct = findBestMatchingProduct(itemName, products)

        // (1) Explicit price spoken or typed now
        if (explicitPrice != null && explicitPrice > 0.0) {
            return ResolvedItemMatch(
                resolvedPrice = explicitPrice,
                matchedProduct = matchedProduct,
                source = PriceSource.EXPLICIT_USER
            )
        }

        // (2) Saved product price
        if (matchedProduct != null && matchedProduct.price > 0.0) {
            return ResolvedItemMatch(
                resolvedPrice = matchedProduct.price,
                matchedProduct = matchedProduct,
                source = PriceSource.SAVED_PRODUCT
            )
        }

        // (3) Last price used for the same item name in past receipts
        val normalizedTarget = normalizeItemName(itemName)
        if (normalizedTarget.isNotBlank()) {
            val sortedReceipts = pastReceiptsNewestFirst.sortedByDescending { it.createdAt }
            for (receipt in sortedReceipts) {
                for (pastItem in receipt.getItems()) {
                    if (pastItem.unitPrice > 0.0 && isItemNameMatch(normalizedTarget, pastItem.name)) {
                        return ResolvedItemMatch(
                            resolvedPrice = pastItem.unitPrice,
                            matchedProduct = null,
                            source = PriceSource.PAST_RECEIPT
                        )
                    }
                }
            }
        }

        // (4) Ask user
        return ResolvedItemMatch(
            resolvedPrice = null,
            matchedProduct = matchedProduct,
            source = PriceSource.ASK_USER
        )
    }

    fun findBestMatchingProduct(itemName: String, products: List<ProductEntity>): ProductEntity? {
        val target = normalizeItemName(itemName)
        if (target.isBlank() || products.isEmpty()) return null

        // Exact normalized match first
        products.firstOrNull { normalizeItemName(it.name) == target }?.let { return it }

        // Basic fuzzy match: pick closest match within acceptable threshold
        var bestProduct: ProductEntity? = null
        var bestScore = Double.MAX_VALUE

        for (product in products) {
            val candidate = normalizeItemName(product.name)
            if (candidate.isBlank()) continue
            if (isFuzzyMatch(target, candidate)) {
                val dist = levenshteinDistance(target, candidate).toDouble()
                if (dist < bestScore) {
                    bestScore = dist
                    bestProduct = product
                }
            }
        }
        return bestProduct
    }

    fun isItemNameMatch(normalizedTarget: String, rawCandidate: String): Boolean {
        val candidate = normalizeItemName(rawCandidate)
        if (normalizedTarget.isBlank() || candidate.isBlank()) return false
        if (normalizedTarget == candidate) return true
        return isFuzzyMatch(normalizedTarget, candidate)
    }

    private fun isFuzzyMatch(a: String, b: String): Boolean {
        if (a == b) return true
        // Singular/plural English tolerance
        if (a.removeSuffix("s") == b.removeSuffix("s")) return true
        if (a.removeSuffix("es") == b.removeSuffix("es")) return true

        val maxLen = maxOf(a.length, b.length)
        val minLen = minOf(a.length, b.length)

        // Substring check when substantial overlap
        if (minLen >= 4 && (a.contains(b) || b.contains(a)) && minLen.toDouble() / maxLen >= 0.6) {
            return true
        }

        val distance = levenshteinDistance(a, b)
        val allowed = when {
            maxLen <= 3 -> 0
            maxLen <= 6 -> 1
            else -> 2
        }
        return distance <= allowed
    }

    internal fun levenshteinDistance(lhs: String, rhs: String): Int {
        if (lhs == rhs) return 0
        if (lhs.isEmpty()) return rhs.length
        if (rhs.isEmpty()) return lhs.length

        var prev = IntArray(rhs.length + 1) { it }
        var curr = IntArray(rhs.length + 1)

        for (i in 1..lhs.length) {
            curr[0] = i
            for (j in 1..rhs.length) {
                val cost = if (lhs[i - 1] == rhs[j - 1]) 0 else 1
                curr[j] = min(
                    min(curr[j - 1] + 1, prev[j] + 1),
                    prev[j - 1] + cost
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[rhs.length]
    }
}
