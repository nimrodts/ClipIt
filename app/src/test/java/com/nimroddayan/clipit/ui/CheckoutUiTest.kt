package com.nimroddayan.clipit.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nimroddayan.clipit.data.model.Coupon
import com.nimroddayan.clipit.ui.components.CouponCardContent
import com.nimroddayan.clipit.ui.components.CouponSheetBody
import com.nimroddayan.clipit.ui.components.CouponSheetHeader
import com.nimroddayan.clipit.ui.components.PendingCouponCard
import com.nimroddayan.clipit.ui.components.RedeemPass
import com.nimroddayan.clipit.ui.theme.ClipItTheme
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The size and text scale of a large phone. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi", fontScale = 1.15f)
class CheckoutUiTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private val expiry = LocalDate.now().plusYears(5).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val card =
            Coupon(id = 1, name = "חנות לדוגמה", currentValue = 93.0, initialValue = 300.0, expirationDate = expiry, categoryId = null, redeemCode = "12345-678")

    @Test
    fun `the quick amounts and the button stay above the keyboard`() {
        val focus = mutableIntStateOf(0)
        lateinit var view: android.view.View
        rule.setContent {
            view = LocalView.current
            ClipItTheme {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                    CouponSheetHeader(card, null, "₪", onDone = {})
                    CouponSheetBody(card, "₪", focus.intValue, {}, {}, {}, {}, {}, {}, {}, Modifier.weight(1f))
                }
            }
        }
        val keyboard = with(rule.density) { 337.dp.roundToPx() }

        focus.intValue = 1
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()
        rule.onNode(hasSetTextAction()).assertIsFocused()
        rule.runOnUiThread {
            val insets = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, keyboard)).build()
            ViewCompat.dispatchApplyWindowInsets(view, insets)
        }
        rule.waitForIdle()

        for (label in listOf("₪25", "All ₪93.00")) rule.onNodeWithText(label).assertHeightIsAtLeast(48.dp)
        val top = rule.onRoot().getUnclippedBoundsInRoot().bottom - 337.dp
        for (label in listOf("₪25", "All ₪93.00", "Use amount")) {
            val bounds = rule.onNodeWithText(label).getUnclippedBoundsInRoot()
            assertTrue("$label ends at ${bounds.bottom}, the keyboard starts at $top", bounds.bottom <= top)
        }
    }

    @Test
    fun `the pass shows the balance and leads to recording the amount`() {
        val events = mutableListOf<String>()
        rule.setContent {
            ClipItTheme { RedeemPass(card, null, null, "₪", { events += "use" }, { events += "redeem" }, { events += "closed" }) }
        }
        rule.onNodeWithText("₪93.00").assertIsDisplayed()
        rule.onNodeWithText("Record amount used").assertIsDisplayed().performClick()
        rule.waitForIdle()
        assertEquals(listOf("closed", "use"), events)
    }

    @Test
    fun `a single-use pass can be marked as redeemed`() {
        val events = mutableListOf<String>()
        rule.setContent {
            ClipItTheme { RedeemPass(card.copy(isOneTime = true), null, null, "₪", { events += "use" }, { events += "redeem" }, { events += "closed" }) }
        }
        rule.onNodeWithText("Mark as redeemed").performClick()
        rule.waitForIdle()
        assertEquals(listOf("closed", "redeem"), events)
    }

    @Test
    fun `a pending coupon with missing details opens the editor instead of being added`() {
        val events = mutableListOf<String>()
        val pending = card.copy(isPending = true, initialValue = 0.0, currentValue = 0.0, expirationDate = 0L, sourceSender = "ShopCo", sourceSms = "הקוד שלך 12345-678")
        rule.setContent {
            ClipItTheme { PendingCouponCard(pending, null, "₪", false, { events += "add" }, {}, { events += "edit" }, {}) }
        }
        rule.onNodeWithText("Value and expiration date not found").assertIsDisplayed()
        rule.onNodeWithText("Fill in").performClick()
        assertEquals(listOf("edit"), events)
    }

    @Test
    fun `the original value lines up with the balance above it`() {
        rule.setContent { ClipItTheme { Column(Modifier.background(MaterialTheme.colorScheme.surface)) { CouponCardContent(card, null, "₪") } } }
        val balance = rule.onNodeWithText("₪93.00").getUnclippedBoundsInRoot()
        val original = rule.onNodeWithText("of ₪300").getUnclippedBoundsInRoot()
        assertEquals(balance.right.value, original.right.value, 1f)
        rule.onNodeWithText("Until", substring = true).assertIsDisplayed()
    }
}
