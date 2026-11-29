package com.example.ui.components

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BajarAmber
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.MealTeal
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/**
 * Zero-animation press indication: paints an immediate crisp highlight on press and removes it
 * immediately on release/cancel without launching ripple fade-in or fade-out animations.
 */
object InstantPressIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode {
        return InstantPressNode(interactionSource)
    }

    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = 0x496E7374
}

private class InstantPressNode(
    private val interactionSource: InteractionSource,
) : Modifier.Node(), DrawModifierNode {
    private var isPressed = false

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                val nextPressed = when (interaction) {
                    is PressInteraction.Press -> true
                    is PressInteraction.Release, is PressInteraction.Cancel -> false
                    else -> isPressed
                }
                if (nextPressed != isPressed) {
                    isPressed = nextPressed
                    invalidateDraw()
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (isPressed) {
            drawRect(color = PressHighlightColor)
        }
    }

    private companion object {
        val PressHighlightColor = Color(0x18888888)
    }
}

val ActionIconRipple: IndicationNodeFactory = InstantPressIndication

val IncomeColorFilter = ColorFilter.tint(IncomeGreen)
val ExpenseColorFilter = ColorFilter.tint(ExpenseCoral)
val BajarColorFilter = ColorFilter.tint(BajarAmber)
val MealColorFilter = ColorFilter.tint(MealTeal)

@Immutable
class FastCardMetrics(
    val corner22: CornerRadius,
    val corner20: CornerRadius,
    val corner16: CornerRadius,
    val corner14: CornerRadius,
    val corner12: CornerRadius,
    val corner8: CornerRadius,
    val corner6: CornerRadius,
    val stroke1: Stroke,
    val badgeSize42: Size,
    val badgeSize44: Size,
    val badgeLeft14Px: Float,
    val iconSize24: Size,
    val iconSize20: Size,
)

@Composable
fun rememberFastCardMetrics(): FastCardMetrics {
    val density = LocalDensity.current
    return remember(density) {
        with(density) {
            val r22 = 22.dp.toPx()
            val r20 = 20.dp.toPx()
            val r16 = 16.dp.toPx()
            val r14 = 14.dp.toPx()
            val r12 = 12.dp.toPx()
            val r8 = 8.dp.toPx()
            val r6 = 6.dp.toPx()
            val b42 = 42.dp.toPx()
            val b44 = 44.dp.toPx()
            val icon24 = 24.dp.toPx()
            val icon20 = 20.dp.toPx()
            FastCardMetrics(
                corner22 = CornerRadius(r22, r22),
                corner20 = CornerRadius(r20, r20),
                corner16 = CornerRadius(r16, r16),
                corner14 = CornerRadius(r14, r14),
                corner12 = CornerRadius(r12, r12),
                corner8 = CornerRadius(r8, r8),
                corner6 = CornerRadius(r6, r6),
                stroke1 = Stroke(width = 1.dp.toPx()),
                badgeSize42 = Size(b42, b42),
                badgeSize44 = Size(b44, b44),
                badgeLeft14Px = 14.dp.toPx(),
                iconSize24 = Size(icon24, icon24),
                iconSize20 = Size(icon20, icon20),
            )
        }
    }
}

fun DrawScope.drawCenteredPainter(
    painter: Painter,
    targetSize: Size,
    colorFilter: ColorFilter?,
) {
    val dx = (size.width - targetSize.width) * 0.5f
    val dy = (size.height - targetSize.height) * 0.5f
    translate(left = dx, top = dy) {
        with(painter) {
            draw(size = targetSize, colorFilter = colorFilter)
        }
    }
}

fun DrawScope.drawLeftBadgeWithPainter(
    badgeLeftPx: Float,
    badgeSize: Size,
    badgeCorner: CornerRadius,
    badgeBg: Color,
    painter: Painter,
    iconSize: Size,
    iconFilter: ColorFilter?,
) {
    val top = (size.height - badgeSize.height) * 0.5f
    drawRoundRect(
        color = badgeBg,
        topLeft = Offset(badgeLeftPx, top),
        size = badgeSize,
        cornerRadius = badgeCorner
    )
    val iconLeft = badgeLeftPx + (badgeSize.width - iconSize.width) * 0.5f
    val iconTop = top + (badgeSize.height - iconSize.height) * 0.5f
    translate(left = iconLeft, top = iconTop) {
        with(painter) {
            draw(size = iconSize, colorFilter = iconFilter)
        }
    }
}

fun Modifier.fastCardSurface(
    backgroundColor: Color,
    borderColor: Color,
    cornerRadius: CornerRadius,
    stroke: Stroke,
): Modifier = this.drawBehind {
    drawRoundRect(color = backgroundColor, cornerRadius = cornerRadius)
    drawRoundRect(color = borderColor, cornerRadius = cornerRadius, style = stroke)
}

fun Modifier.fastBgRect(
    backgroundColor: Color,
    cornerRadius: CornerRadius,
): Modifier = this.drawBehind {
    drawRoundRect(color = backgroundColor, cornerRadius = cornerRadius)
}

private val SegmentedPillShape = RoundedCornerShape(14.dp)
private val ChoiceChipShape = RoundedCornerShape(10.dp)

fun Modifier.fastRoundedCard(
    backgroundColor: Color,
    borderColor: Color,
    cornerRadiusDp: Dp = 16.dp,
    borderWidthDp: Dp = 1.dp,
): Modifier = this.drawWithCache {
    val radiusPx = cornerRadiusDp.toPx()
    val corner = CornerRadius(radiusPx, radiusPx)
    val stroke = Stroke(width = borderWidthDp.toPx())
    onDrawBehind {
        drawRoundRect(color = backgroundColor, cornerRadius = corner)
        drawRoundRect(color = borderColor, cornerRadius = corner, style = stroke)
    }
}

fun Modifier.fastRoundedBg(
    backgroundColor: Color,
    cornerRadiusDp: Dp = 12.dp,
): Modifier = this.drawWithCache {
    val radiusPx = cornerRadiusDp.toPx()
    val corner = CornerRadius(radiusPx, radiusPx)
    onDrawBehind {
        drawRoundRect(color = backgroundColor, cornerRadius = corner)
    }
}

@Composable
@NonRestartableComposable
fun FastText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style,
        maxLines = maxLines,
        overflow = overflow,
        color = ColorProducer { color },
    )
}

@Composable
fun FastProgressBar(
    progress: Float,
    fillColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)
    Canvas(modifier = modifier) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(
            color = trackColor,
            size = size,
            cornerRadius = radius
        )
        if (clamped > 0f) {
            drawRoundRect(
                color = fillColor,
                size = Size(size.width * clamped, size.height),
                cornerRadius = radius
            )
        }
    }
}

@Composable
fun <T> InstantSegmentedBar(
    options: List<T>,
    selected: T,
    labelProvider: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    testTagProvider: ((T) -> String)? = null,
) {
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val unselectedBg = MaterialTheme.colorScheme.surface
    val selectedBg = MaterialTheme.colorScheme.secondaryContainer
    val selectedText = MaterialTheme.colorScheme.onSecondaryContainer
    val unselectedText = MaterialTheme.colorScheme.onSurfaceVariant
    val labelStyle = MaterialTheme.typography.labelLarge

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(SegmentedPillShape)
            .background(unselectedBg)
            .border(1.dp, borderColor, SegmentedPillShape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { idx, option ->
            if (idx > 0) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(borderColor)
                )
            }
            val isSelected = option == selected
            val baseMod = Modifier
                .weight(1f)
                .fillMaxHeight()
                .then(if (isSelected) Modifier.background(selectedBg) else Modifier)
                .clickable(
                    interactionSource = null,
                    indication = InstantPressIndication,
                    role = Role.Tab,
                    onClick = { onSelect(option) }
                )
                .semantics { this.selected = isSelected }
                .padding(horizontal = 8.dp)
            val taggedMod = if (testTagProvider != null) {
                baseMod.testTag(testTagProvider(option))
            } else {
                baseMod
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = taggedMod
            ) {
                FastText(
                    text = labelProvider(option),
                    style = if (isSelected) labelStyle.copy(fontWeight = FontWeight.SemiBold) else labelStyle,
                    color = if (isSelected) selectedText else unselectedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun InstantChoiceChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedBg = MaterialTheme.colorScheme.secondaryContainer
    val selectedFg = MaterialTheme.colorScheme.onSecondaryContainer
    val unselectedBg = MaterialTheme.colorScheme.surface
    val unselectedFg = MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = MaterialTheme.colorScheme.outlineVariant

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(ChoiceChipShape)
            .then(
                if (selected) {
                    Modifier.background(selectedBg, ChoiceChipShape)
                } else {
                    Modifier
                        .background(unselectedBg, ChoiceChipShape)
                        .border(1.dp, borderColor, ChoiceChipShape)
                }
            )
            .clickable(
                interactionSource = null,
                indication = InstantPressIndication,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { this.selected = selected }
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = selectedFg,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
        }
        FastText(
            text = label,
            style = if (selected) {
                MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
            } else {
                MaterialTheme.typography.labelLarge
            },
            color = if (selected) selectedFg else unselectedFg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Synchronous frame-locked drag smoother with directional tremor suppression:
 * - Filters out tiny backward finger tremors (< 4.dp) so content moves strictly straight without
 *   back-and-forth vibration ("kapa kapa").
 * - Blends bursty touch deltas synchronously on the exact input frame (zero skipped frames) and
 *   hands any remaining residual cleanly to [rememberSilkyFlingBehavior] on lift.
 */
@Composable
fun rememberSmoothScrollConnection(
    state: ScrollableState,
    dragBlendAlpha: Float = 0.58f,
    reversalDeadbandDp: Float = 4f,
): NestedScrollConnection {
    val density = LocalDensity.current
    return remember(state, density, dragBlendAlpha, reversalDeadbandDp) {
        val deadbandPx = with(density) { reversalDeadbandDp.dp.toPx() }
        SmoothVerticalScrollController(
            state = state,
            dragBlendAlpha = dragBlendAlpha,
            reversalDeadbandPx = deadbandPx
        )
    }
}

internal class SmoothVerticalScrollController(
    private val state: ScrollableState,
    private val dragBlendAlpha: Float = 0.58f,
    private val reversalDeadbandPx: Float = 12f,
) : NestedScrollConnection {
    internal var pendingRawY: Float = 0f
        private set
    private var activeDirection: Int = 0
    private var reversalAccumPx: Float = 0f

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y == 0f) {
            return Offset.Zero
        }
        val dy = available.y
        if ((dy < 0f && !state.canScrollForward) || (dy > 0f && !state.canScrollBackward)) {
            if ((pendingRawY < 0f && !state.canScrollForward) ||
                (pendingRawY > 0f && !state.canScrollBackward)
            ) {
                pendingRawY = 0f
            }
            reversalAccumPx = 0f
            return Offset.Zero
        }

        val dySign = if (dy < 0f) -1 else 1
        val filteredDy = if (activeDirection == 0) {
            activeDirection = dySign
            reversalAccumPx = 0f
            dy
        } else if (dySign == activeDirection) {
            reversalAccumPx = 0f
            dy
        } else {
            reversalAccumPx += dy
            if (abs(reversalAccumPx) < reversalDeadbandPx) {
                // Absorb reverse micro-tremor so text never twitches backwards
                return Offset(0f, dy)
            } else {
                val overflow = reversalAccumPx
                activeDirection = dySign
                reversalAccumPx = 0f
                pendingRawY = 0f
                overflow
            }
        }

        val total = pendingRawY + filteredDy
        val emit = total * dragBlendAlpha
        pendingRawY = total - emit
        return Offset(0f, dy - emit)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if ((pendingRawY < 0f && available.y > 0f) ||
            (pendingRawY > 0f && available.y < 0f)
        ) {
            pendingRawY = 0f
        }
        activeDirection = 0
        reversalAccumPx = 0f
        return Velocity.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        pendingRawY = 0f
        activeDirection = 0
        reversalAccumPx = 0f
        return Velocity.Zero
    }

    internal fun takePendingDeltaForFling(): Float {
        val leftover = pendingRawY
        pendingRawY = 0f
        return leftover
    }
}

/**
 * Silky exponential fling decay with gentle velocity damping so fast flicks glide straight and
 * smoothly without stroboscopic eye strain or abrupt braking.
 */
@Composable
fun rememberSilkyFlingBehavior(
    smoothConnection: NestedScrollConnection? = null,
    frictionMultiplier: Float = 0.72f,
    velocityScale: Float = 0.80f,
    maxVelocityDp: Float = 1800f,
): FlingBehavior {
    val density = LocalDensity.current
    val controller = smoothConnection as? SmoothVerticalScrollController
    return remember(density, controller, frictionMultiplier, velocityScale, maxVelocityDp) {
        val maxVelPx = with(density) { maxVelocityDp.dp.toPx() }
        val decay = exponentialDecay<Float>(
            frictionMultiplier = frictionMultiplier,
            absVelocityThreshold = 0.5f
        )
        SilkyFlingBehavior(
            flingDecay = decay,
            velocityScale = velocityScale,
            maxVelocityPx = maxVelPx,
            smoothController = controller
        )
    }
}

private class SilkyFlingBehavior(
    private val flingDecay: DecayAnimationSpec<Float>,
    private val velocityScale: Float,
    private val maxVelocityPx: Float,
    private val smoothController: SmoothVerticalScrollController?,
) : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        var remainingExtra = smoothController?.takePendingDeltaForFling() ?: 0f
        val scaled = initialVelocity * velocityScale
        val absScaled = abs(scaled)
        val effectiveVelocity = if (absScaled > maxVelocityPx) {
            val excess = absScaled - maxVelocityPx
            sign(scaled) * (maxVelocityPx + excess * 0.2f).coerceAtMost(maxVelocityPx * 1.25f)
        } else {
            scaled
        }

        var velocityLeft = effectiveVelocity
        if (abs(effectiveVelocity) > 1f) {
            var lastValue = 0f
            AnimationState(
                initialValue = 0f,
                initialVelocity = effectiveVelocity
            ).animateDecay(flingDecay) {
                val decayDelta = value - lastValue
                lastValue = value
                val extraSlice = if (abs(remainingExtra) >= 0.25f) {
                    remainingExtra * 0.35f
                } else {
                    remainingExtra
                }
                remainingExtra -= extraSlice
                val totalDelta = decayDelta + extraSlice
                val consumed = scrollBy(totalDelta)
                velocityLeft = this.velocity
                if (abs(totalDelta - consumed) > 0.5f) {
                    this.cancelAnimation()
                }
            }
        } else if (abs(remainingExtra) >= 0.5f) {
            var lastSettled = 0f
            animate(
                initialValue = 0f,
                targetValue = remainingExtra,
                animationSpec = tween(durationMillis = 65, easing = FastOutSlowInEasing)
            ) { currentValue, _ ->
                val delta = currentValue - lastSettled
                lastSettled = currentValue
                scrollBy(delta)
            }
        }
        return velocityLeft
    }
}
