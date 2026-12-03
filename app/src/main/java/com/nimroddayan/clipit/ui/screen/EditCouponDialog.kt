package com.nimroddayan.clipit.ui.screen

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import com.nimroddayan.clipit.ui.theme.extendedColors
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Label
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.nimroddayan.clipit.data.model.Coupon
import com.nimroddayan.clipit.data.model.CouponForm
import com.nimroddayan.clipit.data.model.hasExpiration
import com.nimroddayan.clipit.data.model.hasValue
import com.nimroddayan.clipit.data.model.realRedeemCode
import com.nimroddayan.clipit.ui.components.AmountField
import com.nimroddayan.clipit.ui.components.RedemptionFields
import com.nimroddayan.clipit.ui.viewmodel.CategoryViewModel
import com.nimroddayan.clipit.ui.viewmodel.CouponViewModel
import com.nimroddayan.clipit.util.formatPlain
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditCouponDialog(
        coupon: Coupon,
        categoryViewModel: CategoryViewModel,
        couponViewModel: CouponViewModel,
        onDismiss: () -> Unit,
) {
        val categories by categoryViewModel.allCategories.collectAsState(initial = emptyList())
        var name by remember { mutableStateOf(coupon.name) }
        var value by remember { mutableStateOf(if (coupon.hasValue) formatPlain(coupon.initialValue) else "") }
        var currentValue by remember { mutableStateOf(formatPlain(coupon.currentValue)) }
        var expiration by remember { mutableStateOf(coupon.expirationDate.takeIf { coupon.hasExpiration }) }
        var redeemCode by remember { mutableStateOf(coupon.realRedeemCode.orEmpty()) }
        var redemptionUrl by remember { mutableStateOf(coupon.redemptionUrl.orEmpty()) }
        var isOneTime by remember { mutableStateOf(coupon.isOneTime) }
        var expanded by remember { mutableStateOf(false) }
        var selectedCategoryId by remember { mutableStateOf(coupon.categoryId) }
        val selectedCategory = categories.find { it.id == selectedCategoryId }
        var showDatePicker by remember { mutableStateOf(false) }
        // DatePicker only supports years 1900-2100. Check if the date is within range.
        val validExpirationDate =
                remember(coupon.expirationDate) {
                        val calendar = java.util.Calendar.getInstance()
                        calendar.timeInMillis = coupon.expirationDate
                        val year = calendar.get(java.util.Calendar.YEAR)
                        if (coupon.hasExpiration && year in 1900..2100) coupon.expirationDate
                        else System.currentTimeMillis()
                }
        val datePickerState =
                rememberDatePickerState(initialSelectedDateMillis = validExpirationDate)

        ModalBottomSheet(
                onDismissRequest = onDismiss,
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = MaterialTheme.extendedColors.sheet,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
                Box(Modifier.verticalScroll(rememberScrollState()).imePadding()) {
                        Column(
                                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                                Text("Edit coupon", style = MaterialTheme.typography.headlineSmall)
                                Spacer(modifier = Modifier.height(24.dp))

                                OutlinedTextField(
                                        value = name,
                                        onValueChange = { name = it },
                                        label = { Text("Coupon Name") },
                                        leadingIcon = {
                                                Icon(Icons.Default.Label, contentDescription = null)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                        Text("One-time use coupon")
                                        Switch(
                                                checked = isOneTime,
                                                onCheckedChange = { isOneTime = it }
                                        )
                                }

                                if (!isOneTime) {
                                        AmountField(value, { value = it }, "Initial Value")
                                        // A coupon that was never added yet is still full.
                                        if (!coupon.isPending) {
                                                AmountField(currentValue, { currentValue = it }, "Current Value")
                                        }
                                }
                                RedemptionFields(
                                        code = redeemCode,
                                        onCodeChange = { redeemCode = it },
                                        link = redemptionUrl,
                                        onLinkChange = { redemptionUrl = it },
                                )
                                Box {
                                        OutlinedTextField(
                                                value =
                                                        expiration?.let {
                                                                SimpleDateFormat(
                                                                                "yyyy-MM-dd",
                                                                                Locale.getDefault()
                                                                        )
                                                                        .format(Date(it))
                                                        }
                                                                ?: "",
                                                onValueChange = {},
                                                label = { Text("Expiration Date") },
                                                readOnly = true,
                                                leadingIcon = {
                                                        Icon(
                                                                Icons.Default.DateRange,
                                                                contentDescription = null
                                                        )
                                                },
                                                modifier = Modifier.fillMaxWidth()
                                        )
                                        Box(
                                                modifier =
                                                        Modifier.matchParentSize().clickable {
                                                                showDatePicker = true
                                                        }
                                        )
                                }

                                if (showDatePicker) {
                                        DatePickerDialog(
                                                onDismissRequest = { showDatePicker = false },
                                                confirmButton = {
                                                        TextButton(
                                                                onClick = {
                                                                        datePickerState
                                                                                .selectedDateMillis
                                                                                ?.let { date ->
                                                                                        val timeZone =
                                                                                                TimeZone.getDefault()
                                                                                        val offset =
                                                                                                timeZone.getOffset(
                                                                                                        date
                                                                                                )
                                                                                        expiration =
                                                                                                date +
                                                                                                        offset
                                                                                }
                                                                        showDatePicker = false
                                                                }
                                                        ) { Text("OK") }
                                                },
                                                dismissButton = {
                                                        TextButton(
                                                                onClick = { showDatePicker = false }
                                                        ) { Text("Cancel") }
                                                }
                                        ) {
                                                DatePicker(
                                                        state = datePickerState,
                                                )
                                        }
                                }

                                ExposedDropdownMenuBox(
                                        expanded = expanded,
                                        onExpandedChange = { expanded = !expanded },
                                ) {
                                        OutlinedTextField(
                                                modifier = Modifier.menuAnchor().fillMaxWidth(),
                                                readOnly = true,
                                                value = selectedCategory?.name ?: "None",
                                                onValueChange = {},
                                                label = { Text("Category") },
                                                leadingIcon = {
                                                        Icon(
                                                                Icons.Default.Category,
                                                                contentDescription = null
                                                        )
                                                },
                                                trailingIcon = {
                                                        ExposedDropdownMenuDefaults.TrailingIcon(
                                                                expanded = expanded
                                                        )
                                                },
                                        )
                                        ExposedDropdownMenu(
                                                expanded = expanded,
                                                onDismissRequest = { expanded = false },
                                        ) {
                                                DropdownMenuItem(
                                                        text = { Text("None") },
                                                        onClick = {
                                                                selectedCategoryId = null
                                                                expanded = false
                                                        },
                                                        contentPadding =
                                                                ExposedDropdownMenuDefaults
                                                                        .ItemContentPadding,
                                                )
                                                categories.forEach { category ->
                                                        DropdownMenuItem(
                                                                text = { Text(category.name) },
                                                                onClick = {
                                                                        selectedCategoryId = category.id
                                                                        expanded = false
                                                                },
                                                                contentPadding =
                                                                        ExposedDropdownMenuDefaults
                                                                                .ItemContentPadding,
                                                        )
                                                }
                                        }
                                }
                                val form =
                                        CouponForm(
                                                name = name,
                                                isOneTime = isOneTime,
                                                initialValue = value,
                                                currentValue = if (coupon.isPending) null else currentValue,
                                                redeemCode = redeemCode,
                                                redemptionUrl = redemptionUrl,
                                                expiration = expiration,
                                        )
                                val error = form.error
                                if (error != null) {
                                        Text(
                                                error,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                                        )
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                        onClick = {
                                                form.applyTo(coupon)?.let { edited ->
                                                        couponViewModel.update(
                                                                edited.copy(categoryId = selectedCategoryId, isPending = false)
                                                        )
                                                        onDismiss()
                                                }
                                        },
                                        modifier = Modifier.fillMaxWidth().height(50.dp),
                                        enabled = error == null
                                ) { Text("Save") }
                        }
                }
        }
}
