package com.zaod.receipt.go.util

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

object LogoStorageHelper {
    fun persistLogoUri(context: Context, uri: Uri): String? {
        return try {
            val logosDir = File(context.filesDir, "logos")
            if (!logosDir.exists()) logosDir.mkdirs()

            val targetFile = File(logosDir, "shop_logo_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return null

            // Remove stale older logo files
            logosDir.listFiles()?.forEach { file ->
                if (file.absolutePath != targetFile.absolutePath) {
                    file.delete()
                }
            }
            targetFile.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun persistLogoBytes(context: Context, bytes: ByteArray, fileName: String = "shop_logo.jpg"): String? {
        return try {
            val logosDir = File(context.filesDir, "logos")
            if (!logosDir.exists()) logosDir.mkdirs()
            val targetFile = File(logosDir, fileName)
            FileOutputStream(targetFile).use { it.write(bytes) }
            targetFile.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
