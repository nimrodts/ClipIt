package com.nimroddayan.clipit.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CouponFormTest {
    private val base = Coupon(name = "", currentValue = 0.0, initialValue = 0.0, expirationDate = 0L, categoryId = 3)
    private val form = CouponForm(name = " Fox ", initialValue = "100", expiration = 1_900_000_000_000L)

    @Test
    fun `a coupon keeps both its code and its link`() {
        val saved = form.copy(redeemCode = "123-456", redemptionUrl = "https://fox.co.il/x").applyTo(base)!!
        assertEquals("123-456", saved.redeemCode)
        assertEquals("https://fox.co.il/x", saved.redemptionUrl)
        assertEquals("Fox", saved.name)
        assertEquals(3L, saved.categoryId)
    }

    @Test
    fun `changing the code leaves the link alone`() {
        val existing = base.copy(redeemCode = "old", redemptionUrl = "https://fox.co.il/x")
        val saved = form.copy(redeemCode = "new", redemptionUrl = existing.redemptionUrl!!).applyTo(existing)!!
        assertEquals("new", saved.redeemCode)
        assertEquals("https://fox.co.il/x", saved.redemptionUrl)
    }

    @Test
    fun `a link pasted as the code becomes the link`() {
        val saved = form.copy(redeemCode = "https://fox.co.il/x").applyTo(base)!!
        assertNull(saved.redeemCode)
        assertEquals("https://fox.co.il/x", saved.redemptionUrl)
    }

    @Test
    fun `a link without a scheme gets one, so it can be opened`() {
        assertEquals("https://bit.ly/x", form.copy(redemptionUrl = "bit.ly/x").applyTo(base)!!.redemptionUrl)
        assertNull(normalizeLink("  "))
    }

    @Test
    fun `an amount with a comma is saved as typed, not as zero`() {
        val saved = form.copy(initialValue = "12,50").applyTo(base)!!
        assertEquals(12.5, saved.initialValue, 0.0)
        assertEquals(12.5, saved.currentValue, 0.0)
    }

    @Test
    fun `an amount that is not a number is refused`() {
        for (amount in listOf("", "abc", "0", "-5")) {
            assertNotNull(form.copy(initialValue = amount).error)
            assertNull(form.copy(initialValue = amount).applyTo(base))
        }
    }

    @Test
    fun `name and expiration are required, and the balance cannot exceed the value`() {
        assertEquals("Give the coupon a name.", form.copy(name = " ").error)
        assertEquals("Pick an expiration date.", form.copy(expiration = null).error)
        assertEquals("Current value can’t be more than the initial value.", form.copy(currentValue = "101").error)
        assertNull(form.error)
    }

    @Test
    fun `editing a redeemed single-use coupon does not make it usable again`() {
        val redeemed = base.copy(isOneTime = true, initialValue = 1.0, currentValue = 0.0)
        assertEquals(0.0, form.copy(isOneTime = true).applyTo(redeemed)!!.currentValue, 0.0)
        assertEquals(1.0, form.copy(isOneTime = true).applyTo(base)!!.currentValue, 0.0)
    }

    @Test
    fun `available balance leaves out expired, single-use and archived coupons`() {
        val card = base.copy(currentValue = 50.0)
        val coupons = listOf(card, card.copy(name = "expired"), card.copy(isOneTime = true), card.copy(isArchived = true))
        assertEquals(50.0, availableBalance(coupons) { it.name == "expired" }, 0.0)
    }
}
