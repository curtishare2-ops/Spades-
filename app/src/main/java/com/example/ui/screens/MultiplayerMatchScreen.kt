package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.ui.components.PlayerAnimal
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.SpadesCard
import com.example.ui.components.SpadesOutlinedButton
import com.example.ui.components.SpadesPrimaryButton
import com.example.ui.components.SpadesTableView
import com.example.ui.components.SpadesTonalButton
import com.example.ui.components.TableViewModelState
import com.example.ui.theme.LocalSpadesColors
import com.example.ui.theme.MonoCodeFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MultiplayerMatchScreen(
    matchId: String,
    viewModel: ClubViewModel,
    onExit: () -> Unit,
) {
    val matchState by remember(matchId) {
        viewModel.observeSingleMatch(matchId)
    }.collectAsStateWithLifecycle(initialValue = UiState.Loading)

    val actionFeedback by viewModel.actionFeedback.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var sawWaitingLobby by remember(matchId) { mutableStateOf(false) }
    var isLeavingLobby by remember(matchId) { mutableStateOf(false) }

    val handleLeaveLobby: () -> Unit = {
        if (!isLeavingLobby) {
            isLeavingLobby = true
            viewModel.leaveWaitingMatch(matchId) { left ->
                isLeavingLobby = false
                if (left) onExit()
            }
        }
    }

    LaunchedEffect(actionFeedback) {
        val msg = actionFeedback ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    when (val current = matchState) {
        is UiState.Loading -> {
            BackHandler { onExit() }
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        is UiState.Error -> {
            BackHandler { onExit() }
            LobbyErrorScreen(message = current.message, onExit = onExit)
        }
        is UiState.Success -> {
            val match = current.data
            if (match == null) {
                BackHandler { onExit() }
                val message = if (sawWaitingLobby) {
                    "The host closed this table."
                } else {
                    "This table is no longer open."
                }
                LobbyErrorScreen(message = message, onExit = onExit)
            } else if (MatchStatus.fromRaw(match.status) == MatchStatus.WAITING) {
                LaunchedEffect(matchId) { sawWaitingLobby = true }
                BackHandler { handleLeaveLobby() }
                MatchWaitingLobby(
                    match = match,
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState,
                    isLeaving = isLeavingLobby,
                    onLeaveTable = handleLeaveLobby,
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
    isLeaving: Boolean,
    onLeaveTable: () -> Unit,
) {
    val colors = LocalSpadesColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isHost = match.hostId == viewModel.currentUserId
    val mode = GameMode.fromNameSafe(match.mode)
    val friends = viewModel.acceptedFriends()
    val hostSeatIndex = match.seatUids.indexOf(match.hostId).coerceAtLeast(0)
    val hostFirstName = match.seatNames
        .getOrNull(hostSeatIndex)
        ?.trim()
        ?.split(Regex("\\s+"))
        ?.firstOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: "host"

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Table ${match.roomCode}",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        softWrap = false,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onLeaveTable,
                        enabled = !isLeaving,
                        modifier = Modifier.testTag("lobby_back_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.leave_table),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding(),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isHost) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 600.dp)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SpadesOutlinedButton(
                                    onClick = onLeaveTable,
                                    enabled = !isLeaving,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    modifier = Modifier.testTag("lobby_leave_table_button"),
                                ) {
                                    if (isLeaving) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    } else {
                                        Icon(
                                            Icons.AutoMirrored.Filled.ExitToApp,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.leave_table),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                SpadesPrimaryButton(
                                    onClick = { viewModel.startMatchFromLobby(match) },
                                    enabled = !isLeaving,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("start_multiplayer_button"),
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (match.seatUids.any { it == "OPEN" }) "Start with Bots" else "Start Match",
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 600.dp)
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = "Waiting for $hostFirstName to start…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                SpadesOutlinedButton(
                                    onClick = onLeaveTable,
                                    enabled = !isLeaving,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("lobby_leave_table_button"),
                                ) {
                                    if (isLeaving) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    } else {
                                        Icon(
                                            Icons.AutoMirrored.Filled.ExitToApp,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.leave_table),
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
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    SpadesCard(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        borderColor = colors.goldAccent.copy(alpha = 0.35f),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Room Code",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Text(
                                    text = match.roomCode,
                                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoCodeFamily),
                                    color = colors.goldAccent,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Text(
                                    text = "${mode.title} • Play to ${match.targetScore}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            SpadesTonalButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("Room Code", match.roomCode))
                                    scope.launch { snackbarHostState.showSnackbar("Copied room code ${match.roomCode}") }
                                },
                                modifier = Modifier.testTag("copy_room_code_button"),
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.copy_code),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }

                if (match.lastActionNote.isNotBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = match.lastActionNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = "Seated Players",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                items(match.seatNames.indices.toList()) { idx ->
                    val seatUid = match.seatUids.getOrElse(idx) { "OPEN" }
                    val rawName = match.seatNames.getOrElse(idx) { "Open Seat" }
                    val isOpen = seatUid == "OPEN"
                    val botNum = if (isOpen) match.seatUids.take(idx + 1).count { it == "OPEN" } else 0
                    val displayName = if (isOpen) "Bot $botNum" else rawName.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
                    val animal = PlayerAnimal.forSeat(seatUid, idx, isOpen)
                    SpadesCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                PlayerAvatar(animal, size = 42.dp, isTurn = false)
                                Column {
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (isOpen) "Auto-fills on start" else if (seatUid == match.hostId) "Host" else "Ready",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                            if (mode == GameMode.PARTNERSHIP_2V2) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (idx % 2 == 0) colors.emeraldContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    border = BorderStroke(
                                        1.dp,
                                        if (idx % 2 == 0) colors.emeraldAccent.copy(alpha = 0.45f)
                                        else MaterialTheme.colorScheme.outlineVariant,
                                    ),
                                ) {
                                    Text(
                                        text = if (idx % 2 == 0) "Team A" else "Team B",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (idx % 2 == 0) colors.onEmeraldContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                if (isHost && friends.isNotEmpty()) {
                    item {
                        Text(
                            text = "Invite Friends",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    items(friends, key = { it.userId }) { friend ->
                        val alreadyInOrInvited = friend.userId in match.memberUids || friend.userId in match.invitedUids
                        val firstName = friend.displayName.trim().split(Regex("\\s+")).firstOrNull() ?: friend.displayName
                        SpadesCard(contentPadding = PaddingValues(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    PlayerAvatar(PlayerAnimal.forSeat(friend.userId, 0, false), size = 38.dp, isTurn = false)
                                    Column {
                                        Text(firstName, style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                        Text("Code ${friend.friendCode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                                    }
                                }
                                SpadesTonalButton(
                                    onClick = { viewModel.inviteFriendToMatch(match, friend.userId, friend.displayName) },
                                    enabled = !alreadyInOrInvited,
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = if (alreadyInOrInvited) "Invited" else "Invite",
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
            SpadesPrimaryButton(onClick = onExit) {
                Text(
                    text = stringResource(R.string.back_to_lobby),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
