package com.zaod.receipt.go.data.repository

import com.zaod.receipt.go.data.local.dao.ShopProfileDao
import com.zaod.receipt.go.data.local.entity.ShopProfile
import kotlinx.coroutines.flow.Flow

class ShopRepository(private val shopProfileDao: ShopProfileDao) {
    val shopProfile: Flow<ShopProfile?> = shopProfileDao.getShopProfile()

    suspend fun getProfileDirect(): ShopProfile? = shopProfileDao.getShopProfileDirect()

    suspend fun saveShopProfile(profile: ShopProfile) {
        shopProfileDao.insertOrUpdate(profile.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun saveShopProfileExact(profile: ShopProfile) {
        shopProfileDao.insertOrUpdate(profile)
    }

    suspend fun incrementReceiptSequence() {
        shopProfileDao.incrementReceiptSequence()
    }
}
