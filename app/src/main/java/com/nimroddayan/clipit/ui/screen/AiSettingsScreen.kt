package com.nimroddayan.clipit.ui.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import com.nimroddayan.clipit.data.gemini.ModelOption
import com.nimroddayan.clipit.ui.components.ActionRow
import com.nimroddayan.clipit.ui.components.AppSlider
import com.nimroddayan.clipit.ui.components.ChoiceRow
import com.nimroddayan.clipit.ui.components.CurrentModelRow
import com.nimroddayan.clipit.ui.components.ModelPickerSheet
import com.nimroddayan.clipit.ui.components.GroupDivider
import com.nimroddayan.clipit.ui.components.GroupNote
import com.nimroddayan.clipit.ui.components.GroupedList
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
    val scope = rememberCoroutineScope()
    var choosing by remember { mutableStateOf(false) }
    val isTesting = selectedId in testingIds
    val selected = models.options.firstOrNull { it.id == selectedId } ?: ModelOption(selectedId, selectedId, available = true)

    Column {
        GroupedList {
            CurrentModelRow(selected, results[selectedId], isTesting, onClick = { choosing = true })
            GroupDivider()
            ActionRow("Test this model", enabled = hasApiKey && selected.available && !isTesting) { viewModel.testModel(selectedId) }
            models.error?.let { error ->
                GroupDivider()
                ActionRow("Try loading the models again", detail = "Couldn’t load them: $error") { viewModel.refreshModels() }
            }
        }
        if (!hasApiKey) GroupNote("Save an API key to test models.", Modifier.padding(top = 10.dp))
    }

    if (choosing) {
        ModelPickerSheet(
                options = models.options,
                selectedId = selectedId,
                results = results,
                testingIds = testingIds,
                canTest = hasApiKey,
                onSelect = {
                    choosing = false
                    scope.launch { viewModel.saveGeminiModel(it.id) }
                },
                onTestAll = viewModel::testAllModels,
                onDismiss = { choosing = false }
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
                AppSlider(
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
