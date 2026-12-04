package com.nimroddayan.clipit

import android.content.Context
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import com.nimroddayan.clipit.ui.theme.ClipItTheme
import com.nimroddayan.clipit.ui.theme.Ground
import com.nimroddayan.clipit.ui.theme.GroundDark
import com.nimroddayan.clipit.ui.theme.NightMode

class MainActivity : ComponentActivity() {
    /** The coupon a tapped notification is about, until Home has opened it. */
    private var couponToOpen by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val isDark = NightMode.isDark(this)
        NightMode.tellAndroid(this, isDark)
        window.setBackgroundDrawable(ColorDrawable((if (isDark) GroundDark else Ground).toArgb()))
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Only a fresh start acts on the intent. Android hands the same one back after a rotation, and when
        // the app is reopened from the recent apps list.
        val isFresh = savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0
        if (isFresh) couponToOpen = intent.couponId()
        val destination = if (isFresh) intent.getStringExtra("destination") else null
        setContent {
            ClipItTheme(darkTheme = isDark) {
                App(application as CouponApplication, destination, couponToOpen, onCouponOpened = { couponToOpen = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.couponId()?.let { couponToOpen = it }
    }

    private fun Intent.couponId(): Long? = getLongExtra(EXTRA_COUPON_ID, -1L).takeIf { it > 0 }

    companion object {
        private const val EXTRA_COUPON_ID = "coupon_id"

        /** Opens the app on one coupon, keeping whatever is open in it if it is already running. */
        fun openCoupon(context: Context, couponId: Long): Intent =
                Intent(context, MainActivity::class.java)
                        .putExtra(EXTRA_COUPON_ID, couponId)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}
