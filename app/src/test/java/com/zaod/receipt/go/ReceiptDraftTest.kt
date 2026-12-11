package com.zaod.receipt.go

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.zaod.receipt.go.data.model.ReceiptItem
import com.zaod.receipt.go.util.FeatureGate
import com.zaod.receipt.go.viewmodel.ReceiptDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReceiptDraftTest {

    @Test
    fun appBrandingStringsAreAccurate() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Receipt Go", context.getString(R.string.app_name))
        assertEquals("POWERED BY ZAOD", context.getString(R.string.powered_by_zaod))
        assertEquals("Made with Receipt Go by ZAOD", context.getString(R.string.default_receipt_branding_footer))
    }

    @Test
    fun receiptDraftCalculatesSubtotalDiscountTaxAndTotalCorrectly() {
        val draft = ReceiptDraft(
            items = listOf(
                ReceiptItem(name = "Sugar", quantity = 2.0, unit = "KG", unitPrice = 160.0),
                ReceiptItem(name = "Milk", quantity = 1.0, unit = "L", unitPrice = 220.0)
            ),
            discountType = "AMOUNT",
            discountValue = 40.0,
            taxType = "PERCENT",
            taxValue = 10.0
        )

        assertEquals(540.0, draft.subtotal, 0.01)
        assertEquals(40.0, draft.discountCalculated, 0.01)
        assertEquals(50.0, draft.taxCalculated, 0.01)
        assertEquals(550.0, draft.totalAmount, 0.01)
    }

    @Test
    fun featureGateLimitsAreConfigured() {
        assertTrue(FeatureGate.isEncryptedBackupEnabled())
        assertTrue(FeatureGate.isVoiceReceiptEnabled())
        assertEquals(30, FeatureGate.VOICE_DAILY_REQUEST_CAP)
        assertEquals(60_000L, FeatureGate.VOICE_MAX_DURATION_MS)
        assertEquals(500, FeatureGate.VOICE_MAX_CHARS)
    }
}
