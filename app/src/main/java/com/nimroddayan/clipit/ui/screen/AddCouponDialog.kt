package com.nimroddayan.clipit.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.unit.dp
import com.nimroddayan.clipit.data.model.Coupon
import com.nimroddayan.clipit.data.model.CouponForm
import com.nimroddayan.clipit.ui.components.CouponFormFields
import com.nimroddayan.clipit.ui.components.FormSheet
import com.nimroddayan.clipit.ui.components.GroupNote
import com.nimroddayan.clipit.ui.components.PressableBlock
import com.nimroddayan.clipit.ui.components.PrimaryButton
import com.nimroddayan.clipit.ui.viewmodel.CategoryViewModel
import com.nimroddayan.clipit.ui.viewmodel.CouponViewModel
import com.nimroddayan.clipit.util.formatPlain
import java.time.LocalDate
import java.time.ZoneId

/** Adding a coupon starts from its message: the fields are mostly there to check what was found. */
@Composable
fun AddCouponDialog(
        categoryViewModel: CategoryViewModel,
        couponViewModel: CouponViewModel,
        onAddCoupon: (Coupon, () -> Unit) -> Unit,
        onDismiss: () -> Unit,
        onAddCategory: () -> Unit
) {
    val categories by categoryViewModel.allCategories.collectAsState()
    val currencySymbol by couponViewModel.currencySymbol.collectAsState()
    val parsedCoupon by couponViewModel.parsedCoupon.collectAsState()
    val isReading by couponViewModel.isLoading.collectAsState()
    val error by couponViewModel.error.collectAsState()
    val clipboard = LocalClipboardManager.current

    var form by remember { mutableStateOf(CouponForm()) }
    var categoryId by remember { mutableStateOf<Long?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var nothingCopied by remember { mutableStateOf(false) }

    // An error belongs to this form; it must not greet the user the next time it opens.
    DisposableEffect(Unit) { onDispose { couponViewModel.clearError() } }

    LaunchedEffect(parsedCoupon) {
        parsedCoupon?.let { found ->
            form =
                    form.copy(
                            name = found.storeName ?: form.name,
                            initialValue = found.initialValue?.let(::formatPlain) ?: form.initialValue,
                            redeemCode = found.redeemCode ?: form.redeemCode,
                            redemptionUrl = found.redemptionUrl ?: form.redemptionUrl,
                            expiration = found.expirationDate?.let(::startOfDay) ?: form.expiration,
                    )
            // Never override a category the user already picked.
            if (categoryId == null) categoryId = categories.firstOrNull { it.id == found.categoryId }?.id
            couponViewModel.clearParsedCoupon()
        }
    }

    FormSheet("New coupon", onDismiss) {
        FillInBlock(isReading) {
            val copied = clipboard.getText()?.text
            nothingCopied = copied.isNullOrBlank()
            if (!isReading && !copied.isNullOrBlank()) {
                couponViewModel.clearError()
                message = copied
                couponViewModel.autofillFromClipboard(copied)
            }
        }
        val problem = if (nothingCopied) "Nothing is copied. Copy the coupon’s message, then try again." else error
        if (problem != null) GroupNote(problem, color = MaterialTheme.colorScheme.error)

        CouponFormFields(
                form = form,
                onFormChange = { form = it },
                categories = categories,
                categoryId = categoryId,
                onCategoryChange = { categoryId = it },
                currencySymbol = currencySymbol,
                onAddCategory = onAddCategory
        )

        // Say what is missing once the user has started, not on an empty form.
        val missing = form.error
        if (missing != null && (form.name.isNotBlank() || form.initialValue.isNotBlank())) {
            GroupNote(missing, color = MaterialTheme.colorScheme.error)
        }
        PrimaryButton("Add coupon", enabled = missing == null && !isReading) {
            val new =
                    Coupon(
                            name = "",
                            currentValue = 0.0,
                            initialValue = 0.0,
                            expirationDate = 0L,
                            categoryId = categoryId,
                            creationMessage = message,
                    )
            form.applyTo(new)?.let { onAddCoupon(it, onDismiss) }
        }
    }
}

/** The quickest way to add a coupon, so it comes first. */
@Composable
private fun FillInBlock(isReading: Boolean, onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme.onPrimaryContainer
    PressableBlock(onClick = onClick, color = MaterialTheme.colorScheme.primaryContainer) {
        Row(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (isReading) CircularProgressIndicator(Modifier.size(24.dp), color = color, strokeWidth = 2.5.dp)
            else Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f)) {
                Text(
                        if (isReading) "Reading the message…" else "Fill in from copied message",
                        style = MaterialTheme.typography.titleMedium,
                        color = color
                )
                Text(
                        "Copy the coupon’s message first, then check the details below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = color
                )
            }
        }
    }
}

/** A date the AI wrote in another format is left for the user to pick. */
private fun startOfDay(date: String): Long? =
        runCatching { LocalDate.parse(date).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }.getOrNull()
