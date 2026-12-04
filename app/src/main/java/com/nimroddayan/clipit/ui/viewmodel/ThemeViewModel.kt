package com.nimroddayan.clipit.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import com.nimroddayan.clipit.ui.theme.NightMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class ThemeViewModel(context: Context) : ViewModel() {
    private val appContext = context.applicationContext

    private val _isDarkTheme = MutableStateFlow(NightMode.isDark(appContext))
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme

    fun setTheme(isDark: Boolean) {
        NightMode.save(appContext, isDark)
        _isDarkTheme.value = isDark
    }
}
