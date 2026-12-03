package com.nimroddayan.clipit.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.net.Uri
import com.nimroddayan.clipit.CouponApplication
import com.nimroddayan.clipit.data.db.AppDatabase
import com.nimroddayan.clipit.data.model.Coupon
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseManagerTest {
    private val app = ApplicationProvider.getApplicationContext<CouponApplication>()

    private val manager = DatabaseManager(app)
    private val picked = File(app.cacheDir, "picked.db")

    @Before fun open() = app.resetDependencies()

    @After
    fun close() {
        AppDatabase.destroyInstance()
        app.resetDependencies()
    }

    /** What happens when the app starts again after its data was replaced. */
    private fun restartApp() = app.resetDependencies()

    private suspend fun names() = app.couponRepository.allCoupons.first().map { it.name }

    private fun coupon(name: String) =
            Coupon(name = name, currentValue = 100.0, initialValue = 100.0, expirationDate = 1_900_000_000_000L, categoryId = null)

    @Test
    fun `the app keeps working after a backup`() = runBlocking {
        app.couponRepository.insert(coupon("Before"))

        assertTrue(DatabaseManager(app).createBackup(File(app.cacheDir, "backup.db")))
        app.couponRepository.insert(coupon("After"))

        assertEquals(listOf("Before", "After"), app.couponRepository.allCoupons.first().map { it.name })
    }

    @Test
    fun `a backup contains the latest changes and can be made repeatedly`() = runBlocking {
        app.couponRepository.insert(coupon("One"))
        assertTrue(manager.createBackup(picked))
        app.couponRepository.insert(coupon("Two"))
        assertTrue(manager.createBackup(picked))

        assertEquals(BackupCheck.Valid(active = 2, archived = 0), manager.check(picked))
        assertFalse("the copy needs no side files", File(picked.path + "-wal").length() > 0)
    }

    @Test
    fun `exporting writes a file that can be imported`() = runBlocking {
        app.couponRepository.insert(coupon("One"))
        assertTrue(manager.exportDatabase(Uri.fromFile(picked)))
        assertEquals(BackupCheck.Valid(active = 1, archived = 0), manager.stageImport(Uri.fromFile(picked)))
        assertEquals(listOf("One"), names())
    }

    @Test
    fun `choosing a file changes nothing until it is confirmed, and can be reversed`() = runBlocking {
        app.couponRepository.insert(coupon("In the backup"))
        manager.exportDatabase(Uri.fromFile(picked))
        app.couponRepository.insert(coupon("Added later"))

        manager.stageImport(Uri.fromFile(picked))
        assertEquals(listOf("In the backup", "Added later"), names())

        assertTrue(manager.replaceWithStagedImport())
        assertTrue(manager.needsRestart)
        restartApp()
        assertEquals(listOf("In the backup"), names())

        assertTrue(manager.restoreSafetyCopy())
        restartApp()
        assertEquals(listOf("In the backup", "Added later"), names())
    }

    @Test
    fun `a file that is not a backup is refused and the data stays`() = runBlocking {
        app.couponRepository.insert(coupon("Mine"))

        picked.writeText("just a photo")
        assertEquals(BackupCheck.NotABackup, manager.stageImport(Uri.fromFile(picked)))
        picked.writeBytes("SQLite format 3\u0000".toByteArray() + ByteArray(5000) { 7 })
        assertEquals(BackupCheck.NotABackup, manager.stageImport(Uri.fromFile(picked)))
        assertFalse(manager.replaceWithStagedImport())

        assertFalse(manager.needsRestart)
        assertEquals(listOf("Mine"), names())
    }

    @Test
    fun `resetting also deletes the copy kept for going back`() = runBlocking {
        app.couponRepository.insert(coupon("Mine"))
        manager.createBackup(picked)
        manager.replaceDatabase(picked)
        restartApp()
        assertTrue(manager.safetyCopyTime() != null)

        manager.resetDatabase()

        assertEquals(null, manager.safetyCopyTime())
        val left = listOf(app.filesDir, app.cacheDir).flatMap { it.listFiles().orEmpty().toList() }.filter { it.name.endsWith(".db") }
        assertEquals(emptyList<File>(), left)
        kotlinx.coroutines.withTimeout(5000) { app.couponRepository.allCoupons.first { it.isEmpty() } }
        Unit
    }

    @Test
    fun `a backup from a newer or much older version is refused`() = runBlocking {
        app.couponRepository.insert(coupon("Mine"))
        for ((version, expected) in listOf(AppDatabase.VERSION + 1 to BackupCheck.TooNew, 12 to BackupCheck.TooOld)) {
            manager.createBackup(picked)
            android.database.sqlite.SQLiteDatabase.openDatabase(picked.path, null, 0).use { it.version = version }
            assertEquals(expected, manager.check(picked))
        }
    }
}
