package com.nimroddayan.clipit.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nimroddayan.clipit.MainActivity
import com.nimroddayan.clipit.R
import com.nimroddayan.clipit.data.ai.AiStatus
import com.nimroddayan.clipit.data.model.Coupon
import com.nimroddayan.clipit.data.model.needsDetails

/** Tells the user about a coupon found in an SMS. Each coupon has one notification; news about it replaces it. */
object CouponNotifier {
    private const val CHANNEL_ID = "coupon_channel"
    private const val TAG = "CouponNotifier"

    /** @param wasRetried the AI failed on this coupon before and has now read it. */
    fun show(context: Context, coupon: Coupon, wasRetried: Boolean = false) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
                        android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
        ) {
            android.util.Log.w(TAG, "Notification permission missing")
            return
        }
        val channel =
                NotificationChannel(CHANNEL_ID, "Coupons found in SMS", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "When ClipIt finds a coupon in a message"
                }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        val id = notificationId(coupon.id)
        val open =
                PendingIntent.getActivity(
                        context,
                        id, // One per coupon; with a shared one every notification would open the latest coupon.
                        MainActivity.openCoupon(context, coupon.id),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
        val text = text(coupon, wasRetried)
        val notification =
                NotificationCompat.Builder(context, CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_stat_clipit)
                        .setColor(ContextCompat.getColor(context, R.color.accent))
                        .setContentTitle(title(coupon))
                        .setContentText(text)
                        .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                        .setContentIntent(open)
                        .setAutoCancel(true)
                        .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    /** Takes the notification away once its coupon has been added or dismissed. */
    fun cancel(context: Context, couponId: Long) = NotificationManagerCompat.from(context).cancel(notificationId(couponId))

    private fun notificationId(couponId: Long): Int = couponId.toInt()

    internal fun title(coupon: Coupon): String = "New coupon: ${coupon.name}"

    internal fun text(coupon: Coupon, wasRetried: Boolean): String {
        // A coupon without a store is named after its sender, which the title then already says.
        val from = coupon.sourceSender?.takeIf { it.isNotBlank() && it != coupon.name }?.let { "From $it. " }.orEmpty()
        return from +
                when {
                    coupon.aiStatus == AiStatus.FAILED_RETRYING -> "The AI isn’t available. ClipIt will try again by itself."
                    coupon.aiStatus == AiStatus.FAILED -> "The AI couldn’t read it. Tap to fill in the details."
                    coupon.needsDetails -> "Some details weren’t in the message. Tap to fill them in."
                    wasRetried -> "The AI has read it now. Tap to check and add it."
                    else -> "Tap to check and add it."
                }
    }
}
