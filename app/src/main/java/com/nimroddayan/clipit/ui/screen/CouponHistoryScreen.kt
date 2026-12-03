package com.nimroddayan.clipit.ui.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Unarchive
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nimroddayan.clipit.data.HistoryAction
import com.nimroddayan.clipit.data.isUndone
import com.nimroddayan.clipit.data.model.CouponHistory
import com.nimroddayan.clipit.ui.components.GroupDivider
import com.nimroddayan.clipit.ui.components.GroupRow
import com.nimroddayan.clipit.ui.components.GroupedList
import com.nimroddayan.clipit.ui.components.SubScreen
import com.nimroddayan.clipit.ui.viewmodel.HistoryViewModel
import com.nimroddayan.clipit.ui.viewmodel.HistoryViewModelFactory
import com.nimroddayan.clipit.util.historyTitle
import com.nimroddayan.clipit.util.undoMessage
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun CouponHistoryScreen(
        couponId: Long,
        viewModelFactory: HistoryViewModelFactory,
        onNavigateUp: () -> Unit,
) {
    val viewModel: HistoryViewModel = viewModel(factory = viewModelFactory)
    viewModel.setCouponId(couponId)
    val coupon by viewModel.coupon.collectAsState()
    val history by viewModel.history.collectAsState()
    val undoPlans by viewModel.undoPlans.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    var confirming by remember { mutableStateOf<CouponHistory?>(null) }

    SubScreen("History", onBack = onNavigateUp, ready = history.isNotEmpty() && coupon != null) {
        if (history.isEmpty()) return@SubScreen
        item {
            Text(coupon?.name.orEmpty(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 4.dp))
        }
        item {
            GroupedList {
                history.forEachIndexed { i, entry ->
                    if (i > 0) GroupDivider()
                    HistoryRow(entry, currencySymbol, onUndo = if (entry.id in undoPlans) ({ confirming = entry }) else null)
                }
            }
        }
    }

    confirming?.let { entry ->
        ConfirmationDialog(
                onConfirm = { viewModel.undo(entry) },
                onDismiss = { confirming = null },
                title = "Undo this change?",
                message = undoPlans[entry.id]?.let { undoMessage(it.before, it.after, currencySymbol) }.orEmpty(),
                confirmLabel = "Undo"
        )
    }
}

@Composable
private fun HistoryRow(entry: CouponHistory, currencySymbol: String, onUndo: (() -> Unit)?) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val title = historyTitle(entry, currencySymbol)
    GroupRow {
        Icon(historyIcon(entry), contentDescription = null, tint = quiet)
        Column(Modifier.weight(1f)) {
            Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (entry.isUndone) quiet else MaterialTheme.colorScheme.onSurface
            )
            if (HistoryAction.EDITED in entry.action) {
                Text(entry.changeSummary, style = MaterialTheme.typography.bodySmall, color = quiet)
            }
            Text(
                    SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(entry.timestamp),
                    style = MaterialTheme.typography.bodySmall,
                    color = quiet
            )
        }
        if (onUndo != null) {
            IconButton(onClick = onUndo) {
                Icon(
                        Icons.AutoMirrored.Outlined.Undo,
                        contentDescription = "Undo: $title",
                        tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

private fun historyIcon(entry: CouponHistory): ImageVector =
        when (entry.action.removePrefix(HistoryAction.UNDONE_PREFIX)) {
            HistoryAction.USED -> Icons.Outlined.ShoppingCart
            HistoryAction.CREATED -> Icons.Outlined.AddCircleOutline
            HistoryAction.ARCHIVED -> Icons.Outlined.Archive
            HistoryAction.UNARCHIVED -> Icons.Outlined.Unarchive
            else -> Icons.Outlined.Edit
        }
