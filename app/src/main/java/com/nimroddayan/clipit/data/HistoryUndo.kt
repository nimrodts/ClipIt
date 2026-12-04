package com.nimroddayan.clipit.data

import com.nimroddayan.clipit.data.model.Coupon
import com.nimroddayan.clipit.data.model.CouponHistory
import kotlin.math.abs
import kotlinx.serialization.json.Json

/** The actions written to a coupon's history. Stored as text, so existing values must not change. */
object HistoryAction {
    const val CREATED = "Coupon Created"
    const val EDITED = "Coupon Edited"
    const val USED = "Coupon Used"
    const val ARCHIVED = "Coupon Archived"
    const val UNARCHIVED = "Coupon Unarchived"

    /** Prefix of an entry that was undone. It stays in the timeline but no longer counts. */
    const val UNDONE_PREFIX = "Undone: "

    const val NO_CHANGES = "No changes"
    const val AUTO_ARCHIVED = "Coupon automatically archived after being fully used."
}

val CouponHistory.isUndone: Boolean
    get() = action.startsWith(HistoryAction.UNDONE_PREFIX)

/** The result of undoing one history entry: the coupon afterwards, and the entries it cancels. */
data class HistoryUndoResult(val coupon: Coupon, val undoneEntries: List<CouponHistory>)

/**
 * Reverses a single history entry against the coupon as it is now, so everything that happened after
 * that entry is kept.
 */
object HistoryUndo {
    private val BalanceChange = Regex("""Balance changed from (-?[0-9.E]+) to (-?[0-9.E]+)""")

    /** Older versions wrote an edit and its matching "used" entry together, this close in time. */
    private const val PAIR_WINDOW_MILLIS = 2_000L

    /**
     * What undoing [entry] would do, or null if it can't be undone.
     *
     * @param history all entries of this coupon, in any order.
     */
    fun plan(entry: CouponHistory, current: Coupon, history: List<CouponHistory>): HistoryUndoResult? {
        val ordered = history.sortedBy { it.id }
        val result =
                when (entry.action) {
                    HistoryAction.USED -> {
                        val edit = ordered.firstOrNull { it.action == HistoryAction.EDITED && isPair(it, entry) }
                        if (edit != null) undoEdit(edit, current, ordered) else undoUse(entry, current, ordered)
                    }
                    HistoryAction.EDITED -> undoEdit(entry, current, ordered)
                    HistoryAction.ARCHIVED ->
                            // After a full use, the use is what should be undone, not the archiving.
                            if (current.isArchived && current.currentValue > 0 && entry.changeSummary != HistoryAction.AUTO_ARCHIVED)
                                    HistoryUndoResult(current.copy(isArchived = false), listOf(entry))
                            else null
                    HistoryAction.UNARCHIVED ->
                            if (!current.isArchived) HistoryUndoResult(current.copy(isArchived = true), listOf(entry))
                            else null
                    else -> null
                }
        return result?.takeIf { it.coupon != current }
    }

    private fun undoUse(entry: CouponHistory, current: Coupon, ordered: List<CouponHistory>): HistoryUndoResult? {
        val amount = entry.changeSummary.toDoubleOrNull() ?: return null
        return bringBackIfEmptied(entry, current, withBalance(current, current.currentValue + amount), ordered)
    }

    private fun undoEdit(entry: CouponHistory, current: Coupon, ordered: List<CouponHistory>): HistoryUndoResult? {
        // Adding a pending coupon used to be logged as an edit without changes.
        if (entry.changeSummary == HistoryAction.NO_CHANGES) return null
        val before = decode(entry) ?: return null
        val pair = ordered.firstOrNull { it.action == HistoryAction.USED && isPair(entry, it) }
        val after =
                ordered.firstOrNull { it.id > entry.id && it.id != pair?.id && it.couponState != null }?.let(::decode)
                        ?: current

        // Put a field back only if this edit changed it and nothing has changed it since.
        fun <T> reverted(field: (Coupon) -> T): T =
                if (field(before) != field(after) && field(current) == field(after)) field(before) else field(current)

        val fields =
                current.copy(
                        name = reverted { it.name },
                        initialValue = reverted { it.initialValue },
                        expirationDate = reverted { it.expirationDate },
                        categoryId = reverted { it.categoryId },
                        redeemCode = reverted { it.redeemCode },
                        redemptionUrl = reverted { it.redemptionUrl },
                        isOneTime = reverted { it.isOneTime },
                )
        // The balance moves by the amount the edit moved it, so later uses still count.
        val delta =
                balanceChange(entry)?.let { (from, to) -> from - to } ?: 0.0
        val result = bringBackIfEmptied(entry, current, withBalance(fields, fields.currentValue + delta), ordered)
        return if (pair == null) result else result.copy(undoneEntries = result.undoneEntries + pair)
    }

    /** A coupon that was archived because it was empty returns to the list once it has money again. */
    private fun bringBackIfEmptied(
            entry: CouponHistory,
            current: Coupon,
            changed: Coupon,
            ordered: List<CouponHistory>
    ): HistoryUndoResult {
        val wasEmptied = current.isArchived && current.currentValue <= 0.0 && changed.currentValue > 0.0
        if (!wasEmptied) return HistoryUndoResult(changed, listOf(entry))
        val archiving = ordered.filter { it.id > entry.id && it.action == HistoryAction.ARCHIVED }
        return HistoryUndoResult(changed.copy(isArchived = false), listOf(entry) + archiving)
    }

    /** Rounded to cents, and never below zero or above what the coupon was worth. */
    private fun withBalance(coupon: Coupon, balance: Double): Coupon =
            coupon.copy(currentValue = (Math.round(balance * 100) / 100.0).coerceIn(0.0, maxOf(0.0, coupon.initialValue)))

    /** The balance before and after an edit, or null if it didn't change. */
    internal fun balanceChange(edit: CouponHistory): Pair<Double, Double>? {
        val (from, to) = BalanceChange.find(edit.changeSummary)?.destructured ?: return null
        return Pair(from.toDoubleOrNull() ?: return null, to.toDoubleOrNull() ?: return null)
    }

    /** Whether [use] was written by the same save as [edit]. */
    internal fun isPair(edit: CouponHistory, use: CouponHistory): Boolean =
            use.id == edit.id + 1 &&
                    use.couponState != null &&
                    use.couponState == edit.couponState &&
                    abs(use.timestamp - edit.timestamp) <= PAIR_WINDOW_MILLIS &&
                    BalanceChange.containsMatchIn(edit.changeSummary)

    /** The coupon as it was just before [entry]. */
    internal fun decode(entry: CouponHistory): Coupon? =
            entry.couponState?.let { state -> runCatching { StateJson.decodeFromString<Coupon>(state) }.getOrNull() }

    private val StateJson = Json { ignoreUnknownKeys = true }
}
