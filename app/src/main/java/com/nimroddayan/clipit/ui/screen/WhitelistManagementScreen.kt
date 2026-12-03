package com.nimroddayan.clipit.ui.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nimroddayan.clipit.data.TrustedSenders
import com.nimroddayan.clipit.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhitelistManagementScreen(viewModel: SettingsViewModel, onNavigateUp: () -> Unit) {
    val whitelist by viewModel.smsSenderWhitelist.collectAsState()
    val senders = TrustedSenders.distinct(whitelist)
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                        title = { Text("Trusted senders") },
                        navigationIcon = {
                            IconButton(onClick = onNavigateUp) {
                                Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back"
                                )
                            }
                        }
                )
            },
            floatingActionButton = {
                FloatingActionButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Add Sender")
                }
            }
    ) { innerPadding ->
        if (whitelist.isEmpty()) {
            Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.Center
            ) {
                Text(
                        text = "Messages from all senders are checked.\nTap + to check only the ones you trust.",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                item {
                    Text(
                            "Only messages from these senders are checked for coupons. Capital letters don’t matter.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                    )
                }
                items(senders) { sender ->
                    ListItem(
                            headlineContent = { Text(sender) },
                            trailingContent = {
                                IconButton(
                                        onClick = {
                                            viewModel.removeSenderFromWhitelist(sender)
                                            scope.launch {
                                                // Removing the last one changes what the list means, so say it.
                                                val result =
                                                        snackbarHostState.showSnackbar(
                                                                message =
                                                                        if (senders.size == 1) "Removed $sender. All senders are checked now."
                                                                        else "Removed $sender",
                                                                actionLabel = "Undo",
                                                                duration = SnackbarDuration.Short
                                                        )
                                                if (result == SnackbarResult.ActionPerformed) viewModel.addSenderToWhitelist(sender)
                                            }
                                        }
                                ) {
                                    Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Remove $sender",
                                            tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    if (showAddDialog) {
        var newSender by remember { mutableStateOf("") }
        AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text("Add trusted sender") },
                text = {
                    OutlinedTextField(
                            value = newSender,
                            onValueChange = { newSender = it },
                            label = { Text("Sender name or number") },
                            singleLine = true
                    )
                },
                confirmButton = {
                    TextButton(
                            onClick = {
                                if (newSender.isNotBlank()) {
                                    viewModel.addSenderToWhitelist(newSender.trim())
                                    showAddDialog = false
                                }
                            }
                    ) { Text("Add") }
                },
                dismissButton = {
                    TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
                }
        )
    }
}
