package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.MatchStatus
import com.example.data.SpadesMatch
import com.example.spades.Card
import com.example.spades.GameMode
import com.example.spades.RoundPhase
import com.example.spades.SpadesEngine
import com.example.spades.TrickPlay
import com.example.ui.components.SpadesTableView
import com.example.ui.components.TableViewModelState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MultiplayerMatchScreen(
    matchId: String,
    viewModel: ClubViewModel,
    onExit: () -> Unit,
) {
    BackHandler { onExit() }

    val matchState by remember(matchId) {
        viewModel.observeSingleMatch(matchId)
    }.collectAsStateWithLifecycle(initialValue = UiState.Loading)

    val actionFeedback by viewModel.actionFeedback.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(actionFeedback) {
        val msg = actionFeedback ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    when (val current = matchState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            LobbyErrorScreen(message = current.message, onExit = onExit)
        }
        is UiState.Success -> {
            val match = current.data
            if (match == null) {
                LobbyErrorScreen(message = "This table is no longer open.", onExit = onExit)
            } else if (MatchStatus.fromRaw(match.status) == MatchStatus.WAITING) {
                MatchWaitingLobby(
                    match = match,
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState,
                    onExit = onExit,
                )
            } else {
                ActiveMultiplayerTable(
                    match = match,
                    viewModel = viewModel,
                    onExit = onExit,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MatchWaitingLobby(
    match: SpadesMatch,
    viewModel: ClubViewModel,
    snackbarHostState: SnackbarHostState,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isHost = match.hostId == viewModel.currentUserId
    val mode = GameMode.fromNameSafe(match.mode)
    val friends = viewModel.acceptedFriends()

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Table ${match.roomCode}", style = MaterialTheme.typography.headlineSmall) },
                navigationIcon = {
                    IconButton(onClick = onExit) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_to_lobby))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Share Room Code", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(match.roomCode, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                            Text("${mode.title} • Play to ${match.targetScore}", style = MaterialTheme.typography.bodyMedium)
                        }
                        FilledTonalButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText("Room Code", match.roomCode))
                                scope.launch { snackbarHostState.showSnackbar("Copied room code ${match.roomCode}") }
                            },
                            modifier = Modifier.testTag("copy_room_code_button"),
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.copy_code))
                        }
                    }
                }
            }

            item {
                Text("Seats", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }

            items(match.seatNames.indices.toList()) { idx ->
                val seatUid = match.seatUids.getOrElse(idx) { "OPEN" }
                val seatName = match.seatNames.getOrElse(idx) { "Open Seat" }
                val isOpen = seatUid == "OPEN"
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(
                                imageVector = if (isOpen) Icons.Default.SmartToy else Icons.Default.Person,
                                contentDescription = null,
                                tint = if (isOpen) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.secondary,
                            )
                            Column {
                                Text(seatName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (isOpen) "Empty seat (auto-fills with Bot on start)" else if (seatUid == match.hostId) "Host" else "Joined",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (mode == GameMode.PARTNERSHIP_2V2) {
                            Text(
                                text = if (idx % 2 == 0) "Team A" else "Team B",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            if (isHost && friends.isNotEmpty()) {
                item {
                    Text("Invite Friends", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
                }
                items(friends, key = { it.userId }) { friend ->
                    val alreadyInOrInvited = friend.userId in match.memberUids || friend.userId in match.invitedUids
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(friend.displayName, style = MaterialTheme.typography.titleMedium)
                                Text("Code: ${friend.friendCode}", style = MaterialTheme.typography.labelSmall)
                            }
                            FilledTonalButton(
                                onClick = { viewModel.inviteFriendToMatch(match, friend.userId, friend.displayName) },
                                enabled = !alreadyInOrInvited,
                            ) {
                                Text(if (alreadyInOrInvited) "Invited" else "Invite")
                            }
                        }
                    }
                }
            }

            if (isHost) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { viewModel.startMatchFromLobby(match) },
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("start_multiplayer_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (match.seatUids.any { it == "OPEN" }) "Start Match (Fill Empty Seats with Bots)"
                                else "Start Match"
                            )
                        }
                        OutlinedButton(
                            onClick = { viewModel.cancelWaitingMatch(match.roomCode, onExit) },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Text("Close Table")
                        }
                    }
                }
            } else {
                item {
                    Text(
                        text = "Waiting for ${match.seatNames.firstOrNull() ?: "host"} to start the match…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveMultiplayerTable(
    match: SpadesMatch,
    viewModel: ClubViewModel,
    onExit: () -> Unit,
) {
    val mode = GameMode.fromNameSafe(match.mode)
    val mySeat = match.seatUids.indexOf(viewModel.currentUserId).coerceAtLeast(0)
    val status = MatchStatus.fromRaw(match.status)
    val isHost = match.hostId == viewModel.currentUserId

    // Record multiplayer win once when match finishes
    var recordedResult by remember(match.roomCode) { mutableStateOf(false) }
    LaunchedEffect(status, match.winnerTeam) {
        if (status == MatchStatus.FINISHED && !recordedResult && match.winnerTeam != -1) {
            recordedResult = true
            viewModel.recordMultiplayerWin(won = match.winnerTeam == (mySeat % 2))
        }
    }

    // Host automatically drives BOT_* turns
    LaunchedEffect(match.status, match.turnSeat, match.roundNumber, match.currentTrickCards.size) {
        if (!isHost) return@LaunchedEffect
        val turnSeat = match.turnSeat
        val turnUid = match.seatUids.getOrNull(turnSeat) ?: return@LaunchedEffect
        if (!turnUid.startsWith("BOT_")) return@LaunchedEffect

        if (status == MatchStatus.BIDDING || status == MatchStatus.PLAYING) {
            delay(700L)
            val hand = match.hands[turnSeat.toString()].orEmpty().mapNotNull { Card.fromCode(it) }.sorted()
            if (status == MatchStatus.BIDDING) {
                val bid = SpadesEngine.chooseBotBid(hand, mode, turnSeat, match.seatBids)
                viewModel.submitMatchBid(match, turnSeat, bid)
            } else {
                val currentTrick = match.currentTrickSeatIndices.zip(match.currentTrickCards).mapNotNull { (s, code) ->
                    Card.fromCode(code)?.let { TrickPlay(s, it) }
                }
                val card = SpadesEngine.chooseBotCard(
                    hand = hand,
                    currentTrick = currentTrick,
                    spadesBroken = match.spadesBroken,
                    seatIndex = turnSeat,
                    seatBids = match.seatBids,
                    seatTricks = match.seatTricks,
                    mode = mode,
                )
                viewModel.submitMatchCard(match, turnSeat, card)
            }
        }
    }

    val myHand = remember(match.hands, mySeat) {
        match.hands[mySeat.toString()].orEmpty().mapNotNull { Card.fromCode(it) }.sorted()
    }
    val currentTrick = remember(match.currentTrickSeatIndices, match.currentTrickCards) {
        match.currentTrickSeatIndices.zip(match.currentTrickCards).mapNotNull { (s, code) ->
            Card.fromCode(code)?.let { TrickPlay(s, it) }
        }
    }
    val lastTrick = remember(match.lastTrickCards, match.lastTrickWinnerSeat) {
        if (match.lastTrickWinnerSeat >= 0) {
            match.lastTrickCards.mapIndexedNotNull { idx, code ->
                Card.fromCode(code)?.let { TrickPlay(idx, it) }
            }
        } else emptyList()
    }

    val phase = when (status) {
        MatchStatus.WAITING -> RoundPhase.BIDDING
        MatchStatus.BIDDING -> RoundPhase.BIDDING
        MatchStatus.PLAYING -> RoundPhase.PLAYING
        MatchStatus.ROUND_OVER -> RoundPhase.ROUND_OVER
        MatchStatus.FINISHED -> RoundPhase.MATCH_OVER
    }

    val roundSummary = remember(phase, match.roundNumber, match.teamScores) {
        if (phase == RoundPhase.ROUND_OVER || phase == RoundPhase.MATCH_OVER) {
            SpadesEngine.scoreRound(
                mode = mode,
                seatBids = match.seatBids,
                seatTricks = match.seatTricks,
                currentTeamScores = listOf(0, 0),
                currentTeamBags = listOf(0, 0),
                roundNumber = match.roundNumber,
            ).let { raw ->
                raw.copy(
                    teamDeltas = raw.teamDeltas.mapIndexed { idx, delta ->
                        delta.copy(
                            newTotalScore = match.teamScores.getOrElse(idx) { 0 },
                            newBags = match.teamBags.getOrElse(idx) { 0 },
                        )
                    }
                )
            }
        } else null
    }

    val recommendedBid = remember(myHand, phase, mySeat, match.seatBids) {
        SpadesEngine.chooseBotBid(myHand, mode, mySeat, match.seatBids)
    }

    val tableState = TableViewModelState(
        title = "Table ${match.roomCode}",
        subtitle = mode.title,
        mode = mode,
        targetScore = match.targetScore,
        phase = phase,
        roundNumber = match.roundNumber,
        mySeatIndex = mySeat,
        seatUids = match.seatUids,
        seatNames = match.seatNames,
        seatIsBot = match.seatUids.map { it.startsWith("BOT_") },
        seatBids = match.seatBids,
        seatTricks = match.seatTricks,
        seatCardCounts = (0 until mode.seatCount).map { idx -> match.hands[idx.toString()]?.size ?: 0 },
        myHand = myHand,
        teamScores = match.teamScores,
        teamBags = match.teamBags,
        currentTrick = currentTrick,
        lastTrick = lastTrick,
        turnSeat = match.turnSeat,
        spadesBroken = match.spadesBroken,
        winnerTeam = match.winnerTeam,
        statusBanner = match.lastActionNote,
        roundSummary = roundSummary,
        recommendedBid = recommendedBid,
    )

    SpadesTableView(
        state = tableState,
        onBidSelected = { bid -> viewModel.submitMatchBid(match, mySeat, bid) },
        onCardPlayed = { card -> viewModel.submitMatchCard(match, mySeat, card) },
        onNextRound = { viewModel.startNextMatchRound(match) },
        onPlayAgain = null,
        onExit = onExit,
    )
}

@Composable
private fun LobbyErrorScreen(message: String, onExit: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(message, style = MaterialTheme.typography.titleMedium)
            Button(onClick = onExit) { Text(stringResource(R.string.back_to_lobby)) }
        }
    }
}
