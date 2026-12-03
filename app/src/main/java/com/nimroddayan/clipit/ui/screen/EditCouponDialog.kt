package com.nimroddayan.clipit.ui.screen

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.nimroddayan.clipit.data.model.Coupon
import com.nimroddayan.clipit.data.model.CouponForm
import com.nimroddayan.clipit.data.model.hasExpiration
import com.nimroddayan.clipit.data.model.hasValue
import com.nimroddayan.clipit.data.model.realRedeemCode
import com.nimroddayan.clipit.ui.components.CouponFormFields
import com.nimroddayan.clipit.ui.components.FormSheet
import com.nimroddayan.clipit.ui.components.GroupNote
import com.nimroddayan.clipit.ui.components.PrimaryButton
import com.nimroddayan.clipit.ui.viewmodel.CategoryViewModel
import com.nimroddayan.clipit.ui.viewmodel.CouponViewModel
import com.nimroddayan.clipit.util.formatPlain

/** Edits a coupon, or completes one found in an SMS and adds it. */
@Composable
fun EditCouponDialog(
        coupon: Coupon,
        categoryViewModel: CategoryViewModel,
        couponViewModel: CouponViewModel,
        onDismiss: () -> Unit,
) {
    val categories by categoryViewModel.allCategories.collectAsState()
    val currencySymbol by couponViewModel.currencySymbol.collectAsState()
    val saveError by couponViewModel.error.collectAsState()
    // An error belongs to this form; it must not greet the user the next time one opens.
    DisposableEffect(Unit) { onDispose { couponViewModel.clearError() } }
    var categoryId by remember { mutableStateOf(coupon.categoryId) }
    var form by remember {
        mutableStateOf(
                CouponForm(
                        name = coupon.name,
                        isOneTime = coupon.isOneTime,
                        initialValue = if (coupon.hasValue) formatPlain(coupon.initialValue) else "",
                        // A coupon that was never added yet is still full.
                        currentValue = if (coupon.isPending) null else formatPlain(coupon.currentValue),
                        redeemCode = coupon.realRedeemCode.orEmpty(),
                        redemptionUrl = coupon.redemptionUrl.orEmpty(),
                        expiration = coupon.expirationDate.takeIf { coupon.hasExpiration },
                )
        )
    }

    FormSheet(if (coupon.isPending) "Check and add" else "Edit coupon", onDismiss) {
        CouponFormFields(
                form = form,
                onFormChange = { form = it },
                categories = categories,
                categoryId = categoryId,
                onCategoryChange = { categoryId = it },
                currencySymbol = currencySymbol
        )
        (form.error ?: saveError)?.let { GroupNote(it, color = MaterialTheme.colorScheme.error) }
        PrimaryButton(if (coupon.isPending) "Add coupon" else "Save", enabled = form.error == null) {
            form.applyTo(coupon)?.let {
                couponViewModel.clearError()
                couponViewModel.update(it.copy(categoryId = categoryId, isPending = false), onDismiss)
            }
        }
    }
}
