package com.nimroddayan.clipit.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nimroddayan.clipit.data.db.AppDatabase
import com.nimroddayan.clipit.data.model.Coupon
import com.nimroddayan.clipit.data.model.CouponHistory
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SpendingTest {
    private val db =
            Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
                    .allowMainThreadQueries()
                    .build()
    private val repository = CouponRepository(db.couponDao(), db.couponHistoryDao())
    private val zone = ZoneId.of("Asia/Jerusalem")

    @After fun close() = db.close()

    private fun card(value: Double) = Coupon(name = "Card", currentValue = value, initialValue = value, expirationDate = 1L, categoryId = null)

    private suspend fun get(id: Long) = db.couponDao().getCouponById(id)!!

    private suspend fun months() = Spending.byMonth(db.couponDao().getSpendable().first(), db.couponHistoryDao().getAll().first(), zone)

    /** Every way of adding up spending has to give the same answer. */
    private suspend fun assertSpent(expected: Double) {
        assertEquals("total", expected, db.couponDao().getTotalSpent().first(), 0.001)
        assertEquals("categories", expected, db.couponDao().getSpendingByCategory().first().sumOf { it.totalSpent }, 0.001)
        assertEquals("months", expected, months().values.sum(), 0.001)
    }

    private fun entry(coupon: Coupon, action: String, summary: String, at: LocalDateTime) =
            CouponHistory(couponId = coupon.id, action = action, changeSummary = summary, timestamp = at.atZone(zone).toInstant().toEpochMilli(), couponState = Json.encodeToString(coupon))

    @Test
    fun `uses count, and an undone use does not`() = runBlocking {
        val id = repository.insert(card(100.0))
        repository.use(get(id), 30.0)
        repository.use(get(id), 20.0)
        assertSpent(50.0)

        repository.undo(db.couponHistoryDao().getHistoryForCoupon(id).first().first { it.changeSummary == "30.0" })
        assertSpent(20.0)
    }

    @Test
    fun `lowering only what is left records spending`() = runBlocking {
        val id = repository.insert(card(100.0))
        repository.update(get(id).copy(currentValue = 60.0))
        assertSpent(40.0)
    }

    @Test
    fun `correcting the value and the balance together is not spending`() = runBlocking {
        val id = repository.insert(card(500.0))
        repository.update(get(id).copy(initialValue = 50.0, currentValue = 50.0))
        assertSpent(0.0)
        repository.use(get(id), 10.0)
        assertSpent(10.0)
    }

    @Test
    fun `a value corrected by mistake and put back leaves the real spending`() = runBlocking {
        // As earlier versions wrote it: the first edit also has a use beside it.
        val day = LocalDateTime.of(2026, 10, 11, 9, 22)
        val id = db.couponDao().insertAll(card(200.0).copy(currentValue = 0.0, isArchived = true)).first()
        fun state(left: Double, value: Double) = card(value).copy(id = id, currentValue = left)
        listOf(
                        entry(state(200.0, 200.0), "Coupon Created", "Coupon created with initial value of 200.0", day),
                        entry(state(200.0, 200.0), "Coupon Edited", "Balance changed from 200.0 to 100.0", day.plusSeconds(2)),
                        entry(state(200.0, 200.0), "Coupon Used", "100.0", day.plusSeconds(2)),
                        entry(state(100.0, 100.0), "Coupon Used", "60.0", day.plusSeconds(7)),
                        entry(state(40.0, 100.0), "Coupon Edited", "Balance changed from 40.0 to 140.0", day.plusSeconds(39)),
                        entry(state(140.0, 200.0), "Coupon Used", "140.0", day.plusDays(1)),
                )
                .forEach { db.couponHistoryDao().insert(it) }
        assertSpent(200.0)
    }

    @Test
    fun `an old edit that recorded spending by hand counts once`() = runBlocking {
        val day = LocalDateTime.of(2026, 10, 12, 21, 50)
        val id = db.couponDao().insertAll(card(700.0).copy(currentValue = 0.0, isArchived = true)).first()
        fun state(left: Double) = card(700.0).copy(id = id, currentValue = left)
        listOf(
                        entry(state(700.0), "Coupon Edited", "Balance changed from 700.0 to 27.0", day),
                        entry(state(700.0), "Coupon Used", "673.0", day),
                        entry(state(27.0), "Coupon Used", "27.0", day.plusDays(41)),
                )
                .forEach { db.couponHistoryDao().insert(it) }
        assertSpent(700.0)
        assertEquals(mapOf(YearMonth.of(2026, 10) to 673.0, YearMonth.of(2026, 11) to 27.0), months())
    }

    @Test
    fun `a purchase just after midnight belongs to the month on the clock`() = runBlocking {
        val id = db.couponDao().insertAll(card(50.0).copy(currentValue = 40.0)).first()
        db.couponHistoryDao().insert(entry(card(50.0).copy(id = id), "Coupon Used", "10.0", LocalDateTime.of(2026, 12, 1, 0, 30)))
        assertEquals(mapOf(YearMonth.of(2026, 12) to 10.0), months())
    }

    @Test
    fun `pending and single-use coupons are not spending`() = runBlocking {
        val pending = repository.insert(card(100.0).copy(isPending = true))
        repository.update(get(pending).copy(currentValue = 20.0))
        val single = repository.insert(card(1.0).copy(isOneTime = true))
        repository.use(get(single), 1.0)
        assertSpent(0.0)
    }
}
