package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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
    height: Dp = 96.dp,
    playable: Boolean = true,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val spadesColors = LocalSpadesColors.current
    val suitColor = if (card.suit.isRed) spadesColors.inkRedSuit else spadesColors.inkBlackSuit
    val liftY by animateDpAsState(
        targetValue = if (highlighted) (-10).dp else 0.dp,
        animationSpec = spring(),
        label = "card_lift",
    )

    val cardBg = if (playable) spadesColors.cardIvory else spadesColors.cardMuted
    val borderColor = when {
        highlighted -> spadesColors.goldAccent
        playable -> spadesColors.cardBorder
        else -> spadesColors.cardBorder.copy(alpha = 0.5f)
    }
    val borderWidth = if (highlighted) 2.dp else 1.dp
    val description = "${card.rank.label} of ${card.suit.name.lowercase()}"

    val padH = if (width >= 56.dp) 5.dp else 3.dp
    val padV = if (width >= 56.dp) 4.dp else 3.dp
    val cornerFont = if (width >= 60.dp) 15.sp else if (width >= 48.dp) 12.sp else 11.sp
    val cornerSuitFont = if (width >= 60.dp) 13.sp else if (width >= 48.dp) 11.sp else 10.sp
    val centerFont = if (width >= 60.dp) 26.sp else if (width >= 48.dp) 21.sp else 18.sp

    Surface(
        modifier = modifier
            .offset(y = liftY)
            .size(width = width, height = height)
            .alpha(if (playable) 1f else 0.58f)
            .semantics { contentDescription = description }
            .testTag("card_${card.code}")
            .let { base ->
                if (onClick != null && playable) {
                    base.clickable(onClick = onClick)
                } else {
                    base
                }
            },
        shape = RoundedCornerShape(if (width >= 56.dp) 10.dp else 8.dp),
        color = cardBg,
        shadowElevation = if (highlighted) 8.dp else if (playable) 4.dp else 1.dp,
        border = BorderStroke(borderWidth, borderColor),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = padH, vertical = padV),
        ) {
            // Top-left corner index
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.TopStart),
            ) {
                Text(
                    text = card.rank.label,
                    color = suitColor,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = cornerFont,
                        fontWeight = FontWeight.Bold,
                        lineHeight = cornerFont,
                    ),
                )
                Text(
                    text = card.suit.symbol,
                    color = suitColor,
                    fontSize = cornerSuitFont,
                    lineHeight = cornerSuitFont,
                )
            }

            // Center watermark pip
            Text(
                text = if (card.rank.value >= 11) card.rank.label else card.suit.symbol,
                color = if (card.suit == Suit.SPADES && card.rank.value == 14) {
                    suitColor
                } else {
                    suitColor.copy(alpha = 0.9f)
                },
                fontSize = centerFont,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center),
            )

            // Bottom-right corner pip
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(1.dp),
                modifier = Modifier.align(Alignment.BottomEnd),
            ) {
                Text(
                    text = card.suit.symbol,
                    color = suitColor,
                    fontSize = if (width >= 60.dp) 11.sp else 9.sp,
                )
                Text(
                    text = card.rank.label,
                    color = suitColor,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = if (width >= 60.dp) 11.sp else 9.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }
    }
}

@Composable
fun CardBackView(
    modifier: Modifier = Modifier,
    width: Dp = 36.dp,
    height: Dp = 50.dp,
) {
    val spadesColors = LocalSpadesColors.current
    Surface(
        modifier = modifier.size(width = width, height = height),
        shape = RoundedCornerShape(7.dp),
        color = spadesColors.feltDeep,
        border = BorderStroke(1.5.dp, spadesColors.cardIvory.copy(alpha = 0.85f)),
        shadowElevation = 3.dp,
    ) {
        val accent = spadesColors.goldAccent.copy(alpha = 0.55f)
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            drawRect(
                color = accent,
                style = Stroke(width = 1.5f),
            )
            drawCircle(
                color = accent,
                radius = size.minDimension * 0.22f,
                center = Offset(size.width / 2f, size.height / 2f),
                style = Stroke(width = 1.5f),
            )
        }
    }
}
