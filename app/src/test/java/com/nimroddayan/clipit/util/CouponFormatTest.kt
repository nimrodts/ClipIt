package com.nimroddayan.clipit.util

import com.nimroddayan.clipit.data.model.ArchiveDates
import com.nimroddayan.clipit.data.model.Coupon
import com.nimroddayan.clipit.data.model.CouponHistory
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class CouponFormatTest {

    private val zone = ZoneId.of("Asia/Jerusalem")
    // 11 Oct 2026, 22:30 local: late in the day, so "days left" must count calendar days, not 24h blocks.
    private val now = LocalDateTime.of(2026, 10, 11, 22, 30).atZone(zone).toInstant().toEpochMilli()

    private fun expiresOn(date: LocalDate, hour: Int = 0) =
            date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun label(date: LocalDate, hour: Int = 0) =
            expiryLabel(expiresOn(date, hour), now = now, zone = zone, locale = Locale.US)

    private val today = LocalDate.of(2026, 10, 11)

    @Test
    fun `expiring today is critical`() {
        val result = label(today, hour = 23)
        assertEquals("Expires today", result.text)
        assertEquals(ExpiryUrgency.Expired, result.urgency)
    }

    @Test
    fun `expiring tomorrow is soon even when less than 24 hours away`() {
        val result = label(today.plusDays(1), hour = 9)
        assertEquals("Expires tomorrow", result.text)
        assertEquals(ExpiryUrgency.Soon, result.urgency)
    }

    @Test
    fun `within a week is soon`() {
        val result = label(today.plusDays(7))
        assertEquals("7 days left", result.text)
        assertEquals(ExpiryUrgency.Soon, result.urgency)
    }

    @Test
    fun `eight to thirty days is normal with a day count`() {
        val result = label(today.plusDays(30))
        assertEquals("30 days left", result.text)
        assertEquals(ExpiryUrgency.Normal, result.urgency)
    }

    @Test
    fun `beyond thirty days shows the date`() {
        val result = label(LocalDate.of(2026, 12, 14))
        assertEquals("Until 14 Dec", result.text)
        assertEquals(ExpiryUrgency.Normal, result.urgency)
    }

    @Test
    fun `a date in another year says which year`() {
        assertEquals("Until 2 Jan 2027", label(LocalDate.of(2027, 1, 2)).text)
        assertEquals("Until 30 Oct 2031", label(LocalDate.of(2031, 10, 30)).text)
    }

    @Test
    fun `yesterday reads as expired one day ago`() {
        val result = label(today.minusDays(1))
        assertEquals("Expired 1 day ago", result.text)
        assertEquals(ExpiryUrgency.Expired, result.urgency)
    }

    @Test
    fun `older expiry counts days`() {
        assertEquals("Expired 3 days ago", label(today.minusDays(3)).text)
    }

    @Test
    fun `days left is reported as a signed calendar day count`() {
        assertEquals(-3L, label(today.minusDays(3)).daysLeft)
        assertEquals(12L, label(today.plusDays(12)).daysLeft)
    }

    @Test
    fun `money uses two decimals and grouping`() {
        assertEquals("₪1,234.50", formatMoney(1234.5, "₪", Locale.US))
    }

    @Test
    fun `money rounds half up to cents`() {
        assertEquals("$0.13", formatMoney(0.125, "$", Locale.US))
    }

    @Test
    fun `negative zero balance shows as zero`() {
        assertEquals("₪0.00", formatMoney(-0.0000001, "₪", Locale.US))
    }

    @Test
    fun `short money drops cents for whole amounts`() {
        assertEquals("₪250", formatMoneyShort(250.0, "₪", Locale.US))
        assertEquals("₪35.90", formatMoneyShort(35.9, "₪", Locale.US))
    }

    @Test
    fun `parse amount accepts a comma decimal separator`() {
        assertEquals(12.5, parseAmount("12,5")!!, 0.0001)
    }

    @Test
    fun `parse amount accepts currency signs, spaces and grouping`() {
        assertEquals(50.0, parseAmount("₪50")!!, 0.0001)
        assertEquals(12.5, parseAmount(" 12,50 ₪ ")!!, 0.0001)
        assertEquals(1234.0, parseAmount("1,234")!!, 0.0001)
        assertEquals(1234.5, parseAmount("1,234.50")!!, 0.0001)
        assertEquals(1234.5, parseAmount("1.234,50")!!, 0.0001)
        assertEquals(1234567.0, parseAmount("1,234,567")!!, 0.0001)
    }

    @Test
    fun `plain amounts can be parsed back`() {
        listOf(300.0, 35.9, 0.0, 1234.0, 12.25).forEach { assertEquals(it, parseAmount(formatPlain(it))!!, 0.0001) }
    }

    @Test
    fun `archived coupon says when it was used up or put away, never its expiry`() {
        val used = LocalDate.of(2026, 11, 22).atTime(17, 30).atZone(zone).toInstant().toEpochMilli()
        val archived = LocalDate.of(2026, 11, 25).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        val coupon =
                Coupon(name = "A", currentValue = 0.0, initialValue = 10.0, expirationDate = expiresOn(LocalDate.of(2031, 1, 1)), categoryId = null, isArchived = true)
        val dates = ArchiveDates(1, used, archived)
        assertEquals("Used 22 Nov 2026", archiveDateLabel(coupon, dates, zone, Locale.US))
        assertEquals("Archived 25 Nov 2026", archiveDateLabel(coupon.copy(currentValue = 4.0), dates, zone, Locale.US))
        assertEquals("Archived", archiveDateLabel(coupon, null, zone, Locale.US))
    }

    @Test
    fun `history titles say what happened, and what no longer counts`() {
        val used = CouponHistory(couponId = 1, action = "Coupon Used", changeSummary = "112.0")
        assertEquals("Used ₪112.00", historyTitle(used, "₪", Locale.US))
        assertEquals("Undone: used ₪112.00", historyTitle(used.copy(action = "Undone: Coupon Used"), "₪", Locale.US))
        assertEquals("Added", historyTitle(used.copy(action = "Coupon Created"), "₪", Locale.US))
        assertEquals("Moved back to coupons", historyTitle(used.copy(action = "Coupon Unarchived"), "₪", Locale.US))
    }

    @Test
    fun `the date picked is the date saved, east and west of UTC`() {
        val day = LocalDate.of(2031, 10, 30)
        val picked = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        for (place in listOf("Asia/Jerusalem", "America/New_York", "Pacific/Auckland")) {
            val here = ZoneId.of(place)
            val saved = pickerToLocalDay(picked, here)
            assertEquals(day, java.time.Instant.ofEpochMilli(saved).atZone(here).toLocalDate())
            assertEquals(picked, localDayToPicker(saved, here))
        }
    }

    @Test
    fun `coupon counts leave out what there is none of`() {
        assertEquals("3 gift cards", couponCounts(3, 0))
        assertEquals("1 single-use voucher", couponCounts(0, 1))
        assertEquals("1 gift card and 2 single-use vouchers", couponCounts(1, 2))
        assertEquals("No coupons", couponCounts(0, 0))
    }

    @Test
    fun `undo message says what will change`() {
        val before = Coupon(name = "A", currentValue = 0.0, initialValue = 300.0, expirationDate = 1L, categoryId = null, isArchived = true)
        assertEquals(
                "The balance goes from ₪0.00 to ₪112.00. The coupon goes back to your list. Everything after this change is kept.",
                undoMessage(before, before.copy(currentValue = 112.0, isArchived = false), "₪", Locale.US)
        )
    }

    @Test
    fun `parse amount rejects blank and non numbers`() {
        assertEquals(null, parseAmount("50 off"))
        assertEquals(null, parseAmount(""))
        assertEquals(null, parseAmount("abc"))
    }
}
