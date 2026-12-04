package com.nimroddayan.clipit.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.os.Build

private const val PREFERENCES = "theme_prefs"
private const val IS_DARK = "is_dark_theme"

/** The theme chosen in Settings. It is the app's own choice and doesn't follow the phone. */
object NightMode {
    fun isDark(context: Context): Boolean =
            context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).getBoolean(IS_DARK, false)

    fun save(context: Context, isDark: Boolean) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit().putBoolean(IS_DARK, isDark).apply()
        tellAndroid(context, isDark)
    }

    /**
     * Android remembers this and draws the start screen to match, before any of the app's code runs.
     * Without it the start screen follows the phone, and flashes when the two differ.
     */
    fun tellAndroid(context: Context, isDark: Boolean = isDark(context)) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        context.getSystemService(UiModeManager::class.java)
                ?.setApplicationNightMode(if (isDark) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO)
    }
}
