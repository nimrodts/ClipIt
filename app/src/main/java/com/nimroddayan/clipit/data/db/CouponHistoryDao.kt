package com.nimroddayan.clipit.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.nimroddayan.clipit.data.model.ArchiveDates
import com.nimroddayan.clipit.data.model.CouponHistory
import kotlinx.coroutines.flow.Flow

@Dao
interface CouponHistoryDao {
    @Insert suspend fun insert(couponHistory: CouponHistory)

    @Query("SELECT * FROM coupon_history WHERE couponId = :couponId ORDER BY timestamp DESC")
    fun getHistoryForCoupon(couponId: Long): Flow<List<CouponHistory>>

    @Query("SELECT * FROM coupon_history") fun getAll(): Flow<List<CouponHistory>>

    @Query("DELETE FROM coupon_history WHERE couponId = :couponId AND timestamp >= :since")
    suspend fun deleteSince(couponId: Long, since: Long)

    /** When each archived coupon was last used and last archived. */
    @Query(
            "SELECT ch.couponId AS couponId, MAX(CASE WHEN ch.action = 'Coupon Used' THEN ch.timestamp END) AS lastUsed, MAX(CASE WHEN ch.action = 'Coupon Archived' THEN ch.timestamp END) AS lastArchived FROM coupon_history ch JOIN coupon co ON ch.couponId = co.id WHERE co.isArchived = 1 GROUP BY ch.couponId"
    )
    fun getArchiveDates(): Flow<List<ArchiveDates>>

    @Delete suspend fun delete(couponHistory: CouponHistory)

    @Update suspend fun update(entries: List<CouponHistory>)
}


