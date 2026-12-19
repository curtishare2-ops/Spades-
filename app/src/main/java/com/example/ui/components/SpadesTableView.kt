package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
 * Strictly enforces naming convention:
 * - "Bot 1", "Bot 2", "Bot 3" for AI seats.
 * - Friend's / player's first name only for human seats.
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

private fun formatBidTricksBadge(bid: Int, tricks: Int): String {
    val bidText = when {
        bid < 0 -> "—"
        bid == 0 -> "Nil"
        else -> bid.toString()
    }
    return "$bidText / $tricks"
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
    val mustFollowSuit = leadSuit != null && state.myHand.any { it.suit == leadSuit }

    val myTeam = state.mySeatIndex % 2
    val oppTeam = 1 - myTeam

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.woodDark)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // Cozy sunlit cartoon green felt tabletop framed by golden-oak wood-grain border
        WoodFramedSunlitTable(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top Playful HUD Bar: Back • Team Scores • Round / Spades Broken • Rules
                PlayfulTableHud(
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
                    modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
                )

                // Main Table Area: Avatars + Centered Animated Trick Arena + Bidding Popup
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .padding(vertical = 2.dp),
                ) {
                    if (state.mode == GameMode.DUEL_1V1) {
                        val oppSeat = relativeSeat(1)
                        val oppBot = state.seatIsBot.getOrElse(oppSeat) { false }
                        val oppName = strictSeatName(state.seatNames.getOrElse(oppSeat) { "Bot 1" }, oppSeat, oppBot, botNumbers)
                        val oppAnimal = CartoonAnimal.forSeat(state.seatUids.getOrElse(oppSeat) { "BOT_1" }, oppSeat, oppBot)

                        CartoonPlayerSeat(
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

                        AnimatedTrickArena(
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

                        CartoonPlayerSeat(
                            animal = CartoonAnimal.forSeat(state.seatUids.getOrElse(northSeat) { "BOT_2" }, northSeat, northBot),
                            name = strictSeatName(state.seatNames.getOrElse(northSeat) { "Bot 2" }, northSeat, northBot, botNumbers),
                            bid = state.seatBids.getOrElse(northSeat) { -1 },
                            tricks = state.seatTricks.getOrElse(northSeat) { 0 },
                            cardCount = state.seatCardCounts.getOrElse(northSeat) { 0 },
                            isTurn = state.turnSeat == northSeat && state.phase in listOf(RoundPhase.BIDDING, RoundPhase.PLAYING),
                            isPartner = true,
                            compact = false,
                            modifier = Modifier.align(Alignment.TopCenter),
                        )

                        CartoonPlayerSeat(
                            animal = CartoonAnimal.forSeat(state.seatUids.getOrElse(westSeat) { "BOT_1" }, westSeat, westBot),
                            name = strictSeatName(state.seatNames.getOrElse(westSeat) { "Bot 1" }, westSeat, westBot, botNumbers),
                            bid = state.seatBids.getOrElse(westSeat) { -1 },
                            tricks = state.seatTricks.getOrElse(westSeat) { 0 },
                            cardCount = state.seatCardCounts.getOrElse(westSeat) { 0 },
                            isTurn = state.turnSeat == westSeat && state.phase in listOf(RoundPhase.BIDDING, RoundPhase.PLAYING),
                            isPartner = false,
                            compact = true,
                            modifier = Modifier.align(Alignment.CenterStart),
                        )

                        CartoonPlayerSeat(
                            animal = CartoonAnimal.forSeat(state.seatUids.getOrElse(eastSeat) { "BOT_3" }, eastSeat, eastBot),
                            name = strictSeatName(state.seatNames.getOrElse(eastSeat) { "Bot 3" }, eastSeat, eastBot, botNumbers),
                            bid = state.seatBids.getOrElse(eastSeat) { -1 },
                            tricks = state.seatTricks.getOrElse(eastSeat) { 0 },
                            cardCount = state.seatCardCounts.getOrElse(eastSeat) { 0 },
                            isTurn = state.turnSeat == eastSeat && state.phase in listOf(RoundPhase.BIDDING, RoundPhase.PLAYING),
                            isPartner = false,
                            compact = true,
                            modifier = Modifier.align(Alignment.CenterEnd),
                        )

                        AnimatedTrickArena(
                            mode = GameMode.PARTNERSHIP_2V2,
                            mySeat = state.mySeatIndex,
                            westSeat = westSeat,
                            northSeat = northSeat,
                            eastSeat = eastSeat,
                            trickPlays = state.currentTrick,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }

                    // Playful status speech pill when not bidding
                    if (!(state.phase == RoundPhase.BIDDING && isMyTurn)) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.cardIvory.copy(alpha = 0.94f),
                            border = BorderStroke(2.dp, colors.cartoonInk),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 2.dp),
                        ) {
                            Text(
                                text = state.statusBanner,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.cartoonInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                    }

                    // Clean, large cartoon bidding popup floating directly over table center so hand stays 100% visible!
                    this@Column.AnimatedVisibility(
                        visible = state.phase == RoundPhase.BIDDING && isMyTurn,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(140)),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .zIndex(40f)
                            .padding(horizontal = 8.dp),
                    ) {
                        CartoonBiddingPopup(
                            recommendedBid = state.recommendedBid,
                            onBidConfirmed = onBidSelected,
                        )
                    }
                }

                // South Seat (Avatar above Nameplate + Bid/Tricks badge) + Fanned 100% Visible Hand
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
                    val myAnimal = CartoonAnimal.forSeat(
                        seatUid = state.seatUids.getOrElse(state.mySeatIndex) { "HUMAN_YOU" },
                        seatIndex = state.mySeatIndex,
                        isBot = false,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(bottom = 2.dp),
                    ) {
                        CartoonPlayerSeat(
                            animal = myAnimal,
                            name = myName,
                            bid = state.seatBids.getOrElse(state.mySeatIndex) { -1 },
                            tricks = state.seatTricks.getOrElse(state.mySeatIndex) { 0 },
                            cardCount = 0,
                            isTurn = isMyTurn && state.phase in listOf(RoundPhase.BIDDING, RoundPhase.PLAYING),
                            isPartner = true,
                            compact = false,
                            avatarSize = 44.dp,
                        )
                    }

                    FannedCartoonHand(
                        hand = state.myHand,
                        roundNumber = state.roundNumber,
                        isPlayingTurn = state.phase == RoundPhase.PLAYING && isMyTurn,
                        mustFollowSuit = mustFollowSuit,
                        legalHand = legalHand,
                        onCardPlayed = onCardPlayed,
                    )
                }
            }
        }

        if (state.phase == RoundPhase.ROUND_OVER || state.phase == RoundPhase.MATCH_OVER) {
            CartoonRoundOrMatchOverlay(
                state = state,
                onNextRound = onNextRound,
                onPlayAgain = onPlayAgain,
                onExit = onExit,
            )
        }
    }

    if (showRulesDialog) {
        CartoonRulesDialog(onDismiss = { showRulesDialog = false })
    }
}

@Composable
private fun WoodFramedSunlitTable(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalSpadesColors.current
    Box(
        modifier = modifier
            .padding(6.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.verticalGradient(
                    listOf(colors.woodLight, colors.woodMid, colors.woodDark)
                )
            )
            .border(3.dp, colors.cartoonInk, RoundedCornerShape(28.dp))
            .drawBehind {
                // Subtle cartoon wood-grain stripes along the oak rail
                val strokeColor = colors.woodGrain.copy(alpha = 0.28f)
                for (i in 1..14) {
                    val y = size.height * (i / 15f)
                    drawLine(
                        color = strokeColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y + 6f),
                        strokeWidth = 3f,
                    )
                }
                // Warm brass corner studs
                val inset = 9.dp.toPx()
                val studs = listOf(
                    Offset(inset, inset),
                    Offset(size.width - inset, inset),
                    Offset(inset, size.height - inset),
                    Offset(size.width - inset, size.height - inset),
                )
                studs.forEach { pt ->
                    drawCircle(colors.cartoonInk, radius = 4.5.dp.toPx(), center = pt)
                    drawCircle(colors.brassStud, radius = 3.dp.toPx(), center = pt)
                }
            }
            .padding(10.dp),
    ) {
        // Sunlit cartoon green felt inner surface
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(20.dp))
                .border(2.5.dp, colors.cartoonInk, RoundedCornerShape(20.dp))
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(colors.feltCenter, colors.feltMid, colors.feltEdge),
                            center = Offset(size.width * 0.5f, size.height * 0.38f),
                            radius = size.maxDimension * 0.78f,
                        )
                    )
                    // Subtle cozy felt dot pattern
                    val spacing = 26.dp.toPx()
                    var y = spacing / 2f
                    while (y < size.height) {
                        var x = spacing / 2f
                        while (x < size.width) {
                            drawCircle(
                                color = colors.feltDot.copy(alpha = 0.20f),
                                radius = 1.6.dp.toPx(),
                                center = Offset(x, y),
                            )
                            x += spacing
                        }
                        y += spacing
                    }
                    // Soft sunlit table ring marking the trick center
                    drawCircle(
                        color = Color.White.copy(alpha = 0.16f),
                        radius = size.minDimension * 0.34f,
                        center = Offset(size.width / 2f, size.height * 0.44f),
                        style = Stroke(width = 3.dp.toPx()),
                    )
                },
            content = content,
        )
    }
}

@Composable
private fun PlayfulTableHud(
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
        // Back button
        Surface(
            shape = CircleShape,
            color = colors.cardIvory,
            border = BorderStroke(2.2.dp, colors.cartoonInk),
            modifier = Modifier.size(48.dp),
        ) {
            IconButton(
                onClick = onExit,
                modifier = Modifier.testTag("table_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back_to_lobby),
                    tint = colors.cartoonInk,
                )
            }
        }

        // Compact chunky team scoreboard
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ScoreBadgePill(
                label = myTeamLabel,
                score = myTeamScore,
                bags = myTeamBags,
                bgColor = colors.goldSoft,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.cardIvory,
                    border = BorderStroke(1.8.dp, colors.cartoonInk),
                ) {
                    Text(
                        text = if (spadesBroken) "R$roundNumber ♠!" else "R$roundNumber • $targetScore",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (spadesBroken) colors.coralDark else colors.cartoonInk,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
            ScoreBadgePill(
                label = oppTeamLabel,
                score = oppTeamScore,
                bags = oppTeamBags,
                bgColor = colors.skySoft,
            )
        }

        // Rules help button
        Surface(
            shape = CircleShape,
            color = colors.cardIvory,
            border = BorderStroke(2.2.dp, colors.cartoonInk),
            modifier = Modifier.size(48.dp),
        ) {
            IconButton(
                onClick = onShowRules,
                modifier = Modifier.testTag("rules_info_button"),
            ) {
                Icon(
                    imageVector = Icons.Default.HelpOutline,
                    contentDescription = "How to play Spades",
                    tint = colors.cartoonInk,
                )
            }
        }
    }
}

@Composable
private fun ScoreBadgePill(
    label: String,
    score: Int,
    bags: Int,
    bgColor: Color,
) {
    val colors = LocalSpadesColors.current
    Box(
        modifier = Modifier
            .drawBehind {
                drawRoundRect(
                    color = colors.cartoonInk.copy(alpha = 0.28f),
                    topLeft = Offset(0f, 2.5.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                )
            },
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = bgColor,
            border = BorderStroke(2.dp, colors.cartoonInk),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "$label  $score",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.cartoonInk,
                )
                Text(
                    text = "$bags bags",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = colors.inkMuted,
                )
            }
        }
    }
}

/**
 * Circular cartoon animal avatar directly above the nameplate,
 * with a compact "Bid / Tricks Won" badge (e.g., "3 / 4") right beside the name.
 */
@Composable
private fun CartoonPlayerSeat(
    animal: CartoonAnimal,
    name: String,
    bid: Int,
    tricks: Int,
    cardCount: Int,
    isTurn: Boolean,
    isPartner: Boolean,
    compact: Boolean,
    avatarSize: androidx.compose.ui.unit.Dp = if (compact) 46.dp else 52.dp,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSpadesColors.current
    val bidWonText = formatBidTricksBadge(bid, tricks)
    val a11yDesc = "$name, Bid ${if (bid < 0) "pending" else if (bid == 0) "Nil" else bid}, Tricks won $tricks"

    Column(
        modifier = modifier
            .semantics { contentDescription = a11yDesc },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // Circular animal avatar DIRECTLY ABOVE nameplate
        CartoonAnimalAvatar(
            animal = animal,
            size = avatarSize,
            isTurn = isTurn,
            ringAccent = if (isPartner) colors.goldAccent else colors.cartoonInk,
        )

        // Nameplate + compact Bid / Tricks Won badge right beside the name
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isTurn) colors.goldAccent else colors.cardIvory,
            border = BorderStroke(if (isTurn) 2.5.dp else 2.dp, colors.cartoonInk),
            shadowElevation = if (isTurn) 4.dp else 1.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = if (compact) 12.sp else 13.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = colors.cartoonInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (isPartner) colors.greenSoft else colors.skySoft,
                    border = BorderStroke(1.5.dp, colors.cartoonInk),
                ) {
                    Text(
                        text = bidWonText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = if (compact) 10.sp else 11.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = colors.cartoonInk,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }
        }

        // Tiny fanned card-count indicator for opponents/partner
        if (cardCount > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy((-5).dp)) {
                repeat(cardCount.coerceAtMost(4)) {
                    CardBackView(width = 12.dp, height = 17.dp)
                }
            }
        }
    }
}

/**
 * Centered trick arena showing all played cards clearly,
 * with bouncy play-in animation AND smooth slide toward the trick winner before clearing.
 */
@Composable
private fun AnimatedTrickArena(
    mode: GameMode,
    mySeat: Int,
    westSeat: Int,
    northSeat: Int,
    eastSeat: Int,
    trickPlays: List<TrickPlay>,
    northSlotLabel: String = "N",
    modifier: Modifier = Modifier,
) {
    val colors = LocalSpadesColors.current
    val isTrickFull = trickPlays.size == mode.seatCount
    val winnerSeat = remember(trickPlays, isTrickFull) {
        if (isTrickFull) SpadesEngine.determineTrickWinner(trickPlays).seatIndex else -1
    }

    val slideProgress = remember { Animatable(0f) }
    LaunchedEffect(isTrickFull, winnerSeat) {
        if (isTrickFull && winnerSeat >= 0) {
            slideProgress.snapTo(0f)
            delay(500L) // Hold full trick so every card is easy to read
            slideProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 550),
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
        alpha = 1f - (slideProgress.value * 0.7f)
        scaleX = 1f - (slideProgress.value * 0.35f)
        scaleY = 1f - (slideProgress.value * 0.35f)
    }

    val myPlay = trickPlays.firstOrNull { it.seatIndex == mySeat }
    val westPlay = trickPlays.firstOrNull { it.seatIndex == westSeat }
    val northPlay = trickPlays.firstOrNull { it.seatIndex == northSeat }
    val eastPlay = trickPlays.firstOrNull { it.seatIndex == eastSeat }

    val cardW = if (mode == GameMode.DUEL_1V1) 58.dp else 52.dp
    val cardH = if (mode == GameMode.DUEL_1V1) 82.dp else 74.dp

    if (mode == GameMode.DUEL_1V1) {
        Column(
            modifier = modifier.then(slideModifier),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TrickSlotAnimated(
                play = northPlay,
                slotLabel = northSlotLabel,
                isWinner = isTrickFull && northPlay?.seatIndex == winnerSeat,
                enterFromY = -28f,
                width = cardW,
                height = cardH,
                placeholderColor = colors.cartoonInk.copy(alpha = 0.25f),
            )
            TrickSlotAnimated(
                play = myPlay,
                slotLabel = "You",
                isWinner = isTrickFull && myPlay?.seatIndex == winnerSeat,
                enterFromY = 28f,
                width = cardW,
                height = cardH,
                placeholderColor = colors.cartoonInk.copy(alpha = 0.25f),
            )
        }
    } else {
        Column(
            modifier = modifier.then(slideModifier),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TrickSlotAnimated(
                play = northPlay,
                slotLabel = "N",
                isWinner = isTrickFull && northPlay?.seatIndex == winnerSeat,
                enterFromY = -26f,
                width = cardW,
                height = cardH,
                placeholderColor = colors.cartoonInk.copy(alpha = 0.25f),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrickSlotAnimated(
                    play = westPlay,
                    slotLabel = "W",
                    isWinner = isTrickFull && westPlay?.seatIndex == winnerSeat,
                    enterFromX = -26f,
                    width = cardW,
                    height = cardH,
                    placeholderColor = colors.cartoonInk.copy(alpha = 0.25f),
                )
                TrickSlotAnimated(
                    play = eastPlay,
                    slotLabel = "E",
                    isWinner = isTrickFull && eastPlay?.seatIndex == winnerSeat,
                    enterFromX = 26f,
                    width = cardW,
                    height = cardH,
                    placeholderColor = colors.cartoonInk.copy(alpha = 0.25f),
                )
            }
            TrickSlotAnimated(
                play = myPlay,
                slotLabel = "You",
                isWinner = isTrickFull && myPlay?.seatIndex == winnerSeat,
                enterFromY = 26f,
                width = cardW,
                height = cardH,
                placeholderColor = colors.cartoonInk.copy(alpha = 0.25f),
            )
        }
    }
}

@Composable
private fun TrickSlotAnimated(
    play: TrickPlay?,
    slotLabel: String,
    isWinner: Boolean,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    placeholderColor: Color,
    enterFromX: Float = 0f,
    enterFromY: Float = 0f,
) {
    if (play != null) {
        val anim = remember(play.card.code) { Animatable(0f) }
        LaunchedEffect(play.card.code) {
            anim.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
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
                scaleX = 0.6f + 0.4f * anim.value
                scaleY = 0.6f + 0.4f * anim.value
                rotationZ = (if (enterFromX != 0f) enterFromX * 0.14f else enterFromY * 0.06f) * anim.value
            },
        )
    } else {
        Box(
            modifier = Modifier
                .size(width = width, height = height)
                .clip(RoundedCornerShape(10.dp))
                .background(placeholderColor.copy(alpha = 0.18f))
                .border(1.8.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = slotLabel,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f),
            )
        }
    }
}
