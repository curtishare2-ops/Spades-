package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.spades.Card
import com.example.spades.GameMode
import com.example.spades.RoundPhase
import com.example.spades.RoundSummary
import com.example.spades.SpadesEngine
import com.example.spades.TrickPlay
import com.example.ui.theme.LocalSpadesColors

data class TableViewModelState(
    val title: String,
    val subtitle: String,
    val mode: GameMode,
    val targetScore: Int,
    val phase: RoundPhase,
    val roundNumber: Int,
    val mySeatIndex: Int,
    val seatNames: List<String>,
    val seatIsBot: List<Boolean>,
    val seatBids: List<Int>,
    val seatTricks: List<Int>,
    val seatCardCounts: List<Int>,
    val myHand: List<Card>,
    val teamScores: List<Int>,
    val teamBags: List<Int>,
    val currentTrick: List<TrickPlay>,
    val lastTrick: List<TrickPlay>,
    val turnSeat: Int,
    val spadesBroken: Boolean,
    val winnerTeam: Int,
    val statusBanner: String,
    val roundSummary: RoundSummary?,
    val recommendedBid: Int,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpadesTableView(
    state: TableViewModelState,
    onBidSelected: (Int) -> Unit,
    onCardPlayed: (Card) -> Unit,
    onNextRound: () -> Unit,
    onPlayAgain: (() -> Unit)?,
    onExit: () -> Unit,
) {
    val spadesColors = LocalSpadesColors.current
    var showRulesDialog by remember { mutableStateOf(false) }

    val relativeSeat: (Int) -> Int = { offset ->
        (state.mySeatIndex + offset) % state.mode.seatCount
    }

    val isMyTurn = state.turnSeat == state.mySeatIndex
    val leadSuit = state.currentTrick.firstOrNull()?.card?.suit
    val legalHand = remember(state.myHand, leadSuit, state.spadesBroken, state.phase, isMyTurn) {
        if (state.phase == RoundPhase.PLAYING && isMyTurn) {
            SpadesEngine.legalCards(state.myHand, leadSuit, state.spadesBroken).toSet()
        } else {
            emptySet()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = state.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Round ${state.roundNumber} • Target ${state.targetScore} • ${state.subtitle}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onExit,
                        modifier = Modifier.testTag("table_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_to_lobby),
                        )
                    }
                },
                actions = {
                    if (state.spadesBroken) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.padding(end = 4.dp),
                        ) {
                            Text(
                                text = "♠ Broken",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    IconButton(
                        onClick = { showRulesDialog = true },
                        modifier = Modifier.testTag("rules_info_button"),
                    ) {
                        Icon(Icons.Default.Info, contentDescription = "Spades rules")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(spadesColors.feltLight, spadesColors.feltDeep),
                            center = Offset(size.width / 2f, size.height * 0.42f),
                            radius = size.maxDimension * 0.72f,
                        )
                    )
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Scoreboard Header Strip
                ScoreboardBar(
                    state = state,
                    modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
                )

                // Opponent / Partner Table Area + Center Trick Arena
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(vertical = 4.dp),
                ) {
                    if (state.mode == GameMode.DUEL_1V1) {
                        val oppSeat = relativeSeat(1)
                        SeatBadge(
                            name = state.seatNames.getOrElse(oppSeat) { "Opponent" },
                            isBot = state.seatIsBot.getOrElse(oppSeat) { false },
                            bid = state.seatBids.getOrElse(oppSeat) { -1 },
                            tricks = state.seatTricks.getOrElse(oppSeat) { 0 },
                            cardCount = state.seatCardCounts.getOrElse(oppSeat) { 0 },
                            isTurn = state.turnSeat == oppSeat && state.phase in listOf(RoundPhase.BIDDING, RoundPhase.PLAYING),
                            isPartner = false,
                            modifier = Modifier.align(Alignment.TopCenter),
                        )

                        // Center Trick Arena (1v1)
                        TrickArena1v1(
                            mySeat = state.mySeatIndex,
                            oppSeat = oppSeat,
                            trickPlays = state.currentTrick,
                            statusBanner = state.statusBanner,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    } else {
                        val westSeat = relativeSeat(1)
                        val northSeat = relativeSeat(2)
                        val eastSeat = relativeSeat(3)

                        SeatBadge(
                            name = state.seatNames.getOrElse(northSeat) { "Partner" },
                            isBot = state.seatIsBot.getOrElse(northSeat) { false },
                            bid = state.seatBids.getOrElse(northSeat) { -1 },
                            tricks = state.seatTricks.getOrElse(northSeat) { 0 },
                            cardCount = state.seatCardCounts.getOrElse(northSeat) { 0 },
                            isTurn = state.turnSeat == northSeat && state.phase in listOf(RoundPhase.BIDDING, RoundPhase.PLAYING),
                            isPartner = true,
                            modifier = Modifier.align(Alignment.TopCenter),
                        )

                        SeatBadge(
                            name = state.seatNames.getOrElse(westSeat) { "West" },
                            isBot = state.seatIsBot.getOrElse(westSeat) { false },
                            bid = state.seatBids.getOrElse(westSeat) { -1 },
                            tricks = state.seatTricks.getOrElse(westSeat) { 0 },
                            cardCount = state.seatCardCounts.getOrElse(westSeat) { 0 },
                            isTurn = state.turnSeat == westSeat && state.phase in listOf(RoundPhase.BIDDING, RoundPhase.PLAYING),
                            isPartner = false,
                            modifier = Modifier.align(Alignment.CenterStart),
                        )

                        SeatBadge(
                            name = state.seatNames.getOrElse(eastSeat) { "East" },
                            isBot = state.seatIsBot.getOrElse(eastSeat) { false },
                            bid = state.seatBids.getOrElse(eastSeat) { -1 },
                            tricks = state.seatTricks.getOrElse(eastSeat) { 0 },
                            cardCount = state.seatCardCounts.getOrElse(eastSeat) { 0 },
                            isTurn = state.turnSeat == eastSeat && state.phase in listOf(RoundPhase.BIDDING, RoundPhase.PLAYING),
                            isPartner = false,
                            modifier = Modifier.align(Alignment.CenterEnd),
                        )

                        TrickArena2v2(
                            mySeat = state.mySeatIndex,
                            westSeat = westSeat,
                            northSeat = northSeat,
                            eastSeat = eastSeat,
                            trickPlays = state.currentTrick,
                            statusBanner = state.statusBanner,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                }

                // My Seat Status + Interactive Bid/Hand Area
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // My seat pill + status banner
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val myBid = state.seatBids.getOrElse(state.mySeatIndex) { -1 }
                        val myTricks = state.seatTricks.getOrElse(state.mySeatIndex) { 0 }
                        Surface(
                            color = if (isMyTurn) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = if (isMyTurn) 1.5.dp else 1.dp,
                                color = if (isMyTurn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = state.seatNames.getOrElse(state.mySeatIndex) { "You" },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isMyTurn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Bid ${if (myBid < 0) "—" else if (myBid == 0) "Nil" else myBid} • Won $myTricks",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text(
                                text = state.statusBanner,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }

                    // Bidding panel when it's our turn to bid
                    AnimatedVisibility(
                        visible = state.phase == RoundPhase.BIDDING && isMyTurn,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        BiddingPanel(
                            recommendedBid = state.recommendedBid,
                            onBidSelected = onBidSelected,
                            modifier = Modifier.padding(vertical = 6.dp),
                        )
                    }

                    // Player's Hand
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy((-14).dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        state.myHand.forEach { card ->
                            val isPlayable = state.phase == RoundPhase.PLAYING && isMyTurn && card in legalHand
                            PlayingCardView(
                                card = card,
                                playable = if (state.phase == RoundPhase.PLAYING && isMyTurn) isPlayable else true,
                                highlighted = isPlayable,
                                onClick = if (isPlayable) {
                                    { onCardPlayed(card) }
                                } else null,
                            )
                        }
                    }
                }
            }

            // Round Over / Match Over Modal Overlay
            if (state.phase == RoundPhase.ROUND_OVER || state.phase == RoundPhase.MATCH_OVER) {
                RoundOrMatchResultOverlay(
                    state = state,
                    onNextRound = onNextRound,
                    onPlayAgain = onPlayAgain,
                    onExit = onExit,
                )
            }
        }
    }

    if (showRulesDialog) {
        SpadesRulesDialog(onDismiss = { showRulesDialog = false })
    }
}

@Composable
private fun ScoreboardBar(
    state: TableViewModelState,
    modifier: Modifier = Modifier,
) {
    val myTeam = state.mySeatIndex % 2
    val oppTeam = 1 - myTeam

    val myTeamLabel = if (state.mode == GameMode.DUEL_1V1) "You" else "Your Team"
    val oppTeamLabel = if (state.mode == GameMode.DUEL_1V1) "Rival" else "Opponents"

    val myTeamSeats = SpadesEngine.seatsForTeam(myTeam, state.mode)
    val oppTeamSeats = SpadesEngine.seatsForTeam(oppTeam, state.mode)

    val myBidTotal = myTeamSeats.sumOf { state.seatBids.getOrElse(it) { -1 }.coerceAtLeast(0) }
    val myTricksTotal = myTeamSeats.sumOf { state.seatTricks.getOrElse(it) { 0 } }
    val oppBidTotal = oppTeamSeats.sumOf { state.seatBids.getOrElse(it) { -1 }.coerceAtLeast(0) }
    val oppTricksTotal = oppTeamSeats.sumOf { state.seatTricks.getOrElse(it) { 0 } }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TeamScoreChip(
                label = myTeamLabel,
                score = state.teamScores.getOrElse(myTeam) { 0 },
                bags = state.teamBags.getOrElse(myTeam) { 0 },
                tricks = myTricksTotal,
                bid = myBidTotal,
                accent = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "VS",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TeamScoreChip(
                label = oppTeamLabel,
                score = state.teamScores.getOrElse(oppTeam) { 0 },
                bags = state.teamBags.getOrElse(oppTeam) { 0 },
                tricks = oppTricksTotal,
                bid = oppBidTotal,
                accent = MaterialTheme.colorScheme.secondary,
                alignEnd = true,
            )
        }
    }
}

@Composable
private fun TeamScoreChip(
    label: String,
    score: Int,
    bags: Int,
    tricks: Int,
    bid: Int,
    accent: Color,
    alignEnd: Boolean = false,
) {
    Column(horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = accent,
        )
        Text(
            text = "$score pts  •  $bags bags",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Tricks $tricks / Bid $bid",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SeatBadge(
    name: String,
    isBot: Boolean,
    bid: Int,
    tricks: Int,
    cardCount: Int,
    isTurn: Boolean,
    isPartner: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.padding(4.dp),
        shape = RoundedCornerShape(14.dp),
        color = if (isTurn) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        border = BorderStroke(
            width = if (isTurn) 1.5.dp else 1.dp,
            color = when {
                isTurn -> MaterialTheme.colorScheme.primary
                isPartner -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                else -> MaterialTheme.colorScheme.outline
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (isBot) {
                    Icon(
                        imageVector = Icons.Default.SmartToy,
                        contentDescription = "Bot",
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                }
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isTurn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "Bid ${if (bid < 0) "…" else if (bid == 0) "Nil" else bid} • Won $tricks",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (cardCount > 0) {
                Spacer(modifier = Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(cardCount.coerceAtMost(4)) {
                        CardBackView(width = 12.dp, height = 17.dp)
                    }
                    if (cardCount > 4) {
                        Text(
                            text = "+${cardCount - 4}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrickArena1v1(
    mySeat: Int,
    oppSeat: Int,
    trickPlays: List<TrickPlay>,
    statusBanner: String,
    modifier: Modifier = Modifier,
) {
    val myPlay = trickPlays.firstOrNull { it.seatIndex == mySeat }
    val oppPlay = trickPlays.firstOrNull { it.seatIndex == oppSeat }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (oppPlay != null) {
            PlayingCardView(card = oppPlay.card, width = 62.dp, height = 90.dp)
        } else {
            EmptyTrickSlot(label = "Rival")
        }

        if (myPlay != null) {
            PlayingCardView(card = myPlay.card, width = 62.dp, height = 90.dp)
        } else {
            EmptyTrickSlot(label = "You")
        }
    }
}

@Composable
private fun TrickArena2v2(
    mySeat: Int,
    westSeat: Int,
    northSeat: Int,
    eastSeat: Int,
    trickPlays: List<TrickPlay>,
    statusBanner: String,
    modifier: Modifier = Modifier,
) {
    val myPlay = trickPlays.firstOrNull { it.seatIndex == mySeat }
    val westPlay = trickPlays.firstOrNull { it.seatIndex == westSeat }
    val northPlay = trickPlays.firstOrNull { it.seatIndex == northSeat }
    val eastPlay = trickPlays.firstOrNull { it.seatIndex == eastSeat }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (northPlay != null) {
            PlayingCardView(card = northPlay.card, width = 54.dp, height = 78.dp)
        } else {
            EmptyTrickSlot(label = "N", small = true)
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (westPlay != null) {
                PlayingCardView(card = westPlay.card, width = 54.dp, height = 78.dp)
            } else {
                EmptyTrickSlot(label = "W", small = true)
            }
            if (eastPlay != null) {
                PlayingCardView(card = eastPlay.card, width = 54.dp, height = 78.dp)
            } else {
                EmptyTrickSlot(label = "E", small = true)
            }
        }

        if (myPlay != null) {
            PlayingCardView(card = myPlay.card, width = 54.dp, height = 78.dp)
        } else {
            EmptyTrickSlot(label = "You", small = true)
        }
    }
}

@Composable
private fun EmptyTrickSlot(label: String, small: Boolean = false) {
    Surface(
        modifier = Modifier.size(
            width = if (small) 54.dp else 62.dp,
            height = if (small) 78.dp else 90.dp,
        ),
        shape = RoundedCornerShape(10.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
    }
}

@Composable
private fun BiddingPanel(
    recommendedBid: Int,
    onBidSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.place_your_bid),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Suggested: ${if (recommendedBid == 0) "Nil" else recommendedBid}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = { onBidSelected(0) },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("bid_0"),
                ) {
                    Text(stringResource(R.string.bid_nil))
                }
                for (bid in 1..13) {
                    val isRecommended = bid == recommendedBid
                    if (isRecommended) {
                        Button(
                            onClick = { onBidSelected(bid) },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("bid_$bid"),
                        ) {
                            Text("$bid")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onBidSelected(bid) },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("bid_$bid"),
                        ) {
                            Text("$bid")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundOrMatchResultOverlay(
    state: TableViewModelState,
    onNextRound: () -> Unit,
    onPlayAgain: (() -> Unit)?,
    onExit: () -> Unit,
) {
    val myTeam = state.mySeatIndex % 2
    val isMatchOver = state.phase == RoundPhase.MATCH_OVER
    val iWon = state.winnerTeam == myTeam

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(20.dp)) {
            Card(
                modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (isMatchOver) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(56.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.EmojiEvents,
                                    contentDescription = "Trophy",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                        Text(
                            text = if (iWon) "Victory!" else "Match Complete",
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (iWon) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    } else {
                        Text(
                            text = "Round ${state.roundNumber} Complete",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    state.roundSummary?.teamDeltas?.forEach { delta ->
                        val teamLabel = if (delta.teamIndex == myTeam) {
                            if (state.mode == GameMode.DUEL_1V1) "You" else "Your Team"
                        } else {
                            if (state.mode == GameMode.DUEL_1V1) "Rival" else "Opponents"
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(teamLabel, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Bid ${delta.bidTotal} • Won ${delta.tricksWon} • Bags ${delta.newBags}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    val sign = if (delta.roundPoints >= 0) "+" else ""
                                    Text(
                                        text = "$sign${delta.roundPoints}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (delta.roundPoints >= 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,
                                    )
                                    Text(
                                        text = "Total ${delta.newTotalScore}",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                        }
                    }

                    if (isMatchOver) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = onExit,
                                modifier = Modifier.weight(1f).testTag("match_exit_button"),
                            ) {
                                Text(stringResource(R.string.back_to_lobby))
                            }
                            if (onPlayAgain != null) {
                                Button(
                                    onClick = onPlayAgain,
                                    modifier = Modifier.weight(1f).testTag("match_play_again_button"),
                                ) {
                                    Text(stringResource(R.string.play_again))
                                }
                            }
                        }
                    } else {
                        Button(
                            onClick = onNextRound,
                            modifier = Modifier.fillMaxWidth().testTag("next_round_button"),
                        ) {
                            Text(stringResource(R.string.next_round))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpadesRulesDialog(onDismiss: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("How to Play Spades", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("• Spades (♠) are always trump and beat all other suits.", style = MaterialTheme.typography.bodyMedium)
                Text("• You must follow the led suit if you hold one. You cannot lead a Spade until Spades are broken (unless you only hold Spades).", style = MaterialTheme.typography.bodyMedium)
                Text("• Making your bid scores 10× bid plus 1 point per overtrick (bag). Every 10 bags triggers a -100 penalty.", style = MaterialTheme.typography.bodyMedium)
                Text("• Missing your bid costs -10× bid. Bidding Nil (0) awards +100 if you win 0 tricks, or -100 if you win any.", style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text("Got it")
            }
        },
    )
}
