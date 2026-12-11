package com.wartegpaksanam.app.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class WartegTone {
    OK,
    WARN,
    BAD,
    NEUTRAL
}

private data class TonePalette(
    val container: Color,
    val content: Color,
    val icon: ImageVector
)

private fun resolveTonePalette(tone: WartegTone): TonePalette = when (tone) {
    WartegTone.OK -> TonePalette(
        container = WartegColors.OkGreenBg,
        content = WartegColors.OkGreen,
        icon = Icons.Outlined.CheckCircle
    )
    WartegTone.WARN -> TonePalette(
        container = WartegColors.WarnAmberBg,
        content = WartegColors.WarnAmber,
        icon = Icons.Outlined.WarningAmber
    )
    WartegTone.BAD -> TonePalette(
        container = WartegColors.BadRedBg,
        content = WartegColors.BadRed,
        icon = Icons.Outlined.ErrorOutline
    )
    WartegTone.NEUTRAL -> TonePalette(
        container = WartegColors.SandSurface,
        content = WartegColors.EspressoInk,
        icon = Icons.Outlined.Info
    )
}

@Composable
fun WartegCard(
    modifier: Modifier = Modifier,
    containerColor: Color = WartegColors.PaperCard,
    borderColor: Color = WartegColors.RuleBorder,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(WartegDimens.CardRadius)
    val border = BorderStroke(1.dp, borderColor)

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = containerColor,
            contentColor = WartegColors.EspressoInk,
            border = border
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content
            )
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            contentColor = WartegColors.EspressoInk,
            border = border
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content
            )
        }
    }
}

@Composable
private fun WartegButtonBase(
    text: String,
    onClick: () -> Unit,
    containerColor: Color,
    pressedColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val interactive = enabled && !loading
    val activeBg = if (isPressed && interactive) pressedColor else containerColor
    val resolvedBg = if (interactive) activeBg else activeBg.copy(alpha = 0.55f)
    val resolvedContent = if (interactive) contentColor else contentColor.copy(alpha = 0.7f)

    Surface(
        onClick = onClick,
        enabled = interactive,
        modifier = modifier.defaultMinSize(
            minWidth = WartegDimens.MinTouchTarget,
            minHeight = WartegDimens.MinTouchTarget
        ),
        shape = RoundedCornerShape(WartegDimens.ControlRadius),
        color = resolvedBg,
        contentColor = resolvedContent,
        border = borderColor?.let { BorderStroke(1.dp, if (interactive) it else it.copy(alpha = 0.5f)) },
        interactionSource = interactionSource
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = resolvedContent
                )
                Spacer(modifier = Modifier.width(8.dp))
            } else if (leadingIcon != null) {
                leadingIcon()
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = resolvedContent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun WartegPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    WartegButtonBase(
        text = text,
        onClick = onClick,
        containerColor = WartegColors.TerracottaAccent,
        pressedColor = WartegColors.TerracottaPressed,
        contentColor = Color.White,
        modifier = modifier,
        enabled = enabled,
        loading = loading,
        leadingIcon = leadingIcon
    )
}

@Composable
fun WartegSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    WartegButtonBase(
        text = text,
        onClick = onClick,
        containerColor = WartegColors.PaperCard,
        pressedColor = WartegColors.SandSurface,
        contentColor = WartegColors.EspressoInk,
        modifier = modifier,
        borderColor = WartegColors.EdgeMuted,
        enabled = enabled,
        loading = loading,
        leadingIcon = leadingIcon
    )
}

@Composable
fun WartegDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    WartegButtonBase(
        text = text,
        onClick = onClick,
        containerColor = WartegColors.BadRed,
        pressedColor = WartegColors.BadRedPressed,
        contentColor = Color.White,
        modifier = modifier,
        enabled = enabled,
        loading = loading,
        leadingIcon = leadingIcon
    )
}

@Composable
fun StatusBadge(
    label: String,
    tone: WartegTone = WartegTone.NEUTRAL,
    modifier: Modifier = Modifier
) {
    val palette = resolveTonePalette(tone)
    Box(
        modifier = modifier
            .background(
                color = palette.container,
                shape = RoundedCornerShape(WartegDimens.BadgeRadius)
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = palette.content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun DashedDivider(
    modifier: Modifier = Modifier,
    color: Color = WartegColors.DashedRule,
    thickness: Dp = 1.5.dp,
    dashLength: Dp = 6.dp,
    gapLength: Dp = 4.dp
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(thickness)
    ) {
        val strokePx = thickness.toPx()
        val y = size.height / 2f
        drawLine(
            color = color,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = strokePx,
            pathEffect = PathEffect.dashPathEffect(
                floatArrayOf(dashLength.toPx(), gapLength.toPx()),
                0f
            )
        )
    }
}

@Composable
fun LeaderLine(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    bold: Boolean = false,
    labelColor: Color = WartegColors.InkSoft,
    valueColor: Color = WartegColors.EspressoInk
) {
    val baseStyle = MaterialTheme.typography.bodyMedium.copy(
        fontFeatureSettings = "tnum",
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
    )

    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            Text(
                text = label,
                style = baseStyle,
                color = if (bold) WartegColors.EspressoInk else labelColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Canvas(modifier = Modifier.height(2.dp)) {
                if (size.width >= 4.dp.toPx()) {
                    drawLine(
                        color = WartegColors.DashedRule,
                        start = Offset(0f, size.height / 2f),
                        end = Offset(size.width, size.height / 2f),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(1.dp.toPx(), 5.dp.toPx()),
                            0f
                        )
                    )
                }
            }
            Text(
                text = value,
                style = baseStyle.copy(
                    fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.SemiBold
                ),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    ) { measurables, constraints ->
        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val valuePlaceable = measurables[2].measure(looseConstraints)

        val dotSidePaddingPx = 8.dp.roundToPx()
        val minDotsWidthPx = 8.dp.roundToPx()
        val minGapPx = 12.dp.roundToPx()

        val labelMaxWidth = if (constraints.hasBoundedWidth) {
            maxOf(0, constraints.maxWidth - valuePlaceable.width - minGapPx)
        } else {
            Constraints.Infinity
        }
        val labelPlaceable = measurables[0].measure(
            looseConstraints.copy(maxWidth = labelMaxWidth)
        )

        val totalWidth = if (constraints.hasBoundedWidth) {
            maxOf(constraints.minWidth, constraints.maxWidth)
        } else {
            maxOf(
                constraints.minWidth,
                labelPlaceable.width + minGapPx + valuePlaceable.width
            )
        }

        val rawGap = totalWidth - labelPlaceable.width - valuePlaceable.width
        val dotsWidth = rawGap - (dotSidePaddingPx * 2)
        val showDots = dotsWidth >= minDotsWidthPx
        val dotsPlaceable = measurables[1].measure(
            Constraints.fixedWidth(if (showDots) dotsWidth else 0)
        )

        val labelBaseline = labelPlaceable[LastBaseline]
        val valueBaseline = valuePlaceable[LastBaseline]
        val hasBaselines =
            labelBaseline != AlignmentLine.Unspecified && valueBaseline != AlignmentLine.Unspecified

        val layoutHeight: Int
        val labelY: Int
        val valueY: Int
        val dotsY: Int

        if (hasBaselines) {
            val baselineY = maxOf(labelBaseline, valueBaseline)
            labelY = baselineY - labelBaseline
            valueY = baselineY - valueBaseline
            layoutHeight = maxOf(
                constraints.minHeight,
                maxOf(labelY + labelPlaceable.height, valueY + valuePlaceable.height)
            )
            dotsY = (baselineY - dotsPlaceable.height - 1.dp.roundToPx())
                .coerceIn(0, maxOf(0, layoutHeight - dotsPlaceable.height))
        } else {
            layoutHeight = maxOf(
                constraints.minHeight,
                maxOf(labelPlaceable.height, valuePlaceable.height)
            )
            labelY = layoutHeight - labelPlaceable.height
            valueY = layoutHeight - valuePlaceable.height
            dotsY = maxOf(0, layoutHeight - dotsPlaceable.height - 3.dp.roundToPx())
        }

        layout(totalWidth, layoutHeight) {
            if (labelPlaceable.width > 0) {
                labelPlaceable.placeRelative(x = 0, y = labelY)
            }
            if (showDots) {
                dotsPlaceable.placeRelative(
                    x = labelPlaceable.width + dotSidePaddingPx,
                    y = dotsY
                )
            }
            valuePlaceable.placeRelative(
                x = maxOf(0, totalWidth - valuePlaceable.width),
                y = valueY
            )
        }
    }
}

@Composable
fun QuantityStepperButton(
    isIncrement: Boolean,
    enabled: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val controlShape = RoundedCornerShape(WartegDimens.ControlRadius)
    val containerColor = when {
        !enabled -> WartegColors.SandSurface
        isIncrement -> WartegColors.TerracottaAccent
        else -> WartegColors.PaperCard
    }
    val border = when {
        !enabled -> BorderStroke(1.dp, WartegColors.RuleBorder)
        isIncrement -> null
        else -> BorderStroke(1.dp, WartegColors.EdgeMuted)
    }
    val iconTint = when {
        !enabled -> WartegColors.EdgeMuted
        isIncrement -> Color.White
        else -> WartegColors.EspressoInk
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(WartegDimens.StepperButtonSize),
        shape = controlShape,
        color = containerColor,
        border = border
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (isIncrement) Icons.Rounded.Add else Icons.Rounded.Remove,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(WartegDimens.StepperIconSize)
            )
        }
    }
}

@Composable
fun QuantityStepper(
    qty: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    min: Int = 0,
    max: Int = Int.MAX_VALUE,
    modifier: Modifier = Modifier
) {
    val canDecrement = qty > min
    val canIncrement = qty < max

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WartegDimens.StepperSpacing)
    ) {
        QuantityStepperButton(
            isIncrement = false,
            enabled = canDecrement,
            contentDescription = "Kurangi jumlah",
            onClick = onDecrement
        )

        Text(
            text = qty.toString(),
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = WartegColors.EspressoInk,
            textAlign = TextAlign.Center,
            modifier = Modifier.defaultMinSize(minWidth = 26.dp)
        )

        QuantityStepperButton(
            isIncrement = true,
            enabled = canIncrement,
            contentDescription = "Tambah jumlah",
            onClick = onIncrement
        )
    }
}

@Composable
fun NoticeBanner(
    tone: WartegTone,
    message: String,
    modifier: Modifier = Modifier,
    title: String? = null
) {
    val palette = resolveTonePalette(tone)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(WartegDimens.ControlRadius),
        color = palette.container,
        contentColor = palette.content
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = palette.icon,
                contentDescription = null,
                tint = palette.content,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = palette.content
                    )
                }
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.content
                )
            }
        }
    }
}

@Composable
fun EmptyStateView(
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    WartegCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = WartegColors.PaperCard,
        contentPadding = PaddingValues(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Inventory2,
                contentDescription = null,
                tint = WartegColors.EdgeMuted,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = WartegColors.InkSoft,
                textAlign = TextAlign.Center
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(modifier = Modifier.height(4.dp))
                WartegSecondaryButton(
                    text = actionLabel,
                    onClick = onAction
                )
            }
        }
    }
}

@Composable
fun LoadingView(
    message: String = "Memuat data...",
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator(
            color = WartegColors.TerracottaAccent,
            trackColor = WartegColors.SandSurface
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = WartegColors.InkSoft,
            textAlign = TextAlign.Center
        )
    }
}
