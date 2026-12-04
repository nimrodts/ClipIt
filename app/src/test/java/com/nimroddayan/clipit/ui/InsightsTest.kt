package com.nimroddayan.clipit.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nimroddayan.clipit.data.model.CategorySpending
import com.nimroddayan.clipit.data.model.Coupon
import com.nimroddayan.clipit.data.model.MonthlySpending
import com.nimroddayan.clipit.ui.screen.InsightsContent
import com.nimroddayan.clipit.ui.theme.ClipItTheme
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
class InsightsTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private val day = 86_400_000L
    private val months = listOf(MonthlySpending("2026-11", 469.0), MonthlySpending("2026-12", 248.0))
    private val categories = listOf(CategorySpending("Food", "#ff9800", 717.0))

    private fun card(balance: Double, daysLeft: Int = 900) =
            Coupon(id = daysLeft.toLong(), name = "Card $daysLeft", currentValue = balance, initialValue = balance, expirationDate = System.currentTimeMillis() + daysLeft * day, categoryId = null)

    private fun show(coupons: List<Coupon>, spent: Double = 717.0, months: List<MonthlySpending> = this.months, categories: List<CategorySpending> = this.categories) =
            rule.setContent { ClipItTheme { InsightsContent(coupons, spent, categories, months, "₪") } }

    private fun scrollTo(text: String) = rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(text))

    @Test
    fun `choosing a month shows its amount`() {
        show(listOf(card(419.0)))
        rule.onNodeWithText("₪248.00").assertIsDisplayed()
        rule.onNodeWithContentDescription("November 2026, ₪469.00").performClick().assertIsSelected()
        rule.onNodeWithText("₪469.00").assertIsDisplayed()
        rule.onNodeWithText("November 2026").assertIsDisplayed()
    }

    @Test
    fun `expiring coupons are listed only when there are some`() {
        show(listOf(card(419.0)))
        rule.onNodeWithText("Nothing expires in the next 30 days.").assertIsDisplayed()
        rule.onNodeWithText("Expiring in the next 30 days").assertDoesNotExist()
    }

    @Test
    fun `a coupon expiring soon is named`() {
        show(listOf(card(419.0), card(20.0, daysLeft = 3)))
        rule.onNodeWithText("Card 3").assertIsDisplayed()
        rule.onNodeWithText("Nothing expires in the next 30 days.").assertDoesNotExist()
    }

    @Test
    fun `an empty wallet shows no empty charts`() {
        show(emptyList(), spent = 0.0, months = months.map { it.copy(totalSpent = 0.0) }, categories = emptyList())
        rule.onNodeWithText("₪0.00").assertIsDisplayed()
        rule.onNodeWithText("No coupons").assertIsDisplayed()
        rule.onNodeWithText("Spent per month").assertDoesNotExist()
        rule.onNodeWithText("Spent by category").assertDoesNotExist()
    }

    @Test
    @Config(fontScale = 1.8f)
    fun `a large balance in a large font is not cut off`() {
        show(listOf(card(1_234_567.89)))
        val layouts = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText("₪1,234,567.89").fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
        assertFalse(layouts.single().didOverflowWidth)
    }

    @Test
    fun `the table repeats the chart`() {
        show(listOf(card(419.0)))
        scrollTo("Show as table")
        rule.onNodeWithText("Show as table").performClick()
        rule.onNodeWithText("Hide table").assertExists()
        rule.onNodeWithText("₪469.00").assertExists()
    }
}
