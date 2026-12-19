package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.data.SpadesRepository
import com.example.spades.GameMode
import com.example.spades.SoloSpadesViewModel
import com.example.spades.SpadesEngine
import com.example.ui.components.SpadesTableView
import com.example.ui.components.TableViewModelState
import com.example.ui.screens.ClubHomeScreen
import com.example.ui.screens.ClubViewModel
import com.example.ui.screens.MultiplayerMatchScreen
import com.example.ui.screens.WelcomeAuthScreen
import com.example.ui.theme.SpadesClubTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            SpadesClubTheme {
                AppContent()
            }
        }
    }
}

private sealed interface AppDestination {
    data object Home : AppDestination
    data class SoloTable(val mode: GameMode, val targetScore: Int) : AppDestination
    data class MultiplayerTable(val matchId: String) : AppDestination
}

@Composable
fun AppContent(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            val cm = CredentialManager.create(context)
            attemptAutoSignIn(
                context = context,
                credentialManager = cm,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = this,
            )
        }
    }

    val user = currentUser
    if (user == null) {
        var offlineSolo by remember { mutableStateOf<AppDestination.SoloTable?>(null) }
        val soloDest = offlineSolo
        if (soloDest == null) {
            WelcomeAuthScreen(
                onAuthSuccess = {},
                onPlaySolo = { mode, target ->
                    offlineSolo = AppDestination.SoloTable(mode, target)
                },
            )
        } else {
            SoloGameRoute(
                mode = soloDest.mode,
                targetScore = soloDest.targetScore,
                onMatchCompleted = null,
                onExit = { offlineSolo = null },
            )
        }
    } else {
        key(user.uid) {
            AuthenticatedClubFlow(currentUserId = user.uid)
        }
    }
}

@Composable
private fun AuthenticatedClubFlow(currentUserId: String) {
    val clubViewModel: ClubViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ClubViewModel(SpadesRepository(db), currentUserId)
            }
        },
    )

    var destination by remember(currentUserId) { mutableStateOf<AppDestination>(AppDestination.Home) }

    when (val dest = destination) {
        is AppDestination.Home -> {
            ClubHomeScreen(
                viewModel = clubViewModel,
                onPlaySolo = { mode, target ->
                    destination = AppDestination.SoloTable(mode, target)
                },
                onOpenMatch = { matchId ->
                    destination = AppDestination.MultiplayerTable(matchId)
                },
            )
        }
        is AppDestination.SoloTable -> {
            SoloGameRoute(
                mode = dest.mode,
                targetScore = dest.targetScore,
                onMatchCompleted = { won -> clubViewModel.recordSoloWin(won) },
                onExit = { destination = AppDestination.Home },
            )
        }
        is AppDestination.MultiplayerTable -> {
            MultiplayerMatchScreen(
                matchId = dest.matchId,
                viewModel = clubViewModel,
                onExit = { destination = AppDestination.Home },
            )
        }
    }
}

@Composable
private fun SoloGameRoute(
    mode: GameMode,
    targetScore: Int,
    onMatchCompleted: ((Boolean) -> Unit)?,
    onExit: () -> Unit,
) {
    BackHandler { onExit() }

    val soloViewModel: SoloSpadesViewModel = viewModel(
        key = "solo_${mode.name}_$targetScore",
        factory = viewModelFactory {
            initializer { SoloSpadesViewModel(onMatchCompleted) }
        },
    )

    LaunchedEffect(mode, targetScore) {
        if (soloViewModel.state.value.hands.isEmpty()) {
            soloViewModel.startNewMatch(mode, targetScore)
        }
    }

    val state by soloViewModel.state.collectAsStateWithLifecycle()
    val myHand = state.hands.firstOrNull().orEmpty()
    val recommendedBid = remember(myHand, state.phase, state.seatBids) {
        SpadesEngine.chooseBotBid(myHand, state.mode, 0, state.seatBids)
    }

    val tableState = TableViewModelState(
        title = "Solo vs Bot",
        subtitle = state.mode.title,
        mode = state.mode,
        targetScore = state.targetScore,
        phase = state.phase,
        roundNumber = state.roundNumber,
        mySeatIndex = 0,
        seatUids = state.seatNames.indices.map { idx -> if (idx == 0) "HUMAN_YOU" else "BOT_$idx" },
        seatNames = state.seatNames,
        seatIsBot = state.seatNames.indices.map { it != 0 },
        seatBids = state.seatBids,
        seatTricks = state.seatTricks,
        seatCardCounts = state.hands.map { it.size },
        myHand = myHand,
        teamScores = state.teamScores,
        teamBags = state.teamBags,
        currentTrick = state.currentTrick,
        lastTrick = state.lastTrick,
        turnSeat = state.turnSeat,
        spadesBroken = state.spadesBroken,
        winnerTeam = state.winnerTeam,
        statusBanner = state.statusBanner,
        roundSummary = state.lastRoundSummary,
        recommendedBid = recommendedBid,
    )

    SpadesTableView(
        state = tableState,
        onBidSelected = { bid -> soloViewModel.submitHumanBid(bid) },
        onCardPlayed = { card -> soloViewModel.playHumanCard(card) },
        onNextRound = { soloViewModel.startNextRound() },
        onPlayAgain = { soloViewModel.startNewMatch(mode, targetScore) },
        onExit = onExit,
    )
}
