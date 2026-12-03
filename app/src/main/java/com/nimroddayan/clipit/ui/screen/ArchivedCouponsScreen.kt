package com.nimroddayan.clipit.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nimroddayan.clipit.CouponApplication
import com.nimroddayan.clipit.data.CouponRepository
import com.nimroddayan.clipit.data.UserPreferencesRepository
import com.nimroddayan.clipit.data.gemini.GeminiApiKeyRepository
import com.nimroddayan.clipit.data.model.ArchiveDates
import com.nimroddayan.clipit.data.model.Category
import com.nimroddayan.clipit.data.model.Coupon
import com.nimroddayan.clipit.data.model.realRedeemCode
import com.nimroddayan.clipit.ui.components.ActionRow
import com.nimroddayan.clipit.ui.components.CouponCardContent
import com.nimroddayan.clipit.ui.components.CouponCardShape
import com.nimroddayan.clipit.ui.components.DeleteRow
import com.nimroddayan.clipit.ui.components.FormSheet
import com.nimroddayan.clipit.ui.components.GroupDivider
import com.nimroddayan.clipit.ui.components.GroupedList
import com.nimroddayan.clipit.ui.components.SubScreen
import com.nimroddayan.clipit.ui.components.pressScale
import com.nimroddayan.clipit.ui.components.rememberHaptics
import com.nimroddayan.clipit.ui.theme.extendedColors
import com.nimroddayan.clipit.ui.viewmodel.CategoryViewModel
import com.nimroddayan.clipit.ui.viewmodel.CategoryViewModelFactory
import com.nimroddayan.clipit.ui.viewmodel.CouponViewModel
import com.nimroddayan.clipit.ui.viewmodel.ViewModelFactory
import com.nimroddayan.clipit.util.archiveDateLabel

@Composable
fun ArchivedCouponsScreen(
        app: CouponApplication,
        onNavigateUp: () -> Unit,
        onNavigateToHistory: (Long) -> Unit,
        repository: CouponRepository = app.couponRepository,
) {
    val context = LocalContext.current
    val factory = remember {
        ViewModelFactory(context, repository, GeminiApiKeyRepository(context), UserPreferencesRepository(context))
    }
    val couponViewModel: CouponViewModel = viewModel(factory = factory)
    val categoryViewModel: CategoryViewModel = viewModel(factory = CategoryViewModelFactory(app.database))
    val archived: List<Coupon>? by couponViewModel.archivedCoupons.collectAsState(initial = null)
    val loadedDates: Map<Long, ArchiveDates>? by couponViewModel.archiveDates.collectAsState(initial = null)
    val loadedCategories by categoryViewModel.loadedCategories.collectAsState()
    val archiveDates = loadedDates.orEmpty()
    val categories = loadedCategories.orEmpty()
    val currencySymbol by couponViewModel.currencySymbol.collectAsState()

    // The list is sorted by the dates, so it waits for them. Shown as each part arrived, the cards
    // shuffled into place.
    val ready = archived != null && loadedDates != null && loadedCategories != null
    // Moving rows explains a change, such as a deleted coupon, so it starts after the first layout.
    var animateItems by remember { mutableStateOf(false) }
    LaunchedEffect(ready) {
        if (ready) {
            withFrameNanos {}
            withFrameNanos {}
            animateItems = true
        }
    }

    var openId by remember { mutableStateOf<Long?>(null) }
    var editing by remember { mutableStateOf<Coupon?>(null) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(couponViewModel) {
        couponViewModel.undoableChanges.collect { change ->
            val result = snackbar.showSnackbar(change.message, actionLabel = "Undo", duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) couponViewModel.undo(change)
        }
    }

    fun categoryOf(coupon: Coupon) = categories.find { it.id == coupon.categoryId }
    fun dateOf(coupon: Coupon) = archiveDateLabel(coupon, archiveDates[coupon.id])

    SubScreen("Archived coupons", onBack = onNavigateUp, snackbar = snackbar) {
        val coupons = archived
        if (!ready || coupons == null) return@SubScreen
        if (coupons.isEmpty()) {
            item {
                Text(
                        "Nothing here yet. Coupons come here when they are used up, or when you archive them.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 24.dp)
                )
            }
        }
        // Finished most recently first.
        val sorted = coupons.sortedByDescending { c -> archiveDates[c.id]?.let { it.lastArchived ?: it.lastUsed } ?: 0L }
        items(sorted, key = { it.id }) { coupon ->
            ArchivedCard(coupon, categoryOf(coupon), currencySymbol, dateOf(coupon), if (animateItems) Modifier.animateItem() else Modifier) {
                openId = coupon.id
            }
        }
    }

    archived?.find { it.id == openId }?.let { coupon ->
        ArchivedCouponSheet(
                coupon = coupon,
                category = categoryOf(coupon),
                currencySymbol = currencySymbol,
                dateLabel = dateOf(coupon),
                onHistory = {
                    openId = null
                    onNavigateToHistory(coupon.id)
                },
                onEdit = {
                    openId = null
                    editing = coupon
                },
                onUnarchive = {
                    openId = null
                    couponViewModel.unarchiveUndoable(coupon)
                },
                onDelete = {
                    openId = null
                    couponViewModel.delete(coupon)
                },
                onDismiss = { openId = null }
        )
    }

    editing?.let { EditCouponDialog(it, categoryViewModel, couponViewModel, onDismiss = { editing = null }) }
}

@Composable
private fun ArchivedCard(
        coupon: Coupon,
        category: Category?,
        currencySymbol: String,
        dateLabel: String,
        modifier: Modifier = Modifier,
        onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
            modifier.pressScale(interaction)
                    .fillMaxWidth()
                    .clip(CouponCardShape)
                    .background(MaterialTheme.extendedColors.card)
                    .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
    ) { CouponCardContent(coupon, category, currencySymbol, archivedLabel = dateLabel) }
}

@Composable
private fun ArchivedCouponSheet(
        coupon: Coupon,
        category: Category?,
        currencySymbol: String,
        dateLabel: String,
        onHistory: () -> Unit,
        onEdit: () -> Unit,
        onUnarchive: () -> Unit,
        onDelete: () -> Unit,
        onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val haptics = rememberHaptics()
    FormSheet(title = null, onDismiss = onDismiss) {
        CouponCardContent(coupon, category, currencySymbol, archivedLabel = dateLabel)
        GroupedList(container = MaterialTheme.extendedColors.fill) {
            coupon.realRedeemCode?.let { code ->
                var copied by remember { mutableStateOf(false) }
                ActionRow(if (copied) "Code copied" else "Copy code", icon = Icons.Outlined.ContentCopy, detail = code) {
                    clipboard.setText(AnnotatedString(code))
                    copied = true
                    haptics.confirm()
                }
                GroupDivider()
            }
            ActionRow("History", icon = Icons.Outlined.History, onClick = onHistory)
            GroupDivider()
            ActionRow("Edit coupon", icon = Icons.Outlined.Edit, onClick = onEdit)
            // A used-up coupon would come back empty. Undoing its last use in History returns the money too.
            if (coupon.currentValue > 0) {
                GroupDivider()
                ActionRow("Move back to coupons", icon = Icons.Outlined.Unarchive, onClick = onUnarchive)
            }
            GroupDivider()
            DeleteRow(onDelete = onDelete)
        }
    }
}
