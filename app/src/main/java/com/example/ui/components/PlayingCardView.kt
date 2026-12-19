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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
    val suitColor = if (card.suit.isRed) colors.inkRedSuit else colors.inkBlackSuit
    val animatedLift by animateDpAsState(
        targetValue = liftOffset,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f),
        label = "card_lift",
    )
    val animatedScale by animateFloatAsState(
        targetValue = if (highlighted || winningGlow) 1.07f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f),
        label = "card_scale",
    )

    val cardBg = if (dimmed) colors.cardDim else colors.cardIvory
    val borderColor = when {
        winningGlow -> colors.goldAccent
        highlighted -> colors.goldAccent
        else -> colors.cardBorder
    }
    val borderWidth = if (highlighted || winningGlow) 3.dp else 2.2.dp
    val cornerShape = RoundedCornerShape(if (width >= 56.dp) 12.dp else 10.dp)

    val rankFont = when {
        width >= 66.dp -> 17.sp
        width >= 56.dp -> 15.sp
        width >= 48.dp -> 14.sp
        else -> 12.sp
    }
    val suitCornerFont = when {
        width >= 66.dp -> 15.sp
        width >= 56.dp -> 14.sp
        width >= 48.dp -> 12.sp
        else -> 11.sp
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

    Box(
        modifier = modifier
            .offset(y = animatedLift)
            .size(width = width, height = height)
            .graphicsLayer {
                scaleX = animatedScale
                scaleY = animatedScale
            }
            .drawBehind {
                val cr = (if (width >= 56.dp) 12.dp else 10.dp).toPx()
                if (winningGlow || highlighted) {
                    drawRoundRect(
                        color = colors.goldAccent.copy(alpha = 0.55f),
                        topLeft = Offset(-3.dp.toPx(), -3.dp.toPx()),
                        size = Size(size.width + 6.dp.toPx(), size.height + 6.dp.toPx()),
                        cornerRadius = CornerRadius(cr + 3.dp.toPx(), cr + 3.dp.toPx()),
                    )
                }
                // Playful thick cartoon drop shadow
                drawRoundRect(
                    color = colors.cartoonInk.copy(alpha = if (dimmed) 0.16f else 0.30f),
                    topLeft = Offset(1.dp.toPx(), 3.5.dp.toPx()),
                    size = Size(size.width, size.height),
                    cornerRadius = CornerRadius(cr, cr),
                )
            }
            .alpha(if (dimmed) 0.72f else 1f)
            .semantics { contentDescription = description }
            .testTag("card_${card.code}")
            .let { base ->
                if (onClick != null && playable) {
                    base.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    base
                }
            },
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = cornerShape,
            color = cardBg,
            border = BorderStroke(borderWidth, borderColor),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (!dimmed) Color.White.copy(alpha = 0.35f) else Color.Transparent
                    )
                    .padding(horizontal = padH, vertical = padV),
            ) {
                // Crisp high-contrast top-left corner index (always visible in fan!)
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
                        ),
                    )
                    Text(
                        text = card.suit.symbol,
                        color = suitColor,
                        fontSize = suitCornerFont,
                        fontWeight = FontWeight.Bold,
                        lineHeight = suitCornerFont,
                    )
                }

                // Bold center watermark pip
                Text(
                    text = if (card.rank.value >= 11) card.rank.label else card.suit.symbol,
                    color = if (card.suit == Suit.SPADES && card.rank.value == 14) {
                        colors.cartoonInk
                    } else {
                        suitColor.copy(alpha = if (dimmed) 0.55f else 0.92f)
                    },
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = centerFont,
                        fontWeight = FontWeight.Bold,
                        lineHeight = centerFont,
                    ),
                    modifier = Modifier.align(Alignment.Center).offset(y = 2.dp),
                )

                // Subtle bottom-right mini corner
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(1.dp),
                    modifier = Modifier.align(Alignment.BottomEnd),
                ) {
                    Text(
                        text = card.suit.symbol,
                        color = suitColor.copy(alpha = 0.85f),
                        fontSize = if (width >= 56.dp) 10.sp else 8.sp,
                    )
                    Text(
                        text = card.rank.label,
                        color = suitColor.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = if (width >= 56.dp) 10.sp else 8.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
fun CardBackView(
    modifier: Modifier = Modifier,
    width: Dp = 32.dp,
    height: Dp = 44.dp,
) {
    val colors = LocalSpadesColors.current
    Box(
        modifier = modifier
            .size(width = width, height = height)
            .drawBehind {
                drawRoundRect(
                    color = colors.cartoonInk.copy(alpha = 0.28f),
                    topLeft = Offset(1.dp.toPx(), 2.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                )
            },
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(6.dp),
            color = colors.cardBackPrimary,
            border = BorderStroke(1.8.dp, colors.cartoonInk),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.5.dp),
            ) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.72f),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    style = Stroke(width = 1.4.dp.toPx()),
                )
                drawCircle(
                    color = colors.goldAccent.copy(alpha = 0.85f),
                    radius = size.minDimension * 0.22f,
                    center = Offset(size.width / 2f, size.height / 2f),
                )
            }
        }
    }
}
