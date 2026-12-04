package com.nimroddayan.clipit.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.nimroddayan.clipit.data.model.Category
import com.nimroddayan.clipit.data.model.Coupon
import com.nimroddayan.clipit.data.model.SortOption
import com.nimroddayan.clipit.ui.components.CategoryDot
import com.nimroddayan.clipit.ui.components.AppSnackbar
import com.nimroddayan.clipit.ui.components.PillButton
import com.nimroddayan.clipit.ui.components.CouponCardShape
import com.nimroddayan.clipit.ui.components.CouponSheetBody
import com.nimroddayan.clipit.ui.components.CouponSheetHeader
import com.nimroddayan.clipit.ui.components.PendingCouponCard
import com.nimroddayan.clipit.ui.components.RedeemPass
import com.nimroddayan.clipit.ui.components.SectionCaption
import com.nimroddayan.clipit.ui.components.SmallButton
import com.nimroddayan.clipit.ui.components.SwipeableCouponCard
import com.nimroddayan.clipit.ui.components.categoryColor
import com.nimroddayan.clipit.ui.components.pressScale
import com.nimroddayan.clipit.ui.components.redeemValue
import com.nimroddayan.clipit.ui.components.rememberHaptics
import com.nimroddayan.clipit.ui.motion.Motion
import com.nimroddayan.clipit.ui.motion.projectedDistance
import com.nimroddayan.clipit.ui.motion.rubberband
import com.nimroddayan.clipit.ui.motion.springStiffness
import com.nimroddayan.clipit.ui.theme.extendedColors
import com.nimroddayan.clipit.ui.viewmodel.CategoryViewModel
import com.nimroddayan.clipit.ui.viewmodel.CouponViewModel
import com.nimroddayan.clipit.util.formatMoney
import com.nimroddayan.clipit.worker.CouponNotifier
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
private val FabSize = 56.dp
private val FabMargin = 16.dp

@OptIn(ExperimentalSharedTransitionApi::class)
private val SheetBoundsTransform = BoundsTransform { _, _ ->
    spring(dampingRatio = 1f, stiffness = springStiffness(0.38f), visibilityThreshold = Rect.VisibilityThreshold)
}

private fun SortOption.caption(): String =
        when (this) {
            SortOption.DateAddedDesc -> "Newest first"
            SortOption.DateAddedAsc -> "Oldest first"
            SortOption.DateAsc -> "Expiring first"
            SortOption.DateDesc -> "Expiring last"
            SortOption.NameAsc -> "A to Z"
            SortOption.NameDesc -> "Z to A"
        }

/** How long after the list first appears new rows still rise in (the stagger plus its spring). */
private const val FirstShowWindowMillis = 600L
/** Per-row delay of the first-show stagger, capped so a long list doesn't keep the user waiting. */
private const val StaggerStepMillis = 40L
private const val StaggerMaxSteps = 8
/** How far a row rises as it fades in on first show. */
private val EntranceRise = 12.dp
/** Loading shorter than this shows no skeleton at all. */
private const val SkeletonDelayMillis = 150L
private const val SkeletonRows = 4
private val SkeletonCardHeight = 92.dp

/**
 * First-show entrance: the row fades in while rising [EntranceRise], critically damped, after a
 * stagger by its top-to-bottom [order]. Decided once, when the row is first composed: a row
 * composed after the first show (scrolled into view, added later) just appears.
 */
@Composable
private fun Modifier.entrance(firstShow: Boolean, order: Int): Modifier {
    val play = remember { firstShow }
    if (!play) return this
    val progress = remember { Animatable(0f) }
    val risePx = with(LocalDensity.current) { EntranceRise.toPx() }
    LaunchedEffect(Unit) {
        delay(order.coerceIn(0, StaggerMaxSteps) * StaggerStepMillis)
        progress.animateTo(1f, Motion.standard(0.4f))
    }
    // Read in the draw layer, so the entrance doesn't recompose the row every frame.
    return graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * risePx
    }
}

/** A coupon-card-shaped block that breathes while the list loads. */
@Composable
private fun CouponCardSkeleton(modifier: Modifier = Modifier) {
    val pulse by
            rememberInfiniteTransition(label = "skeleton")
                    .animateFloat(
                            initialValue = 1f,
                            targetValue = 0.55f,
                            animationSpec =
                                    infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                            label = "skeletonPulse"
                    )
    Box(
            modifier.fillMaxWidth()
                    .height(SkeletonCardHeight)
                    .graphicsLayer { alpha = pulse }
                    .clip(CouponCardShape)
                    .background(MaterialTheme.extendedColors.card)
    )
}

private fun List<Coupon>.sortedBy(option: SortOption): List<Coupon> =
        sortedWith(
                when (option) {
                    SortOption.NameAsc -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                    SortOption.NameDesc -> compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.name }
                    SortOption.DateAsc -> compareBy { it.expirationDate }
                    SortOption.DateDesc -> compareByDescending { it.expirationDate }
                    SortOption.DateAddedAsc -> compareBy { it.id }
                    SortOption.DateAddedDesc -> compareByDescending { it.id }
                }
        )

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun HomeScreen(
        coupons: List<Coupon>,
        categoriesViewModel: CategoryViewModel,
        couponsLoaded: Boolean = true,
        couponViewModel: CouponViewModel,
        onAddCoupon: () -> Unit,
        onNavigateToHistory: (Long) -> Unit,
        bottomPadding: Dp = 0.dp,
        onSheetOpenChange: (Boolean) -> Unit = {},
        /** A coupon to open as soon as the list is ready, from a notification. */
        couponToOpen: Long? = null,
        onCouponOpened: () -> Unit = {},
) {
    // Each source is null until it has loaded, so the list can wait for all of them.
    val loadedCategories by categoriesViewModel.loadedCategories.collectAsState()
    val loadedSort by couponViewModel.sortOption.collectAsState()
    val loadedPending: List<Coupon>? by couponViewModel.pendingCoupons.collectAsState(initial = null)
    val categories = loadedCategories.orEmpty()
    val sortOption = loadedSort ?: SortOption.DateAddedDesc
    val pendingCoupons = loadedPending.orEmpty()
    val currencySymbol by couponViewModel.currencySymbol.collectAsState()

    // The list is shown once, complete and in its final order. Each source used to arrive on its
    // own frame (coupons, then categories pushing them down, then the saved sort re-sorting them)
    // and every step animated, so opening the app looked like the cards shuffling into place.
    val ready = couponsLoaded && loadedCategories != null && loadedSort != null && loadedPending != null
    // Item animations explain *changes* (archive, undo, re-sort), so they switch on only after the
    // first complete layout has landed.
    var animateItems by remember { mutableStateOf(false) }
    LaunchedEffect(ready) {
        if (ready) {
            withFrameNanos {}
            withFrameNanos {}
            animateItems = true
        }
    }
    fun LazyItemScope.itemMotion(): Modifier = if (animateItems) Modifier.animateItem() else Modifier

    // Rows composed during this window rise in, staggered; rows composed later (scrolled into view,
    // added, restored by undo) just appear, so only the first look at the list is choreographed.
    var firstShow by remember { mutableStateOf(true) }
    LaunchedEffect(ready) {
        if (ready) {
            delay(FirstShowWindowMillis)
            firstShow = false
        }
    }
    // Skeleton only if loading is slow enough to notice; a fast local load would just flicker.
    var showSkeleton by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SkeletonDelayMillis)
        showSkeleton = true
    }
    val aiRetryingIds by couponViewModel.aiRetryingIds.collectAsState()

    val ext = MaterialTheme.extendedColors
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val snackbarHostState = remember { SnackbarHostState() }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryIds by rememberSaveable { mutableStateOf(emptySet<Long>()) }
    var showSortMenu by remember { mutableStateOf(false) }
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    // Counts requests to start typing an amount, so asking again while the sheet is open works. 0 = none.
    var focusUse by remember { mutableIntStateOf(0) }
    var pass by remember { mutableStateOf<Pair<Coupon, Offset?>?>(null) }
    var editCoupon by remember { mutableStateOf<Coupon?>(null) }
    var hiddenPendingIds by remember { mutableStateOf(emptySet<Long>()) }
    val cardCenters = remember { mutableMapOf<Long, Offset>() }

    fun categoryOf(c: Coupon): Category? = categories.find { it.id == c.categoryId }

    fun showMessage(message: String, onUndo: (() -> Unit)? = null, onExpire: (() -> Unit)? = null) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            var undone = false
            try {
                val result =
                        snackbarHostState.showSnackbar(
                                message = message,
                                actionLabel = if (onUndo != null) "Undo" else null,
                                duration = SnackbarDuration.Short
                        )
                if (result == SnackbarResult.ActionPerformed && onUndo != null) {
                    undone = true
                    onUndo()
                }
            } finally {
                // Also runs if the screen goes away mid-snackbar, so a dismissal is never lost.
                if (!undone) onExpire?.invoke()
            }
        }
    }

    LaunchedEffect(couponViewModel) {
        couponViewModel.undoableChanges.collect { change ->
            showMessage(change.message, onUndo = {
                haptics.tick()
                couponViewModel.undo(change)
            })
        }
    }

    val filteredCoupons =
            coupons.filter { c ->
                c.name.contains(searchQuery, ignoreCase = true) &&
                        (selectedCategoryIds.isEmpty() || c.categoryId in selectedCategoryIds)
            }
                    .sortedBy(sortOption)
    val visiblePending = pendingCoupons.filter { it.id !in hiddenPendingIds }

    // The sheet keeps showing the last coupon while it animates away.
    val selectedCoupon = coupons.find { it.id == selectedId }
    var lastSheetCoupon by remember { mutableStateOf<Coupon?>(null) }
    if (selectedCoupon != null) lastSheetCoupon = selectedCoupon
    LaunchedEffect(selectedId, selectedCoupon) {
        // Fully used or removed elsewhere: let the sheet go.
        if (selectedId != null && selectedCoupon == null) selectedId = null
    }
    val sheetOpen = selectedId != null && selectedCoupon != null
    LaunchedEffect(sheetOpen) { onSheetOpenChange(sheetOpen) }

    val dragY = remember { Animatable(0f) }
    var sheetHeightPx by remember { mutableFloatStateOf(1f) }
    val openProgress = animateFloatAsState(if (sheetOpen) 1f else 0f, Motion.sheet(), label = "sheetDepth")
    // Read only inside graphicsLayer blocks: reading it during composition would recompose the
    // whole screen on every frame of the sheet's open, close and drag.
    fun depth() = openProgress.value * (1f - (dragY.value / sheetHeightPx).coerceIn(0f, 1f))
    val showScrim by remember { derivedStateOf { depth() > 0.001f } }

    // A card held aside by a use swipe (coupon id to offset), so it can slide home once the use
    // sheet closes and the card is rebuilt.
    var heldCard by remember { mutableStateOf<Pair<Long, Float>?>(null) }

    fun openSheet(c: Coupon, use: Boolean = false) {
        focusManager.clearFocus()
        focusUse = if (use) focusUse + 1 else 0
        scope.launch { dragY.snapTo(0f) }
        selectedId = c.id
    }
    fun closeSheet() {
        focusManager.clearFocus()
        selectedId = null
    }
    LaunchedEffect(couponToOpen, ready) {
        if (couponToOpen == null || !ready) return@LaunchedEffect
        // Asked from the database, because the list may not have caught up with a coupon that just arrived.
        val coupon = couponViewModel.find(couponToOpen)
        when {
            coupon == null -> showMessage("That coupon isn’t here anymore")
            coupon.isPending -> editCoupon = coupon
            coupon.isArchived -> showMessage("${coupon.name} is in your archive")
            else -> openSheet(coupon)
        }
        onCouponOpened()
    }
    // A notification has done its job once its coupon was added or dismissed.
    val context = LocalContext.current
    var announcedIds by remember { mutableStateOf(emptySet<Long>()) }
    LaunchedEffect(loadedPending) {
        val ids = loadedPending?.map { it.id }?.toSet() ?: return@LaunchedEffect
        (announcedIds - ids).forEach { CouponNotifier.cancel(context, it) }
        announcedIds = ids
    }
    // Release of a sheet drag at [offset] px with [velocity] px/s: dismiss, or spring back.
    fun settleSheet(offset: Float, velocity: Float) {
        val projected = offset + projectedDistance(velocity)
        if (projected > sheetHeightPx * 0.28f && velocity > -100f) {
            closeSheet()
        } else {
            scope.launch { dragY.animateTo(0f, Motion.momentum(0.3f), velocity) }
        }
    }
    // Pulling the body down past its top drags the whole sheet, the same as the header does.
    val sheetBodyDrag = remember {
        object : NestedScrollConnection {
            var pulled = 0f

            fun moveTo(next: Float) {
                pulled = next
                scope.launch { dragY.snapTo(next) }
            }

            // Pulled down, then back up: lift the sheet before the body starts scrolling.
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (pulled <= 0f || available.y >= 0f) return Offset.Zero
                val take = maxOf(available.y, -pulled)
                moveTo(pulled + take)
                return Offset(0f, take)
            }

            // Whatever downward drag the body couldn't use (it is at the top) moves the sheet.
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                if (pulled == 0f) pulled = dragY.value // grab a sheet that is still springing back
                moveTo(pulled + available.y)
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pulled <= 0f) return Velocity.Zero
                val from = pulled
                pulled = 0f
                settleSheet(from, available.y)
                return available
            }
        }
    }
    BackHandler(enabled = sheetOpen) { closeSheet() }

    val listState = rememberLazyListState()
    LaunchedEffect(listState.isScrollInProgress) { if (listState.isScrollInProgress) focusManager.clearFocus() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    // The add button steps out of the way while reading down the list and returns on any scroll up.
    var fabShown by remember { mutableStateOf(true) }
    val fabScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -1f) fabShown = false else if (available.y > 1f) fabShown = true
                return Offset.Zero
            }
        }
    }
    val listAtTop by remember { derivedStateOf { !listState.canScrollBackward } }
    val fabVisible = (fabShown || listAtTop) && !sheetOpen
    var snackbarHeightPx by remember { mutableFloatStateOf(0f) }

    SharedTransitionLayout(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            Scaffold(
                    modifier =
                            Modifier.graphicsLayer {
                                        // Dim to focus: push the list back while the sheet is up.
                                        val depth = depth()
                                        val s = 1f - 0.055f * depth
                                        scaleX = s
                                        scaleY = s
                                        if (depth > 0.001f) {
                                            clip = true
                                            shape = RoundedCornerShape((24 * depth).dp)
                                        }
                                    }
                                    .nestedScroll(fabScroll)
                                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                                    .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) },
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    topBar = {
                        LargeTopAppBar(
                                title = { Text("Coupons") },
                                actions = {
                                    Box {
                                        IconButton(onClick = { showSortMenu = true }) {
                                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort")
                                        }
                                        SortMenu(
                                                expanded = showSortMenu,
                                                selected = sortOption,
                                                onSelect = {
                                                    couponViewModel.saveSortOption(it)
                                                    showSortMenu = false
                                                },
                                                onDismiss = { showSortMenu = false }
                                        )
                                    }
                                },
                                colors =
                                        TopAppBarDefaults.largeTopAppBarColors(
                                                containerColor = MaterialTheme.colorScheme.background,
                                                scrolledContainerColor = ext.bar,
                                        ),
                                scrollBehavior = scrollBehavior
                        )
                    }
            ) { innerPadding ->
                LazyColumn(
                        state = listState,
                        contentPadding =
                                PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = innerPadding.calculateTopPadding() + 4.dp,
                                        // Room for the add button, so it never covers the last card.
                                        bottom = bottomPadding + FabSize + FabMargin + 24.dp
                                ),
                        modifier = Modifier.fillMaxSize()
                ) {
                    item(key = "search") {
                        SearchField(searchQuery, onQueryChange = { searchQuery = it }, onDone = { focusManager.clearFocus() })
                    }
                    if (!ready && showSkeleton) {
                        // In the rough shape of the list it stands in for, like RestaurantRatings.
                        items(SkeletonRows, key = { "skeleton-$it" }) {
                            CouponCardSkeleton(Modifier.padding(top = if (it == 0) 22.dp else 0.dp, bottom = 10.dp))
                        }
                    }
                    // Top-to-bottom order of the rows, for the first-show stagger.
                    val pendingOrder = 1
                    val listCaptionOrder = if (visiblePending.isNotEmpty()) pendingOrder + 1 + visiblePending.size else 1
                    if (ready && categories.isNotEmpty()) {
                        item(key = "chips") {
                            Box(Modifier.entrance(firstShow, order = 0)) {
                            CategoryChips(
                                    categories = categories,
                                    selectedIds = selectedCategoryIds,
                                    onToggle = { id ->
                                        selectedCategoryIds =
                                                if (id in selectedCategoryIds) selectedCategoryIds - id else selectedCategoryIds + id
                                    },
                                    onClear = { selectedCategoryIds = emptySet() }
                            )
                            }
                        }
                    }
                    if (ready && visiblePending.isNotEmpty()) {
                        item(key = "pending-caption") {
                            SectionCaption(
                                    "Found in your SMS",
                                    trailing = visiblePending.size.toString(),
                                    modifier =
                                            itemMotion()
                                                    .entrance(firstShow, pendingOrder)
                                                    .padding(top = 22.dp, bottom = 10.dp)
                            )
                        }
                        itemsIndexed(visiblePending, key = { _, it -> "pending-${it.id}" }) { i, p ->
                            PendingCouponCard(
                                    coupon = p,
                                    category = categoryOf(p),
                                    currencySymbol = currencySymbol,
                                    isRetryingAi = p.id in aiRetryingIds,
                                    onAdd = {
                                        haptics.confirm()
                                        couponViewModel.approve(p)
                                        showMessage("Added ${p.name}")
                                    },
                                    onDismiss = {
                                        // Hidden now, deleted once the Undo window passes.
                                        hiddenPendingIds = hiddenPendingIds + p.id
                                        showMessage(
                                                "Dismissed ${p.name}",
                                                onUndo = { hiddenPendingIds = hiddenPendingIds - p.id },
                                                onExpire = {
                                                    couponViewModel.reject(p)
                                                    hiddenPendingIds = hiddenPendingIds - p.id
                                                }
                                        )
                                    },
                                    onEdit = { editCoupon = p },
                                    onRetryAi = { couponViewModel.retryAi(p) },
                                    modifier = itemMotion().entrance(firstShow, pendingOrder + 1 + i).padding(bottom = 10.dp)
                            )
                        }
                    }
                    if (ready) item(key = "list-caption") {
                        SectionCaption(
                                sortOption.caption(),
                                trailing =
                                        when {
                                            coupons.isEmpty() -> null
                                            filteredCoupons.size == coupons.size -> "${coupons.size}"
                                            else -> "${filteredCoupons.size} of ${coupons.size}"
                                        },
                                modifier =
                                        itemMotion()
                                                .entrance(firstShow, listCaptionOrder)
                                                .padding(top = 22.dp, bottom = 10.dp)
                        )
                    }
                    if (ready && filteredCoupons.isEmpty()) {
                        item(key = "empty") {
                            EmptyState(
                                    hasCoupons = coupons.isNotEmpty(),
                                    query = searchQuery,
                                    onClear = {
                                        searchQuery = ""
                                        selectedCategoryIds = emptySet()
                                    },
                                    onAdd = onAddCoupon
                            )
                        }
                    }
                    itemsIndexed(if (ready) filteredCoupons else emptyList(), key = { _, it -> it.id }) { i, coupon ->
                        var heightPx by remember { mutableIntStateOf(0) }
                        Box(
                                itemMotion()
                                        .entrance(firstShow, listCaptionOrder + 1 + i)
                                        .padding(bottom = 10.dp)
                                        // Hold the row's space while its card is up in the sheet.
                                        .heightIn(min = with(density) { heightPx.toDp() })
                        ) {
                            AnimatedVisibility(
                                    visible = selectedId != coupon.id,
                                    enter = fadeIn(),
                                    exit = fadeOut()
                            ) {
                                SwipeableCouponCard(
                                        coupon = coupon,
                                        category = categoryOf(coupon),
                                        currencySymbol = currencySymbol,
                                        onClick = { openSheet(coupon) },
                                        onLongPress = {
                                            if (coupon.redeemValue() != null) pass = coupon to cardCenters[coupon.id]
                                            else showMessage("No redeem code saved for ${coupon.name}")
                                        },
                                        onSwipeUse = { at ->
                                            heldCard = coupon.id to at
                                            openSheet(coupon, use = true)
                                        },
                                        holdAside = selectedId == coupon.id,
                                        heldOffset = heldCard?.takeIf { it.first == coupon.id }?.second ?: 0f,
                                        onReturnedHome = { if (heldCard?.first == coupon.id) heldCard = null },
                                        onSwipeRedeem = { couponViewModel.redeemOneTimeUndoable(coupon) },
                                        onSwipeArchive = { couponViewModel.archiveUndoable(coupon) },
                                        modifier =
                                                Modifier.onSizeChanged { heightPx = it.height }
                                                        .onGloballyPositioned { cardCenters[coupon.id] = it.boundsInWindow().center },
                                        cardModifier =
                                                Modifier.sharedBounds(
                                                        rememberSharedContentState(key = "coupon-${coupon.id}"),
                                                        animatedVisibilityScope = this@AnimatedVisibility,
                                                        boundsTransform = SheetBoundsTransform,
                                                        clipInOverlayDuringTransition = OverlayClip(CouponCardShape)
                                                )
                                )
                            }
                        }
                    }
                }
            }

            // Add button: floats above the tab bar, rises over a snackbar, slides under the bar to hide.
            val fabHidden = animateFloatAsState(if (fabVisible) 0f else 1f, Motion.standard(0.3f), label = "fabHidden")
            val fabLift = animateFloatAsState(snackbarHeightPx, Motion.standard(0.3f), label = "fabLift")
            val fabInteraction = remember { MutableInteractionSource() }
            Box(
                    Modifier.align(Alignment.BottomEnd)
                            .padding(end = 20.dp, bottom = bottomPadding + FabMargin)
                            .graphicsLayer {
                                val hidden = fabHidden.value
                                translationY = hidden * (size.height + (bottomPadding + FabMargin).toPx()) - fabLift.value
                                alpha = 1f - hidden
                            }
                            .pressScale(fabInteraction, 0.92f)
                            .shadow(10.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                            .size(FabSize)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable(
                                    interactionSource = fabInteraction,
                                    indication = null,
                                    enabled = fabVisible,
                                    role = Role.Button,
                                    onClick = onAddCoupon
                            ),
                    contentAlignment = Alignment.Center
            ) {
                Icon(
                        Icons.Filled.Add,
                        contentDescription = "Add coupon",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(28.dp)
                )
            }

            // Scrim
            if (showScrim) {
                Box(
                        Modifier.fillMaxSize()
                                .graphicsLayer { alpha = depth() }
                                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
                                .pointerInput(Unit) { detectTapGestures { closeSheet() } }
                )
            }

            // Detail sheet: morphs out of the card it was opened from.
            AnimatedVisibility(
                    visible = sheetOpen,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
            ) {
                val c = lastSheetCoupon
                if (c != null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                        Column(
                                Modifier.fillMaxWidth()
                                        .fillMaxHeight(0.92f)
                                        .onSizeChanged { sheetHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                                        .offset { IntOffset(0, dragY.value.roundToInt()) }
                                        .sharedBounds(
                                                rememberSharedContentState(key = "coupon-${c.id}"),
                                                animatedVisibilityScope = this@AnimatedVisibility,
                                                boundsTransform = SheetBoundsTransform,
                                                clipInOverlayDuringTransition = OverlayClip(SheetShape)
                                        )
                                        .clip(SheetShape)
                                        .background(ext.sheet)
                                        .nestedScroll(sheetBodyDrag)
                        ) {
                          // The sheet sits outside the Scaffold, so nothing else sets its content color.
                          CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                            CouponSheetHeader(
                                    coupon = c,
                                    category = categoryOf(c),
                                    currencySymbol = currencySymbol,
                                    onDone = ::closeSheet,
                                    modifier =
                                            Modifier.pointerInput(c.id) {
                                                val tracker = VelocityTracker()
                                                var raw = 0f
                                                detectVerticalDragGestures(
                                                        onDragStart = {
                                                            tracker.resetTracking()
                                                            raw = dragY.value
                                                            scope.launch { dragY.stop() }
                                                        },
                                                        onVerticalDrag = { change, dy ->
                                                            change.consume()
                                                            raw += dy
                                                            // The header moves with the finger, so track the
                                                            // accumulated drag rather than local positions.
                                                            tracker.addPosition(change.uptimeMillis, Offset(0f, raw))
                                                            val next = if (raw < 0f) -rubberband(-raw, sheetHeightPx) else raw
                                                            scope.launch { dragY.snapTo(next) }
                                                        },
                                                        onDragEnd = { settleSheet(dragY.value, tracker.calculateVelocity().y) },
                                                        onDragCancel = { scope.launch { dragY.animateTo(0f, Motion.standard(0.3f)) } }
                                                )
                                            }
                            )
                            CouponSheetBody(
                                    coupon = c,
                                    currencySymbol = currencySymbol,
                                    focusUse = focusUse,
                                    onUse = { amount ->
                                        couponViewModel.useUndoable(
                                                c,
                                                amount,
                                                "Used ${formatMoney(amount, currencySymbol)} from ${c.name}"
                                        )
                                    },
                                    onRedeem = {
                                        closeSheet()
                                        couponViewModel.redeemOneTimeUndoable(c)
                                    },
                                    onShowCode = { origin -> pass = c to origin },
                                    onHistory = {
                                        closeSheet()
                                        onNavigateToHistory(c.id)
                                    },
                                    onEdit = { editCoupon = c },
                                    onArchive = {
                                        closeSheet()
                                        couponViewModel.archiveUndoable(c)
                                    },
                                    onDelete = {
                                        closeSheet()
                                        couponViewModel.delete(c)
                                        showMessage("Deleted ${c.name}")
                                    },
                                    modifier = Modifier.weight(1f)
                            )
                          }
                        }
                    }
                }
            }

            SnackbarHost(
                    snackbarHostState,
                    modifier =
                            Modifier.align(Alignment.BottomCenter)
                                    .then(if (sheetOpen) Modifier.navigationBarsPadding() else Modifier.padding(bottom = bottomPadding))
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    // Empty host measures 0; a shown snackbar lifts the add button by its height.
                                    .onSizeChanged { snackbarHeightPx = it.height.toFloat() }
            ) { AppSnackbar(it) }
        }
    }

    pass?.let { (coupon, origin) ->
        RedeemPass(
                coupon = coupon,
                category = categoryOf(coupon),
                originInWindow = origin,
                currencySymbol = currencySymbol,
                onUse = { openSheet(coupon, use = true) },
                onRedeem = {
                    closeSheet()
                    couponViewModel.redeemOneTimeUndoable(coupon)
                },
                onDismiss = { pass = null }
        )
    }

    editCoupon?.let { coupon ->
        // Its own form for each coupon, so one coupon's details are never saved to another.
        key(coupon.id) {
        EditCouponDialog(
                coupon = coupon,
                categoryViewModel = categoriesViewModel,
                couponViewModel = couponViewModel,
                onDismiss = { editCoupon = null }
        )
        }
    }
}

@Composable
private fun SortMenu(expanded: Boolean, selected: SortOption, onSelect: (SortOption) -> Unit, onDismiss: () -> Unit) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        listOf(
                SortOption.DateAddedDesc to "Date added (newest)",
                SortOption.DateAddedAsc to "Date added (oldest)",
                SortOption.DateAsc to "Expiration (soonest)",
                SortOption.DateDesc to "Expiration (latest)",
                SortOption.NameAsc to "Name (A–Z)",
                SortOption.NameDesc to "Name (Z–A)",
        ).forEach { (option, label) ->
            DropdownMenuItem(
                    text = { Text(label) },
                    onClick = { onSelect(option) },
                    trailingIcon = { if (option == selected) Icon(Icons.Filled.Check, contentDescription = "Selected") }
            )
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, onDone: () -> Unit) {
    val ext = MaterialTheme.extendedColors
    Row(
            Modifier.fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ext.fillStrong)
                    .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text("Search coupons", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onDone() }),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search coupons" }
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun CategoryChips(
        categories: List<Category>,
        selectedIds: Set<Long>,
        onToggle: (Long) -> Unit,
        onClear: () -> Unit,
) {
    LazyRow(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "all") { Chip("All", selected = selectedIds.isEmpty(), dot = null, onClick = onClear) }
        items(categories, key = { it.id }) { category ->
            Chip(category.name, selected = category.id in selectedIds, dot = categoryColor(category.colorHex)) { onToggle(category.id) }
        }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, dot: Color?, onClick: () -> Unit) {
    PillButton(
            onClick = onClick,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.extendedColors.card,
            modifier = Modifier.semantics { this.selected = selected },
            horizontalPadding = 14.dp
    ) {
        if (dot != null) {
            CategoryDot(dot, size = 7.dp)
            Spacer(Modifier.width(6.dp))
        }
        Text(
                label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
                color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun EmptyState(hasCoupons: Boolean, query: String, onClear: () -> Unit, onAdd: () -> Unit) {
    Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
                if (hasCoupons) "No coupons match" else "No coupons yet",
                style = MaterialTheme.typography.titleLarge,
        )
        Text(
                when {
                    !hasCoupons -> "Add one with +, or ClipIt will find them in your SMS."
                    query.isNotBlank() -> "Nothing matches “$query” with these filters."
                    else -> "No coupons in the selected categories."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        if (hasCoupons) SmallButton("Clear filters", filled = false, onClick = onClear)
        else SmallButton("Add coupon", filled = true, onClick = onAdd)
    }
}
