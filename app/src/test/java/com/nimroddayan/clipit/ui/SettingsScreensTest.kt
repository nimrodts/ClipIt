package com.nimroddayan.clipit.ui

import android.os.Looper
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nimroddayan.clipit.CouponApplication
import com.nimroddayan.clipit.data.CouponRepository
import com.nimroddayan.clipit.data.UserPreferencesRepository
import com.nimroddayan.clipit.data.db.CouponHistoryDao
import com.nimroddayan.clipit.data.db.AppDatabase
import com.nimroddayan.clipit.data.gemini.DetectionMode
import com.nimroddayan.clipit.data.gemini.GeminiApiKeyRepository
import com.nimroddayan.clipit.data.gemini.ModelOption
import com.nimroddayan.clipit.data.gemini.ModelTestResult
import com.nimroddayan.clipit.data.gemini.ModelTestStatus
import com.nimroddayan.clipit.ui.components.ModelPickerSheet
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
class SettingsScreensTest {
    private val app = ApplicationProvider.getApplicationContext<CouponApplication>()
    private val keys = GeminiApiKeyRepository(app)
    private val viewModels = ViewModelStore()

    /** Outside the compose rule, so the database closes only after everything reading it has stopped. */
    @get:Rule(order = 0)
    val database =
            object : ExternalResource() {
                override fun before() = app.resetDependencies()

                override fun after() {
                    viewModels.clear()
                    shadowOf(Looper.getMainLooper()).idle()
                    AppDatabase.destroyInstance()
                    app.resetDependencies()
                }
            }

    @get:Rule(order = 1) val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun <T : ViewModel> owned(viewModel: T): T = viewModel.also { viewModels.put(it.javaClass.name, it) }

    private fun couponViewModel(repository: CouponRepository = app.couponRepository) =
            owned(ViewModelFactory(app, repository, keys, UserPreferencesRepository(app)).create(CouponViewModel::class.java))

    private fun settingsViewModel() = owned(factory().create(SettingsViewModel::class.java))

    private fun categoryViewModel() = owned(CategoryViewModel(app.database))

    private fun factory() = ViewModelFactory(app, app.couponRepository, keys, UserPreferencesRepository(app))

    /** Robolectric doesn't deliver touches to a bottom sheet's window, so its rows are used as a screen reader would. */
    private fun SemanticsNodeInteraction.activate() = performSemanticsAction(SemanticsActions.OnClick)

    /** The test runs on the main thread, so its work has to be let through while waiting. */
    private fun eventually(condition: () -> Boolean) =
            rule.waitUntil(5000) {
                shadowOf(Looper.getMainLooper()).idle()
                rule.waitForIdle()
                condition()
            }

    private fun waitFor(text: String) =
            rule.waitUntil(5000) { rule.onAllNodes(androidx.compose.ui.test.hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun `an AI choice is saved as soon as it is tapped`() {
        val settings = settingsViewModel()
        rule.setContent { ClipItTheme { AiSettingsScreen(settings, {}) } }
        rule.onNodeWithText("Never use AI").performClick()
        eventually { runBlocking { keys.getDetectionMode.first() } == DetectionMode.REGEX_ONLY }
    }

    @Test
    fun `choosing a strategy does not change the width of its text`() {
        val settings = settingsViewModel()
        rule.setContent { ClipItTheme { AiSettingsScreen(settings, {}) } }
        fun size() =
                rule.onNodeWithText("Only likely coupons").fetchSemanticsNode().size to
                        rule.onNodeWithText("Recommended.", substring = true, useUnmergedTree = true).fetchSemanticsNode().size
        val whileSelected = size()
        rule.onNodeWithText("Never use AI").performClick()
        eventually { runBlocking { keys.getDetectionMode.first() } == DetectionMode.REGEX_ONLY }
        rule.waitForIdle()
        assertEquals(whileSelected, size())
    }

    @Test
    fun `the model list says which model is in use and why others fail`() {
        fun model(id: String) = ModelOption(id, "Model $id ($id)", available = true)
        fun tested(status: ModelTestStatus) = ModelTestResult(status, null, 0L)
        val chosen = mutableListOf<String>()
        rule.setContent {
            ClipItTheme {
                ModelPickerSheet(
                        options = listOf(model("a"), model("b"), model("c")),
                        selectedId = "b",
                        results = mapOf("a" to tested(ModelTestStatus.NO_FREE_QUOTA), "b" to tested(ModelTestStatus.WORKS)),
                        testingIds = emptySet(),
                        canTest = true,
                        onSelect = { chosen += it.id },
                        onTestAll = {},
                        onDismiss = {}
                )
            }
        }
        rule.onNodeWithText("Model b").assertIsDisplayed()
        rule.onNodeWithText("In use").assertIsDisplayed()
        rule.onNodeWithText("Not free with your key").assertIsDisplayed()
        rule.onNodeWithText("Model c").activate()
        assertEquals(listOf("c"), chosen)
    }

    @Test
    fun `adding a coupon needs a name, a value and a date`() {
        val categories = categoryViewModel()
        val coupons = couponViewModel()
        rule.setContent {
            ClipItTheme {
                AddCouponDialog(categories, coupons, { _, _ -> }, {}, {})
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
        val categories = categoryViewModel()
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
    fun `the archive is complete in its very first frame`() = runBlocking {
        val id = app.couponRepository.insert(Coupon(name = "Old card", currentValue = 100.0, initialValue = 100.0, expirationDate = 1L, categoryId = null))
        app.couponRepository.archive(app.couponRepository.getCouponById(id)!!)
        // Loaded in the background, as it is while the main screen is showing.
        val coupons = couponViewModel()
        val categories = categoryViewModel()
        rule.waitUntil(5000) {
            shadowOf(Looper.getMainLooper()).idle()
            coupons.archive.value != null && categories.loadedCategories.value != null
        }
        rule.mainClock.autoAdvance = false
        rule.setContent { ClipItTheme { ArchivedCouponsScreen(coupons, categories, {}, {}) } }
        rule.onNodeWithText("Old card").assertIsDisplayed()
        Unit
    }

    @Test
    fun `the archive appears once, already in order`() = runBlocking {
        val repository = app.couponRepository
        val names = (1..6).map { "Card $it" }
        for (name in names) {
            val id = repository.insert(Coupon(name = name, currentValue = 100.0, initialValue = 100.0, expirationDate = 1L, categoryId = null))
            repository.archive(repository.getCouponById(id)!!)
            Thread.sleep(5) // each archived strictly after the one before
        }
        val seen = mutableSetOf<List<String>>()
        rule.mainClock.autoAdvance = false
        // The dates arrive well after the coupons, as they can on a phone.
        val history = app.database.couponHistoryDao()
        val slowHistory =
                object : CouponHistoryDao by history {
                    override fun getArchiveDates() = history.getArchiveDates().onStart { delay(150) }.flowOn(Dispatchers.IO)
                }
        val slowRepository = CouponRepository(app.database.couponDao(), slowHistory)
        val coupons = couponViewModel(slowRepository)
        val categories = categoryViewModel()
        rule.setContent { ClipItTheme { ArchivedCouponsScreen(coupons, categories, {}, {}) } }
        // Look at every frame, not only at where the list ends up.
        repeat(150) {
            shadowOf(Looper.getMainLooper()).idle()
            rule.mainClock.advanceTimeByFrame()
            Thread.sleep(2)
            val rows = rule.onAllNodes(hasText("Card", substring = true)).fetchSemanticsNodes()
            if (rows.isNotEmpty()) {
                seen += rows.sortedBy { it.positionInRoot.y }.map { row -> row.config[SemanticsProperties.Text].first { it.text.startsWith("Card") }.text }
            }
        }
        assertEquals(setOf(names.reversed()), seen)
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
        val coupons = couponViewModel()
        val categories = categoryViewModel()
        rule.setContent { ClipItTheme { ArchivedCouponsScreen(coupons, categories, {}, {}) } }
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
