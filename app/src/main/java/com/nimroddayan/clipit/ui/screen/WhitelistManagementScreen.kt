package com.nimroddayan.clipit.ui.screen

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.nimroddayan.clipit.data.TrustedSenders
import com.nimroddayan.clipit.ui.components.FormSheet
import com.nimroddayan.clipit.ui.components.GroupDivider
import com.nimroddayan.clipit.ui.components.GroupNote
import com.nimroddayan.clipit.ui.components.GroupRow
import com.nimroddayan.clipit.ui.components.GroupedList
import com.nimroddayan.clipit.ui.components.PrimaryButton
import com.nimroddayan.clipit.ui.components.SubScreen
import com.nimroddayan.clipit.ui.components.TextRow
import com.nimroddayan.clipit.ui.theme.extendedColors
import com.nimroddayan.clipit.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.launch

@Composable
fun WhitelistManagementScreen(viewModel: SettingsViewModel, onNavigateUp: () -> Unit) {
    val trusted by viewModel.smsSenderWhitelist.collectAsState()
    val senders = TrustedSenders.distinct(trusted)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var adding by remember { mutableStateOf(false) }

    fun remove(sender: String) {
        viewModel.removeSenderFromWhitelist(sender)
        scope.launch {
            // Removing the last one changes what the list means, so say it.
            val message = if (senders.size == 1) "Removed $sender. All senders are checked now." else "Removed $sender"
            val result = snackbar.showSnackbar(message, actionLabel = "Undo", duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) viewModel.addSenderToWhitelist(sender)
        }
    }

    SubScreen(
            "Trusted senders",
            onBack = onNavigateUp,
            actions = { IconButton(onClick = { adding = true }) { Icon(Icons.Filled.Add, contentDescription = "Add sender") } },
            snackbar = snackbar
    ) {
        if (senders.isEmpty()) {
            item {
                GroupedList {
                    GroupRow { Text("All senders are checked", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f)) }
                }
            }
            item { GroupNote("Tap + to check only messages from senders you trust.") }
        } else {
            item {
                GroupedList {
                    senders.forEachIndexed { i, sender ->
                        if (i > 0) GroupDivider()
                        GroupRow {
                            Text(sender, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            IconButton(onClick = { remove(sender) }) {
                                Icon(
                                        Icons.Outlined.Delete,
                                        contentDescription = "Remove $sender",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            item { GroupNote("Only messages from these senders are checked for coupons. Capital letters don’t matter.") }
        }
    }

    if (adding) {
        var sender by remember { mutableStateOf("") }
        FormSheet("Add trusted sender", onDismiss = { adding = false }) {
            GroupedList(container = MaterialTheme.extendedColors.fill) {
                TextRow("Sender name or number", sender, { sender = it }, placeholder = "As it appears in your messages")
            }
            PrimaryButton("Add", enabled = sender.isNotBlank()) {
                viewModel.addSenderToWhitelist(sender)
                adding = false
            }
        }
    }
}
