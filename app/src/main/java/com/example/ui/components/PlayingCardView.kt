package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.spades.Card
import com.example.spades.Suit
import com.example.ui.theme.LocalSpadesColors

@Composable
fun PlayingCardView(
    card: Card,
    modifier: Modifier = Modifier,
    width: Dp = 66.dp,
    height: Dp = 94.dp,
    playable: Boolean = true,
    dimmed: Boolean = false,
    highlighted: Boolean = false,
    winningGlow: Boolean = false,
    liftOffset: Dp = 0.dp,
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalSpadesColors.current
    val suitColor = if (card.suit.isRed) colors.suitRubyInk else colors.suitDarkInk

    val animatedLift by animateDpAsState(
        targetValue = liftOffset,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 500f),
        label = "card_lift",
    )
    val animatedScale by animateFloatAsState(
        targetValue = if (highlighted || winningGlow) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 500f),
        label = "card_scale",
    )

    val cornerRadius = if (width >= 56.dp) 10.dp else 8.dp
    val cornerShape = RoundedCornerShape(cornerRadius)
    val cardBg = if (dimmed) colors.cardFaceDim else colors.cardFace
    val borderColor = when {
        winningGlow -> colors.goldAccent
        highlighted -> colors.emeraldAccent
        else -> colors.cardEdge
    }
    val borderWidth = if (highlighted || winningGlow) 2.dp else 1.dp
    val elevation = when {
        winningGlow -> 10.dp
        highlighted -> 9.dp
        dimmed -> 1.dp
        else -> 4.dp
    }

    val rankFont = when {
        width >= 66.dp -> 17.sp
        width >= 56.dp -> 15.sp
        width >= 48.dp -> 13.5.sp
        else -> 12.sp
    }
    val suitCornerFont = when {
        width >= 66.dp -> 14.sp
        width >= 56.dp -> 12.5.sp
        width >= 48.dp -> 11.5.sp
        else -> 10.sp
    }
    val centerFont = when {
        width >= 66.dp -> 30.sp
        width >= 56.dp -> 26.sp
        width >= 48.dp -> 22.sp
        else -> 18.sp
    }
    val padH = if (width >= 54.dp) 5.dp else 3.5.dp
    val padV = if (width >= 54.dp) 4.dp else 3.dp

    val description = "${card.rank.label} of ${card.suit.name.lowercase()}"
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        shape = cornerShape,
        color = cardBg,
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = elevation,
        modifier = modifier
            .offset(y = animatedLift)
            .size(width = width, height = height)
            .graphicsLayer {
                scaleX = animatedScale
                scaleY = animatedScale
            }
            .alpha(if (dimmed) 0.62f else 1f)
            .clip(cornerShape)
            .semantics { contentDescription = description }
            .testTag("card_${card.code}")
            .let { base ->
                if (onClick != null && playable) {
                    base.clickable(
                        interactionSource = interactionSource,
                        indication = ripple(bounded = true, color = colors.emeraldAccent),
                        onClick = onClick,
                    )
                } else {
                    base
                }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        if (!dimmed) {
                            listOf(Color.White, cardBg)
                        } else {
                            listOf(cardBg, cardBg)
                        }
                    )
                )
                .padding(horizontal = padH, vertical = padV),
        ) {
            // Crisp high-contrast top-left index (always readable in hand fan)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.TopStart),
            ) {
                Text(
                    text = card.rank.label,
                    color = suitColor,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = rankFont,
                        fontWeight = FontWeight.Bold,
                        lineHeight = rankFont,
                        letterSpacing = (-0.5).sp,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = card.suit.symbol,
                    color = suitColor,
                    fontSize = suitCornerFont,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = suitCornerFont,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            // Minimalist centered rank/suit watermark
            Text(
                text = if (card.rank.value >= 11) card.rank.label else card.suit.symbol,
                color = if (card.suit == Suit.SPADES && card.rank.value == 14) {
                    colors.suitDarkInk
                } else {
                    suitColor.copy(alpha = if (dimmed) 0.55f else 0.90f)
                },
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = centerFont,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = centerFont,
                ),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.align(Alignment.Center).offset(y = 2.dp),
            )

            // Subtle mirrored bottom-right corner mark
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(1.dp),
                modifier = Modifier.align(Alignment.BottomEnd),
            ) {
                Text(
                    text = card.suit.symbol,
                    color = suitColor.copy(alpha = 0.72f),
                    fontSize = if (width >= 56.dp) 10.sp else 8.sp,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = card.rank.label,
                    color = suitColor.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (width >= 56.dp) 10.sp else 8.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
fun CardBackView(
    modifier: Modifier = Modifier,
    width: Dp = 28.dp,
    height: Dp = 40.dp,
) {
    val colors = LocalSpadesColors.current
    Surface(
        modifier = modifier
            .size(width = width, height = height)
            .shadow(2.dp, RoundedCornerShape(5.dp)),
        shape = RoundedCornerShape(5.dp),
        color = colors.cardBackPrimary,
        border = BorderStroke(1.dp, colors.goldAccent.copy(alpha = 0.5f)),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp),
        ) {
            drawRoundRect(
                color = colors.goldAccent.copy(alpha = 0.35f),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                style = Stroke(width = 0.8.dp.toPx()),
            )
            // Subtle central geometric diamond lattice mark
            val cx = size.width / 2f
            val cy = size.height / 2f
            val rx = size.width * 0.24f
            val ry = size.height * 0.22f
            val diamond = Path().apply {
                moveTo(cx, cy - ry)
                lineTo(cx + rx, cy)
                lineTo(cx, cy + ry)
                lineTo(cx - rx, cy)
                close()
            }
            drawPath(diamond, color = colors.cardBackAccent)
            drawPath(diamond, color = colors.goldAccent.copy(alpha = 0.6f), style = Stroke(0.8.dp.toPx()))
        }
    }
}
