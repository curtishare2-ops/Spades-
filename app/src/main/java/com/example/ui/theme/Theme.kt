package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class SpadesTableColors(
    val feltDeep: Color = FeltEmeraldDeep,
    val feltMid: Color = FeltEmeraldMid,
    val feltLight: Color = FeltEmeraldLight,
    val cardIvory: Color = IvoryCard,
    val cardBorder: Color = IvoryBorder,
    val cardMuted: Color = IvoryMuted,
    val inkBlackSuit: Color = InkCharcoal,
    val inkRedSuit: Color = SuitCrimson,
    val goldAccent: Color = BurnishedGold,
    val goldSubtle: Color = BurnishedGoldDim,
)

val LocalSpadesColors = staticCompositionLocalOf { SpadesTableColors() }

private val ClubDarkColorScheme = darkColorScheme(
    primary = BurnishedGold,
    onPrimary = ObsidianTable,
    primaryContainer = BurnishedGoldContainer,
    onPrimaryContainer = BurnishedGold,
    secondary = SoftMint,
    onSecondary = ObsidianTable,
    secondaryContainer = SoftMintContainer,
    onSecondaryContainer = SoftMint,
    tertiary = IvoryCard,
    onTertiary = InkCharcoal,
    background = ObsidianTable,
    onBackground = TextOnDark,
    surface = ObsidianSurface,
    onSurface = TextOnDark,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondaryDark,
    outline = OutlineSubtle,
    error = ErrorCoral,
    onError = ObsidianTable,
    errorContainer = ErrorContainerDark,
    onErrorContainer = ErrorCoral,
)

val SpadesShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun SpadesClubTheme(
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalSpadesColors provides SpadesTableColors()) {
        MaterialTheme(
            colorScheme = ClubDarkColorScheme,
            typography = SpadesTypography,
            shapes = SpadesShapes,
            content = content,
        )
    }
}
