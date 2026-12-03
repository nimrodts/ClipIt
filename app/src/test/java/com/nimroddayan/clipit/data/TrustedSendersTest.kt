package com.nimroddayan.clipit.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrustedSendersTest {
    private val spellings = setOf("SHOPCO", "ShopCo", "Shopco")

    @Test
    fun `case and spaces do not matter`() {
        assertTrue(TrustedSenders.allows(setOf("ShopCo"), "shopco"))
        assertTrue(TrustedSenders.allows(setOf("ShopCo "), "SHOPCO"))
        assertFalse(TrustedSenders.allows(setOf("ShopCo"), "ShopCo2"))
    }

    @Test
    fun `an empty list checks everyone`() = assertTrue(TrustedSenders.allows(emptySet(), "anyone"))

    @Test
    fun `adding another spelling or a blank changes nothing`() {
        assertEquals(setOf("ShopCo"), TrustedSenders.add(setOf("ShopCo"), "shopco"))
        assertEquals(setOf("ShopCo"), TrustedSenders.add(setOf("ShopCo"), " "))
        assertEquals(setOf("ShopCo", "Fox"), TrustedSenders.add(setOf("ShopCo"), " Fox "))
    }

    @Test
    fun `saved spellings show once and are removed together`() {
        assertEquals(listOf("Fox", "SHOPCO"), TrustedSenders.distinct(spellings + "Fox"))
        assertEquals(setOf("Fox"), TrustedSenders.remove(spellings + "Fox", "SHOPCO"))
    }
}
