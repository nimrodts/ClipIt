package com.nimroddayan.clipit.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nimroddayan.clipit.data.CouponRepository
import com.nimroddayan.clipit.data.HistoryUndo
import com.nimroddayan.clipit.data.db.CouponHistoryDao
import com.nimroddayan.clipit.data.model.Coupon
import com.nimroddayan.clipit.data.model.CouponHistory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The coupon as it is, and as it would be after an undo. */
data class UndoPreview(val before: Coupon, val after: Coupon)

class HistoryViewModel(
        private val couponHistoryDao: CouponHistoryDao,
        private val couponRepository: CouponRepository,
        private val userPreferencesRepository: com.nimroddayan.clipit.data.UserPreferencesRepository
) : ViewModel() {
    val currencySymbol: StateFlow<String> =
            userPreferencesRepository
                    .selectedCurrency
                    .map { code ->
                        com.nimroddayan.clipit.data.model.Currency.fromCode(code).symbol
                    }
                    .stateIn(
                            scope = viewModelScope,
                            started = SharingStarted.WhileSubscribed(5000),
                            initialValue = "₪"
                    )

    private val couponId = MutableStateFlow(-1L)

    val history: StateFlow<List<CouponHistory>> =
            couponId
                    .flatMapLatest { couponId -> couponHistoryDao.getHistoryForCoupon(couponId) }
                    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val coupon: StateFlow<Coupon?> =
            couponId
                    .flatMapLatest { couponRepository.getCouponByIdFlow(it) }
                    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** What undoing each entry would do to the coupon, by entry id. Entries that can't be undone are absent. */
    val undoPlans: StateFlow<Map<Long, UndoPreview>> =
            combine(coupon, history) { current, entries ->
                        if (current == null) emptyMap()
                        else
                                entries.mapNotNull { entry ->
                                            HistoryUndo.plan(entry, current, entries)?.let {
                                                entry.id to UndoPreview(before = current, after = it.coupon)
                                            }
                                        }
                                        .toMap()
                    }
                    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    fun setCouponId(couponId: Long) {
        this.couponId.value = couponId
    }

    fun undo(operation: CouponHistory) {
        viewModelScope.launch { couponRepository.undo(operation) }
    }

    suspend fun getCoupon(couponId: Long): Coupon? {
        return couponRepository.getCouponById(couponId)
    }
}
