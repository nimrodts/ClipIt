package com.nimroddayan.clipit.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.input.KeyboardType
import com.nimroddayan.clipit.data.model.Category
import com.nimroddayan.clipit.data.model.CouponForm
import com.nimroddayan.clipit.data.model.normalizeLink
import com.nimroddayan.clipit.ui.theme.extendedColors
import com.nimroddayan.clipit.util.formatDate
import com.nimroddayan.clipit.util.localDayToPicker
import com.nimroddayan.clipit.util.pickerToLocalDay

/** The fields of a coupon, shared by Add and Edit. The balance row shows only when the form has a balance. */
@Composable
fun CouponFormFields(
        form: CouponForm,
        onFormChange: (CouponForm) -> Unit,
        categories: List<Category>,
        categoryId: Long?,
        onCategoryChange: (Long?) -> Unit,
        currencySymbol: String,
        onAddCategory: (() -> Unit)? = null,
) {
    val block = MaterialTheme.extendedColors.fill
    GroupedList(container = block) {
        TextRow("Name", form.name, { onFormChange(form.copy(name = it)) }, placeholder = "Store or card name")
        GroupDivider()
        SwitchRow("Single use", form.isOneTime) { onFormChange(form.copy(isOneTime = it)) }
        if (!form.isOneTime) {
            GroupDivider()
            AmountRow("Value", form.initialValue, currencySymbol) { onFormChange(form.copy(initialValue = it)) }
            if (form.currentValue != null) {
                GroupDivider()
                AmountRow("Left on it now", form.currentValue, currencySymbol) { onFormChange(form.copy(currentValue = it)) }
            }
        }
    }
    GroupedList(container = block) {
        TextRow("Redeem code", form.redeemCode, { onFormChange(form.copy(redeemCode = it)) }, placeholder = "Optional")
        GroupDivider()
        TextRow(
                "Redemption link",
                form.redemptionUrl,
                { onFormChange(form.copy(redemptionUrl = it)) },
                placeholder = "Optional",
                keyboardType = KeyboardType.Uri
        )
    }
    GroupedList(container = block) {
        var pickingDate by remember { mutableStateOf(false) }
        PickerRow("Expires", form.expiration?.let { formatDate(it) } ?: "Choose a date", onClick = { pickingDate = true })
        if (pickingDate) {
            ExpirationPicker(
                    initial = form.expiration,
                    onPick = {
                        onFormChange(form.copy(expiration = it))
                        pickingDate = false
                    },
                    onDismiss = { pickingDate = false }
            )
        }
        GroupDivider()
        if (categories.isEmpty() && onAddCategory != null) {
            PickerRow("Category", "Create one", onClick = onAddCategory)
        } else {
            CategoryPickerRow(categories, categoryId, onCategoryChange)
        }
    }
}

@Composable
private fun AmountRow(label: String, value: String, currencySymbol: String, onValueChange: (String) -> Unit) {
    TextRow(label, value, onValueChange, placeholder = "0", prefix = currencySymbol, keyboardType = KeyboardType.Decimal)
}

@Composable
private fun CategoryPickerRow(categories: List<Category>, selectedId: Long?, onSelect: (Long?) -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    Box {
        PickerRow("Category", categories.find { it.id == selectedId }?.name ?: "None", onClick = { choosing = true })
        DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
            (listOf<Category?>(null) + categories).forEach { category ->
                DropdownMenuItem(
                        text = { Text(category?.name ?: "None") },
                        leadingIcon = category?.let { { CategoryDot(categoryColor(it.colorHex)) } },
                        trailingIcon = {
                            if (category?.id == selectedId) Icon(Icons.Outlined.Check, contentDescription = "Selected")
                        },
                        onClick = {
                            onSelect(category?.id)
                            choosing = false
                        }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpirationPicker(initial: Long?, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = localDayToPicker(initial ?: System.currentTimeMillis()))
    DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(onClick = { state.selectedDateMillis?.let { onPick(pickerToLocalDay(it)) } ?: onDismiss() }) {
                    Text("OK")
                }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) { DatePicker(state) }
}

/** Opens a saved link. False if there is nothing on the phone that can open it. */
fun UriHandler.openLink(link: String): Boolean {
    val target = normalizeLink(link) ?: return false
    return runCatching { openUri(target) }.isSuccess
}
