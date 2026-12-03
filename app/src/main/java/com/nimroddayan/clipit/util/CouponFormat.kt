package com.nimroddayan.clipit.util

import com.nimroddayan.clipit.data.HistoryAction
import com.nimroddayan.clipit.data.isUndone
import com.nimroddayan.clipit.data.model.ArchiveDates
import com.nimroddayan.clipit.data.model.Coupon
import com.nimroddayan.clipit.data.model.CouponHistory
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

enum class ExpiryUrgency { Normal, Soon, Expired }

data class ExpiryLabel(val text: String, val urgency: ExpiryUrgency, val daysLeft: Long)

/**
 * Relative expiry for a coupon card: "Expires today", "Expires tomorrow", "N days left",
 * "Until 14 Mar" ("Until 14 Mar 2031" in another year), or "Expired N days ago". Days are calendar days in [zone].
 */
fun expiryLabel(
        expirationDate: Long,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault(),
): ExpiryLabel {
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val expiry = Instant.ofEpochMilli(expirationDate).atZone(zone).toLocalDate()
    val days = ChronoUnit.DAYS.between(today, expiry)
    return when {
        days < 0 -> {
            val ago = -days
            ExpiryLabel("Expired $ago day${if (ago == 1L) "" else "s"} ago", ExpiryUrgency.Expired, days)
        }
        days == 0L -> ExpiryLabel("Expires today", ExpiryUrgency.Expired, days)
        days == 1L -> ExpiryLabel("Expires tomorrow", ExpiryUrgency.Soon, days)
        days <= 7 -> ExpiryLabel("$days days left", ExpiryUrgency.Soon, days)
        days <= 30 -> ExpiryLabel("$days days left", ExpiryUrgency.Normal, days)
        else ->
                ExpiryLabel(
                        "Until " + expiry.format(DateTimeFormatter.ofPattern(if (expiry.year == today.year) "d MMM" else "d MMM yyyy", locale)),
                        ExpiryUrgency.Normal,
                        days
                )
    }
}

/** Full date for detail views, e.g. "22 Oct 2026". */
fun formatDate(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): String =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
                .format(DateTimeFormatter.ofPattern("d MMM yyyy", locale))

/** The date picker works in UTC midnights; coupons store the start of the day where the phone is. */
fun pickerToLocalDay(utcMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()

/** The reverse of [pickerToLocalDay]. A date outside the picker's years opens it on today. */
fun localDayToPicker(millis: Long, zone: ZoneId = ZoneId.systemDefault(), now: Long = System.currentTimeMillis()): Long {
    val day = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    val shown = if (day.year in 1900..2100) day else Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    return shown.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}

/** One history entry in a few words, such as "Used ₪112.00" or "Undone: archived". */
fun historyTitle(entry: CouponHistory, symbol: String, locale: Locale = Locale.getDefault()): String {
    val action = entry.action.removePrefix(HistoryAction.UNDONE_PREFIX)
    val title =
            when (action) {
                HistoryAction.USED ->
                        entry.changeSummary.toDoubleOrNull()?.let { "Used " + formatMoney(it, symbol, locale) } ?: "Used"
                HistoryAction.CREATED -> "Added"
                HistoryAction.EDITED -> "Edited"
                HistoryAction.ARCHIVED -> "Archived"
                HistoryAction.UNARCHIVED -> "Moved back to coupons"
                else -> action
            }
    return if (entry.isUndone) "Undone: " + title.replaceFirstChar { it.lowercase(locale) } else title
}

/** "3 gift cards and 1 single-use voucher"; a kind there is none of is left out. */
fun couponCounts(giftCards: Int, singleUse: Int): String {
    fun count(n: Int, what: String) = "$n $what${if (n == 1) "" else "s"}"
    return when {
        giftCards == 0 && singleUse == 0 -> "No coupons"
        singleUse == 0 -> count(giftCards, "gift card")
        giftCards == 0 -> count(singleUse, "single-use voucher")
        else -> "${count(giftCards, "gift card")} and ${count(singleUse, "single-use voucher")}"
    }
}

/** When an archived coupon was finished: used up, or put away with money left. */
fun archiveDateLabel(
        coupon: Coupon,
        dates: ArchiveDates?,
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault(),
): String {
    val used = dates?.lastUsed.takeIf { coupon.currentValue <= 0 }
    val archived = dates?.lastArchived
    return when {
        used != null -> "Used ${formatDate(used, zone, locale)}"
        archived != null -> "Archived ${formatDate(archived, zone, locale)}"
        else -> "Archived"
    }
}

/** Says what undoing a history entry will change, before it happens. */
fun undoMessage(before: Coupon, after: Coupon, symbol: String, locale: Locale = Locale.getDefault()): String {
    val effects = mutableListOf<String>()
    if (before.currentValue != after.currentValue && !after.isOneTime) {
        effects += "The balance goes from ${formatMoney(before.currentValue, symbol, locale)} to ${formatMoney(after.currentValue, symbol, locale)}."
    }
    if (before.isArchived && !after.isArchived) effects += "The coupon goes back to your list."
    if (!before.isArchived && after.isArchived) effects += "The coupon goes back to the archive."
    val details =
            listOfNotNull(
                    "name".takeIf { before.name != after.name },
                    "initial value".takeIf { before.initialValue != after.initialValue },
                    "expiration date".takeIf { before.expirationDate != after.expirationDate },
                    "category".takeIf { before.categoryId != after.categoryId },
                    "redeem code".takeIf { before.redeemCode != after.redeemCode },
                    "redemption link".takeIf { before.redemptionUrl != after.redemptionUrl },
                    "single-use setting".takeIf { before.isOneTime != after.isOneTime },
            )
    if (details.isNotEmpty()) effects += "Restored to how it was before: ${details.joinToString()}."
    return effects.joinToString(" ") + " Everything after this change is kept."
}

private fun moneyFormat(locale: Locale, decimals: Int): NumberFormat =
        NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = decimals
            maximumFractionDigits = decimals
            isGroupingUsed = true
        }

private fun toCents(amount: Double): BigDecimal =
        BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP).let {
            if (it.signum() == 0) BigDecimal.ZERO.setScale(2) else it
        }

/** "₪1,234.50" */
fun formatMoney(amount: Double, symbol: String, locale: Locale = Locale.getDefault()): String =
        symbol + moneyFormat(locale, 2).format(toCents(amount))

/** "₪250" for whole amounts, "₪35.90" otherwise. For compact labels such as "of ₪250". */
fun formatMoneyShort(amount: Double, symbol: String, locale: Locale = Locale.getDefault()): String {
    val cents = toCents(amount)
    val whole = cents.stripTrailingZeros().scale() <= 0
    return symbol + moneyFormat(locale, if (whole) 0 else 2).format(cents)
}

/** An amount as a person would type it: "300" or "35.90". Always readable by [parseAmount]. */
fun formatPlain(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.2f", value)

/**
 * Parses what a person types or pastes into an amount field: "12.5", "12,5", "₪50", "1,234.50".
 * A single comma is a decimal separator unless exactly three digits follow it ("1,234").
 */
fun parseAmount(text: String): Double? {
    val number = text.filterNot { it.isWhitespace() || it in CurrencySymbols || it.category == CharCategory.FORMAT }
    if (number.any { it !in '0'..'9' && it != '.' && it != ',' && it != '-' }) return null
    val comma = number.lastIndexOf(',')
    val dot = number.lastIndexOf('.')
    val commaIsGrouping =
            comma >= 0 &&
                    (dot > comma || number.count { it == ',' } > 1 || (dot < 0 && number.length - comma - 1 == 3 && comma > 0))
    val normalized =
            when {
                commaIsGrouping -> number.replace(",", "")
                comma > dot && dot >= 0 -> number.replace(".", "").replace(',', '.') // "1.234,50"
                else -> number.replace(',', '.')
            }
    return normalized.toDoubleOrNull()
}

private const val CurrencySymbols = "₪$€£¥"
