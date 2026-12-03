package com.nimroddayan.clipit.ui.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.nimroddayan.clipit.data.gemini.DetectionMode
import com.nimroddayan.clipit.ui.components.ActionRow
import com.nimroddayan.clipit.ui.components.ChoiceRow
import com.nimroddayan.clipit.ui.components.GroupDivider
import com.nimroddayan.clipit.ui.components.GroupNote
import com.nimroddayan.clipit.ui.components.GroupedList
import com.nimroddayan.clipit.ui.components.PickerRow
import com.nimroddayan.clipit.ui.components.SectionCaption
import com.nimroddayan.clipit.ui.components.SmallButton
import com.nimroddayan.clipit.ui.components.SubScreen
import com.nimroddayan.clipit.ui.components.TextRow
import com.nimroddayan.clipit.ui.viewmodel.SettingsViewModel
import java.util.Locale
import kotlinx.coroutines.launch

/** Every choice is saved as it is made. Only the key has a button, because a half-typed key is no use. */
@Composable
fun AiSettingsScreen(viewModel: SettingsViewModel, onNavigateUp: () -> Unit) {
    val savedKey by viewModel.geminiApiKey.collectAsState()
    val detectionMode by viewModel.detectionMode.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { viewModel.refreshModels() }

    SubScreen("AI coupon detection", onBack = onNavigateUp, snackbar = snackbar) {
        item { SectionCaption("Gemini API key") }
        item {
            var key by remember(savedKey) { mutableStateOf(savedKey) }
            GroupedList {
                TextRow(
                        "Key",
                        key,
                        { key = it },
                        placeholder = "Paste your key",
                        keyboardType = KeyboardType.Password,
                        visualTransformation = PasswordVisualTransformation(),
                        trailing =
                                if (key.trim() == savedKey) null
                                else {
                                    {
                                        SmallButton("Save", filled = true, onClick = {
                                            scope.launch {
                                                viewModel.saveGeminiApiKey(key.trim())
                                                viewModel.refreshModels()
                                                snackbar.showSnackbar(if (key.isBlank()) "Key removed" else "Key saved")
                                            }
                                        })
                                    }
                                }
                )
            }
        }

        item { SectionCaption("Which messages to read", Modifier.padding(top = 14.dp)) }
        item {
            GroupedList {
                DetectionMode.entries.forEachIndexed { i, mode ->
                    if (i > 0) GroupDivider()
                    ChoiceRow(mode.label, mode == detectionMode, detail = mode.explanation) {
                        scope.launch { viewModel.saveDetectionMode(mode) }
                    }
                }
            }
        }

        item { SectionCaption("Model", Modifier.padding(top = 14.dp)) }
        item { ModelGroup(viewModel, hasApiKey = savedKey.isNotBlank()) }

        item { AdvancedGroup(viewModel, Modifier.padding(top = 14.dp)) }
    }
}

private val DetectionMode.label: String
    get() =
            when (this) {
                DetectionMode.LOCAL_HEURISTIC -> "Only likely coupons"
                DetectionMode.REGEX_ONLY -> "Never use AI"
                DetectionMode.ALWAYS_EXTRACT -> "Every message"
            }

private val DetectionMode.explanation: String
    get() =
            when (this) {
                DetectionMode.LOCAL_HEURISTIC -> "Recommended. Messages are checked on the phone first, and only likely coupons go to the AI."
                DetectionMode.REGEX_ONLY -> "Works offline and sends nothing, but finds fewer details."
                DetectionMode.ALWAYS_EXTRACT -> "Nothing is filtered first, so private messages go to the AI too. Trusted senders still apply."
            }

@Composable
private fun ModelGroup(viewModel: SettingsViewModel, hasApiKey: Boolean) {
    val models by viewModel.modelListState.collectAsState()
    val selectedId by viewModel.geminiModel.collectAsState()
    val results by viewModel.modelTestResults.collectAsState()
    val testingIds by viewModel.testingModelIds.collectAsState()
    val isTestingAll by viewModel.isTestingAllModels.collectAsState()
    val scope = rememberCoroutineScope()
    var choosing by remember { mutableStateOf(false) }
    var confirmTestAll by remember { mutableStateOf<Int?>(null) }
    val isTesting = selectedId in testingIds
    val result = results[selectedId]

    Column {
        GroupedList {
            Box {
                PickerRow(
                        "Model",
                        // The id in brackets is for the list; here it only pushes the name out.
                        (models.options.firstOrNull { it.id == selectedId }?.label ?: selectedId).substringBefore(" ("),
                        onClick = { choosing = true }
                )
                DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                    models.options.forEach { option ->
                        DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(option.label)
                                        results[option.id]?.let {
                                            Text(
                                                    it.badge,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                },
                                trailingIcon = {
                                    if (option.id == selectedId) Icon(Icons.Outlined.Check, contentDescription = "Selected")
                                },
                                enabled = option.available,
                                onClick = {
                                    choosing = false
                                    scope.launch { viewModel.saveGeminiModel(option.id) }
                                }
                        )
                    }
                }
            }
            GroupDivider()
            ActionRow(
                    if (isTesting) "Testing…" else "Test this model",
                    enabled = hasApiKey && !isTesting,
                    trailing = { if (isTesting) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) }
            ) { viewModel.testModel(selectedId) }
            GroupDivider()
            ActionRow(
                    if (isTestingAll) "Testing all models…" else "Test all models",
                    enabled = hasApiKey && !isTestingAll
            ) { confirmTestAll = viewModel.testableModelIds().size }
            models.error?.let { error ->
                GroupDivider()
                ActionRow("Try loading the models again", detail = "Couldn’t load them: $error") { viewModel.refreshModels() }
            }
        }
        val note =
                when {
                    !hasApiKey -> "Save an API key to test models."
                    models.isLoading -> "Loading models…"
                    else -> result?.description
                }
        if (note != null) {
            val failed = hasApiKey && !models.isLoading && result?.isFailure == true
            GroupNote(
                    note,
                    Modifier.padding(top = 10.dp),
                    color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    confirmTestAll?.let { count ->
        AlertDialog(
                onDismissRequest = { confirmTestAll = null },
                title = { Text("Test all models?") },
                text = {
                    Text("This sends 1 short request to each of $count models. Each one counts as one request against that model's limits.")
                },
                confirmButton = {
                    TextButton(
                            onClick = {
                                confirmTestAll = null
                                viewModel.testAllModels()
                            }
                    ) { Text("Test $count models") }
                },
                dismissButton = { TextButton(onClick = { confirmTestAll = null }) { Text("Cancel") } }
        )
    }
}

/** Rarely needed, so it stays folded. */
@Composable
private fun AdvancedGroup(viewModel: SettingsViewModel, modifier: Modifier = Modifier) {
    val saved by viewModel.geminiTemperature.collectAsState()
    var temperature by remember(saved) { mutableStateOf(saved) }
    var open by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    GroupedList(modifier) {
        ActionRow(if (open) "Hide advanced" else "Advanced") { open = !open }
        if (open) {
            GroupDivider()
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text("Temperature: ${String.format(Locale.US, "%.2f", temperature)}", style = MaterialTheme.typography.bodyLarge)
                Text(
                        "Lower gives more consistent results.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                        value = temperature,
                        onValueChange = { temperature = it },
                        onValueChangeFinished = { scope.launch { viewModel.saveGeminiTemperature(temperature) } },
                        valueRange = 0f..1f,
                        steps = 19,
                        modifier = Modifier.semantics { contentDescription = "Temperature" }
                )
            }
        }
    }
}
