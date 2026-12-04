package com.nimroddayan.clipit.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nimroddayan.clipit.data.model.CategorySpending
import com.nimroddayan.clipit.data.model.Coupon
import com.nimroddayan.clipit.data.model.MonthlySpending
import com.nimroddayan.clipit.data.model.availableBalance
import com.nimroddayan.clipit.ui.components.BalanceBar
import com.nimroddayan.clipit.ui.components.CategoryDot
import com.nimroddayan.clipit.ui.components.GroupDivider
import com.nimroddayan.clipit.ui.components.GroupRow
import com.nimroddayan.clipit.ui.components.GroupedList
import com.nimroddayan.clipit.ui.components.categoryColor
import com.nimroddayan.clipit.ui.components.expiryColor
import com.nimroddayan.clipit.ui.components.pressScale
import com.nimroddayan.clipit.ui.motion.Motion
import com.nimroddayan.clipit.ui.theme.extendedColors
import com.nimroddayan.clipit.ui.theme.tabular
import com.nimroddayan.clipit.ui.viewmodel.DashboardViewModel
import com.nimroddayan.clipit.util.couponCounts
import com.nimroddayan.clipit.util.expiryLabel
import com.nimroddayan.clipit.util.formatMoney
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Insights: what's available to spend, what's about to expire, and where money went. */
@Composable
fun DashboardScreen(
        viewModel: DashboardViewModel,
        coupons: List<Coupon> = emptyList(),
        bottomPadding: Dp = 0.dp,
) {
    val totalSpent by viewModel.totalSpent.collectAsState()
    val spendingByCategory by viewModel.spendingByCategory.collectAsState()
    val spendingByMonth by viewModel.spendingByMonth.collectAsState()
    val currencySymbol by viewModel.currencySymbol.collectAsState()
    InsightsContent(coupons, totalSpent, spendingByCategory, spendingByMonth, currencySymbol, bottomPadding)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InsightsContent(
        coupons: List<Coupon>,
        totalSpent: Double,
        spendingByCategory: List<CategorySpending>,
        spendingByMonth: List<MonthlySpending>,
        currencySymbol: String,
        bottomPadding: Dp = 0.dp,
) {
    val now = System.currentTimeMillis()
    val active = coupons.filter { expiryLabel(it.expirationDate, now).daysLeft >= 0 }
    val available = availableBalance(coupons) { expiryLabel(it.expirationDate, now).daysLeft < 0 }
    val expiringSoon =
            active.filter { expiryLabel(it.expirationDate, now).daysLeft <= 30 }.sortedBy { it.expirationDate }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                LargeTopAppBar(
                        title = { Text("Insights") },
                        colors =
                                TopAppBarDefaults.largeTopAppBarColors(
                                        containerColor = MaterialTheme.colorScheme.background,
                                        scrolledContainerColor = MaterialTheme.extendedColors.bar
                                ),
                        scrollBehavior = scrollBehavior
                )
            }
    ) { padding ->
        LazyColumn(
                contentPadding =
                        PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = padding.calculateTopPadding(),
                                bottom = bottomPadding + 32.dp
                        ),
                modifier = Modifier.fillMaxSize()
        ) {
            item(key = "wallet") {
                Wallet(
                        available = available,
                        spent = totalSpent,
                        counts = couponCounts(active.count { !it.isOneTime }, active.count { it.isOneTime }),
                        nothingExpires = active.isNotEmpty() && expiringSoon.isEmpty(),
                        currencySymbol = currencySymbol
                )
            }
            if (expiringSoon.isNotEmpty()) {
                item(key = "soon-title") { SectionTitle("Expiring in the next 30 days") }
                item(key = "soon") { ExpiringList(expiringSoon, now, currencySymbol) }
            }
            if (spendingByMonth.any { it.totalSpent > 0 }) {
                item(key = "months-title") { SectionTitle("Spent per month") }
                item(key = "months") { MonthlySpendingCard(spendingByMonth, currencySymbol) }
            }
            if (spendingByCategory.isNotEmpty()) {
                item(key = "categories-title") { SectionTitle("Spent by category") }
                item(key = "categories") { CategoryCard(spendingByCategory, currencySymbol) }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
            text,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 36.dp, bottom = 12.dp)
    )
}

/**
 * All the coupons as if they were one: what is left, over a bar of what it started with. It sits on the
 * ground rather than in a card, so it reads as the page's own headline.
 */
@Composable
private fun Wallet(available: Double, spent: Double, counts: String, nothingExpires: Boolean, currencySymbol: String) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Text("Available to spend", style = MaterialTheme.typography.bodyLarge, color = quiet)
        val amount = formatMoney(available, currencySymbol)
        // Shrinks until it fits, for a large balance or a large system font. Drawn only once it does.
        var scale by remember(amount, LocalDensity.current.fontScale) { mutableFloatStateOf(1f) }
        var fits by remember(amount, LocalDensity.current.fontScale) { mutableStateOf(false) }
        Text(
                amount,
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 60.sp * scale, lineHeight = 68.sp * scale),
                maxLines = 1,
                softWrap = false,
                onTextLayout = { if (it.didOverflowWidth && scale > 0.4f) scale *= 0.92f else fits = true },
                modifier = Modifier.drawWithContent { if (fits) drawContent() }
        )
        Spacer(Modifier.height(16.dp))
        BalanceBar(if (available + spent > 0) (available / (available + spent)).toFloat() else 0f, dim = false, height = 12)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(counts, style = MaterialTheme.typography.bodyMedium, color = quiet, modifier = Modifier.weight(1f))
            Text("${formatMoney(spent, currencySymbol)} spent so far", style = MaterialTheme.typography.bodyMedium.tabular, color = quiet)
        }
        if (nothingExpires) {
            Text(
                    "Nothing expires in the next 30 days.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = quiet,
                    modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
private fun ExpiringList(coupons: List<Coupon>, now: Long, currencySymbol: String) {
    GroupedList {
        coupons.forEachIndexed { i, coupon ->
            if (i > 0) GroupDivider()
            val expiry = expiryLabel(coupon.expirationDate, now)
            GroupRow {
                Column(Modifier.weight(1f)) {
                    Text(coupon.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(expiry.text, style = MaterialTheme.typography.bodySmall, color = expiryColor(expiry), fontWeight = FontWeight.Medium)
                }
                Text(
                        if (coupon.isOneTime) "Single use" else formatMoney(coupon.currentValue, currencySymbol),
                        style = MaterialTheme.typography.titleMedium.tabular
                )
            }
        }
    }
}

private fun monthLabel(month: String, pattern: String): String =
        runCatching { YearMonth.parse(month).format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault())) }.getOrDefault(month)

private val ChartHeight = 168.dp

/** Solid bars, one per month. The chosen month is green and named above, so the bars need no numbers of their own. */
@Composable
private fun MonthlySpendingCard(data: List<MonthlySpending>, currencySymbol: String) {
    var selected by rememberSaveable { mutableIntStateOf(data.lastIndex) }
    var showTable by rememberSaveable { mutableStateOf(false) }
    val max = data.maxOf { it.totalSpent }
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant

    GroupedList {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 10.dp)) {
            data.getOrNull(selected)?.let { month ->
                Text(monthLabel(month.month, "MMMM yyyy"), style = MaterialTheme.typography.bodyMedium, color = quiet)
                Text(formatMoney(month.totalSpent, currencySymbol), style = MaterialTheme.typography.displaySmall.tabular)
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                data.forEachIndexed { i, month ->
                    MonthBar(
                            label = monthLabel(month.month, "MMM"),
                            description = "${monthLabel(month.month, "MMMM yyyy")}, ${formatMoney(month.totalSpent, currencySymbol)}",
                            fraction = if (max > 0) (month.totalSpent / max).toFloat() else 0f,
                            isSelected = i == selected,
                            onClick = { selected = i },
                            modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        GroupDivider()
        GroupRow(onClick = { showTable = !showTable }) {
            Text(
                    if (showTable) "Hide table" else "Show as table",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary
            )
        }
        AnimatedVisibility(showTable, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            Column {
                data.reversed().forEach { month ->
                    GroupDivider()
                    GroupRow {
                        Text(monthLabel(month.month, "MMMM yyyy"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text(formatMoney(month.totalSpent, currencySymbol), style = MaterialTheme.typography.bodyLarge.tabular, color = quiet)
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthBar(
        label: String,
        description: String,
        fraction: Float,
        isSelected: Boolean,
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val resting = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f)
    val color by animateColorAsState(if (isSelected) MaterialTheme.colorScheme.primary else resting, Motion.quick(), label = "monthBar")
    Column(
            modifier.selectable(isSelected, interactionSource = interaction, indication = null, role = Role.RadioButton, onClick = onClick)
                    .semantics { contentDescription = description },
            horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.fillMaxWidth().height(ChartHeight).pressScale(interaction, 0.96f), contentAlignment = Alignment.BottomCenter) {
            // A month without spending keeps a low stub, so the row of months stays even.
            Box(
                    Modifier.fillMaxWidth()
                            .heightIn(min = 6.dp)
                            .fillMaxHeight(fraction)
                            .clip(RoundedCornerShape(if (fraction > 0.06f) 10.dp else 3.dp))
                            .background(color)
            )
        }
        Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 10.dp).clearAndSetSemantics {}
        )
    }
}

/** One bar split by category, so the parts are compared with the whole and the strong colors stay small. */
@Composable
private fun CategoryCard(data: List<CategorySpending>, currencySymbol: String) {
    val sorted = data.sortedByDescending { it.totalSpent }
    val total = sorted.sumOf { it.totalSpent }.coerceAtLeast(0.01)
    GroupedList {
        Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 10.dp).height(12.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            sorted.forEach {
                Box(
                        Modifier.weight((it.totalSpent / total).toFloat().coerceAtLeast(0.02f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(4.dp))
                                .background(categoryColor(it.colorHex))
                )
            }
        }
        sorted.forEachIndexed { i, category ->
            if (i > 0) GroupDivider()
            GroupRow {
                CategoryDot(categoryColor(category.colorHex), size = 10.dp)
                Text(category.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Text(formatMoney(category.totalSpent, currencySymbol), style = MaterialTheme.typography.titleMedium.tabular)
            }
        }
    }
}
