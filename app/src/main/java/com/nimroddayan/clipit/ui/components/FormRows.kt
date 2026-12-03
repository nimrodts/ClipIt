package com.nimroddayan.clipit.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nimroddayan.clipit.ui.theme.extendedColors
import com.nimroddayan.clipit.ui.theme.tabular
import kotlinx.coroutines.delay

/** A form in a sheet: a title, then grouped rows on grey blocks. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormSheet(title: String?, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.extendedColors.sheet,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
                Modifier.fillMaxWidth()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (title != null) {
                Text(
                        title,
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
                )
            }
            content()
        }
    }
}

/** A labeled text field as one row of a [GroupedList]. Tapping anywhere on the row starts typing. */
@Composable
fun TextRow(
        label: String,
        value: String,
        onValueChange: (String) -> Unit,
        modifier: Modifier = Modifier,
        placeholder: String = "",
        prefix: String? = null,
        keyboardType: KeyboardType = KeyboardType.Text,
        visualTransformation: VisualTransformation = VisualTransformation.None,
        trailing: (@Composable () -> Unit)? = null,
) {
    val focus = remember { FocusRequester() }
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
            modifier.fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        focus.requestFocus()
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = quiet)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (prefix != null) Text(prefix, style = MaterialTheme.typography.bodyLarge, color = quiet)
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = quiet, maxLines = 1)
                    }
                    BasicTextField(
                            value = value,
                            onValueChange = onValueChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.tabular.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                            visualTransformation = visualTransformation,
                            modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = label }
                    )
                }
            }
        }
        trailing?.invoke()
    }
}

/** A row that opens something to choose from. */
@Composable
fun PickerRow(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    GroupRow(modifier.semantics { role = Role.Button }, onClick = onClick) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(
                value,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
        )
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.extendedColors.inkTertiary)
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    GroupRow(Modifier.toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(
                checked = checked,
                onCheckedChange = null,
                colors =
                        SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedThumbColor = Color.White,
                                uncheckedTrackColor = MaterialTheme.extendedColors.inkTertiary,
                                uncheckedThumbColor = Color.White,
                                uncheckedBorderColor = Color.Transparent,
                        )
        )
    }
}

/** One of several options, applied as soon as it is tapped. */
@Composable
fun ChoiceRow(label: String, isSelected: Boolean, detail: String? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    GroupRow(
            Modifier.semantics {
                role = Role.RadioButton
                selected = isSelected
            },
            onClick = if (enabled) onClick else null
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                    label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else quiet
            )
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = quiet)
        }
        // The space is always kept, so choosing another option doesn't re-wrap the text.
        Box(Modifier.size(24.dp)) {
            if (isSelected) Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

/** A slider in the app's own shapes: the thin bar of a coupon's balance, with a round handle. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSlider(
        value: Float,
        onValueChange: (Float) -> Unit,
        onValueChangeFinished: () -> Unit,
        valueRange: ClosedFloatingPointRange<Float>,
        steps: Int,
        modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Slider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            steps = steps,
            interactionSource = interaction,
            modifier = modifier,
            thumb = {
                // The ring in the card's color sets the handle apart from the bar without a shadow.
                Box(
                        Modifier.size(28.dp)
                                .background(MaterialTheme.extendedColors.card, CircleShape)
                                .padding(3.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                )
            },
            track = { state ->
                val range = state.valueRange.endInclusive - state.valueRange.start
                BalanceBar(if (range > 0f) (state.value - state.valueRange.start) / range else 0f, dim = false, height = 6)
            }
    )
}

/** A row that does something right away. */
@Composable
fun ActionRow(
        label: String,
        icon: ImageVector? = null,
        detail: String? = null,
        destructive: Boolean = false,
        enabled: Boolean = true,
        trailing: (@Composable () -> Unit)? = null,
        onClick: () -> Unit,
) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val color =
            when {
                !enabled -> quiet
                destructive -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurface
            }
    GroupRow(Modifier.semantics { role = Role.Button }, onClick = if (enabled) onClick else null) {
        if (icon != null) Icon(icon, contentDescription = null, tint = if (destructive) color else quiet)
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = color)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = quiet)
        }
        trailing?.invoke()
    }
}

/** Deleting can't be undone, so it takes a second tap within three seconds instead of a dialog. */
@Composable
fun DeleteRow(label: String = "Delete", onDelete: () -> Unit) {
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(armed) {
        if (armed) {
            delay(3000)
            armed = false
        }
    }
    ActionRow(
            if (armed) "Tap again to delete permanently" else label,
            icon = Icons.Outlined.Delete,
            destructive = true,
            onClick = { if (armed) onDelete() else armed = true }
    )
}

/** Explains the group next to it. */
@Composable
fun GroupNote(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = color, modifier = modifier.padding(horizontal = 16.dp))
}
