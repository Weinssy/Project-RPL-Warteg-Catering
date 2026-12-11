package com.wartegpaksanam.app.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object WartegDimens {
    val BadgeRadius = 4.dp
    val ControlRadius = 6.dp
    val CardRadius = 10.dp
    val MinTouchTarget = 48.dp
    val StepperButtonSize = 32.dp
    val StepperIconSize = 16.dp
    val StepperSpacing = 4.dp
}

val WartegShapes = Shapes(
    extraSmall = RoundedCornerShape(WartegDimens.BadgeRadius),
    small = RoundedCornerShape(WartegDimens.ControlRadius),
    medium = RoundedCornerShape(WartegDimens.CardRadius),
    large = RoundedCornerShape(WartegDimens.CardRadius),
    extraLarge = RoundedCornerShape(WartegDimens.CardRadius)
)

@Immutable
data class WartegColorPalette(
    val creamBackground: Color = CreamBackground,
    val sandSurface: Color = SandSurface,
    val paperCard: Color = PaperCard,
    val espressoInk: Color = EspressoInk,
    val inkSoft: Color = InkSoft,
    val ruleBorder: Color = RuleBorder,
    val edgeMuted: Color = EdgeMuted,
    val dashedRule: Color = DashedRuleColor,
    val terracottaAccent: Color = TerracottaAccent,
    val terracottaPressed: Color = TerracottaPressed,
    val okGreen: Color = OkGreen,
    val okGreenBg: Color = OkGreenBg,
    val okGreenPressed: Color = OkGreenPressed,
    val warnAmber: Color = WarnAmber,
    val warnAmberBg: Color = WarnAmberBg,
    val badRed: Color = BadRed,
    val badRedBg: Color = BadRedBg,
    val badRedPressed: Color = BadRedPressed
)

val LocalWartegColors = staticCompositionLocalOf { WartegColorPalette() }

object WartegColors {
    val CreamBackground: Color = com.wartegpaksanam.app.core.designsystem.CreamBackground
    val SandSurface: Color = com.wartegpaksanam.app.core.designsystem.SandSurface
    val PaperCard: Color = com.wartegpaksanam.app.core.designsystem.PaperCard
    val EspressoInk: Color = com.wartegpaksanam.app.core.designsystem.EspressoInk
    val InkSoft: Color = com.wartegpaksanam.app.core.designsystem.InkSoft
    val RuleBorder: Color = com.wartegpaksanam.app.core.designsystem.RuleBorder
    val EdgeMuted: Color = com.wartegpaksanam.app.core.designsystem.EdgeMuted
    val DashedRule: Color = com.wartegpaksanam.app.core.designsystem.DashedRuleColor
    val TerracottaAccent: Color = com.wartegpaksanam.app.core.designsystem.TerracottaAccent
    val TerracottaPressed: Color = com.wartegpaksanam.app.core.designsystem.TerracottaPressed
    val OkGreen: Color = com.wartegpaksanam.app.core.designsystem.OkGreen
    val OkGreenBg: Color = com.wartegpaksanam.app.core.designsystem.OkGreenBg
    val OkGreenPressed: Color = com.wartegpaksanam.app.core.designsystem.OkGreenPressed
    val WarnAmber: Color = com.wartegpaksanam.app.core.designsystem.WarnAmber
    val WarnAmberBg: Color = com.wartegpaksanam.app.core.designsystem.WarnAmberBg
    val BadRed: Color = com.wartegpaksanam.app.core.designsystem.BadRed
    val BadRedBg: Color = com.wartegpaksanam.app.core.designsystem.BadRedBg
    val BadRedPressed: Color = com.wartegpaksanam.app.core.designsystem.BadRedPressed

    val current: WartegColorPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalWartegColors.current
}

private val WartegLightColorScheme = lightColorScheme(
    primary = TerracottaAccent,
    onPrimary = Color.White,
    primaryContainer = SandSurface,
    onPrimaryContainer = EspressoInk,
    secondary = EspressoInk,
    onSecondary = CreamBackground,
    secondaryContainer = SandSurface,
    onSecondaryContainer = EspressoInk,
    tertiary = OkGreen,
    onTertiary = Color.White,
    tertiaryContainer = OkGreenBg,
    onTertiaryContainer = OkGreen,
    background = CreamBackground,
    onBackground = EspressoInk,
    surface = PaperCard,
    onSurface = EspressoInk,
    surfaceVariant = SandSurface,
    onSurfaceVariant = InkSoft,
    surfaceContainer = CreamBackground,
    surfaceContainerLow = PaperCard,
    surfaceContainerHigh = SandSurface,
    outline = EdgeMuted,
    outlineVariant = RuleBorder,
    error = BadRed,
    onError = Color.White,
    errorContainer = BadRedBg,
    onErrorContainer = BadRed
)

@Composable
fun WartegTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalWartegColors provides WartegColorPalette()) {
        MaterialTheme(
            colorScheme = WartegLightColorScheme,
            typography = WartegTypography,
            shapes = WartegShapes,
            content = content
        )
    }
}
