package com.nimroddayan.clipit.data.model

/** Stored as the expiration date of a pending coupon whose message had none. Never used once it is added. */
const val UNKNOWN_EXPIRATION = 0L

private val PlaceholderCode = Regex("""REVIEW-\d+""")

/** Older versions gave a coupon without a code a made-up "REVIEW-…" one. It is not a real code. */
val Coupon.realRedeemCode: String?
    get() = redeemCode?.takeIf { it.isNotBlank() && !PlaceholderCode.matches(it) }

val Coupon.hasExpiration: Boolean
    get() = expirationDate != UNKNOWN_EXPIRATION

val Coupon.hasValue: Boolean
    get() = isOneTime || initialValue > 0

/** A pending coupon has to be completed in the editor before it can be added. */
val Coupon.needsDetails: Boolean
    get() = !hasExpiration || !hasValue

/** What can be spent now: the balance of every coupon that isn't single use, expired or archived. */
fun availableBalance(coupons: List<Coupon>, isExpired: (Coupon) -> Boolean): Double =
        coupons.filter { !it.isOneTime && !it.isArchived && !it.isPending && !isExpired(it) }.sumOf { it.currentValue }
