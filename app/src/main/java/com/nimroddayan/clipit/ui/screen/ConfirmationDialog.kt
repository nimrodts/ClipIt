package com.nimroddayan.clipit.ui.screen

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** [onDismiss] is also called after [onConfirm]. */
@Composable
fun ConfirmationDialog(
        onConfirm: () -> Unit,
        onDismiss: () -> Unit,
        title: String,
        message: String,
        /** Names what will happen, such as "Delete". */
        confirmLabel: String,
        /** Null when there is nothing to go back to. */
        dismissLabel: String? = "Cancel",
        destructive: Boolean = false,
) {
    AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(title) },
            text = { Text(message) },
            confirmButton = {
                TextButton(
                        onClick = {
                            onConfirm()
                            onDismiss()
                        }
                ) { Text(confirmLabel, color = if (destructive) MaterialTheme.colorScheme.error else Color.Unspecified) }
            },
            dismissButton = dismissLabel?.let { label -> { TextButton(onClick = onDismiss) { Text(label) } } }
    )
}
