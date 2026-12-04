package com.nimroddayan.clipit.ui

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nimroddayan.clipit.CouponApplication
import com.nimroddayan.clipit.MainActivity
import com.nimroddayan.clipit.data.ai.AiStatus
import com.nimroddayan.clipit.data.db.AppDatabase
import com.nimroddayan.clipit.data.model.Coupon
import com.nimroddayan.clipit.worker.CouponNotifier
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
class NotificationTest {
    private val app = ApplicationProvider.getApplicationContext<CouponApplication>()
    private var scenario: ActivityScenario<MainActivity>? = null

    @get:Rule(order = 0)
    val database =
            object : ExternalResource() {
                override fun before() = app.resetDependencies()

                override fun after() {
                    scenario?.close()
                    shadowOf(Looper.getMainLooper()).idle()
                    AppDatabase.destroyInstance()
                    app.resetDependencies()
                }
            }

    @get:Rule(order = 1) val rule = createEmptyComposeRule()

    private val found =
            Coupon(name = "Fox", currentValue = 50.0, initialValue = 50.0, expirationDate = 1_950_000_000_000L, categoryId = null, redeemCode = "F1", isPending = true, sourceSender = "ShopCo", sourceSms = "Your card")

    private fun notifications(): List<Notification> =
            shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications

    private fun waitFor(text: String) =
            rule.waitUntil(8000) {
                shadowOf(Looper.getMainLooper()).idle()
                rule.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
            }

    @Test
    fun `the text says what happened and what to do`() {
        assertEquals("From ShopCo. Tap to check and add it.", CouponNotifier.text(found, false))
        assertEquals("From ShopCo. The AI has read it now. Tap to check and add it.", CouponNotifier.text(found, true))
        assertEquals("From ShopCo. Some details weren’t in the message. Tap to fill them in.", CouponNotifier.text(found.copy(expirationDate = 0L), false))
        assertEquals("The AI couldn’t read it. Tap to fill in the details.", CouponNotifier.text(found.copy(name = "ShopCo", aiStatus = AiStatus.FAILED), false))
        assertEquals("New coupon: Fox", CouponNotifier.title(found))
    }

    @Test
    fun `each coupon has one notification that opens that coupon`() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        CouponNotifier.show(app, found.copy(id = 7))
        CouponNotifier.show(app, found.copy(id = 8, name = "Other"))
        CouponNotifier.show(app, found.copy(id = 7), wasRetried = true)
        assertEquals(2, notifications().size)

        val opened = notifications().map { shadowOf(it.contentIntent).savedIntent.getLongExtra("coupon_id", -1) }
        assertEquals(setOf(7L, 8L), opened.toSet())
        assertNotEquals(0, notifications().first().color)

        CouponNotifier.cancel(app, 7)
        assertEquals(1, notifications().size)
    }

    @Test
    fun `tapping a found coupon opens it to check and add`() {
        val id = runBlocking { app.couponRepository.insert(found) }
        scenario = ActivityScenario.launch(MainActivity.openCoupon(app, id))
        waitFor("Check and add")
        rule.onNodeWithText("Check and add").assertIsDisplayed()
    }

    @Test
    fun `a notification for a coupon that was dismissed says so`() {
        scenario = ActivityScenario.launch(MainActivity.openCoupon(app, 999))
        waitFor("That coupon isn’t here anymore")
    }

    @Test
    fun `an already added coupon opens its own sheet, also while the app is running`() {
        val id = runBlocking { app.couponRepository.insert(found.copy(isPending = false)) }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor("Fox")
        scenario!!.onActivity { activity ->
            MainActivity::class.java.getDeclaredMethod("onNewIntent", android.content.Intent::class.java).apply { isAccessible = true }.invoke(activity, MainActivity.openCoupon(app, id))
        }
        waitFor("REDEEM CODE")
        assertTrue(rule.onAllNodes(hasText("F1")).fetchSemanticsNodes().isNotEmpty())
    }
}
