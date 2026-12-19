package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalSpadesColors
import kotlin.math.abs

enum class PlayerAnimal(
    @DrawableRes val resId: Int,
    val label: String,
) {
    WOLF(R.drawable.ic_avatar_wolf, "Wolf"),
    FOX(R.drawable.ic_avatar_fox, "Fox"),
    OWL(R.drawable.ic_avatar_owl, "Owl"),
    BEAR(R.drawable.ic_avatar_bear, "Bear");

    companion object {
        fun forSeat(seatUid: String, seatIndex: Int, isBot: Boolean): PlayerAnimal {
            if (isBot) {
                return when (seatIndex % 4) {
                    1 -> FOX
                    2 -> OWL
                    3 -> BEAR
                    else -> WOLF
                }
            }
            if (seatUid == "HUMAN_YOU") return WOLF
            val idx = abs(seatUid.hashCode()) % entries.size
            return entries[idx]
        }
    }
}

/**
 * Clean circular profile avatar with minimalist flat-vector animal art
 * and a refined Material glowing ring highlight when it is the player's turn.
 */
@Composable
fun PlayerAvatar(
    animal: PlayerAnimal,
    size: Dp,
    isTurn: Boolean,
    modifier: Modifier = Modifier,
    ringAccent: Color? = null,
) {
    val colors = LocalSpadesColors.current
    val activeAccent = ringAccent ?: colors.goldAccent
    val infiniteTransition = rememberInfiniteTransition(label = "turn_ring")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow_alpha",
    )

    val ringColor by animateColorAsState(
        targetValue = if (isTurn) activeAccent else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(220),
        label = "ring_color",
    )

    Box(
        modifier = modifier
            .size(size + if (isTurn) 6.dp else 2.dp)
            .drawBehind {
                if (isTurn) {
                    drawCircle(
                        color = activeAccent.copy(alpha = glowAlpha),
                        radius = this.size.minDimension / 2f + 2.dp.toPx(),
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .border(
                    width = if (isTurn) 2.5.dp else 1.25.dp,
                    color = ringColor,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(id = animal.resId),
                contentDescription = "${animal.label} avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * Refined Material 3 elevated container surface with subtle hairline border.
 */
@Composable
fun SpadesCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    cornerRadius: Dp = 18.dp,
    tonalElevation: Dp = 1.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        tonalElevation = tonalElevation,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/**
 * Single-line safe Material 3 primary button (>= 48.dp touch target, balanced horizontal padding).
 */
@Composable
fun SpadesPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
        ),
        contentPadding = contentPadding,
        modifier = modifier.height(48.dp),
        content = content,
    )
}

@Composable
fun SpadesTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        contentPadding = contentPadding,
        modifier = modifier.height(48.dp),
        content = content,
    )
}

@Composable
fun SpadesOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor),
        contentPadding = contentPadding,
        modifier = modifier.height(48.dp),
        content = content,
    )
}

/**
 * Clean single-line M3 selectable segmented chip with comfortable padding and 48.dp height.
 */
@Composable
fun SpadesSegmentedChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = tween(160),
        label = "chip_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(160),
        label = "chip_fg",
    )
    val border by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(160),
        label = "chip_border",
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, border),
        modifier = modifier.height(46.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        ) {
            if (leadingIcon != null) {
                Box(modifier = Modifier.size(16.dp), contentAlignment = Alignment.Center) {
                    leadingIcon()
                }
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Sleek atmospheric dark-emerald card table hero artwork rendered cleanly in Compose Canvas.
 */
@Composable
fun SpadesHeroBanner(
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalSpadesColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(22.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            .drawBehind {
                // Deep emerald ambient gradient
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(colors.feltDeep, colors.feltHighlight, Color(0xFF0D2522)),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height),
                    )
                )
                // Soft spotlight behind fanned cards
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.emeraldAccent.copy(alpha = 0.20f), Color.Transparent),
                        center = Offset(size.width * 0.80f, size.height * 0.48f),
                        radius = size.height * 0.95f,
                    ),
                    center = Offset(size.width * 0.80f, size.height * 0.48f),
                    radius = size.height * 0.95f,
                )
                // Subtle arc table line
                drawCircle(
                    color = colors.goldAccent.copy(alpha = 0.14f),
                    radius = size.height * 1.1f,
                    center = Offset(size.width * 0.86f, size.height * 0.56f),
                    style = Stroke(width = 1.5.dp.toPx()),
                )

                // Decorative fanned minimalist card silhouettes on the right
                val cardW = size.height * 0.42f
                val cardH = cardW * 1.4f
                val anchorX = size.width * 0.78f
                val anchorY = size.height * 0.54f

                val angles = listOf(-20f, -6f, 10f)
                val shifts = listOf(-cardW * 0.48f, -cardW * 0.12f, cardW * 0.26f)
                angles.forEachIndexed { idx, deg ->
                    rotate(degrees = deg, pivot = Offset(anchorX + shifts[idx], anchorY + cardH * 0.35f)) {
                        val topLeft = Offset(anchorX + shifts[idx] - cardW / 2f, anchorY - cardH / 2f)
                        val isFront = idx == 2
                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.28f),
                            topLeft = topLeft + Offset(0f, 6.dp.toPx()),
                            size = Size(cardW, cardH),
                            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                        )
                        drawRoundRect(
                            color = if (isFront) colors.cardFace else Color(0xFF173D36),
                            topLeft = topLeft,
                            size = Size(cardW, cardH),
                            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                        )
                        drawRoundRect(
                            color = if (isFront) colors.goldAccent else colors.goldAccent.copy(alpha = 0.35f),
                            topLeft = topLeft,
                            size = Size(cardW, cardH),
                            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                            style = Stroke(width = if (isFront) 1.5.dp.toPx() else 1.dp.toPx()),
                        )
                    }
                }
            },
    ) {
        // Subtle dark scrim on left so typography has strong WCAG contrast
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color(0xB8081412), Color(0x33081412), Color.Transparent)
                    )
                )
                .padding(horizontal = 22.dp, vertical = 20.dp),
            content = content,
        )
    }
}

/**
 * Clean single-line spade glyph badge for branding headers.
 */
@Composable
fun SpadeEmblemBadge(size: Dp = 36.dp) {
    val colors = LocalSpadesColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.emeraldContainer,
        border = BorderStroke(1.dp, colors.goldAccent.copy(alpha = 0.55f)),
        modifier = Modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "♠",
                color = colors.goldAccent,
                fontSize = (size.value * 0.52f).sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
