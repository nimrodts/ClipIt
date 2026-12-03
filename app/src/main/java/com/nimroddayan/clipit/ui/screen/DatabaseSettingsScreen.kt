package com.nimroddayan.clipit.ui.screen

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.common.api.ApiException
import com.nimroddayan.clipit.data.BackupCheck
import com.nimroddayan.clipit.data.DatabaseManager
import com.nimroddayan.clipit.data.GoogleDriveManager
import com.nimroddayan.clipit.ui.components.ActionRow
import com.nimroddayan.clipit.ui.components.GroupDivider
import com.nimroddayan.clipit.ui.components.GroupNote
import com.nimroddayan.clipit.ui.components.GroupedList
import com.nimroddayan.clipit.ui.components.SectionCaption
import com.nimroddayan.clipit.ui.components.SubScreen
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** What the screen is busy with. One thing at a time, because they all touch the same database. */
private enum class Busy { Export, CheckImport, Replace, DriveBackup, DriveRestore }

private enum class Confirm { Restore, GoBack, Disconnect, Reset }

private const val SIGN_IN_CANCELLED = 12501

@Composable
fun DatabaseSettingsScreen(onNavigateUp: () -> Unit, onResetDatabase: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val database = remember { DatabaseManager(context) }
    val drive = remember { GoogleDriveManager(context) }
    val snackbar = remember { SnackbarHostState() }
    val safetyCopyTime = remember { database.safetyCopyTime() }

    var account by remember { mutableStateOf<GoogleSignInAccount?>(null) }
    var lastBackup by remember { mutableStateOf<Long?>(null) }
    var busy by remember { mutableStateOf<Busy?>(null) }
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    var importToConfirm by remember { mutableStateOf<BackupCheck.Valid?>(null) }
    var signInError by remember { mutableStateOf<String?>(null) }
    // Set when the database was closed: true if the data was replaced, false if that failed.
    var reloadBecause by remember { mutableStateOf<Boolean?>(null) }

    fun say(message: String) {
        scope.launch { snackbar.showSnackbar(message) }
    }

    /** Runs [work] with its row showing progress. A failure is reported, never swallowed. */
    fun runTask(what: Busy, failure: String, work: suspend () -> Unit) {
        if (busy != null) return
        busy = what
        scope.launch {
            try {
                work()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                say(listOfNotNull(failure, e.message).joinToString(" "))
            } finally {
                busy = null
            }
        }
    }

    fun finishReplace(replaced: Boolean) {
        if (replaced || database.needsRestart) reloadBecause = replaced
        else say("That backup can’t be used. Nothing was changed.")
    }

    LaunchedEffect(Unit) { account = drive.getLastSignedInAccount() }
    LaunchedEffect(account) {
        lastBackup = account?.let { runCatching { drive.getBackupMetadata(it) }.getOrNull() }
    }

    val signIn =
            rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                try {
                    account = GoogleSignIn.getSignedInAccountFromIntent(result.data).getResult(ApiException::class.java)
                } catch (e: ApiException) {
                    e.printStackTrace()
                    // Backing out of the account picker is a choice, not an error.
                    if (e.statusCode != SIGN_IN_CANCELLED) signInError = signInProblem(e.statusCode)
                }
            }
    val exportFile =
            rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
                if (uri != null) {
                    runTask(Busy.Export, "Couldn’t save the backup file.") {
                        say(if (database.exportDatabase(uri)) "Backup file saved" else "Couldn’t save the backup file. Try another folder.")
                    }
                }
            }
    val importFile =
            rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                if (uri != null) {
                    runTask(Busy.CheckImport, "Couldn’t read that file.") {
                        when (val check = database.stageImport(uri)) {
                            is BackupCheck.Valid -> importToConfirm = check
                            BackupCheck.NotABackup -> say("That isn’t a ClipIt backup. Nothing was changed.")
                            BackupCheck.TooOld -> say("That backup is too old to open. Nothing was changed.")
                            BackupCheck.TooNew -> say("That backup is from a newer ClipIt. Update the app first. Nothing was changed.")
                        }
                    }
                }
            }

    val idle = busy == null
    @Composable
    fun Progress(what: Busy) {
        if (busy == what) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
    }

    SubScreen("Backup & database", onBack = onNavigateUp, snackbar = snackbar) {
        item { SectionCaption("Google Drive") }
        item {
            GroupedList {
                val signedIn = account
                if (signedIn == null) {
                    ActionRow("Connect Google Drive", icon = Icons.Outlined.Cloud) { signIn.launch(drive.getSignInClient().signInIntent) }
                } else {
                    ActionRow(
                            "Back up now",
                            icon = Icons.Outlined.CloudUpload,
                            detail = lastBackup?.let { "Last backup ${dateTime(it)}" } ?: "No backup found yet",
                            enabled = idle,
                            trailing = { Progress(Busy.DriveBackup) }
                    ) {
                        runTask(Busy.DriveBackup, "Backup failed.") {
                            drive.uploadBackup(signedIn)
                            say("Backed up to Google Drive")
                            lastBackup = runCatching { drive.getBackupMetadata(signedIn) }.getOrNull() ?: lastBackup
                        }
                    }
                    GroupDivider()
                    ActionRow(
                            "Restore the last backup",
                            icon = Icons.Outlined.CloudDownload,
                            enabled = idle,
                            trailing = { Progress(Busy.DriveRestore) }
                    ) { confirm = Confirm.Restore }
                    GroupDivider()
                    ActionRow("Disconnect", icon = Icons.AutoMirrored.Outlined.Logout, detail = signedIn.email, enabled = idle) {
                        confirm = Confirm.Disconnect
                    }
                }
            }
        }

        item { SectionCaption("Backup file", Modifier.padding(top = 14.dp)) }
        item {
            GroupedList {
                ActionRow(
                        "Export a backup file",
                        icon = Icons.Outlined.SaveAlt,
                        enabled = idle,
                        trailing = { Progress(Busy.Export) }
                ) { exportFile.launch("coupon_database.db") }
                GroupDivider()
                ActionRow(
                        "Import a backup file",
                        icon = Icons.Outlined.FileOpen,
                        enabled = idle,
                        trailing = {
                            Progress(Busy.CheckImport)
                            Progress(Busy.Replace)
                        }
                ) { importFile.launch("*/*") }
                if (safetyCopyTime != null) {
                    GroupDivider()
                    ActionRow(
                            "Go back to before the last import",
                            icon = Icons.Outlined.Restore,
                            detail = "Your data from ${dateTime(safetyCopyTime)}",
                            enabled = idle
                    ) { confirm = Confirm.GoBack }
                }
            }
        }
        item { GroupNote("Importing asks first, and keeps a copy of your current data.") }

        item {
            GroupedList(Modifier.padding(top = 14.dp)) {
                ActionRow("Reset database", icon = Icons.Outlined.DeleteForever, destructive = true, enabled = idle) {
                    confirm = Confirm.Reset
                }
            }
        }
        item { GroupNote("Deletes every coupon and category on this phone.") }
    }

    importToConfirm?.let { backup ->
        ConfirmationDialog(
                onConfirm = {
                    importToConfirm = null
                    runTask(Busy.Replace, "Import failed.") { finishReplace(database.replaceWithStagedImport()) }
                },
                onDismiss = {
                    // Also called after confirming, when the file is still needed.
                    if (importToConfirm != null) database.discardStagedImport()
                    importToConfirm = null
                },
                title = "Replace your data?",
                message =
                        "This backup has ${backup.active} active and ${backup.archived} archived coupons. They replace everything in " +
                                "the app now. Your current data is kept, so you can go back to it from this screen.",
                confirmLabel = "Replace"
        )
    }

    when (confirm) {
        Confirm.Restore ->
                ConfirmationDialog(
                        onConfirm = {
                            val signedIn = account
                            if (signedIn != null) {
                                runTask(Busy.DriveRestore, "Restore failed.") {
                                    if (drive.restoreBackup(signedIn)) finishReplace(database.replaceDatabase(drive.getTempRestoreFile()))
                                    else say("No backup found in Google Drive")
                                }
                            }
                        },
                        onDismiss = { confirm = null },
                        title = "Restore the last backup?",
                        message =
                                "This replaces your current data with the version from Google Drive. Your current data is kept, so you " +
                                        "can go back to it from this screen.",
                        confirmLabel = "Restore"
                )
        Confirm.GoBack ->
                ConfirmationDialog(
                        onConfirm = { runTask(Busy.Replace, "Couldn’t go back.") { finishReplace(database.restoreSafetyCopy()) } },
                        onDismiss = { confirm = null },
                        title = "Go back?",
                        message =
                                "This brings back your data from ${safetyCopyTime?.let(::dateTime)}, before the last import or restore. " +
                                        "Your current data is kept in its place.",
                        confirmLabel = "Go back"
                )
        Confirm.Disconnect ->
                ConfirmationDialog(
                        onConfirm = { drive.getSignInClient().signOut().addOnCompleteListener { account = null } },
                        onDismiss = { confirm = null },
                        title = "Disconnect Google Drive?",
                        message = "Backups already in your Drive stay there.",
                        confirmLabel = "Disconnect"
                )
        Confirm.Reset ->
                ConfirmationDialog(
                        onConfirm = onResetDatabase,
                        onDismiss = { confirm = null },
                        title = "Delete everything?",
                        message =
                                "This permanently deletes all your coupons and categories from this phone, and the copy kept from the " +
                                        "last import. It can’t be undone.",
                        confirmLabel = "Delete everything",
                        destructive = true
                )
        null -> {}
    }

    reloadBecause?.let { replaced ->
        ConfirmationDialog(
                onConfirm = { restartApp(context) },
                onDismiss = { restartApp(context) },
                title = if (replaced) "Data replaced" else "Your data wasn’t replaced",
                message = "ClipIt will now reload.",
                confirmLabel = "OK",
                dismissLabel = null
        )
    }

    signInError?.let { problem ->
        ConfirmationDialog(
                onConfirm = {},
                onDismiss = { signInError = null },
                title = "Couldn’t connect",
                message = problem,
                confirmLabel = "OK",
                dismissLabel = null
        )
    }
}

private fun dateTime(millis: Long): String = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(millis))

/** The code is kept for the cases that have to be looked up. */
private fun signInProblem(code: Int): String =
        when (code) {
            7 -> "Check your internet connection, then try again."
            10 -> "This build of ClipIt isn’t registered for Google sign-in: its SHA-1 fingerprint is missing in Google Cloud Console. (10)"
            12502 -> "A sign-in is already in progress."
            else -> "Google sign-in failed. Try again. ($code)"
        }

private fun restartApp(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    intent.putExtra("destination", "database_settings")
    context.startActivity(intent)
    // Kill the process to ensure a clean reload of the database.
    Runtime.getRuntime().exit(0)
}
