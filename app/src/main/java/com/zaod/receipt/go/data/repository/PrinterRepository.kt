package com.zaod.receipt.go.data.repository

import com.zaod.receipt.go.data.local.dao.PrinterSettingsDao
import com.zaod.receipt.go.data.local.entity.PrinterSettingsEntity
import kotlinx.coroutines.flow.Flow

class PrinterRepository(private val printerSettingsDao: PrinterSettingsDao) {
    val printerSettings: Flow<PrinterSettingsEntity?> = printerSettingsDao.getPrinterSettings()

    suspend fun getSettingsDirect(): PrinterSettingsEntity {
        return printerSettingsDao.getPrinterSettingsDirect() ?: PrinterSettingsEntity()
    }

    suspend fun savePrinterSettings(settings: PrinterSettingsEntity) {
        printerSettingsDao.insertOrUpdate(settings.copy(updatedAt = System.currentTimeMillis()))
    }
}
