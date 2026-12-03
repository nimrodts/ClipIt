package com.nimroddayan.clipit.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.nimroddayan.clipit.data.db.AppDatabase
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What a file chosen for import turned out to be. */
sealed interface BackupCheck {
    /** A ClipIt backup this version can open. */
    data class Valid(val active: Int, val archived: Int) : BackupCheck

    data object NotABackup : BackupCheck

    data object TooOld : BackupCheck

    /** Made by a newer version of the app. */
    data object TooNew : BackupCheck
}

class DatabaseManager(private val context: Context) {

    private val dbFile: File
        get() = context.getDatabasePath("coupon_database")

    /** The data as it was before the last import or restore. */
    private val safetyCopy: File
        get() = File(context.filesDir, "before_last_import.db")

    /** Holds a file picked for import while the user decides. */
    private val stagedImport: File
        get() = File(context.cacheDir, "import_staged.db")

    /** The database was closed to be replaced, so nothing can be read or saved until the app restarts. */
    val needsRestart: Boolean
        get() = AppDatabase.isClosed

    /** When the data was last replaced, or null if there is nothing to go back to. */
    fun safetyCopyTime(): Long? = safetyCopy.takeIf { it.exists() }?.lastModified()

    suspend fun exportDatabase(uri: Uri): Boolean =
            withContext(Dispatchers.IO) {
                val temp = File(context.cacheDir, "backup_temp.db")
                try {
                    if (!createBackup(temp)) return@withContext false
                    val output = context.contentResolver.openOutputStream(uri) ?: return@withContext false
                    output.use { out -> temp.inputStream().use { it.copyTo(out) } }
                    true
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.printStackTrace()
                    false
                } finally {
                    temp.delete()
                }
            }

    /**
     * Writes a self-contained copy of the live database to [destFile], leaving the app's own
     * connection open. The file and its write-ahead log are copied under a write lock, so nothing
     * can change between the two, and the log is then folded into the copy.
     */
    suspend fun createBackup(destFile: File): Boolean =
            withContext(Dispatchers.IO) {
                val destWal = File(destFile.path + "-wal")
                try {
                    deleteWithSideFiles(destFile)
                    val db = AppDatabase.getDatabase(context).openHelper.writableDatabase
                    db.beginTransactionNonExclusive()
                    try {
                        dbFile.copyTo(destFile, overwrite = true)
                        File(dbFile.path + "-wal").takeIf { it.exists() }?.copyTo(destWal, overwrite = true)
                    } finally {
                        db.endTransaction()
                    }
                    open(destFile).use { copy ->
                        copy.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
                    }
                    if (check(destFile) !is BackupCheck.Valid) throw IOException("The backup copy is not readable")
                    true
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.printStackTrace()
                    deleteWithSideFiles(destFile)
                    false
                }
            }

    /** Copies a picked file aside and checks it. Nothing is replaced until [replaceWithStagedImport]. */
    suspend fun stageImport(uri: Uri): BackupCheck =
            withContext(Dispatchers.IO) {
                try {
                    deleteWithSideFiles(stagedImport)
                    val input = context.contentResolver.openInputStream(uri) ?: return@withContext BackupCheck.NotABackup
                    input.use { source -> stagedImport.outputStream().use { source.copyTo(it) } }
                    check(stagedImport)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.printStackTrace()
                    BackupCheck.NotABackup
                }
            }

    suspend fun replaceWithStagedImport(): Boolean = replaceDatabase(stagedImport)

    /** Goes back to the data from before the last import. That data is kept in turn, so this can be reversed. */
    suspend fun restoreSafetyCopy(): Boolean =
            withContext(Dispatchers.IO) {
                val source = File(context.cacheDir, "safety_restore.db")
                try {
                    // Copied first, because replacing the database overwrites the safety copy.
                    safetyCopy.copyTo(source, overwrite = true)
                } catch (e: IOException) {
                    e.printStackTrace()
                    return@withContext false
                }
                replaceDatabase(source)
            }

    /**
     * Replaces the live database with [newDbFile] after checking it and keeping a copy of the
     * current data. False means nothing was replaced. Afterwards the app must restart if [needsRestart].
     */
    suspend fun replaceDatabase(newDbFile: File): Boolean =
            withContext(Dispatchers.IO) {
                val incoming = File(dbFile.path + ".incoming")
                val newSafetyCopy = File(context.cacheDir, "safety_new.db")
                try {
                    if (check(newDbFile) !is BackupCheck.Valid) return@withContext false
                    // Everything that can fail happens before the live database is touched.
                    newDbFile.copyTo(incoming, overwrite = true)
                    if (!createBackup(newSafetyCopy)) return@withContext false
                    newSafetyCopy.copyTo(safetyCopy, overwrite = true)

                    AppDatabase.destroyInstance()
                    // Leftover side files would be applied to the new database and damage it.
                    File(dbFile.path + "-wal").delete()
                    File(dbFile.path + "-shm").delete()
                    // One step: the old file stays in place unless the new one fully takes over.
                    Files.move(incoming.toPath(), dbFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
                    true
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.printStackTrace()
                    false
                } finally {
                    incoming.delete()
                    deleteWithSideFiles(newSafetyCopy)
                    deleteWithSideFiles(newDbFile)
                }
            }

    /** Whether [file] is an intact ClipIt database this version can open. */
    internal fun check(file: File): BackupCheck {
        if (!hasSqliteHeader(file)) return BackupCheck.NotABackup
        return try {
            open(file).use { db ->
                val intact =
                        db.rawQuery("PRAGMA quick_check(1)", null).use { it.moveToFirst() && it.getString(0) == "ok" }
                val tables =
                        db.rawQuery("SELECT lower(name) FROM sqlite_master WHERE type = 'table'", null).use { c ->
                            buildSet { while (c.moveToNext()) add(c.getString(0)) }
                        }
                when {
                    !intact || !tables.containsAll(RequiredTables) -> BackupCheck.NotABackup
                    db.version < AppDatabase.OLDEST_SUPPORTED_VERSION -> BackupCheck.TooOld
                    db.version > AppDatabase.VERSION -> BackupCheck.TooNew
                    else -> BackupCheck.Valid(active = count(db, 0), archived = count(db, 1))
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            BackupCheck.NotABackup
        }
    }

    private fun count(db: SQLiteDatabase, archived: Int): Int =
            db.rawQuery("SELECT COUNT(*) FROM Coupon WHERE isArchived = $archived", null).use {
                it.moveToFirst()
                it.getInt(0)
            }

    private fun hasSqliteHeader(file: File): Boolean {
        if (!file.exists() || file.length() < SqliteHeader.size) return false
        val start = ByteArray(SqliteHeader.size)
        file.inputStream().use { if (it.read(start) != start.size) return false }
        return start.contentEquals(SqliteHeader)
    }

    /** The default error handler deletes a corrupt file; a file being checked must be left alone. */
    private fun open(file: File): SQLiteDatabase =
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE) {
                throw IOException("Corrupt database file")
            }

    private fun deleteWithSideFiles(file: File) {
        listOf("", "-wal", "-shm", "-journal").forEach { File(file.path + it).delete() }
    }

    /** Forgets a picked file the user decided not to import. */
    fun discardStagedImport() = deleteWithSideFiles(stagedImport)

    /** Deletes everything, including the copies kept on the phone for going back. */
    fun resetDatabase() {
        val copies = listOf("import_staged.db", "safety_restore.db", "safety_new.db", "backup_temp.db", "restore_temp.db", "drive_backup_temp.db")
        (copies.map { File(context.cacheDir, it) } + safetyCopy).forEach(::deleteWithSideFiles)
        val db = AppDatabase.getDatabase(context)
        CoroutineScope(Dispatchers.IO).launch { db.clearAllTables() }
    }

    private companion object {
        val SqliteHeader = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
        val RequiredTables = setOf("coupon", "category", "coupon_history")
    }
}
