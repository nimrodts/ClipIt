package com.nimroddayan.clipit.data.model

import com.nimroddayan.clipit.util.parseAmount

/** What was typed into the Add or Edit coupon form. Both forms share these rules. */
data class CouponForm(
        val name: String = "",
        val isOneTime: Boolean = false,
        val initialValue: String = "",
        /** Only Edit has this field; a new coupon starts full. */
        val currentValue: String? = null,
        val redeemCode: String = "",
        val redemptionUrl: String = "",
        val expiration: Long? = null,
) {
    private val initialAmount: Double?
        get() = if (isOneTime) 1.0 else parseAmount(initialValue)

    private val currentAmount: Double?
        get() = if (isOneTime) 1.0 else if (currentValue == null) initialAmount else parseAmount(currentValue)

    /** The first thing that has to be fixed before saving, or null when the form is complete. */
    val error: String?
        get() {
            val initial = initialAmount
            val current = currentAmount
            return when {
                name.isBlank() -> "Give the coupon a name."
                initial == null || initial <= 0 -> "Initial value must be a number above zero."
                current == null || current < 0 -> "Current value must be a number."
                current > initial + 1e-9 -> "Current value can’t be more than the initial value."
                expiration == null -> "Pick an expiration date."
                else -> null
            }
        }

    /** [base] with the form's values, or null while there is an [error]. */
    fun applyTo(base: Coupon): Coupon? {
        if (error != null) return null
        val code = redeemCode.trim()
        val link = redemptionUrl.trim()
        // A link pasted into the code field is still a link.
        val codeIsLink = isWebLink(code) && (link.isEmpty() || link == code)
        // A single-use coupon has no amount to edit, so whether it was redeemed is kept.
        val keepAmounts = isOneTime && base.isOneTime
        return base.copy(
                name = name.trim(),
                isOneTime = isOneTime,
                initialValue = if (keepAmounts) base.initialValue else initialAmount ?: return null,
                currentValue = if (keepAmounts) base.currentValue else currentAmount ?: return null,
                redeemCode = code.takeIf { it.isNotEmpty() && !codeIsLink },
                redemptionUrl = normalizeLink(if (codeIsLink) code else link),
                expirationDate = expiration ?: return null,
        )
    }
}

private fun isWebLink(text: String): Boolean =
        text.startsWith("http://", ignoreCase = true) || text.startsWith("https://", ignoreCase = true)

/** A link Android can open: "bit.ly/x" needs a scheme. Blank becomes null. */
fun normalizeLink(text: String?): String? {
    val link = text?.trim().orEmpty()
    return when {
        link.isEmpty() -> null
        "://" in link -> link
        else -> "https://$link"
    }
}
