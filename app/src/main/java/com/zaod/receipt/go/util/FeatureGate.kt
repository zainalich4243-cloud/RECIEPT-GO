package com.zaod.receipt.go.util

/**
 * Central feature gate configuration for Receipt Go v1.1.
 * All core business features are unlocked cleanly without ads or paywalls.
 */
object FeatureGate {
    const val VOICE_DAILY_REQUEST_CAP: Int = 30
    const val VOICE_MAX_DURATION_MS: Long = 60_000L
    const val VOICE_MAX_CHARS: Int = 500

    fun isEncryptedBackupEnabled(): Boolean = true
    fun isVoiceReceiptEnabled(): Boolean = true
}
