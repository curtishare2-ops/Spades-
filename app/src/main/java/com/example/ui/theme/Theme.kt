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
    val feltHighlight: Color = FeltHighlight,
    val feltMid: Color = FeltMid,
    val feltDeep: Color = FeltDeep,
    val tableBezelOuter: Color = TableBezelOuter,
    val tableBezelInner: Color = TableBezelInner,
    val cardFace: Color = CardFaceWhite,
    val cardFaceDim: Color = CardFaceDim,
    val cardEdge: Color = CardEdgeSubtle,
    val suitDarkInk: Color = SuitDarkInk,
    val suitRubyInk: Color = SuitRubyInk,
    val cardBackPrimary: Color = CardBackTeal,
    val cardBackAccent: Color = CardBackTealLight,
    val goldAccent: Color = ChampagneGold,
    val onGold: Color = ChampagneOnGold,
    val goldContainer: Color = ChampagneContainer,
    val onGoldContainer: Color = ChampagneOnContainer,
    val emeraldAccent: Color = EmeraldPrimary,
    val emeraldContainer: Color = EmeraldPrimaryContainer,
    val onEmeraldContainer: Color = EmeraldOnPrimaryContainer,
    val textPrimary: Color = TextPrimary,
    val textSecondary: Color = TextSecondary,
    val textTertiary: Color = TextTertiary,
    val avatarFox: Color = AvatarBgFox,
    val avatarBear: Color = AvatarBgBear,
    val avatarOwl: Color = AvatarBgOwl,
    val avatarWolf: Color = AvatarBgWolf,
)

val LocalSpadesColors = staticCompositionLocalOf { SpadesTableColors() }

private val SpadesDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldPrimaryContainer,
    onPrimaryContainer = EmeraldOnPrimaryContainer,
    secondary = TealSecondary,
    onSecondary = TealOnSecondary,
    secondaryContainer = TealSecondaryContainer,
    onSecondaryContainer = TealOnSecondaryContainer,
    tertiary = ChampagneGold,
    onTertiary = ChampagneOnGold,
    tertiaryContainer = ChampagneContainer,
    onTertiaryContainer = ChampagneOnContainer,
    background = SlateObsidian,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateSurfaceContainerHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = SlateSurfaceLowest,
    surfaceContainerLow = SlateSurfaceContainerLow,
    surfaceContainer = SlateSurfaceContainer,
    surfaceContainerHigh = SlateSurfaceContainerHigh,
    surfaceContainerHighest = SlateSurfaceContainerHighest,
    outline = SlateOutline,
    outlineVariant = SlateOutlineVariant,
    error = RoseError,
    onError = RoseOnError,
    errorContainer = RoseErrorContainer,
    onErrorContainer = RoseOnErrorContainer,
)

val SpadesShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp),
)

@Composable
fun SpadesClubTheme(
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalSpadesColors provides SpadesTableColors()) {
        MaterialTheme(
            colorScheme = SpadesDarkColorScheme,
            typography = SpadesTypography,
            shapes = SpadesShapes,
            content = content,
        )
    }
}
