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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.invalidateMeasurement
import androidx.compose.ui.node.invalidateSemantics
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BajarAmber
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeGreen
import com.example.ui.theme.LocalAppTextMeasurer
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
        val PressHighlightColor = Color(0x2E808080)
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

private fun computeAutoFitTextStyle(
    textMeasurer: TextMeasurer,
    text: String,
    style: TextStyle,
    minFontSize: TextUnit,
    textAlign: TextAlign,
    maxWidthPx: Int,
    layoutDirection: LayoutDirection,
): TextStyle {
    val styled = style.copy(textAlign = textAlign)
    val baseSize = if (style.fontSize != TextUnit.Unspecified) style.fontSize.value else 16f
    val minSize = minFontSize.value.coerceAtMost(baseSize)
    if (maxWidthPx <= 0 || maxWidthPx == Constraints.Infinity || minSize >= baseSize || text.isEmpty()) {
        return styled
    }

    val maxFit = textMeasurer.measure(
        text = text,
        style = styled,
        maxLines = 1,
        softWrap = false,
        layoutDirection = layoutDirection
    )
    if (!maxFit.didOverflowWidth && maxFit.size.width <= maxWidthPx) {
        return styled
    }

    var lo = (minSize * 2f).toInt()
    var hi = ((baseSize * 2f).toInt() - 1).coerceAtLeast(lo)
    var bestSp = minSize.sp
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        val candSp = (mid / 2f).sp
        val res: TextLayoutResult = textMeasurer.measure(
            text = text,
            style = styled.copy(fontSize = candSp),
            maxLines = 1,
            softWrap = false,
            layoutDirection = layoutDirection
        )
        if (!res.didOverflowWidth && res.size.width <= maxWidthPx) {
            bestSp = candSp
            lo = mid + 1
        } else {
            hi = mid - 1
        }
    }
    return styled.copy(fontSize = bestSp)
}

private class AutoFitLayoutCache {
    var text: String = ""
    var style: TextStyle? = null
    var minFontSize: TextUnit = TextUnit.Unspecified
    var textAlign: TextAlign = TextAlign.Start
    var minWidthPx: Int = -1
    var maxWidthPx: Int = -1
    var layoutDirection: LayoutDirection = LayoutDirection.Ltr
    var density: Density? = null
    var allowTwoLineWrap: Boolean = false
    var result: TextLayoutResult? = null
}

private fun measureAutoFitLayoutResult(
    cache: AutoFitLayoutCache,
    textMeasurer: TextMeasurer,
    text: String,
    style: TextStyle,
    minFontSize: TextUnit,
    textAlign: TextAlign,
    minWidthPx: Int,
    maxWidthPx: Int,
    layoutDirection: LayoutDirection,
    density: Density,
    allowTwoLineWrap: Boolean,
): TextLayoutResult {
    val cached = cache.result
    if (cached != null &&
        cache.text == text &&
        cache.style == style &&
        cache.minFontSize == minFontSize &&
        cache.textAlign == textAlign &&
        cache.minWidthPx == minWidthPx &&
        cache.maxWidthPx == maxWidthPx &&
        cache.layoutDirection == layoutDirection &&
        cache.density == density &&
        cache.allowTwoLineWrap == allowTwoLineWrap
    ) {
        return cached
    }

    val boundedConstraints = if (maxWidthPx > 0 && maxWidthPx != Constraints.Infinity) {
        Constraints(minWidth = minWidthPx.coerceAtMost(maxWidthPx), maxWidth = maxWidthPx)
    } else {
        Constraints()
    }

    val fittedStyle = computeAutoFitTextStyle(
        textMeasurer = textMeasurer,
        text = text,
        style = style,
        minFontSize = minFontSize,
        textAlign = textAlign,
        maxWidthPx = maxWidthPx,
        layoutDirection = layoutDirection
    )

    val measured = if (!allowTwoLineWrap || maxWidthPx <= 0 || maxWidthPx == Constraints.Infinity || text.isEmpty()) {
        textMeasurer.measure(
            text = text,
            style = fittedStyle,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            constraints = boundedConstraints,
            layoutDirection = layoutDirection,
            density = density
        )
    } else {
        val singleCheck = textMeasurer.measure(
            text = text,
            style = fittedStyle,
            maxLines = 1,
            softWrap = false,
            layoutDirection = layoutDirection,
            density = density
        )
        if (singleCheck.didOverflowWidth || singleCheck.size.width > maxWidthPx) {
            val wrapSize = maxOf(minFontSize.value, 10f).sp
            val wrapStyle = fittedStyle.copy(fontSize = wrapSize, lineHeight = (wrapSize.value * 1.2f).sp)
            textMeasurer.measure(
                text = text,
                style = wrapStyle,
                maxLines = 2,
                softWrap = true,
                overflow = TextOverflow.Clip,
                constraints = boundedConstraints,
                layoutDirection = layoutDirection,
                density = density
            )
        } else {
            textMeasurer.measure(
                text = text,
                style = fittedStyle,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                constraints = boundedConstraints,
                layoutDirection = layoutDirection,
                density = density
            )
        }
    }

    cache.text = text
    cache.style = style
    cache.minFontSize = minFontSize
    cache.textAlign = textAlign
    cache.minWidthPx = minWidthPx
    cache.maxWidthPx = maxWidthPx
    cache.layoutDirection = layoutDirection
    cache.density = density
    cache.allowTwoLineWrap = allowTwoLineWrap
    cache.result = measured
    return measured
}

private fun DrawScope.drawAlignedAutoFitResult(
    result: TextLayoutResult,
    color: Color,
    textAlign: TextAlign,
    layoutDirection: LayoutDirection,
) {
    val extraW = (size.width - result.size.width).coerceAtLeast(0f)
    val topLeftX = when (textAlign) {
        TextAlign.Right -> extraW
        TextAlign.End -> if (layoutDirection == LayoutDirection.Rtl) 0f else extraW
        TextAlign.Left -> 0f
        TextAlign.Start -> if (layoutDirection == LayoutDirection.Rtl) extraW else 0f
        TextAlign.Center -> extraW * 0.5f
        else -> 0f
    }
    val topLeftY = ((size.height - result.size.height) * 0.5f).coerceAtLeast(0f)
    drawText(
        textLayoutResult = result,
        color = color,
        topLeft = Offset(topLeftX, topLeftY)
    )
}

private data class AutoFitTextElement(
    val text: String,
    val style: TextStyle,
    val color: Color,
    val minFontSize: TextUnit,
    val textAlign: TextAlign,
    val allowTwoLineWrap: Boolean,
    val textMeasurer: TextMeasurer,
    val layoutDirection: LayoutDirection,
    val density: Density,
) : ModifierNodeElement<AutoFitTextNode>() {
    override fun create(): AutoFitTextNode = AutoFitTextNode(
        displayText = text,
        style = style,
        color = color,
        minFontSize = minFontSize,
        textAlign = textAlign,
        allowTwoLineWrap = allowTwoLineWrap,
        textMeasurer = textMeasurer,
        textLayoutDirection = layoutDirection,
        textDensity = density,
    )

    override fun update(node: AutoFitTextNode) {
        node.update(
            text = text,
            style = style,
            color = color,
            minFontSize = minFontSize,
            textAlign = textAlign,
            allowTwoLineWrap = allowTwoLineWrap,
            textMeasurer = textMeasurer,
            layoutDirection = layoutDirection,
            density = density,
        )
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "autoFitText"
        properties["text"] = text
    }
}

private class AutoFitTextNode(
    private var displayText: String,
    private var style: TextStyle,
    private var color: Color,
    private var minFontSize: TextUnit,
    private var textAlign: TextAlign,
    private var allowTwoLineWrap: Boolean,
    private var textMeasurer: TextMeasurer,
    private var textLayoutDirection: LayoutDirection,
    private var textDensity: Density,
) : Modifier.Node(), LayoutModifierNode, DrawModifierNode, SemanticsModifierNode {

    private val cache = AutoFitLayoutCache()
    private var lastDrawnResult: TextLayoutResult? = null

    fun update(
        text: String,
        style: TextStyle,
        color: Color,
        minFontSize: TextUnit,
        textAlign: TextAlign,
        allowTwoLineWrap: Boolean,
        textMeasurer: TextMeasurer,
        layoutDirection: LayoutDirection,
        density: Density,
    ) {
        val textChanged = this.displayText != text
        val layoutChanged = textChanged ||
            this.style != style ||
            this.minFontSize != minFontSize ||
            this.textAlign != textAlign ||
            this.allowTwoLineWrap != allowTwoLineWrap ||
            this.textMeasurer !== textMeasurer ||
            this.textLayoutDirection != layoutDirection ||
            this.textDensity != density
        val drawChanged = layoutChanged || this.color != color

        this.displayText = text
        this.style = style
        this.color = color
        this.minFontSize = minFontSize
        this.textAlign = textAlign
        this.allowTwoLineWrap = allowTwoLineWrap
        this.textMeasurer = textMeasurer
        this.textLayoutDirection = layoutDirection
        this.textDensity = density

        if (textChanged) invalidateSemantics()
        if (layoutChanged) invalidateMeasurement()
        if (drawChanged) invalidateDraw()
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val res = measureAutoFitLayoutResult(
            cache = cache,
            textMeasurer = textMeasurer,
            text = displayText,
            style = style,
            minFontSize = minFontSize,
            textAlign = textAlign,
            minWidthPx = constraints.minWidth,
            maxWidthPx = constraints.maxWidth,
            layoutDirection = textLayoutDirection,
            density = textDensity,
            allowTwoLineWrap = allowTwoLineWrap,
        )
        if (lastDrawnResult !== res) {
            invalidateDraw()
        }
        val width = constraints.constrainWidth(res.size.width)
        val height = constraints.constrainHeight(res.size.height)
        val placeable = measurable.measure(Constraints.fixed(width, height))
        return layout(width, height) {
            placeable.place(0, 0)
        }
    }

    override fun ContentDrawScope.draw() {
        val res = cache.result
        lastDrawnResult = res
        if (res != null) {
            drawAlignedAutoFitResult(
                result = res,
                color = color,
                textAlign = textAlign,
                layoutDirection = textLayoutDirection,
            )
        }
        drawContent()
    }

    override fun SemanticsPropertyReceiver.applySemantics() {
        text = AnnotatedString(displayText)
    }
}

/**
 * Single-line auto-fitting text for balance counters, KPI cards, and monetary amounts.
 * Uses a single [Modifier.Node] implementing [LayoutModifierNode], [DrawModifierNode], and
 * [SemanticsModifierNode] so text updates redraw immediately even when size stays constant.
 */
@Composable
fun AutoFitAmountText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    minFontSize: TextUnit = 9.5.sp,
    textAlign: TextAlign = TextAlign.Start,
) {
    val textMeasurer = LocalAppTextMeasurer.current ?: rememberTextMeasurer()
    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current

    Spacer(
        modifier = modifier.then(
            AutoFitTextElement(
                text = text,
                style = style,
                color = color,
                minFontSize = minFontSize,
                textAlign = textAlign,
                allowTwoLineWrap = false,
                textMeasurer = textMeasurer,
                layoutDirection = layoutDirection,
                density = density,
            )
        )
    )
}

/**
 * Label text that tries to fit cleanly on 1 line down to [minFontSize], and falls back to 2 wrapped
 * lines instead of truncating with an ellipsis on narrow screens or larger system font scales.
 */
@Composable
fun AutoFitLabelText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    minFontSize: TextUnit = 9.sp,
    textAlign: TextAlign = TextAlign.Start,
) {
    val textMeasurer = LocalAppTextMeasurer.current ?: rememberTextMeasurer()
    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current

    Spacer(
        modifier = modifier.then(
            AutoFitTextElement(
                text = text,
                style = style,
                color = color,
                minFontSize = minFontSize,
                textAlign = textAlign,
                allowTwoLineWrap = true,
                textMeasurer = textMeasurer,
                layoutDirection = layoutDirection,
                density = density,
            )
        )
    )
}

@Composable
fun InstantActionButton(
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadiusDp: Dp = 14.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadiusDp)
    val effectiveBg = if (enabled) containerColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val effectiveContent = if (enabled) contentColor else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .fastRoundedBg(effectiveBg, cornerRadiusDp)
            .clickable(
                interactionSource = null,
                indication = InstantPressIndication,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(contentPadding)
    ) {
        CompositionLocalProvider(LocalContentColor provides effectiveContent) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    content = content
                )
            }
        }
    }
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
            val horizPad = if (options.size >= 4) 4.dp else 8.dp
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
                .padding(horizontal = horizPad)
            val taggedMod = if (testTagProvider != null) {
                baseMod.testTag(testTagProvider(option))
            } else {
                baseMod
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = taggedMod
            ) {
                AutoFitAmountText(
                    text = labelProvider(option),
                    style = if (isSelected) labelStyle.copy(fontWeight = FontWeight.SemiBold) else labelStyle,
                    color = if (isSelected) selectedText else unselectedText,
                    minFontSize = 9.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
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
            color = if (selected) selectedFg else unselectedFg
        )
    }
}

/**
 * Zero-lag synchronous scroll connection. By default (`dragBlendAlpha = 1.0f`, `reversalDeadbandDp = 0f`),
 * 100% of user drag deltas pass straight through without direction deadbands or pull-to-refresh friction.
 */
@Composable
fun rememberSmoothScrollConnection(
    state: ScrollableState,
    dragBlendAlpha: Float = 1.0f,
    reversalDeadbandDp: Float = 0f,
): NestedScrollConnection {
    val density = LocalDensity.current
    return remember(state, density, dragBlendAlpha, reversalDeadbandDp) {
        val deadbandPx = if (reversalDeadbandDp <= 0f) 0f else with(density) { reversalDeadbandDp.dp.toPx() }
        SmoothVerticalScrollController(
            state = state,
            dragBlendAlpha = dragBlendAlpha,
            reversalDeadbandPx = deadbandPx
        )
    }
}

internal class SmoothVerticalScrollController(
    private val state: ScrollableState,
    private val dragBlendAlpha: Float = 1.0f,
    private val reversalDeadbandPx: Float = 4.5f,
) : NestedScrollConnection {
    internal var pendingRawY: Float = 0f
        private set
    private var activeDirection: Int = 0
    private var reversalAccumPx: Float = 0f

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y == 0f) {
            return Offset.Zero
        }
        if (dragBlendAlpha >= 0.999f && reversalDeadbandPx <= 0.01f) {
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
        val emit = if (dragBlendAlpha >= 0.999f) total else total * dragBlendAlpha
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
 * Crisp, responsive fling decay that settles cleanly without holding `isScrollInProgress`
 * open after the list visually stops, so taps on child buttons register immediately.
 */
@Composable
fun rememberSilkyFlingBehavior(
    smoothConnection: NestedScrollConnection? = null,
    frictionMultiplier: Float = 0.94f,
    velocityScale: Float = 1.0f,
    maxVelocityDp: Float = 5200f,
): FlingBehavior {
    val density = LocalDensity.current
    val controller = smoothConnection as? SmoothVerticalScrollController
    return remember(density, controller, frictionMultiplier, velocityScale, maxVelocityDp) {
        val maxVelPx = with(density) { maxVelocityDp.dp.toPx() }
        val velThresholdPx = with(density) { 28.dp.toPx() }.coerceAtLeast(12f)
        val decay = exponentialDecay<Float>(
            frictionMultiplier = frictionMultiplier,
            absVelocityThreshold = velThresholdPx
        )
        SilkyFlingBehavior(
            flingDecay = decay,
            velocityScale = velocityScale,
            velocityThresholdPx = velThresholdPx,
            maxVelocityPx = maxVelPx,
            smoothController = controller
        )
    }
}

private class SilkyFlingBehavior(
    private val flingDecay: DecayAnimationSpec<Float>,
    private val velocityScale: Float,
    private val velocityThresholdPx: Float,
    private val maxVelocityPx: Float,
    private val smoothController: SmoothVerticalScrollController?,
) : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        var remainingExtra = smoothController?.takePendingDeltaForFling() ?: 0f
        val scaled = initialVelocity * velocityScale
        val absScaled = abs(scaled)
        val effectiveVelocity = if (absScaled > maxVelocityPx) {
            val excess = absScaled - maxVelocityPx
            sign(scaled) * (maxVelocityPx + excess * 0.5f).coerceAtMost(maxVelocityPx * 1.25f)
        } else {
            scaled
        }

        var velocityLeft = effectiveVelocity
        if (abs(effectiveVelocity) > velocityThresholdPx) {
            var lastValue = 0f
            AnimationState(
                initialValue = 0f,
                initialVelocity = effectiveVelocity
            ).animateDecay(flingDecay) {
                val decayDelta = value - lastValue
                lastValue = value
                val extraSlice = if (abs(remainingExtra) >= 0.25f) {
                    remainingExtra * 0.5f
                } else {
                    remainingExtra
                }
                remainingExtra -= extraSlice
                val totalDelta = decayDelta + extraSlice
                val consumed = scrollBy(totalDelta)
                velocityLeft = this.velocity
                val unconsumed = abs(totalDelta - consumed)
                if (unconsumed > 0.05f || (abs(totalDelta) > 0.01f && abs(consumed) < 0.005f)) {
                    velocityLeft = if (abs(consumed) < 0.005f) 0f else this.velocity
                    this.cancelAnimation()
                }
            }
        } else if (abs(remainingExtra) >= 0.5f) {
            var lastSettled = 0f
            animate(
                initialValue = 0f,
                targetValue = remainingExtra,
                animationSpec = tween(durationMillis = 24, easing = FastOutSlowInEasing)
            ) { currentValue, _ ->
                val delta = currentValue - lastSettled
                lastSettled = currentValue
                scrollBy(delta)
            }
            velocityLeft = 0f
        } else {
            velocityLeft = 0f
        }
        return velocityLeft
    }
}
