package com.nimroddayan.clipit.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.nimroddayan.clipit.data.model.CategorySpending
import com.nimroddayan.clipit.data.model.Coupon
import kotlinx.coroutines.flow.Flow

@Dao
interface CouponDao {
    @Query("SELECT * FROM coupon WHERE isArchived = 0 AND isPending = 0")
    fun getAll(): Flow<List<Coupon>>

    @Query("SELECT * FROM coupon WHERE isPending = 1") fun getPendingCoupons(): Flow<List<Coupon>>

    @Query("SELECT * FROM coupon WHERE id = :couponId")
    suspend fun getCouponById(couponId: Long): Coupon?

    @Query("SELECT * FROM coupon WHERE redeemCode = :redeemCode")
    suspend fun getCouponByRedeemCode(redeemCode: String): Coupon?

    @Query("SELECT * FROM coupon WHERE id = :couponId")
    fun getCouponByIdFlow(couponId: Long): Flow<Coupon?>

    @Query("SELECT * FROM coupon WHERE isArchived = 1 AND isPending = 0")
    fun getArchived(): Flow<List<Coupon>>

    // Spending comes from recorded uses, the same source as the monthly chart, so correcting a
    // coupon's value isn't counted as money spent.
    @Query(
            "SELECT IFNULL(SUM(CAST(ch.changeSummary AS REAL)), 0) FROM coupon_history ch JOIN coupon co ON ch.couponId = co.id WHERE ch.action = 'Coupon Used' AND co.isOneTime = 0 AND co.isPending = 0"
    )
    fun getTotalSpent(): Flow<Double>

    @Query(
            "SELECT IFNULL(c.name, 'Uncategorized') as name, IFNULL(c.colorHex, '#808080') as colorHex, SUM(CAST(ch.changeSummary AS REAL)) as totalSpent FROM coupon_history ch JOIN coupon co ON ch.couponId = co.id LEFT JOIN category c ON co.categoryId = c.id WHERE ch.action = 'Coupon Used' AND co.isOneTime = 0 AND co.isPending = 0 GROUP BY c.name, c.colorHex"
    )
    fun getSpendingByCategory(): Flow<List<CategorySpending>>

    @Query("UPDATE coupon SET categoryId = :newCategoryId WHERE categoryId = :oldCategoryId")
    suspend fun updateCategoryForCoupons(oldCategoryId: Long, newCategoryId: Long?)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(vararg coupons: Coupon): List<Long>

    @Delete suspend fun delete(coupon: Coupon)

    @Query("DELETE FROM coupon") suspend fun clearAll()

    @Update suspend fun update(coupon: Coupon)
}
