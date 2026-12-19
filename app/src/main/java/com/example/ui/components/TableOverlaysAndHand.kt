package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.spades.Card
import com.example.spades.GameMode
import com.example.spades.RoundPhase
import com.example.ui.theme.LocalSpadesColors
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Dynamically fanned single-arc hand that guarantees ALL cards (13 down to 1)
 * remain 100% visible without clipping or horizontal scrolling on mobile and desktop.
 * Supports hover lift (desktop/mouse) and tap-to-preview + tap-again-to-play (touch).
 */
@Composable
fun FannedCartoonHand(
    hand: List<Card>,
    roundNumber: Int,
    isPlayingTurn: Boolean,
    mustFollowSuit: Boolean,
    legalHand: Set<Card>,
    onCardPlayed: (Card) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSpadesColors.current
    var previewCard by remember(hand, isPlayingTurn) { mutableStateOf<Card?>(null) }
    var hoveredCard by remember { mutableStateOf<Card?>(null) }

    // Smooth bouncy deal animation per round
    val dealProgress = remember(roundNumber) { Animatable(0f) }
    LaunchedEffect(roundNumber) {
        dealProgress.snapTo(0f)
        dealProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
        )
    }

    val activePreview = if (isPlayingTurn) previewCard else null

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Gentle floating play prompt when a card is tapped to preview
        AnimatedVisibility(
            visible = activePreview != null,
            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.9f),
            exit = fadeOut(tween(120)),
        ) {
            activePreview?.let { selected ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.goldAccent,
                    border = BorderStroke(2.dp, colors.cartoonInk),
                    modifier = Modifier
                        .padding(bottom = 4.dp)
                        .clickable {
                            previewCard = null
                            onCardPlayed(selected)
                        }
                        .testTag("confirm_play_card_chip"),
                ) {
                    Text(
                        text = "Tap ${selected.displayName} again to play!",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.cartoonInk,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            if (hand.isEmpty()) return@BoxWithConstraints

            val count = hand.size
            val usableWidth = (maxWidth - 12.dp).coerceAtLeast(240.dp)
            // Dynamic card size scales up as hand gets smaller and on wider tablets/desktop
            val cardWidth = when {
                usableWidth >= 620.dp -> (usableWidth * 0.125f).coerceIn(66.dp, 86.dp)
                usableWidth >= 460.dp -> (usableWidth * 0.145f).coerceIn(58.dp, 76.dp)
                count <= 6 -> 68.dp
                count <= 9 -> 62.dp
                else -> 54.dp
            }.coerceAtMost(usableWidth * 0.28f)
            val cardHeight = (cardWidth * 1.42f).coerceIn(76.dp, 108.dp)

            val naturalGap = 6.dp
            val idealTotalWidth = cardWidth * count + naturalGap * (count - 1).coerceAtLeast(0)
            val step = if (count <= 1) {
                0.dp
            } else if (idealTotalWidth <= usableWidth) {
                cardWidth + naturalGap
            } else {
                // Guarantee EVERY card's corner rank+suit is visible inside the viewport!
                (usableWidth - cardWidth) / (count - 1)
            }
            val totalSpan = cardWidth + step * (count - 1).coerceAtLeast(0)
            val startX = (maxWidth - totalSpan) / 2f

            val density = LocalDensity.current
            val midIndex = (count - 1) / 2f
            val maxAngle = if (count <= 2) 0f else if (count <= 6) 5f else 8f
            val maxArcDp = if (count <= 2) 0f else if (count <= 6) 6f else 12f

            val containerMaxHeight = maxHeight
            Box(modifier = Modifier.fillMaxSize()) {
                hand.forEachIndexed { index, card ->
                    val norm = if (count <= 1) 0f else (index - midIndex) / midIndex.coerceAtLeast(1f)
                    val isPlayable = !isPlayingTurn || card in legalHand
                    val isDimmed = isPlayingTurn && !isPlayable
                    val isSelected = isPlayingTurn && card == previewCard
                    val isHovered = isPlayingTurn && isPlayable && card == hoveredCard
                    val isPopped = isSelected || isHovered

                    val fanRotation = if (isPopped) norm * 1.5f else norm * maxAngle
                    val arcDropDp = (norm * norm) * maxArcDp
                    val dealDropPx = with(density) { (1f - dealProgress.value) * 34.dp.toPx() }
                    val dealScale = 0.85f + 0.15f * dealProgress.value

                    val targetX = startX + step * index
                    val xPx = with(density) { targetX.toPx() }
                    val baseYPx = with(density) { (containerMaxHeight - cardHeight - 10.dp).toPx() }
                    val arcPx = with(density) { arcDropDp.dp.toPx() }
                    val liftDp = when {
                        isSelected -> (-20).dp
                        isHovered -> (-14).dp
                        else -> 0.dp
                    }

                    PlayingCardView(
                        card = card,
                        width = cardWidth,
                        height = cardHeight,
                        playable = isPlayingTurn && isPlayable,
                        dimmed = isDimmed,
                        highlighted = isPopped,
                        liftOffset = liftDp,
                        modifier = Modifier
                            .zIndex(if (isSelected) 30f else if (isHovered) 25f else index.toFloat())
                            .offset {
                                IntOffset(
                                    x = xPx.roundToInt(),
                                    y = (baseYPx + arcPx - (if (count <= 6) 0f else with(density) { 4.dp.toPx() }) + dealDropPx).roundToInt(),
                                )
                            }
                            .graphicsLayer {
                                rotationZ = fanRotation
                                scaleX = dealScale
                                scaleY = dealScale
                            }
                            .pointerInput(card, isPlayable) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Main)
                                        when (event.type) {
                                            PointerEventType.Enter -> if (isPlayable) hoveredCard = card
                                            PointerEventType.Exit -> if (hoveredCard == card) hoveredCard = null
                                            else -> Unit
                                        }
                                    }
                                }
                            },
                        onClick = if (isPlayingTurn && isPlayable) {
                            {
                                if (previewCard == card) {
                                    previewCard = null
                                    onCardPlayed(card)
                                } else {
                                    previewCard = card
                                }
                            }
                        } else null,
                    )
                }
            }
        }
    }
}

/**
 * Clean, large, tactile cartoon bidding popup grid (Nil, 1–13)
 * with a clear "Place Bid" confirmation button.
 */
@Composable
fun CartoonBiddingPopup(
    recommendedBid: Int,
    onBidConfirmed: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSpadesColors.current
    var selectedBid by remember(recommendedBid) { mutableIntStateOf(recommendedBid.coerceIn(0, 13)) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 390.dp)
            .drawBehind {
                drawRoundRect(
                    color = colors.cartoonInk.copy(alpha = 0.35f),
                    topLeft = Offset(0f, 6.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                )
            },
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(3.dp, colors.cartoonInk),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Your Bid!",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.cartoonInk,
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.goldSoft,
                        border = BorderStroke(1.8.dp, colors.cartoonInk),
                    ) {
                        Text(
                            text = "Hint: ${if (recommendedBid == 0) "Nil" else recommendedBid}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.cartoonInk,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                    }
                }

                // Clean 2-row grid: Row 1 = Nil, 1..6; Row 2 = 7..13
                val rows = listOf(
                    listOf(0, 1, 2, 3, 4, 5, 6),
                    listOf(7, 8, 9, 10, 11, 12, 13),
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    rows.forEach { rowBids ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            rowBids.forEach { bid ->
                                val isSelected = selectedBid == bid
                                val isNil = bid == 0
                                val bg = when {
                                    isSelected -> colors.goldAccent
                                    isNil -> colors.lavenderSoft
                                    else -> colors.cardIvory
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(if (isNil) 1.25f else 1f)
                                        .height(48.dp)
                                        .drawBehind {
                                            drawRoundRect(
                                                color = colors.cartoonInk,
                                                topLeft = Offset(0f, 3.dp.toPx()),
                                                size = size.copy(height = size.height - 3.dp.toPx()),
                                                cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                                            )
                                        }
                                        .padding(bottom = 3.dp)
                                        .background(bg, RoundedCornerShape(12.dp))
                                        .border(
                                            width = if (isSelected) 2.5.dp else 1.8.dp,
                                            color = if (isSelected) colors.cartoonInk else colors.cartoonInk.copy(alpha = 0.7f),
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = { selectedBid = bid },
                                        )
                                        .testTag("bid_$bid"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (isNil) "Nil" else "$bid",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontSize = if (isNil) 14.sp else 17.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = colors.cartoonInk,
                                    )
                                }
                            }
                        }
                    }
                }

                CartoonButton(
                    onClick = { onBidConfirmed(selectedBid) },
                    containerColor = colors.greenAccent,
                    shadowColor = colors.greenDark,
                    contentColor = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirm_bid_button"),
                    contentPadding = PaddingValues(vertical = 11.dp),
                ) {
                    Text(
                        text = if (selectedBid == 0) "Place Bid: Nil" else "Place Bid: $selectedBid",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
fun CartoonRoundOrMatchOverlay(
    state: TableViewModelState,
    onNextRound: () -> Unit,
    onPlayAgain: (() -> Unit)?,
    onExit: () -> Unit,
) {
    val colors = LocalSpadesColors.current
    val myTeam = state.mySeatIndex % 2
    val isMatchOver = state.phase == RoundPhase.MATCH_OVER
    val iWon = state.winnerTeam == myTeam

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.cartoonInk.copy(alpha = 0.55f))
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        CartoonCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            borderColor = colors.cartoonInk,
            borderWidth = 3.dp,
            cornerRadius = 28.dp,
            shadowOffsetY = 6.dp,
            contentPadding = PaddingValues(20.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (isMatchOver) {
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .background(colors.goldAccent, CircleShape)
                            .border(3.dp, colors.cartoonInk, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = "Trophy",
                            tint = colors.cartoonInk,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                    Text(
                        text = if (iWon) "You Won!" else "Good Game!",
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 30.sp),
                        color = colors.cartoonInk,
                    )
                } else {
                    Text(
                        text = "Round ${state.roundNumber} Over!",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.cartoonInk,
                    )
                }

                state.roundSummary?.teamDeltas?.forEach { delta ->
                    val isMine = delta.teamIndex == myTeam
                    val teamLabel = if (isMine) {
                        if (state.mode == GameMode.DUEL_1V1) "You" else "Your Team"
                    } else {
                        if (state.mode == GameMode.DUEL_1V1) "Bot 1" else "Opponents"
                    }
                    val cardTint = if (isMine) colors.goldSoft else colors.skySoft
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = cardTint,
                        border = BorderStroke(2.dp, colors.cartoonInk),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(teamLabel, style = MaterialTheme.typography.titleMedium, color = colors.cartoonInk)
                                Text(
                                    text = "Books ${delta.tricksWon} / Bid ${delta.bidTotal} • Bags ${delta.newBags}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.inkMuted,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                val sign = if (delta.roundPoints >= 0) "+" else ""
                                Text(
                                    text = "$sign${delta.roundPoints}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (delta.roundPoints >= 0) colors.greenDark else colors.coralDark,
                                )
                                Text(
                                    text = "${delta.newTotalScore} pts",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.cartoonInk,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))
                if (isMatchOver) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CartoonButton(
                            onClick = onExit,
                            containerColor = colors.skyAccent,
                            shadowColor = colors.skyDark,
                            contentColor = Color.White,
                            modifier = Modifier.weight(1f).testTag("match_exit_button"),
                        ) {
                            Text(stringResource(R.string.back_to_lobby), style = MaterialTheme.typography.labelLarge, color = Color.White)
                        }
                        if (onPlayAgain != null) {
                            CartoonButton(
                                onClick = onPlayAgain,
                                containerColor = colors.greenAccent,
                                shadowColor = colors.greenDark,
                                contentColor = Color.White,
                                modifier = Modifier.weight(1f).testTag("match_play_again_button"),
                            ) {
                                Text(stringResource(R.string.play_again), style = MaterialTheme.typography.labelLarge, color = Color.White)
                            }
                        }
                    }
                } else {
                    CartoonButton(
                        onClick = onNextRound,
                        containerColor = colors.greenAccent,
                        shadowColor = colors.greenDark,
                        contentColor = Color.White,
                        modifier = Modifier.fillMaxWidth().testTag("next_round_button"),
                    ) {
                        Text(stringResource(R.string.next_round), style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun CartoonRulesDialog(onDismiss: () -> Unit) {
    val colors = LocalSpadesColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                "How to Play Spades",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.cartoonInk,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("• Spades (♠) are trump and beat all other suits!", style = MaterialTheme.typography.bodyLarge)
                Text("• Follow the led suit if you have one. No leading Spades until Spades are broken.", style = MaterialTheme.typography.bodyLarge)
                Text("• Bid how many tricks (books) you'll win. Each made trick scores 10 pts (+1 bag over your bid).", style = MaterialTheme.typography.bodyLarge)
                Text("• 10 bags = -100 penalty. Nil (0 bid) = +100 if you win 0 tricks, or -100 if you win any!", style = MaterialTheme.typography.bodyLarge)
            }
        },
        confirmButton = {
            CartoonButton(
                onClick = onDismiss,
                containerColor = colors.goldAccent,
                shadowColor = colors.goldDark,
            ) {
                Text("Got it!", style = MaterialTheme.typography.labelLarge)
            }
        },
    )
}
