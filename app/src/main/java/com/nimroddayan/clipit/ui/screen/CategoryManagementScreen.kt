package com.nimroddayan.clipit.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nimroddayan.clipit.data.model.Category
import com.nimroddayan.clipit.ui.components.CategoryDot
import com.nimroddayan.clipit.ui.components.DeleteRow
import com.nimroddayan.clipit.ui.components.FormSheet
import com.nimroddayan.clipit.ui.components.GroupDivider
import com.nimroddayan.clipit.ui.components.GroupNote
import com.nimroddayan.clipit.ui.components.GroupRow
import com.nimroddayan.clipit.ui.components.GroupedList
import com.nimroddayan.clipit.ui.components.PrimaryButton
import com.nimroddayan.clipit.ui.components.SectionCaption
import com.nimroddayan.clipit.ui.components.SubScreen
import com.nimroddayan.clipit.ui.components.TextRow
import com.nimroddayan.clipit.ui.components.categoryColor
import com.nimroddayan.clipit.ui.theme.extendedColors
import com.nimroddayan.clipit.ui.viewmodel.CategoryViewModel
import com.nimroddayan.clipit.util.availableIcons
import com.nimroddayan.clipit.util.getContrastColor
import com.nimroddayan.clipit.util.getIconByName

/** The colors a category can have, with the names a screen reader says. */
private val CategoryColors =
        listOf(
                "#F44336" to "Red",
                "#E91E63" to "Pink",
                "#9C27B0" to "Purple",
                "#673AB7" to "Deep purple",
                "#3F51B5" to "Indigo",
                "#2196F3" to "Blue",
                "#03A9F4" to "Light blue",
                "#00BCD4" to "Cyan",
                "#009688" to "Teal",
                "#4CAF50" to "Green",
                "#8BC34A" to "Light green",
                "#CDDC39" to "Lime",
                "#FFEB3B" to "Yellow",
                "#FFC107" to "Amber",
                "#FF9800" to "Orange",
                "#FF5722" to "Deep orange",
                "#795548" to "Brown",
                "#9E9E9E" to "Grey",
                "#607D8B" to "Blue grey",
                "#000000" to "Black",
        )

@Composable
fun CategoryManagementScreen(viewModel: CategoryViewModel, onNavigateUp: () -> Unit) {
    val loaded by viewModel.loadedCategories.collectAsState()
    // A category with id 0 is a new one.
    var editing by remember { mutableStateOf<Category?>(null) }

    SubScreen(
            "Categories",
            onBack = onNavigateUp,
            ready = loaded != null,
            actions = {
                IconButton(
                        onClick = {
                            editing = Category(name = "", colorHex = CategoryColors.first().first, iconName = availableIcons.keys.first())
                        }
                ) { Icon(Icons.Filled.Add, contentDescription = "Add category") }
            }
    ) {
        val categories = loaded ?: return@SubScreen
        if (categories.isEmpty()) {
            item { GroupNote("No categories yet. Tap + to add one.", Modifier.padding(vertical = 24.dp)) }
        } else {
            item {
                GroupedList {
                    categories.forEachIndexed { i, category ->
                        if (i > 0) GroupDivider()
                        GroupRow(onClick = { editing = category }) {
                            CategoryDot(categoryColor(category.colorHex), size = 10.dp)
                            Text(category.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Icon(
                                    getIconByName(category.iconName),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                            )
                            Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.extendedColors.inkTertiary)
                        }
                    }
                }
            }
        }
    }

    editing?.let { category ->
        CategorySheet(
                category = category,
                onSave = {
                    if (it.id == 0L) viewModel.insert(it) else viewModel.update(it)
                    editing = null
                },
                onDelete = {
                    viewModel.delete(category)
                    editing = null
                },
                onDismiss = { editing = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategorySheet(category: Category, onSave: (Category) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    val isNew = category.id == 0L
    var draft by remember { mutableStateOf(category) }
    val ext = MaterialTheme.extendedColors
    val ink = MaterialTheme.colorScheme.onSurface

    FormSheet(if (isNew) "New category" else "Edit category", onDismiss) {
        GroupedList(container = ext.fill) {
            TextRow("Name", draft.name, { draft = draft.copy(name = it) }, placeholder = "Groceries, clothes…")
        }
        SectionCaption("Color")
        FlowRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween, maxItemsInEachRow = 5) {
            CategoryColors.forEach { (hex, name) ->
                val isSelected = draft.colorHex.equals(hex, ignoreCase = true)
                Box(
                        Modifier.size(52.dp)
                                .selectable(isSelected, role = Role.RadioButton) { draft = draft.copy(colorHex = hex) }
                                .semantics { contentDescription = name },
                        contentAlignment = Alignment.Center
                ) {
                    Box(
                            Modifier.size(40.dp)
                                    .clip(CircleShape)
                                    .background(categoryColor(hex))
                                    // Keeps black visible on the dark sheet.
                                    .border(1.dp, ext.hairline, CircleShape),
                            contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) Icon(Icons.Filled.Check, contentDescription = null, tint = getContrastColor(hex))
                    }
                }
            }
        }
        SectionCaption("Icon")
        FlowRow(
                Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                maxItemsInEachRow = 6
        ) {
            availableIcons.forEach { (name, icon) ->
                val isSelected = draft.iconName == name
                Box(
                        Modifier.size(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSelected) ink else ext.fill)
                                .selectable(isSelected, role = Role.RadioButton) { draft = draft.copy(iconName = name) }
                                .semantics { contentDescription = name },
                        contentAlignment = Alignment.Center
                ) {
                    Icon(
                            icon,
                            contentDescription = null,
                            tint = if (isSelected) ext.sheet else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        PrimaryButton(if (isNew) "Add category" else "Save", enabled = draft.name.isNotBlank()) {
            onSave(draft.copy(name = draft.name.trim()))
        }
        if (!isNew) {
            GroupedList(container = ext.fill) { DeleteRow("Delete category", onDelete = onDelete) }
            GroupNote("Its coupons stay, without a category.")
        }
    }
}
