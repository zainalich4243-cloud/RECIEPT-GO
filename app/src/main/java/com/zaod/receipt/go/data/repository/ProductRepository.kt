package com.zaod.receipt.go.data.repository

import com.zaod.receipt.go.data.local.dao.ProductDao
import com.zaod.receipt.go.data.local.entity.ProductEntity
import kotlinx.coroutines.flow.Flow

class ProductRepository(private val productDao: ProductDao) {
    val allProducts: Flow<List<ProductEntity>> = productDao.getAllProducts()

    fun searchProducts(query: String): Flow<List<ProductEntity>> =
        productDao.searchProducts(query.trim())

    suspend fun getAllProductsDirect(): List<ProductEntity> = productDao.getAllProductsDirect()

    suspend fun getProductById(id: String): ProductEntity? = productDao.getProductById(id)

    suspend fun getProductByBarcode(barcode: String): ProductEntity? {
        val clean = barcode.trim()
        if (clean.isBlank()) return null
        return productDao.getProductByBarcode(clean)
    }

    suspend fun getProductByName(name: String): ProductEntity? {
        val norm = ProductEntity.normalizeName(name)
        if (norm.isBlank()) return null
        return productDao.getProductByNormalizedName(norm)
    }

    suspend fun saveProduct(product: ProductEntity) {
        val cleanBarcode = product.barcode?.trim()?.takeIf { it.isNotEmpty() }
        val normalized = ProductEntity.normalizeName(product.name)
        productDao.upsertProduct(
            product.copy(
                barcode = cleanBarcode,
                name = product.name.trim(),
                normalizedName = normalized,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun upsertProductExact(product: ProductEntity) {
        productDao.upsertProduct(product)
    }

    suspend fun touchLastUsed(id: String) {
        productDao.touchLastUsed(id, System.currentTimeMillis())
    }

    suspend fun deleteProductById(id: String) {
        productDao.deleteProductById(id)
    }

    suspend fun clearAllProducts() {
        productDao.clearAllProducts()
    }
}
