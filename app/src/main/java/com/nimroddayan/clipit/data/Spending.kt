package com.nimroddayan.clipit.data

import com.nimroddayan.clipit.data.model.Coupon
import com.nimroddayan.clipit.data.model.CouponHistory
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/**
 * When money was spent, read from the history.
 *
 * What was spent from a coupon is its value minus what is left on it. So an edit that only lowers what is
 * left records spending, while one that corrects the value and the balance together does not. The months
 * add up to the same total as the coupons do.
 */
object Spending {
    /** @param coupons the coupons that count; history of any other is ignored. */
    fun byMonth(coupons: List<Coupon>, history: List<CouponHistory>, zone: ZoneId = ZoneId.systemDefault()): Map<YearMonth, Double> {
        val entriesByCoupon = history.groupBy { it.couponId }
        val months = mutableMapOf<YearMonth, Double>()
        for (coupon in coupons) {
            val entries = entriesByCoupon[coupon.id].orEmpty().sortedBy { it.id }
            for (entry in entries) {
                val spent = spentIn(entry, entries, coupon)
                if (spent != 0.0) months.merge(YearMonth.from(Instant.ofEpochMilli(entry.timestamp).atZone(zone)), spent, Double::plus)
            }
        }
        return months
    }

    private fun spentIn(entry: CouponHistory, entries: List<CouponHistory>, current: Coupon): Double =
            when (entry.action) {
                HistoryAction.USED ->
                        // Older versions wrote a use next to an edit that lowered the balance; the edit covers it.
                        if (entries.any { it.action == HistoryAction.EDITED && HistoryUndo.isPair(it, entry) }) 0.0
                        else entry.changeSummary.toDoubleOrNull() ?: 0.0
                HistoryAction.EDITED -> spentByEdit(entry, entries, current)
                // Undone entries no longer count, and the rest don't move money.
                else -> 0.0
            }

    private fun spentByEdit(edit: CouponHistory, entries: List<CouponHistory>, current: Coupon): Double {
        val before = HistoryUndo.decode(edit)
        val (balanceBefore, balanceAfter) = HistoryUndo.balanceChange(edit) ?: (0.0 to 0.0)
        val valueBefore = before?.initialValue ?: return balanceBefore - balanceAfter
        // Older edits don't say how the value changed, but the next entry holds the coupon as they left it.
        val after = entries.firstOrNull { it.id > edit.id && !HistoryUndo.isPair(edit, it) && it.couponState != null }
        val valueAfter = (after?.let(HistoryUndo::decode) ?: current).initialValue
        return (balanceBefore - balanceAfter) - (valueBefore - valueAfter)
    }
}
