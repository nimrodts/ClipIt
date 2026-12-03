package com.nimroddayan.clipit.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nimroddayan.clipit.data.db.AppDatabase
import com.nimroddayan.clipit.data.model.Coupon
import com.nimroddayan.clipit.data.model.CouponHistory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Undoing one history entry must reverse only that entry. */
@RunWith(AndroidJUnit4::class)
class HistoryUndoTest {
    private val db =
            Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
                    .allowMainThreadQueries()
                    .build()
    private val repository = CouponRepository(db.couponDao(), db.couponHistoryDao())
    private var id = 0L

    @After fun close() = db.close()

    private suspend fun start(value: Double = 300.0) {
        id = repository.insert(Coupon(name = "Card", currentValue = value, initialValue = value, expirationDate = 1L, categoryId = null, redeemCode = "C1"))
    }

    private suspend fun now() = db.couponDao().getCouponById(id)!!

    private suspend fun entries() = db.couponHistoryDao().getHistoryForCoupon(id).first().sortedBy { it.id }

    private suspend fun entry(action: String) = entries().first { it.action == action }

    private suspend fun canUndo(entry: CouponHistory) = HistoryUndo.plan(entry, now(), entries()) != null

    @Test
    fun `undoing an edit keeps the uses that came after it`() = runBlocking {
        start()
        repository.update(now().copy(name = "Wrong name"))
        repository.use(now(), 95.0)
        repository.use(now(), 112.0)

        repository.undo(entry("Coupon Edited"))

        assertEquals("Card", now().name)
        assertEquals(93.0, now().currentValue, 0.001)
    }

    @Test
    fun `undoing a balance correction moves the balance by that correction`() = runBlocking {
        start()
        repository.update(now().copy(currentValue = 250.0))
        repository.use(now(), 100.0)

        repository.undo(entry("Coupon Edited"))

        assertEquals(200.0, now().currentValue, 0.001)
    }

    @Test
    fun `undoing in any order gives the same balance`() = runBlocking {
        start(100.0)
        repository.use(now(), 50.0)
        repository.update(now().copy(currentValue = 40.0))

        repository.undo(entry("Coupon Used"))
        assertEquals(90.0, now().currentValue, 0.001)
        repository.undo(entry("Coupon Edited"))
        assertEquals(100.0, now().currentValue, 0.001)
    }

    @Test
    fun `a field changed again later is left alone`() = runBlocking {
        start()
        repository.update(now().copy(name = "Second", redeemCode = "C2"))
        repository.update(now().copy(name = "Third"))

        repository.undo(entry("Coupon Edited"))

        assertEquals("Third", now().name)
        assertEquals("C1", now().redeemCode)
    }

    @Test
    fun `undoing the use that emptied a coupon brings it back to the list`() = runBlocking {
        start(50.0)
        repository.use(now(), 50.0)
        assertTrue(now().isArchived)
        assertFalse("archiving follows from the use", canUndo(entry("Coupon Archived")))

        repository.undo(entry("Coupon Used"))

        assertFalse(now().isArchived)
        assertEquals(50.0, now().currentValue, 0.001)
        assertEquals(listOf("Coupon Created", "Undone: Coupon Used", "Undone: Coupon Archived"), entries().map { it.action })
    }

    @Test
    fun `undoing an archive keeps the balance`() = runBlocking {
        start()
        repository.use(now(), 100.0)
        repository.archive(now())

        repository.undo(entry("Coupon Archived"))

        assertFalse(now().isArchived)
        assertEquals(200.0, now().currentValue, 0.001)
    }

    @Test
    fun `an entry can be undone once`() = runBlocking {
        start()
        repository.use(now(), 30.0)
        val use = entry("Coupon Used")

        repository.undo(use)
        repository.undo(use)

        assertEquals(300.0, now().currentValue, 0.001)
    }

    @Test
    fun `creation cannot be undone`() = runBlocking {
        start()
        assertFalse(canUndo(entry("Coupon Created")))
    }

    // Entries already on the phone, written by earlier versions.

    @Test
    fun `the old no-changes entry of an added SMS coupon cannot reset it to pending`() = runBlocking {
        start()
        val old =
                CouponHistory(couponId = id, action = "Coupon Edited", changeSummary = "No changes", couponState = Json.encodeToString(now().copy(isPending = true)))
        db.couponHistoryDao().insert(old)
        repository.use(now(), 207.0)

        val entry = entry("Coupon Edited")
        assertNull(HistoryUndo.plan(entry, now(), entries()))
        repository.undo(entry)
        assertFalse(now().isPending)
        assertEquals(93.0, now().currentValue, 0.001)
    }

    @Test
    fun `an old edit and its matching use are undone together, from either one`() = runBlocking {
        for (action in listOf("Coupon Edited", "Coupon Used")) {
            start(100.0)
            val state = Json.encodeToString(now())
            db.couponHistoryDao().insert(CouponHistory(couponId = id, action = "Coupon Edited", changeSummary = "Balance changed from 100.0 to 60.0", couponState = state))
            db.couponHistoryDao().insert(CouponHistory(couponId = id, action = "Coupon Used", changeSummary = "40.0", couponState = state))
            db.couponDao().update(now().copy(currentValue = 60.0))

            repository.undo(entry(action))

            assertEquals(100.0, now().currentValue, 0.001)
            assertTrue(entries().drop(1).all { it.isUndone })
            db.couponDao().delete(now())
        }
    }
}
