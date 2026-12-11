package com.zaod.receipt.go.data.repository

import com.zaod.receipt.go.data.local.dao.ReceiptDao
import com.zaod.receipt.go.data.local.entity.ReceiptEntity
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class ReceiptRepository(private val receiptDao: ReceiptDao) {
    val allReceipts: Flow<List<ReceiptEntity>> = receiptDao.getAllReceipts()
    val totalReceiptsCount: Flow<Int> = receiptDao.getTotalReceiptsCount()
    val totalSales: Flow<Double> = receiptDao.getTotalSales()

    fun getTodayReceiptsCount(): Flow<Int> {
        return receiptDao.getTodayReceiptsCount(getStartOfDayTimestamp())
    }

    fun getTodayTotalSales(): Flow<Double> {
        return receiptDao.getTodayTotalSales(getStartOfDayTimestamp())
    }

    fun getRecentReceipts(limit: Int = 5): Flow<List<ReceiptEntity>> {
        return receiptDao.getRecentReceipts(limit)
    }

    fun filterReceipts(
        query: String,
        startTimestamp: Long?,
        endTimestamp: Long?,
        minAmount: Double?,
        maxAmount: Double?,
        docType: String?
    ): Flow<List<ReceiptEntity>> {
        return receiptDao.filterReceipts(
            query = query.trim(),
            startTimestamp = startTimestamp,
            endTimestamp = endTimestamp,
            minAmount = minAmount,
            maxAmount = maxAmount,
            docType = docType
        )
    }

    suspend fun getAllReceiptsDirect(): List<ReceiptEntity> = receiptDao.getAllReceiptsDirect()

    suspend fun getRecentReceiptsDirect(limit: Int = 100): List<ReceiptEntity> =
        receiptDao.getRecentReceiptsDirect(limit)

    suspend fun getReceiptById(id: Long): ReceiptEntity? = receiptDao.getReceiptById(id)

    suspend fun getReceiptByUuid(uuid: String): ReceiptEntity? = receiptDao.getReceiptByUuid(uuid)

    suspend fun getReceiptByNumber(number: String): ReceiptEntity? = receiptDao.getReceiptByNumber(number)

    suspend fun getMaxSequenceNumberByType(docType: String): Long {
        return receiptDao.getMaxSequenceNumberByType(docType) ?: 0L
    }

    suspend fun insertReceipt(receipt: ReceiptEntity): Long = receiptDao.insertReceipt(receipt)

    suspend fun updateReceipt(receipt: ReceiptEntity) = receiptDao.updateReceipt(receipt)

    suspend fun deleteReceiptById(id: Long) = receiptDao.deleteReceiptById(id)

    suspend fun clearAllReceipts() = receiptDao.clearAllReceipts()

    private fun getStartOfDayTimestamp(): Long {
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }
}
