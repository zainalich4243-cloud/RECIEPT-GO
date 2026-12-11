package com.zaod.receipt.go

import com.zaod.receipt.go.data.local.entity.ProductEntity
import com.zaod.receipt.go.data.local.entity.ReceiptEntity
import com.zaod.receipt.go.data.model.ReceiptItem
import com.zaod.receipt.go.util.PriceResolver
import com.zaod.receipt.go.util.PriceSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PriceResolverTest {

    private val sugarProduct = ProductEntity(
        id = "p1",
        barcode = "123456",
        name = "Sugar White",
        normalizedName = "sugar white",
        price = 160.0,
        unit = "KG"
    )

    private val milkProduct = ProductEntity(
        id = "p2",
        barcode = null,
        name = "Fresh Milk",
        normalizedName = "fresh milk",
        price = 220.0,
        unit = "L"
    )

    private val pastReceiptOlder = ReceiptEntity(
        id = 1,
        uuid = "u1",
        receiptNumber = "RC-000001",
        sequenceNumber = 1,
        createdAt = 1000L,
        formattedDateTime = "01 Jan 2026",
        itemsJson = ReceiptItem.listToJsonString(
            listOf(ReceiptItem(name = "Basmati Rice", quantity = 1.0, unit = "KG", unitPrice = 320.0))
        )
    )

    private val pastReceiptNewer = ReceiptEntity(
        id = 2,
        uuid = "u2",
        receiptNumber = "RC-000002",
        sequenceNumber = 2,
        createdAt = 5000L,
        formattedDateTime = "02 Jan 2026",
        itemsJson = ReceiptItem.listToJsonString(
            listOf(ReceiptItem(name = "Basmati Rice", quantity = 1.0, unit = "KG", unitPrice = 360.0))
        )
    )

    @Test
    fun explicitPriceAlwaysWinsOverSavedProduct() {
        val result = PriceResolver.resolvePrice(
            itemName = "Sugar White",
            explicitPrice = 175.0,
            products = listOf(sugarProduct, milkProduct),
            pastReceiptsNewestFirst = listOf(pastReceiptNewer, pastReceiptOlder)
        )
        assertEquals(175.0, result.resolvedPrice ?: 0.0, 0.01)
        assertEquals(PriceSource.EXPLICIT_USER, result.source)
    }

    @Test
    fun savedProductWinsOverPastReceiptWithFuzzyNameMatch() {
        val result = PriceResolver.resolvePrice(
            itemName = "Fresh Milks",
            explicitPrice = null,
            products = listOf(sugarProduct, milkProduct),
            pastReceiptsNewestFirst = listOf(pastReceiptNewer, pastReceiptOlder)
        )
        assertEquals(220.0, result.resolvedPrice ?: 0.0, 0.01)
        assertEquals(PriceSource.SAVED_PRODUCT, result.source)
        assertEquals("p2", result.matchedProduct?.id)
    }

    @Test
    fun newestPastReceiptPriceIsUsedWhenNotInCatalog() {
        val result = PriceResolver.resolvePrice(
            itemName = "basmati rice",
            explicitPrice = null,
            products = listOf(sugarProduct),
            pastReceiptsNewestFirst = listOf(pastReceiptOlder, pastReceiptNewer)
        )
        assertEquals(360.0, result.resolvedPrice ?: 0.0, 0.01)
        assertEquals(PriceSource.PAST_RECEIPT, result.source)
    }

    @Test
    fun unknownItemWithNoPricePromptsUser() {
        val result = PriceResolver.resolvePrice(
            itemName = "Saffron Special",
            explicitPrice = null,
            products = listOf(sugarProduct, milkProduct),
            pastReceiptsNewestFirst = listOf(pastReceiptNewer)
        )
        assertNull(result.resolvedPrice)
        assertEquals(PriceSource.ASK_USER, result.source)
    }
}
