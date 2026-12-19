package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.spades.Card
import com.example.spades.GameMode
import com.example.spades.RoundPhase
import com.example.spades.RoundSummary
import com.example.spades.SpadesEngine
import com.example.spades.TrickPlay
import com.example.ui.theme.LocalSpadesColors
import kotlinx.coroutines.delay

data class TableViewModelState(
    val title: String,
    val subtitle: String,
    val mode: GameMode,
    val targetScore: Int,
    val phase: RoundPhase,
    val roundNumber: Int,
    val mySeatIndex: Int,
    val seatUids: List<String>,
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

/**
 * Strictly enforces naming rules:
 * - "Bot 1", "Bot 2", "Bot 3" for AI seats.
 * - First name only for human players.
 */
private fun strictSeatName(
    rawName: String,
    seatIndex: Int,
    isBot: Boolean,
    botNumbers: Map<Int, Int>,
): String {
    if (isBot) {
        val botIdx = botNumbers[seatIndex] ?: 1
        return "Bot $botIdx"
    }
    val trimmed = rawName.trim()
    val first = trimmed.split(Regex("\\s+")).firstOrNull()?.takeIf { it.isNotEmpty() }
    return first ?: "Player"
}

private fun buildBotNumberMap(seatIsBot: List<Boolean>): Map<Int, Int> {
    var counter = 1
    val map = mutableMapOf<Int, Int>()
    seatIsBot.forEachIndexed { idx, isBot ->
        if (isBot) {
            map[idx] = counter
            counter++
        }
    }
    return map
}

private fun formatBidTricksPill(bid: Int, tricks: Int, verbose: Boolean): String {
    val bidText = when {
        bid < 0 -> "—"
        bid == 0 -> "Nil"
        else -> bid.toString()
    }
    return if (verbose) "Bid $bidText • $tricks" else "$bidText / $tricks"
}

@Composable
fun SpadesTableView(
    state: TableViewModelState,
    onBidSelected: (Int) -> Unit,
    onCardPlayed: (Card) -> Unit,
    onNextRound: () -> Unit,
    onPlayAgain: (() -> Unit)?,
    onExit: () -> Unit,
) {
    val colors = LocalSpadesColors.current
    var showRulesDialog by remember { mutableStateOf(false) }

    val botNumbers = remember(state.seatIsBot) { buildBotNumberMap(state.seatIsBot) }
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

    val myTeam = state.mySeatIndex % 2
    val oppTeam = 1 - myTeam

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        EmeraldFeltTableSurface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Sleek top HUD bar: Back • Team Scores • Round/Trump • Rules
                TableHudBar(
                    roundNumber = state.roundNumber,
                    targetScore = state.targetScore,
                    myTeamScore = state.teamScores.getOrElse(myTeam) { 0 },
                    myTeamBags = state.teamBags.getOrElse(myTeam) { 0 },
                    oppTeamScore = state.teamScores.getOrElse(oppTeam) { 0 },
                    oppTeamBags = state.teamBags.getOrElse(oppTeam) { 0 },
                    myTeamLabel = if (state.mode == GameMode.DUEL_1V1) "You" else "Us",
                    oppTeamLabel = if (state.mode == GameMode.DUEL_1V1) "Rival" else "Them",
                    spadesBroken = state.spadesBroken,
                    onExit = onExit,
                    onShowRules = { showRulesDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 700.dp),
                )

                // Main Playing Area: Avatars + Centered Animated Trick Arena + Bidding Modal
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 700.dp)
                        .padding(vertical = 4.dp),
                ) {
                    if (state.mode == GameMode.DUEL_1V1) {
                        val oppSeat = relativeSeat(1)
                        val oppBot = state.seatIsBot.getOrElse(oppSeat) { false }
                        val oppName = strictSeatName(state.seatNames.getOrElse(oppSeat) { "Bot 1" }, oppSeat, oppBot, botNumbers)
                        val oppAnimal = PlayerAnimal.forSeat(state.seatUids.getOrElse(oppSeat) { "BOT_1" }, oppSeat, oppBot)

                        SpadesPlayerSeat(
                            animal = oppAnimal,
                            name = oppName,
                            bid = state.seatBids.getOrElse(oppSeat) { -1 },
                            tricks = state.seatTricks.getOrElse(oppSeat) { 0 },
                            cardCount = state.seatCardCounts.getOrElse(oppSeat) { 0 },
                            isTurn = state.turnSeat == oppSeat && state.phase in listOf(RoundPhase.BIDDING, RoundPhase.PLAYING),
                            isPartner = false,
                            compact = false,
                            modifier = Modifier.align(Alignment.TopCenter),
                        )

                        SpadesTrickArena(
                            mode = GameMode.DUEL_1V1,
                            mySeat = state.mySeatIndex,
                            westSeat = -1,
                            northSeat = oppSeat,
                            eastSeat = -1,
                            trickPlays = state.currentTrick,
                            northSlotLabel = oppName,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    } else {
                        val westSeat = relativeSeat(1)
                        val northSeat = relativeSeat(2)
                        val eastSeat = relativeSeat(3)

                        val northBot = state.seatIsBot.getOrElse(northSeat) { false }
                        val westBot = state.seatIsBot.getOrElse(westSeat) { false }
                        val eastBot = state.seatIsBot.getOrElse(eastSeat) { false }

                        SpadesPlayerSeat(
                            animal = PlayerAnimal.forSeat(state.seatUids.getOrElse(northSeat) { "BOT_2" }, northSeat, northBot),
                            name = strictSeatName(state.seatNames.getOrElse(northSeat) { "Bot 2" }, northSeat, northBot, botNumbers),
                            bid = state.seatBids.getOrElse(northSeat) { -1 },
                            tricks = state.seatTricks.getOrElse(northSeat) { 0 },
                            cardCount = state.seatCardCounts.getOrElse(northSeat) { 0 },
                            isTurn = state.turnSeat == northSeat && state.phase in listOf(RoundPhase.BIDDING, RoundPhase.PLAYING),
                            isPartner = true,
                            compact = false,
                            modifier = Modifier.align(Alignment.TopCenter),
                        )

                        SpadesPlayerSeat(
                            animal = PlayerAnimal.forSeat(state.seatUids.getOrElse(westSeat) { "BOT_1" }, westSeat, westBot),
                            name = strictSeatName(state.seatNames.getOrElse(westSeat) { "Bot 1" }, westSeat, westBot, botNumbers),
                            bid = state.seatBids.getOrElse(westSeat) { -1 },
                            tricks = state.seatTricks.getOrElse(westSeat) { 0 },
                            cardCount = state.seatCardCounts.getOrElse(westSeat) { 0 },
                            isTurn = state.turnSeat == westSeat && state.phase in listOf(RoundPhase.BIDDING, RoundPhase.PLAYING),
                            isPartner = false,
                            compact = true,
                            modifier = Modifier.align(Alignment.CenterStart),
                        )

                        SpadesPlayerSeat(
                            animal = PlayerAnimal.forSeat(state.seatUids.getOrElse(eastSeat) { "BOT_3" }, eastSeat, eastBot),
                            name = strictSeatName(state.seatNames.getOrElse(eastSeat) { "Bot 3" }, eastSeat, eastBot, botNumbers),
                            bid = state.seatBids.getOrElse(eastSeat) { -1 },
                            tricks = state.seatTricks.getOrElse(eastSeat) { 0 },
                            cardCount = state.seatCardCounts.getOrElse(eastSeat) { 0 },
                            isTurn = state.turnSeat == eastSeat && state.phase in listOf(RoundPhase.BIDDING, RoundPhase.PLAYING),
                            isPartner = false,
                            compact = true,
                            modifier = Modifier.align(Alignment.CenterEnd),
                        )

                        SpadesTrickArena(
                            mode = GameMode.PARTNERSHIP_2V2,
                            mySeat = state.mySeatIndex,
                            westSeat = westSeat,
                            northSeat = northSeat,
                            eastSeat = eastSeat,
                            trickPlays = state.currentTrick,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }

                    // Minimal status pill at bottom of felt when not bidding
                    if (!(state.phase == RoundPhase.BIDDING && isMyTurn)) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.86f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 2.dp),
                        ) {
                            Text(
                                text = state.statusBanner,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                    }

                    // Streamlined Material Bidding Modal floating over table center (hand stays visible!)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = state.phase == RoundPhase.BIDDING && isMyTurn,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(130)),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .zIndex(40f)
                            .padding(horizontal = 6.dp),
                    ) {
                        SpadesBiddingModal(
                            recommendedBid = state.recommendedBid,
                            onBidConfirmed = onBidSelected,
                        )
                    }
                }

                // South Seat (Avatar directly above nameplate + Bid/Tricks pill) + 100% visible fanned hand
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val myName = strictSeatName(
                        rawName = state.seatNames.getOrElse(state.mySeatIndex) { "You" },
                        seatIndex = state.mySeatIndex,
                        isBot = false,
                        botNumbers = botNumbers,
                    )
                    val myAnimal = PlayerAnimal.forSeat(
                        seatUid = state.seatUids.getOrElse(state.mySeatIndex) { "HUMAN_YOU" },
                        seatIndex = state.mySeatIndex,
                        isBot = false,
                    )
                    SpadesPlayerSeat(
                        animal = myAnimal,
                        name = myName,
                        bid = state.seatBids.getOrElse(state.mySeatIndex) { -1 },
                        tricks = state.seatTricks.getOrElse(state.mySeatIndex) { 0 },
                        cardCount = 0,
                        isTurn = isMyTurn && state.phase in listOf(RoundPhase.BIDDING, RoundPhase.PLAYING),
                        isPartner = true,
                        compact = false,
                        avatarSize = 44.dp,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )

                    FannedSpadesHand(
                        hand = state.myHand,
                        roundNumber = state.roundNumber,
                        isPlayingTurn = state.phase == RoundPhase.PLAYING && isMyTurn,
                        legalHand = legalHand,
                        onCardPlayed = onCardPlayed,
                    )
                }
            }
        }

        if (state.phase == RoundPhase.ROUND_OVER || state.phase == RoundPhase.MATCH_OVER) {
            SpadesRoundOrMatchOverlay(
                state = state,
                onNextRound = onNextRound,
                onPlayAgain = onPlayAgain,
                onExit = onExit,
            )
        }
    }

    if (showRulesDialog) {
        SpadesRulesDialog(onDismiss = { showRulesDialog = false })
    }
}

@Composable
private fun EmeraldFeltTableSurface(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalSpadesColors.current
    Box(
        modifier = modifier
            .padding(6.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.tableBezelOuter)
            .border(1.dp, colors.tableBezelInner, RoundedCornerShape(24.dp))
            .padding(5.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(20.dp))
                .border(1.dp, colors.goldAccent.copy(alpha = 0.22f), RoundedCornerShape(20.dp))
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(colors.feltHighlight, colors.feltMid, colors.feltDeep),
                            center = Offset(size.width * 0.5f, size.height * 0.42f),
                            radius = size.maxDimension * 0.72f,
                        )
                    )
                    // Subtle hairline ellipse marking the center trick zone
                    drawCircle(
                        color = colors.goldAccent.copy(alpha = 0.14f),
                        radius = size.minDimension * 0.31f,
                        center = Offset(size.width / 2f, size.height * 0.43f),
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.05f),
                        radius = size.minDimension * 0.35f,
                        center = Offset(size.width / 2f, size.height * 0.43f),
                        style = Stroke(width = 0.8.dp.toPx()),
                    )
                },
            content = content,
        )
    }
}

@Composable
private fun TableHudBar(
    roundNumber: Int,
    targetScore: Int,
    myTeamScore: Int,
    myTeamBags: Int,
    oppTeamScore: Int,
    oppTeamBags: Int,
    myTeamLabel: String,
    oppTeamLabel: String,
    spadesBroken: Boolean,
    onExit: () -> Unit,
    onShowRules: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSpadesColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.size(48.dp),
        ) {
            IconButton(
                onClick = onExit,
                modifier = Modifier.testTag("table_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back_to_lobby),
                    tint = colors.textPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ScorePill(
                label = myTeamLabel,
                score = myTeamScore,
                bags = myTeamBags,
                highlight = true,
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
                border = BorderStroke(
                    1.dp,
                    if (spadesBroken) colors.goldAccent.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
                Text(
                    text = if (spadesBroken) "R$roundNumber • ♠" else "R$roundNumber / $targetScore",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (spadesBroken) colors.goldAccent else colors.textSecondary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                )
            }
            ScorePill(
                label = oppTeamLabel,
                score = oppTeamScore,
                bags = oppTeamBags,
                highlight = false,
            )
        }

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.size(48.dp),
        ) {
            IconButton(
                onClick = onShowRules,
                modifier = Modifier.testTag("rules_info_button"),
            ) {
                Icon(
                    imageVector = Icons.Default.HelpOutline,
                    contentDescription = "Spades rules",
                    tint = colors.textPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun ScorePill(
    label: String,
    score: Int,
    bags: Int,
    highlight: Boolean,
) {
    val colors = LocalSpadesColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (highlight) {
            colors.emeraldContainer.copy(alpha = 0.92f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f)
        },
        border = BorderStroke(
            1.dp,
            if (highlight) colors.emeraldAccent.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "$label $score",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (highlight) colors.onEmeraldContainer else colors.textPrimary,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = "$bags bags",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                color = colors.textSecondary,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * Circular minimalist animal avatar directly above nameplate,
 * with a clean single-line Material pill displaying Bid & Tricks Won.
 */
@Composable
private fun SpadesPlayerSeat(
    animal: PlayerAnimal,
    name: String,
    bid: Int,
    tricks: Int,
    cardCount: Int,
    isTurn: Boolean,
    isPartner: Boolean,
    compact: Boolean,
    avatarSize: Dp = if (compact) 44.dp else 50.dp,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSpadesColors.current
    val pillText = formatBidTricksPill(bid, tricks, verbose = !compact)
    val a11yDesc = "$name, Bid ${if (bid < 0) "pending" else if (bid == 0) "Nil" else bid}, Tricks won $tricks"

    Column(
        modifier = modifier.semantics { contentDescription = a11yDesc },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        // Minimalist circular animal avatar directly above nameplate
        PlayerAvatar(
            animal = animal,
            size = avatarSize,
            isTurn = isTurn,
            ringAccent = if (isPartner) colors.emeraldAccent else colors.goldAccent,
        )

        // Sleek Material nameplate
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (isTurn) {
                MaterialTheme.colorScheme.surfaceContainerHighest
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f)
            },
            border = BorderStroke(
                width = if (isTurn) 1.5.dp else 1.dp,
                color = if (isTurn) {
                    if (isPartner) colors.emeraldAccent else colors.goldAccent
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
            ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = if (compact) 11.5.sp else 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = colors.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isPartner) {
                        colors.emeraldContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                ) {
                    Text(
                        text = pillText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = if (compact) 9.5.sp else 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = if (isPartner) colors.onEmeraldContainer else colors.textSecondary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }
        }

        // Subtle card-count indicator for opponents/partner
        if (cardCount > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                repeat(cardCount.coerceAtMost(4)) {
                    CardBackView(width = 11.dp, height = 16.dp)
                }
            }
        }
    }
}

/**
 * Centered trick arena with crisp balanced spacing, slide-to-center play animations,
 * golden winning card highlight, and smooth slide toward trick winner before clearing.
 */
@Composable
private fun SpadesTrickArena(
    mode: GameMode,
    mySeat: Int,
    westSeat: Int,
    northSeat: Int,
    eastSeat: Int,
    trickPlays: List<TrickPlay>,
    northSlotLabel: String = "N",
    modifier: Modifier = Modifier,
) {
    val isTrickFull = trickPlays.size == mode.seatCount
    val winnerSeat = remember(trickPlays, isTrickFull) {
        if (isTrickFull) SpadesEngine.determineTrickWinner(trickPlays).seatIndex else -1
    }

    val slideProgress = remember { Animatable(0f) }
    LaunchedEffect(isTrickFull, winnerSeat) {
        if (isTrickFull && winnerSeat >= 0) {
            slideProgress.snapTo(0f)
            delay(500L)
            slideProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            )
        } else {
            slideProgress.snapTo(0f)
        }
    }

    val targetOffsetX = when (winnerSeat) {
        westSeat -> -140f
        eastSeat -> 140f
        else -> 0f
    }
    val targetOffsetY = when (winnerSeat) {
        northSeat -> -130f
        mySeat -> 130f
        else -> 0f
    }

    val slideModifier = Modifier.graphicsLayer {
        translationX = targetOffsetX * slideProgress.value * density
        translationY = targetOffsetY * slideProgress.value * density
        alpha = 1f - (slideProgress.value * 0.72f)
        scaleX = 1f - (slideProgress.value * 0.25f)
        scaleY = 1f - (slideProgress.value * 0.25f)
    }

    val myPlay = trickPlays.firstOrNull { it.seatIndex == mySeat }
    val westPlay = trickPlays.firstOrNull { it.seatIndex == westSeat }
    val northPlay = trickPlays.firstOrNull { it.seatIndex == northSeat }
    val eastPlay = trickPlays.firstOrNull { it.seatIndex == eastSeat }

    val cardW = if (mode == GameMode.DUEL_1V1) 60.dp else 54.dp
    val cardH = if (mode == GameMode.DUEL_1V1) 84.dp else 76.dp

    if (mode == GameMode.DUEL_1V1) {
        Column(
            modifier = modifier.then(slideModifier),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            TrickSlotView(
                play = northPlay,
                slotLabel = northSlotLabel,
                isWinner = isTrickFull && northPlay?.seatIndex == winnerSeat,
                enterFromY = -28f,
                width = cardW,
                height = cardH,
            )
            TrickSlotView(
                play = myPlay,
                slotLabel = "You",
                isWinner = isTrickFull && myPlay?.seatIndex == winnerSeat,
                enterFromY = 28f,
                width = cardW,
                height = cardH,
            )
        }
    } else {
        Column(
            modifier = modifier.then(slideModifier),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TrickSlotView(
                play = northPlay,
                slotLabel = "N",
                isWinner = isTrickFull && northPlay?.seatIndex == winnerSeat,
                enterFromY = -26f,
                width = cardW,
                height = cardH,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrickSlotView(
                    play = westPlay,
                    slotLabel = "W",
                    isWinner = isTrickFull && westPlay?.seatIndex == winnerSeat,
                    enterFromX = -26f,
                    width = cardW,
                    height = cardH,
                )
                TrickSlotView(
                    play = eastPlay,
                    slotLabel = "E",
                    isWinner = isTrickFull && eastPlay?.seatIndex == winnerSeat,
                    enterFromX = 26f,
                    width = cardW,
                    height = cardH,
                )
            }
            TrickSlotView(
                play = myPlay,
                slotLabel = "S",
                isWinner = isTrickFull && myPlay?.seatIndex == winnerSeat,
                enterFromY = 26f,
                width = cardW,
                height = cardH,
            )
        }
    }
}

@Composable
private fun TrickSlotView(
    play: TrickPlay?,
    slotLabel: String,
    isWinner: Boolean,
    width: Dp,
    height: Dp,
    enterFromX: Float = 0f,
    enterFromY: Float = 0f,
) {
    if (play != null) {
        val anim = remember(play.card.code) { Animatable(0f) }
        LaunchedEffect(play.card.code) {
            anim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            )
        }
        PlayingCardView(
            card = play.card,
            width = width,
            height = height,
            winningGlow = isWinner,
            modifier = Modifier.graphicsLayer {
                translationX = enterFromX * (1f - anim.value) * density
                translationY = enterFromY * (1f - anim.value) * density
                scaleX = 0.88f + 0.12f * anim.value
                scaleY = 0.88f + 0.12f * anim.value
                alpha = 0.25f + 0.75f * anim.value
            },
        )
    } else {
        Box(
            modifier = Modifier
                .size(width = width, height = height)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.12f))
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = slotLabel,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.45f),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}
