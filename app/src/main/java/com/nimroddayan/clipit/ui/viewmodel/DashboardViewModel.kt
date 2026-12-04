package com.nimroddayan.clipit.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nimroddayan.clipit.data.Spending
import com.nimroddayan.clipit.data.UserPreferencesRepository
import com.nimroddayan.clipit.data.db.AppDatabase
import com.nimroddayan.clipit.data.model.CategorySpending
import com.nimroddayan.clipit.data.model.MonthlySpending
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class DashboardViewModel(db: AppDatabase, userPreferencesRepository: UserPreferencesRepository) :
        ViewModel() {
        private val couponDao = db.couponDao()
        private val couponHistoryDao = db.couponHistoryDao()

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

        val totalSpent: StateFlow<Double> =
                couponDao
                        .getTotalSpent()
                        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), 0.0)

        val spendingByCategory: StateFlow<List<CategorySpending>> =
                couponDao
                        .getSpendingByCategory()
                        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())

        val spendingByMonth: StateFlow<List<MonthlySpending>> =
                combine(couponDao.getSpendable(), couponHistoryDao.getAll()) { coupons, history ->
                                val spent = Spending.byMonth(coupons, history)
                                val thisMonth = YearMonth.now()
                                (5L downTo 0L).map { ago ->
                                        val month = thisMonth.minusMonths(ago)
                                        // A balance corrected upwards can outweigh a month's uses; the chart stops at zero.
                                        MonthlySpending(month.toString(), (spent[month] ?: 0.0).coerceAtLeast(0.0))
                                }
                        }
                        .flowOn(Dispatchers.Default)
                        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())
}
