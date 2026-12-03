package com.nimroddayan.clipit.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nimroddayan.clipit.CouponApplication
import com.nimroddayan.clipit.data.UserPreferencesRepository
import com.nimroddayan.clipit.data.db.AppDatabase
import com.nimroddayan.clipit.data.gemini.DetectionMode
import com.nimroddayan.clipit.data.gemini.GeminiApiKeyRepository
import com.nimroddayan.clipit.data.model.Category
import com.nimroddayan.clipit.data.model.Coupon
import com.nimroddayan.clipit.ui.screen.AddCouponDialog
import com.nimroddayan.clipit.ui.screen.AiSettingsScreen
import com.nimroddayan.clipit.ui.screen.ArchivedCouponsScreen
import com.nimroddayan.clipit.ui.screen.CategoryManagementScreen
import com.nimroddayan.clipit.ui.theme.ClipItTheme
import com.nimroddayan.clipit.ui.viewmodel.CategoryViewModel
import com.nimroddayan.clipit.ui.viewmodel.CouponViewModel
import com.nimroddayan.clipit.ui.viewmodel.SettingsViewModel
import com.nimroddayan.clipit.ui.viewmodel.ViewModelFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
class SettingsScreensTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private val app = ApplicationProvider.getApplicationContext<CouponApplication>()
    private val keys = GeminiApiKeyRepository(app)
    private val factory
        get() = ViewModelFactory(app, app.couponRepository, keys, UserPreferencesRepository(app))

    @Before fun open() = app.resetDependencies()

    @After
    fun close() {
        AppDatabase.destroyInstance()
        app.resetDependencies()
    }

    /** Robolectric doesn't deliver touches to a bottom sheet's window, so its rows are used as a screen reader would. */
    private fun SemanticsNodeInteraction.activate() = performSemanticsAction(SemanticsActions.OnClick)

    /** The test runs on the main thread, so its work has to be let through while waiting. */
    private fun eventually(condition: () -> Boolean) =
            rule.waitUntil(5000) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                rule.waitForIdle()
                condition()
            }

    private fun waitFor(text: String) =
            rule.waitUntil(5000) { rule.onAllNodes(androidx.compose.ui.test.hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun `an AI choice is saved as soon as it is tapped`() {
        rule.setContent { ClipItTheme { AiSettingsScreen(factory.create(SettingsViewModel::class.java), {}) } }
        rule.onNodeWithText("Never use AI").performClick()
        eventually { runBlocking { keys.getDetectionMode.first() } == DetectionMode.REGEX_ONLY }
    }

    @Test
    fun `adding a coupon needs a name, a value and a date`() {
        rule.setContent {
            ClipItTheme {
                AddCouponDialog(CategoryViewModel(app.database), factory.create(CouponViewModel::class.java), { _, _ -> }, {}, {})
            }
        }
        rule.onNodeWithText("Fill in from copied message").assertIsDisplayed()
        rule.onNodeWithContentDescription("Name").performTextInput("Fox")
        rule.onNodeWithText("Initial value must be a number above zero.").performScrollTo().assertIsDisplayed()
        rule.onNodeWithContentDescription("Value").performTextInput("12,50")
        rule.onNodeWithText("Pick an expiration date.").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Add coupon").assertIsNotEnabled()
    }

    @Test
    fun `a category keeps its id when edited, and deleting takes two taps`() = runBlocking {
        val id = app.database.categoryDao().insert(Category(name = "Food", colorHex = "#ff9800", iconName = "Cafe"))
        val categories = CategoryViewModel(app.database)
        rule.setContent { ClipItTheme { CategoryManagementScreen(categories, {}) } }
        waitFor("Food")
        rule.onNodeWithText("Food").performClick()
        rule.onNodeWithContentDescription("Teal").activate()
        rule.onNodeWithText("Save").performScrollTo().activate()
        eventually { runBlocking { app.database.categoryDao().getAll().first().single().colorHex } == "#009688" }
        assertEquals(id, app.database.categoryDao().getAll().first().single().id)

        rule.onNodeWithText("Food").performClick()
        rule.onNodeWithText("Delete category").performScrollTo().activate()
        assertEquals(1, app.database.categoryDao().getAll().first().size)
        rule.onNodeWithText("Tap again to delete permanently").activate()
        eventually { runBlocking { app.database.categoryDao().getAll().first().isEmpty() } }
    }

    @Test
    fun `only an archived coupon with money left can be moved back`() = runBlocking {
        val repository = app.couponRepository
        suspend fun add(name: String, used: Double) {
            val id = repository.insert(Coupon(name = name, currentValue = 100.0, initialValue = 100.0, expirationDate = 1L, categoryId = null))
            repository.use(repository.getCouponById(id)!!, used)
            if (used < 100) repository.archive(repository.getCouponById(id)!!)
        }
        add("Empty card", 100.0)
        add("Half card", 50.0)
        rule.setContent { ClipItTheme { ArchivedCouponsScreen(app, {}, {}) } }
        waitFor("Empty card")

        rule.onNodeWithText("Empty card").performClick()
        rule.onNodeWithText("Edit coupon").assertIsDisplayed()
        rule.onNodeWithText("Move back to coupons").assertDoesNotExist()
        rule.runOnUiThread { org.robolectric.shadows.ShadowDialog.getLatestDialog().onBackPressed() }
        rule.waitForIdle()

        rule.onNodeWithText("Half card").performClick()
        rule.onNodeWithText("Move back to coupons").activate()
        eventually { runBlocking { repository.allCoupons.first().map { it.name } } == listOf("Half card") }
        rule.onNodeWithText("Undo").assertIsDisplayed()
        Unit
    }
}
