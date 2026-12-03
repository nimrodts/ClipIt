package com.nimroddayan.clipit.ui.screen

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.nimroddayan.clipit.data.model.Currency
import com.nimroddayan.clipit.ui.components.ChoiceRow
import com.nimroddayan.clipit.ui.components.FormSheet
import com.nimroddayan.clipit.ui.components.GroupDivider
import com.nimroddayan.clipit.ui.components.GroupNote
import com.nimroddayan.clipit.ui.components.GroupedList
import com.nimroddayan.clipit.ui.theme.extendedColors

@Composable
fun CurrencySelectionDialog(currentCurrencyCode: String, onCurrencySelected: (Currency) -> Unit, onDismiss: () -> Unit) {
    val current = Currency.fromCode(currentCurrencyCode)
    FormSheet("Currency", onDismiss) {
        GroupedList(container = MaterialTheme.extendedColors.fill) {
            Currency.entries.forEachIndexed { i, currency ->
                if (i > 0) GroupDivider()
                ChoiceRow(currency.displayName.substringBefore(" ("), currency == current, detail = "${currency.symbol}  ${currency.code}") {
                    onCurrencySelected(currency)
                    onDismiss()
                }
            }
        }
        GroupNote("Only the symbol changes. Amounts are not converted.")
    }
}
