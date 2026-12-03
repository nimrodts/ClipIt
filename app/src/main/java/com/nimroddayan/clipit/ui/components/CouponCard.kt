package com.nimroddayan.clipit.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nimroddayan.clipit.data.model.Category
import com.nimroddayan.clipit.data.model.Coupon
import com.nimroddayan.clipit.ui.motion.Motion
import com.nimroddayan.clipit.ui.motion.rubberband
import com.nimroddayan.clipit.ui.motion.rubberbandInverse
import com.nimroddayan.clipit.ui.motion.shouldCommitSwipe
import com.nimroddayan.clipit.ui.motion.springStiffness
import com.nimroddayan.clipit.ui.theme.extendedColors
import com.nimroddayan.clipit.ui.theme.tabular
import com.nimroddayan.clipit.util.ExpiryLabel
import com.nimroddayan.clipit.util.ExpiryUrgency
import com.nimroddayan.clipit.util.expiryLabel
import com.nimroddayan.clipit.util.formatMoney
import com.nimroddayan.clipit.util.formatMoneyShort
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val CouponCardShape = RoundedCornerShape(18.dp)

/**
 * Fraction of the card width the *finger* must (be projected to) travel to commit. The card
 * itself stays near home, so the decision follows the finger, not the card.
 */
private const val CommitFraction = 0.4f
/** The card can never travel further than this fraction of its width while held. */
private const val MaxTravelFraction = 0.36f
/**
 * How much the card yields to the finger, from the first pixel: it moves at most this fraction
 * of the drag and less the further it goes. Lower = heavier.
 */
private const val Yield = 0.46f
/** How far the card gives way ("falls") once the finger crosses the commit point. */
private val GravityPull = 28.dp
/** Padding between the card edge and the revealed action label. */
private val ActionInset = 22.dp
/** Breathing room past the label once the card has given way. */
private val RevealMargin = 16.dp
/** Used for the label's width until it has been measured. */
private val FallbackActionWidth = 100.dp
/** Once committed, the finger must come back this far before it un-commits. */
private val ArmHysteresis = 24.dp
/** The card has mass: it chases the finger through this spring rather than sticking to it. */
private val FollowSpring = spring<Float>(dampingRatio = 0.82f, stiffness = springStiffness(0.13f))
/** The pull past the commit point lands with a little bounce. */
private val GravitySpring = spring<Float>(dampingRatio = 0.6f, stiffness = springStiffness(0.22f))
/** How long after crossing the commit point the bouncier gravity spring stays in charge. */
private const val GravityMillis = 220L
private const val LongPressMillis = 450L
private const val HoldHintMillis = 120L

@Composable
fun expiryColor(expiry: ExpiryLabel): Color =
        when (expiry.urgency) {
            ExpiryUrgency.Expired -> MaterialTheme.colorScheme.error
            ExpiryUrgency.Soon -> MaterialTheme.extendedColors.warn
            ExpiryUrgency.Normal -> MaterialTheme.colorScheme.onSurfaceVariant
        }

@Composable
fun BalanceBar(fraction: Float, dim: Boolean, modifier: Modifier = Modifier, height: Int = 4) {
    val ext = MaterialTheme.extendedColors
    Box(
            modifier.fillMaxWidth()
                    .height(height.dp)
                    .clip(RoundedCornerShape((height / 2).dp))
                    .background(ext.fillStrong)
    ) {
        Box(
                Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape((height / 2).dp))
                        .background(if (dim) ext.inkTertiary else MaterialTheme.colorScheme.primary)
        )
    }
}

@Composable
fun Pill(text: String, modifier: Modifier = Modifier) {
    Surface(
            modifier = modifier,
            shape = MaterialTheme.shapes.extraSmall,
            color = MaterialTheme.extendedColors.fill,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
                text,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

/** The card's face: name and balance, category and relative expiry, balance bar. */
@Composable
fun CouponCardContent(
        coupon: Coupon,
        category: Category?,
        currencySymbol: String,
        modifier: Modifier = Modifier,
        /** Shown instead of the expiry once the coupon is archived. */
        archivedLabel: String? = null,
) {
    val ext = MaterialTheme.extendedColors
    val expiry = remember(coupon.expirationDate) { expiryLabel(coupon.expirationDate) }
    val fraction by
            animateFloatAsState(
                    targetValue =
                            if (coupon.initialValue > 0) (coupon.currentValue / coupon.initialValue).toFloat()
                            else 0f,
                    animationSpec = Motion.standard(0.5f),
                    label = "balance"
            )
    Column(modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 15.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                    coupon.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(12.dp))
            if (coupon.isOneTime) {
                Pill("Single use")
            } else {
                Text(
                        formatMoney(coupon.currentValue, currencySymbol),
                        style =
                                MaterialTheme.typography.titleLarge
                                        .copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                                        .tabular,
                        color =
                                if (coupon.currentValue <= 0) ext.inkTertiary
                                else MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier.weight(1f)
          ) {
            CategoryDot(categoryColor(category?.colorHex))
            Text(
                    category?.name ?: "Uncategorized",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
            )
            Text("·", style = MaterialTheme.typography.bodySmall, color = ext.inkTertiary)
            Text(
                    archivedLabel ?: expiry.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (archivedLabel != null) MaterialTheme.colorScheme.onSurfaceVariant else expiryColor(expiry),
                    fontWeight =
                            if (archivedLabel != null || expiry.urgency == ExpiryUrgency.Normal) FontWeight.Normal else FontWeight.Medium,
                    maxLines = 1
            )
          }
            if (!coupon.isOneTime) {
                Text(
                        "of ${formatMoneyShort(coupon.initialValue, currencySymbol)}",
                        style = MaterialTheme.typography.bodySmall.tabular,
                        color = ext.inkTertiary,
                        maxLines = 1
                )
            }
        }
        if (!coupon.isOneTime) {
            Spacer(Modifier.height(12.dp))
            BalanceBar(fraction, dim = archivedLabel != null || expiry.daysLeft < 0)
        }
    }
}

private enum class GestureMode { Pending, Swipe, Scroll, LongPress }

/**
 * A coupon card that is tapped to open, long-pressed to show its code, and swiped:
 * right to use (or redeem a single-use coupon), left to archive.
 *
 * After a touch-slop of hysteresis the card chases the finger through a spring (so it has weight),
 * against heavy resistance the whole way: it yields only a fraction of the drag and stays near
 * home. When the finger crosses the commit point the card gives way by [GravityPull] and holds
 * there until the finger comes back past a hysteresis band. On release it decides by the
 * finger's projected position rather than where it was let go.
 * It can be caught mid-flight.
 *
 * A committed use swipe holds the card aside, with the action uncovered, and reports that offset
 * through [onSwipeUse]. While [holdAside] is true (its sheet is open) the card stays there; the
 * moment it turns false the card springs home from wherever it is. That is driven by state, not by
 * a timer or by the card being rebuilt, so it can't be missed. If the card was disposed while the
 * sheet was open, [heldOffset] lets the rebuilt card start where it was held; [onReturnedHome]
 * says that offset has been taken back.
 *
 * @param cardModifier applied to the moving card surface (e.g. a shared-element modifier).
 */
@Composable
fun SwipeableCouponCard(
        coupon: Coupon,
        category: Category?,
        currencySymbol: String,
        onClick: () -> Unit,
        onLongPress: () -> Unit,
        onSwipeUse: (heldAt: Float) -> Unit,
        onSwipeRedeem: () -> Unit,
        onSwipeArchive: () -> Unit,
        modifier: Modifier = Modifier,
        cardModifier: Modifier = Modifier,
        holdAside: Boolean = false,
        heldOffset: Float = 0f,
        onReturnedHome: () -> Unit = {},
) {
    val ext = MaterialTheme.extendedColors
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val offset = remember { Animatable(heldOffset) }
    // A finger is on the card: it owns the offset, so nothing else may move it.
    var touching by remember { mutableStateOf(false) }
    val currentOnReturnedHome by rememberUpdatedState(onReturnedHome)
    LaunchedEffect(holdAside) {
        if (!holdAside && offset.value != 0f && !touching) {
            // The held offset is consumed now; a later rebuild must not start aside again.
            currentOnReturnedHome()
            // From the live value, critically damped: no momentum carried this, so no bounce.
            offset.animateTo(0f, Motion.standard(0.35f))
        }
    }
    var widthPx by remember { mutableFloatStateOf(1f) }
    var pressed by remember { mutableStateOf(false) }
    var holding by remember { mutableStateOf(false) }
    var armed by remember { mutableStateOf(false) }

    val currentCoupon by rememberUpdatedState(coupon)
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val currentOnUse by rememberUpdatedState(onSwipeUse)
    val currentOnRedeem by rememberUpdatedState(onSwipeRedeem)
    val currentOnArchive by rememberUpdatedState(onSwipeArchive)

    val scale by
            animateFloatAsState(
                    targetValue = if (holding) 0.95f else if (pressed) 0.97f else 1f,
                    animationSpec =
                            when {
                                holding -> tween(330, easing = FastOutLinearInEasing)
                                pressed -> tween(100, easing = LinearOutSlowInEasing)
                                else -> Motion.standard(0.3f)
                            },
                    label = "cardPress"
            )
    val iconScale by
            animateFloatAsState(
                    targetValue = if (armed) 1.28f else 1f,
                    animationSpec = spring(dampingRatio = 0.5f, stiffness = 700f),
                    label = "armedIcon"
            )

    // How far the finger has dragged, in its own space; the card shows a resisted fraction of it.
    var fingerDrag by remember { mutableFloatStateOf(0f) }
    // Width of the revealed label + icon behind the card, measured once the swipe shows it.
    var actionWidthPx by remember { mutableFloatStateOf(0f) }

    /** How far the card must travel for the action's label and icon to be fully uncovered. */
    fun revealPx(): Float =
            with(density) {
                (if (actionWidthPx > 0f) actionWidthPx else FallbackActionWidth.toPx()) +
                        ActionInset.toPx() + RevealMargin.toPx()
            }

    fun settle(velocity: Float) {
        val x = fingerDrag
        fingerDrag = 0f
        armed = false
        if (shouldCommitSwipe(x, velocity, widthPx * CommitFraction)) {
            haptics.confirm()
            val c = currentCoupon
            if (x > 0 && !c.isOneTime) {
                // Use: hold with the action uncovered, open the sheet once the card is there.
                val held = revealPx()
                val closeEnoughPx = with(density) { 2.dp.toPx() }
                scope.launch {
                    // Open the sheet the moment the card is visibly in place. Waiting for the spring
                    // to fully settle means sitting through its invisible sub-pixel tail, which
                    // reads as a pause. Usually the card is already there when the finger lifts.
                    var opened = false
                    fun open() {
                        if (!opened) {
                            opened = true
                            currentOnUse(held)
                        }
                    }
                    if (abs(offset.value - held) < closeEnoughPx) open()
                    offset.animateTo(held, Motion.standard(0.25f), offset.velocity) {
                        if (abs(value - held) < closeEnoughPx) open()
                    }
                    open()
                }
                return
            }
            val action = if (x < 0) currentOnArchive else currentOnRedeem
            // Fly off in the swipe direction, and act only once the card has fully left the
            // screen, so nothing cuts the motion short. The spring's tail past the edge is
            // invisible, so there's no need to wait for it to settle.
            scope.launch {
                var acted = false
                offset.animateTo(sign(x) * widthPx * 1.15f, Motion.standard(0.3f), velocity) {
                    if (!acted && abs(value) >= widthPx) {
                        acted = true
                        action()
                    }
                }
                if (!acted) action()
            }
        } else {
            scope.launch { offset.animateTo(0f, Motion.momentum(), offset.velocity) }
        }
    }

    Box(modifier.fillMaxWidth().onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }) {
        // Only the swipe direction recomposes; the offset itself is read in the draw layer, so a
        // swipe doesn't rebuild the card every frame.
        val direction by remember { derivedStateOf { sign(offset.value) } }
        if (direction != 0f) {
            val toRight = direction > 0
            val revealPx = with(density) { 40.dp.toPx() }
            Row(
                    modifier =
                            Modifier.matchParentSize()
                                    .graphicsLayer { alpha = (abs(offset.value) / revealPx).coerceIn(0f, 1f) }
                                    .clip(CouponCardShape)
                                    .background(if (toRight) MaterialTheme.colorScheme.primary else ext.archive)
                                    .padding(horizontal = ActionInset),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (toRight) Arrangement.Start else Arrangement.End
            ) {
                val tint = if (toRight) MaterialTheme.colorScheme.onPrimary else Color.White
                Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.onSizeChanged { actionWidthPx = it.width.toFloat() }
                ) {
                if (toRight) {
                    Icon(
                            if (coupon.isOneTime) Icons.Outlined.CheckCircle else Icons.Outlined.ShoppingCart,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.graphicsLayer { scaleX = iconScale; scaleY = iconScale }
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (coupon.isOneTime) "Redeem" else "Use", color = tint, style = MaterialTheme.typography.labelLarge)
                } else {
                    Text("Archive", color = tint, style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.width(8.dp))
                    Icon(
                            Icons.Outlined.Archive,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.graphicsLayer { scaleX = iconScale; scaleY = iconScale }
                    )
                }
                }
            }
        }

        Box(
                // Ahead of graphicsLayer, so the finger is measured against the card's resting place.
                // Measured against the moving card, each frame's offset fed back into the next and
                // the card shook.
                Modifier.pointerInput(coupon.id) {
                            val slop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                touching = true
                                var mode = GestureMode.Pending
                                var settled = false
                                try {
                                val tracker = VelocityTracker()
                                tracker.addPosition(down.uptimeMillis, down.position)
                                val startOffset = offset.value
                                val maxTravelPx = widthPx * MaxTravelFraction
                                val commitPx = widthPx * CommitFraction
                                val pullPx = GravityPull.toPx()
                                val armHysteresisPx = ArmHysteresis.toPx()
                                if (abs(startOffset) > 1f || offset.isRunning) {
                                    // Caught mid-flight: keep tracking from where it is.
                                    mode = GestureMode.Swipe
                                    scope.launch { offset.stop() }
                                } else {
                                    pressed = true
                                }
                                // Where the card heads for a given finger drag.
                                fun goalFor(drag: Float, isArmed: Boolean): Float {
                                    val resisted = rubberband(drag, maxTravelPx, Yield)
                                    // Committed: give way by the pull, and at least far enough
                                    // that the action's label and icon are fully uncovered.
                                    return if (isArmed) sign(drag) * maxOf(abs(resisted) + pullPx, revealPx())
                                    else resisted
                                }
                                // Caught mid-flight, pick up the finger drag that explains where
                                // the card is. The held spot and a card flying off lie past what
                                // the resistance curve can reach, where its inverse saturates and
                                // the card would ignore the finger, so invert a clamped value and
                                // carry the rest as a fixed bias: the card continues from exactly
                                // where it was caught and still answers every pixel of drag.
                                val startDrag =
                                        rubberbandInverse(
                                                startOffset.coerceIn(-maxTravelPx / 2, maxTravelPx / 2),
                                                maxTravelPx,
                                                Yield
                                        )
                                armed = abs(startDrag) > commitPx
                                val catchBias = startOffset - goalFor(startDrag, armed)
                                val holdJob =
                                        scope.launch {
                                            delay(HoldHintMillis)
                                            if (mode == GestureMode.Pending) holding = true
                                        }
                                val deadline = down.uptimeMillis + LongPressMillis
                                var hysteresis = 0f
                                var gravityUntil = 0L
                                fingerDrag = startDrag
                                var tapped = false
                                var releaseVelocity = 0f

                                while (true) {
                                    val event: PointerEvent? =
                                            if (mode == GestureMode.Pending) {
                                                val remaining = deadline - SystemClock.uptimeMillis()
                                                if (remaining <= 0) null
                                                else withTimeoutOrNull(remaining) { awaitPointerEvent() }
                                            } else {
                                                awaitPointerEvent()
                                            }

                                    if (event == null) {
                                        mode = GestureMode.LongPress
                                        pressed = false
                                        holding = false
                                        haptics.longPress()
                                        currentOnLongPress()
                                        // Swallow the rest of this touch so lifting doesn't count as a tap.
                                        do {
                                            val e = awaitPointerEvent()
                                            e.changes.forEach { it.consume() }
                                        } while (e.changes.any { it.pressed })
                                        break
                                    }

                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (change.changedToUpIgnoreConsumed()) {
                                        if (mode == GestureMode.Pending && !change.isConsumed) tapped = true
                                        if (mode == GestureMode.Swipe) {
                                            tracker.addPosition(change.uptimeMillis, change.position)
                                            releaseVelocity = tracker.calculateVelocity().x
                                        }
                                        break
                                    }
                                    if (mode == GestureMode.Pending && change.isConsumed) {
                                        mode = GestureMode.Scroll // a scrolling parent took this touch
                                        break
                                    }

                                    tracker.addPosition(change.uptimeMillis, change.position)
                                    val total: Offset = change.position - down.position
                                    if (mode == GestureMode.Pending) {
                                        if (abs(total.x) > slop && abs(total.x) > abs(total.y)) {
                                            mode = GestureMode.Swipe
                                            hysteresis = sign(total.x) * slop
                                            pressed = false
                                            holding = false
                                        } else if (abs(total.y) > slop) {
                                            mode = GestureMode.Scroll
                                            break
                                        }
                                    }
                                    if (mode == GestureMode.Swipe) {
                                        change.consume()
                                        val drag = startDrag + total.x - hysteresis
                                        fingerDrag = drag
                                        // Arm when the finger reaches the commit point; disarm only
                                        // once it comes back a bit, so it doesn't flutter at the edge.
                                        val nowArmed =
                                                if (armed) abs(drag) > commitPx - armHysteresisPx
                                                else abs(drag) > commitPx
                                        if (nowArmed != armed) {
                                            armed = nowArmed
                                            haptics.tick()
                                            gravityUntil = change.uptimeMillis + GravityMillis
                                        }
                                        val spec =
                                                if (change.uptimeMillis < gravityUntil) GravitySpring
                                                else FollowSpring
                                        val goal = goalFor(drag, armed) + catchBias
                                        // Animatable keeps velocity across retargets, so the card
                                        // carries momentum as it chases the finger.
                                        scope.launch {
                                            offset.animateTo(goal, spec)
                                        }
                                    }
                                }

                                holdJob.cancel()
                                pressed = false
                                holding = false
                                touching = false
                                settled = true
                                when {
                                    tapped -> currentOnClick()
                                    mode == GestureMode.Swipe -> settle(releaseVelocity)
                                }
                                } finally {
                                    // The gesture was cut off (the system took the touch, or the
                                    // card left composition mid-swipe). Never leave the card
                                    // stranded where the finger last had it.
                                    if (!settled) {
                                        touching = false
                                        pressed = false
                                        holding = false
                                        if (mode == GestureMode.Swipe) settle(0f)
                                    }
                                }
                            }
                        }
                        // A placement offset rather than a draw-only translation, so the sheet's
                        // shared-element morph sees where the card really is: it grows out of the
                        // card's current spot and returns to it. Read in the placement lambda, so a
                        // swipe re-places the card without recomposing or remeasuring it.
                        .offset { IntOffset(offset.value.roundToInt(), 0) }
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .then(cardModifier)
                        .clip(CouponCardShape)
                        .background(ext.card)
                        .semantics(mergeDescendants = true) {
                            role = Role.Button
                            onClick(label = "Open details") {
                                currentOnClick()
                                true
                            }
                            onLongClick(label = "Show redeem code") {
                                currentOnLongPress()
                                true
                            }
                            customActions =
                                    listOf(
                                            CustomAccessibilityAction(
                                                    if (coupon.isOneTime) "Redeem" else "Use"
                                            ) {
                                                if (currentCoupon.isOneTime) currentOnRedeem() else currentOnUse(0f)
                                                true
                                            },
                                            CustomAccessibilityAction("Archive") {
                                                currentOnArchive()
                                                true
                                            },
                                    )
                        }
        ) {
            CouponCardContent(coupon, category, currencySymbol)
        }
    }
}
