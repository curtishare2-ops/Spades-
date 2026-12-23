package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.spades.Card
import com.example.spades.GameMode
import com.example.spades.RoundPhase
import com.example.ui.theme.LocalSpadesColors
import kotlin.math.roundToInt

/**
 * Dynamically calculated single-arc hand guaranteeing ALL cards (13 down to 1)
 * remain 100% visible with zero clipping or horizontal scrolling on phone and desktop.
 * Supports BOTH:
 * - Single tap on a valid card to play straight to center.
 * - Dragging a valid card upward into the center play area and releasing to play.
 */
@Composable
fun FannedSpadesHand(
    hand: List<Card>,
    roundNumber: Int,
    isPlayingTurn: Boolean,
    legalHand: Set<Card>,
    onCardPlayed: (Card) -> Unit,
    onDragStateChange: (isDragging: Boolean, isOverDropZone: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var hoveredCard by remember { mutableStateOf<Card?>(null) }
    var draggingCard by remember { mutableStateOf<Card?>(null) }
    var rawDragOffset by remember { mutableStateOf(Offset.Zero) }

    val density = LocalDensity.current
    val dropThresholdPx = with(density) { -68.dp.toPx() }

    // Clear drag state if turn ends mid-gesture
    LaunchedEffect(isPlayingTurn) {
        if (!isPlayingTurn && draggingCard != null) {
            draggingCard = null
            rawDragOffset = Offset.Zero
            onDragStateChange(false, false)
        }
    }

    // Snappy Material deal animation on new round
    val dealProgress = remember(roundNumber) { Animatable(0f) }
    LaunchedEffect(roundNumber) {
        dealProgress.snapTo(0f)
        dealProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        )
    }

    val animatedReturnOffset by animateOffsetAsState(
        targetValue = if (draggingCard != null) rawDragOffset else Offset.Zero,
        animationSpec = if (draggingCard != null) {
            spring(stiffness = Spring.StiffnessHigh)
        } else {
            spring(dampingRatio = 0.78f, stiffness = 420f)
        },
        label = "card_drag_offset",
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(124.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        if (hand.isEmpty()) return@BoxWithConstraints

        val containerMaxHeight = maxHeight
        val count = hand.size
        val usableWidth = (maxWidth - 12.dp).coerceAtLeast(240.dp)

        // Dynamic card dimensions scaling smoothly with viewport width and remaining cards
        val cardWidth = when {
            usableWidth >= 620.dp -> (usableWidth * 0.12f).coerceIn(66.dp, 86.dp)
            usableWidth >= 460.dp -> (usableWidth * 0.14f).coerceIn(58.dp, 76.dp)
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
            // Guarantees every card's corner rank + suit stays fully visible in viewport
            (usableWidth - cardWidth) / (count - 1)
        }
        val totalSpan = cardWidth + step * (count - 1).coerceAtLeast(0)
        val startX = (maxWidth - totalSpan) / 2f

        val midIndex = (count - 1) / 2f
        val maxAngle = if (count <= 2) 0f else if (count <= 6) 3.5f else 6f
        val maxArcDp = if (count <= 2) 0f else if (count <= 6) 4f else 10f

        Box(modifier = Modifier.fillMaxSize()) {
            hand.forEachIndexed { index, card ->
                val norm = if (count <= 1) 0f else (index - midIndex) / midIndex.coerceAtLeast(1f)
                val isPlayable = !isPlayingTurn || card in legalHand
                val isDimmed = isPlayingTurn && !isPlayable
                val isDragging = draggingCard == card
                val isHovered = isPlayingTurn && isPlayable && card == hoveredCard && draggingCard == null
                val isPopped = isDragging || isHovered

                val fanRotation = when {
                    isDragging -> (rawDragOffset.x * 0.04f).coerceIn(-12f, 12f)
                    isHovered -> norm * 1.2f
                    else -> norm * maxAngle
                }
                val arcDropDp = (norm * norm) * maxArcDp
                val dealDropPx = with(density) { (1f - dealProgress.value) * 26.dp.toPx() }
                val dealAlpha = 0.2f + 0.8f * dealProgress.value

                val targetX = startX + step * index
                val xPx = with(density) { targetX.toPx() }
                val baseYPx = with(density) { (containerMaxHeight - cardHeight - 8.dp).toPx() }
                val arcPx = with(density) { arcDropDp.dp.toPx() }
                val activeDrag = if (isDragging) animatedReturnOffset else Offset.Zero
                val liftDp = if (isHovered) (-12).dp else 0.dp

                PlayingCardView(
                    card = card,
                    width = cardWidth,
                    height = cardHeight,
                    playable = isPlayingTurn && isPlayable,
                    dimmed = isDimmed,
                    highlighted = isPopped,
                    liftOffset = liftDp,
                    modifier = Modifier
                        .zIndex(if (isDragging) 100f else if (isHovered) 25f else index.toFloat())
                        .offset {
                            IntOffset(
                                x = (xPx + activeDrag.x).roundToInt(),
                                y = (baseYPx + arcPx - (if (count <= 6) 0f else with(density) { 4.dp.toPx() }) + dealDropPx + activeDrag.y).roundToInt(),
                            )
                        }
                        .graphicsLayer {
                            rotationZ = fanRotation
                            alpha = dealAlpha
                            val s = if (isDragging) 1.06f else 1f
                            scaleX = s
                            scaleY = s
                        }
                        .pointerInput(card, isPlayingTurn, isPlayable) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    when (event.type) {
                                        PointerEventType.Enter -> if (isPlayingTurn && isPlayable) hoveredCard = card
                                        PointerEventType.Exit -> if (hoveredCard == card) hoveredCard = null
                                        else -> Unit
                                    }
                                }
                            }
                        }
                        .pointerInput(card, isPlayingTurn, isPlayable) {
                            if (!isPlayingTurn || !isPlayable) return@pointerInput
                            detectDragGestures(
                                onDragStart = {
                                    draggingCard = card
                                    rawDragOffset = Offset.Zero
                                    onDragStateChange(true, false)
                                },
                                onDragCancel = {
                                    draggingCard = null
                                    rawDragOffset = Offset.Zero
                                    onDragStateChange(false, false)
                                },
                                onDragEnd = {
                                    val shouldPlay = rawDragOffset.y <= dropThresholdPx
                                    draggingCard = null
                                    rawDragOffset = Offset.Zero
                                    onDragStateChange(false, false)
                                    if (shouldPlay) {
                                        onCardPlayed(card)
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val updated = rawDragOffset + dragAmount
                                    rawDragOffset = Offset(
                                        x = updated.x,
                                        y = updated.y.coerceAtMost(24f),
                                    )
                                    onDragStateChange(true, rawDragOffset.y <= dropThresholdPx)
                                },
                            )
                        },
                    onClick = if (isPlayingTurn && isPlayable) {
                        {
                            // Direct single tap throws the valid card straight to the center play area
                            draggingCard = null
                            rawDragOffset = Offset.Zero
                            onDragStateChange(false, false)
                            onCardPlayed(card)
                        }
                    } else null,
                )
            }
        }
    }
}

/**
 * Clean Material 3 elevated modal card for bidding with evenly spaced Nil & 1–13 buttons
 * and a clear full-width "Place Bid" action button.
 */
@Composable
fun SpadesBiddingModal(
    recommendedBid: Int,
    onBidConfirmed: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSpadesColors.current
    var selectedBid by remember(recommendedBid) { mutableIntStateOf(recommendedBid.coerceIn(0, 13)) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 396.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        shadowElevation = 12.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Select Your Bid",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.goldContainer,
                    border = BorderStroke(1.dp, colors.goldAccent.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = "Suggested: ${if (recommendedBid == 0) "Nil" else recommendedBid}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.onGoldContainer,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            // Evenly spaced 2-row grid: Row 1 = Nil, 1–6; Row 2 = 7–13
            val rows = listOf(
                listOf(0, 1, 2, 3, 4, 5, 6),
                listOf(7, 8, 9, 10, 11, 12, 13),
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.forEach { rowBids ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        rowBids.forEach { bid ->
                            val isSelected = selectedBid == bid
                            val isNil = bid == 0
                            val bg = when {
                                isSelected -> MaterialTheme.colorScheme.primary
                                isNil -> MaterialTheme.colorScheme.tertiaryContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerHighest
                            }
                            val fg = when {
                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                isNil -> MaterialTheme.colorScheme.onTertiaryContainer
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            val border = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }

                            Surface(
                                onClick = { selectedBid = bid },
                                shape = RoundedCornerShape(12.dp),
                                color = bg,
                                border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, border),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .testTag("bid_$bid"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (isNil) "Nil" else "$bid",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontSize = if (isNil) 13.sp else 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = fg,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            SpadesPrimaryButton(
                onClick = { onBidConfirmed(selectedBid) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("confirm_bid_button"),
            ) {
                Text(
                    text = if (selectedBid == 0) "Place Bid • Nil" else "Place Bid • $selectedBid",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun SpadesRoundOrMatchOverlay(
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
            .background(Color.Black.copy(alpha = 0.62f))
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            shadowElevation = 16.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (isMatchOver) {
                    Surface(
                        shape = CircleShape,
                        color = colors.goldContainer,
                        border = BorderStroke(1.5.dp, colors.goldAccent),
                        modifier = Modifier.size(60.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = "Trophy",
                                tint = colors.goldAccent,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }
                    Text(
                        text = if (iWon) "Victory" else "Match Complete",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                } else {
                    Text(
                        text = "Round ${state.roundNumber} Complete",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                state.roundSummary?.teamDeltas?.forEach { delta ->
                    val isMine = delta.teamIndex == myTeam
                    val teamLabel = if (isMine) {
                        if (state.mode == GameMode.DUEL_1V1) "You" else "Us"
                    } else {
                        if (state.mode == GameMode.DUEL_1V1) "Opponent" else "Them"
                    }
                    val trickWord = if (delta.tricksWon == 1) "Trick" else "Tricks"
                    val outcomeLabel = if (delta.bidTotal > 0 && delta.tricksWon < delta.bidTotal) {
                        "Set"
                    } else {
                        val overCount = (delta.tricksWon - delta.bidTotal).coerceAtLeast(0)
                        "+$overCount over"
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isMine) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isMine) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = teamLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Text(
                                    text = "${delta.tricksWon} $trickWord • Bid ${delta.bidTotal} • $outcomeLabel",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                val sign = if (delta.roundPoints >= 0) "+" else ""
                                Text(
                                    text = "$sign${delta.roundPoints}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (delta.roundPoints >= 0) colors.emeraldAccent else MaterialTheme.colorScheme.error,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Text(
                                    text = "${delta.newTotalScore} pts",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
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
                        SpadesOutlinedButton(
                            onClick = onExit,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("match_exit_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.back_to_lobby),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (onPlayAgain != null) {
                            SpadesPrimaryButton(
                                onClick = onPlayAgain,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("match_play_again_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.play_again),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                } else {
                    SpadesPrimaryButton(
                        onClick = onNextRound,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("next_round_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.next_round),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SpadesRulesDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Spades Rules",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RuleLine("Spades (♠) are always trump and beat other suits.")
                RuleLine("Follow the led suit when possible. Spades cannot be led until broken.")
                RuleLine("Bid how many tricks you'll win: 10 pts per bid trick, +1 per overtrick.")
                RuleLine("No overtrick penalty. Missing your bid scores −10 per bid trick. Nil (0) scores +100 or −100.")
            }
        },
        confirmButton = {
            SpadesPrimaryButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "Done",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        },
    )
}

@Composable
private fun RuleLine(text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = "•",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun SpadesLeaveMatchDialog(
    onCancel: () -> Unit,
    onConfirmLeave: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Leave current match?",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = "Your progress in this game will be lost.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SpadesOutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("leave_dialog_cancel_button"),
                    ) {
                        Text(
                            text = "Cancel",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    SpadesPrimaryButton(
                        onClick = onConfirmLeave,
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("leave_dialog_confirm_button"),
                    ) {
                        Text(
                            text = "Leave",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        },
        confirmButton = {},
    )
}
