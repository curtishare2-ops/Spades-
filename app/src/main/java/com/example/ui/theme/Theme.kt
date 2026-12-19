package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class SpadesTableColors(
    val feltCenter: Color = SunlitFeltCenter,
    val feltMid: Color = SunlitFeltMid,
    val feltEdge: Color = SunlitFeltEdge,
    val feltDot: Color = FeltDotTint,
    val woodLight: Color = WoodRailLight,
    val woodMid: Color = WoodRailMid,
    val woodDark: Color = WoodRailDark,
    val woodGrain: Color = WoodGrainLine,
    val brassStud: Color = BrassStud,
    val cartoonInk: Color = CartoonInk,
    val inkMuted: Color = CartoonInkMuted,
    val cardIvory: Color = CardCream,
    val cardDim: Color = CardCreamDim,
    val cardBorder: Color = CardOutline,
    val inkBlackSuit: Color = SuitBlackInk,
    val inkRedSuit: Color = SuitRedInk,
    val goldAccent: Color = SunnyGold,
    val goldDark: Color = SunnyGoldDark,
    val goldSoft: Color = SunnyGoldSoft,
    val skyAccent: Color = SkyBlue,
    val skyDark: Color = SkyBlueDark,
    val skySoft: Color = SkyBlueSoft,
    val greenAccent: Color = LeafGreen,
    val greenDark: Color = LeafGreenDark,
    val greenSoft: Color = LeafGreenSoft,
    val coralAccent: Color = BerryCoral,
    val coralDark: Color = BerryCoralDark,
    val coralSoft: Color = BerryCoralSoft,
    val lavenderSoft: Color = LavenderSoft,
    val lavenderBorder: Color = LavenderBorder,
    val cardBackPrimary: Color = CardBackRoyal,
    val cardBackDark: Color = CardBackDark,
    val creamShadow: Color = CreamShadow,
)

val LocalSpadesColors = staticCompositionLocalOf { SpadesTableColors() }

private val PlayfulLightColorScheme = lightColorScheme(
    primary = SunnyGold,
    onPrimary = CartoonInk,
    primaryContainer = SunnyGoldSoft,
    onPrimaryContainer = CartoonInk,
    secondary = SkyBlue,
    onSecondary = Color.White,
    secondaryContainer = SkyBlueSoft,
    onSecondaryContainer = CartoonInk,
    tertiary = LeafGreen,
    onTertiary = Color.White,
    background = CreamCanvas,
    onBackground = CartoonInk,
    surface = CreamSurface,
    onSurface = CartoonInk,
    surfaceVariant = CreamSurfaceAlt,
    onSurfaceVariant = CartoonInkMuted,
    outline = CartoonInk,
    outlineVariant = CreamShadow,
    error = BerryCoral,
    onError = Color.White,
    errorContainer = BerryCoralSoft,
    onErrorContainer = BerryCoralDark,
)

val SpadesShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
)

@Composable
fun SpadesClubTheme(
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalSpadesColors provides SpadesTableColors()) {
        MaterialTheme(
            colorScheme = PlayfulLightColorScheme,
            typography = SpadesTypography,
            shapes = SpadesShapes,
            content = content,
        )
    }
}
