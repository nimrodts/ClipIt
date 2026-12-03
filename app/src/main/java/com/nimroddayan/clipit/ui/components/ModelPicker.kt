package com.nimroddayan.clipit.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nimroddayan.clipit.data.gemini.ModelHealth
import com.nimroddayan.clipit.data.gemini.ModelOption
import com.nimroddayan.clipit.data.gemini.ModelOptions
import com.nimroddayan.clipit.data.gemini.ModelTestResult
import com.nimroddayan.clipit.ui.theme.extendedColors
import com.nimroddayan.clipit.util.formatDate

private val ModelHealth.title: String
    get() =
            when (this) {
                ModelHealth.Works -> "Working"
                ModelHealth.TryLater -> "Busy or used up for the day"
                ModelHealth.Untested -> "Not tested"
                ModelHealth.Fails -> "Not working"
            }

@Composable
private fun ModelHealth.color(): Color =
        when (this) {
            ModelHealth.Works -> MaterialTheme.colorScheme.primary
            ModelHealth.TryLater -> MaterialTheme.extendedColors.warn
            ModelHealth.Untested -> MaterialTheme.colorScheme.onSurfaceVariant
            ModelHealth.Fails -> MaterialTheme.colorScheme.error
        }

/** Says at a glance whether a model works: each state has its own shape as well as its own color. */
@Composable
private fun HealthIcon(health: ModelHealth, isTesting: Boolean) {
    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
        if (isTesting) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
            Icon(
                    when (health) {
                        ModelHealth.Works -> Icons.Filled.CheckCircle
                        ModelHealth.TryLater -> Icons.Filled.Schedule
                        ModelHealth.Untested -> Icons.Outlined.RadioButtonUnchecked
                        ModelHealth.Fails -> Icons.Filled.Cancel
                    },
                    contentDescription = null,
                    tint = health.color()
            )
        }
    }
}

/** The chosen model and whether it works, in one row. */
@Composable
fun CurrentModelRow(option: ModelOption, result: ModelTestResult?, isTesting: Boolean, onClick: () -> Unit) {
    val health = ModelOptions.health(option, result)
    GroupRow(Modifier.semantics { role = Role.Button }, onClick = onClick) {
        HealthIcon(health, isTesting)
        Column(Modifier.weight(1f)) {
            Text(option.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                    when {
                        isTesting -> "Testing…"
                        !option.available -> "No longer offered by Google"
                        result == null -> "Not tested yet"
                        else -> "${result.summary} · tested ${formatDate(result.testedAt)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isTesting) MaterialTheme.colorScheme.onSurfaceVariant else health.color()
            )
        }
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.extendedColors.inkTertiary)
    }
}

/** Every model, grouped by whether it works, so the ones worth choosing come first. */
@Composable
fun ModelPickerSheet(
        options: List<ModelOption>,
        selectedId: String,
        results: Map<String, ModelTestResult>,
        testingIds: Set<String>,
        canTest: Boolean,
        onSelect: (ModelOption) -> Unit,
        onTestAll: () -> Unit,
        onDismiss: () -> Unit,
) {
    val isTesting = testingIds.isNotEmpty()
    // Rows stay where they are during a test, so none moves away under a finger. They regroup once it ends.
    var settledResults by remember { mutableStateOf(results) }
    if (!isTesting && settledResults != results) settledResults = results
    val groups = remember(options, settledResults) { ModelOptions.byHealth(options, settledResults) }
    val sharedNames = remember(options) { options.groupBy { it.name }.filterValues { it.size > 1 }.keys }

    FormSheet("Choose a model", onDismiss) {
        val fill = MaterialTheme.extendedColors.fill
        GroupedList(container = fill) {
            val count = options.count { it.available }
            ActionRow(
                    if (isTesting) "Testing… ${testingIds.size} left" else "Check which models work",
                    detail = if (canTest) "Sends one short request to each of the $count models." else "Save an API key first.",
                    enabled = canTest && !isTesting && count > 0,
                    trailing = { if (isTesting) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) },
                    onClick = onTestAll
            )
        }
        groups.forEach { (health, models) ->
            SectionCaption(health.title, Modifier.padding(top = 4.dp), trailing = models.size.toString())
            GroupedList(container = fill) {
                models.forEachIndexed { i, option ->
                    if (i > 0) GroupDivider()
                    ModelRow(
                            option = option,
                            result = results[option.id],
                            isTesting = option.id in testingIds,
                            isSelected = option.id == selectedId,
                            showId = option.name in sharedNames,
                            onClick = { onSelect(option) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ModelRow(
        option: ModelOption,
        result: ModelTestResult?,
        isTesting: Boolean,
        isSelected: Boolean,
        showId: Boolean,
        onClick: () -> Unit,
) {
    val health = ModelOptions.health(option, result)
    // The heading already says that a model works or wasn't tested; only a problem needs explaining.
    val reason =
            when {
                isTesting -> "Testing…"
                !option.available -> "No longer offered by Google"
                health == ModelHealth.Works || health == ModelHealth.Untested -> null
                else -> result?.summary
            }
    GroupRow(
            Modifier.semantics {
                role = Role.RadioButton
                selected = isSelected
            },
            onClick = if (option.available) onClick else null
    ) {
        HealthIcon(health, isTesting)
        Column(Modifier.weight(1f)) {
            Text(option.name, style = MaterialTheme.typography.bodyLarge)
            listOfNotNull(reason, option.id.takeIf { showId && it != option.name }).forEach {
                Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                )
            }
        }
        // Words, because a second check mark next to the "works" one would be read as the same thing.
        if (isSelected) Text("In use", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}
