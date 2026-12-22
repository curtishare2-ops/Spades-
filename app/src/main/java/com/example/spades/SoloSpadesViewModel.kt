package com.example.spades

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SoloSpadesViewModel(
    private val onMatchCompleted: ((won: Boolean) -> Unit)? = null,
) : ViewModel() {

    private val _state = MutableStateFlow(SoloGameState())
    val state: StateFlow<SoloGameState> = _state.asStateFlow()

    private var botJob: Job? = null

    fun startNewMatch(mode: GameMode, targetScore: Int) {
        botJob?.cancel()
        val seatNames = if (mode == GameMode.DUEL_1V1) {
            listOf("You", "Bot 1")
        } else {
            listOf("You", "Bot 1", "Bot 2", "Bot 3")
        }
        val hands = SpadesEngine.dealHands(mode)
        val dealer = 0
        val firstTurn = 1 % mode.seatCount
        _state.value = SoloGameState(
            mode = mode,
            targetScore = targetScore,
            phase = RoundPhase.BIDDING,
            roundNumber = 1,
            seatNames = seatNames,
            hands = hands,
            seatBids = List(mode.seatCount) { -1 },
            seatTricks = List(mode.seatCount) { 0 },
            teamScores = listOf(0, 0),
            teamBags = listOf(0, 0),
            currentTrick = emptyList(),
            lastTrick = emptyList(),
            lastTrickWinnerSeat = -1,
            dealerSeat = dealer,
            turnSeat = firstTurn,
            spadesBroken = false,
            winnerTeam = -1,
            statusBanner = "${seatNames[firstTurn]} is bidding…",
            lastRoundSummary = null,
        )
        scheduleBotIfNeeded()
    }

    fun submitHumanBid(bid: Int) {
        val cur = _state.value
        if (cur.phase != RoundPhase.BIDDING || cur.turnSeat != 0) return
        applyBid(seatIndex = 0, bid = bid.coerceIn(0, 13))
    }

    fun playHumanCard(card: Card) {
        val cur = _state.value
        if (cur.phase != RoundPhase.PLAYING || cur.turnSeat != 0) return
        val hand = cur.hands.getOrNull(0).orEmpty()
        val leadSuit = cur.currentTrick.firstOrNull()?.card?.suit
        if (!SpadesEngine.canPlayCard(card, hand, leadSuit, cur.spadesBroken)) return
        applyCardPlay(seatIndex = 0, card = card)
    }

    fun startNextRound() {
        val cur = _state.value
        if (cur.phase != RoundPhase.ROUND_OVER) return
        val nextDealer = (cur.dealerSeat + 1) % cur.mode.seatCount
        val firstTurn = (nextDealer + 1) % cur.mode.seatCount
        val hands = SpadesEngine.dealHands(cur.mode)
        _state.value = cur.copy(
            phase = RoundPhase.BIDDING,
            roundNumber = cur.roundNumber + 1,
            hands = hands,
            seatBids = List(cur.mode.seatCount) { -1 },
            seatTricks = List(cur.mode.seatCount) { 0 },
            currentTrick = emptyList(),
            lastTrick = emptyList(),
            lastTrickWinnerSeat = -1,
            dealerSeat = nextDealer,
            turnSeat = firstTurn,
            spadesBroken = false,
            statusBanner = if (firstTurn == 0) "Your turn to bid" else "${cur.seatNames[firstTurn]} is bidding…",
        )
        scheduleBotIfNeeded()
    }

    private fun applyBid(seatIndex: Int, bid: Int) {
        val cur = _state.value
        val updatedBids = cur.seatBids.toMutableList().apply { this[seatIndex] = bid }
        val allBid = updatedBids.none { it < 0 }
        if (allBid) {
            val leadSeat = (cur.dealerSeat + 1) % cur.mode.seatCount
            val banner = if (leadSeat == 0) "Your lead!" else "${cur.seatNames[leadSeat]} leads"
            _state.value = cur.copy(
                seatBids = updatedBids,
                phase = RoundPhase.PLAYING,
                turnSeat = leadSeat,
                statusBanner = banner,
            )
        } else {
            val nextTurn = (seatIndex + 1) % cur.mode.seatCount
            val bidLabel = if (bid == 0) "Nil" else bid.toString()
            val banner = if (nextTurn == 0) {
                "${cur.seatNames[seatIndex]} bid $bidLabel • Your bid"
            } else {
                "${cur.seatNames[seatIndex]} bid $bidLabel"
            }
            _state.value = cur.copy(
                seatBids = updatedBids,
                turnSeat = nextTurn,
                statusBanner = banner,
            )
        }
        scheduleBotIfNeeded()
    }

    private fun applyCardPlay(seatIndex: Int, card: Card) {
        val cur = _state.value
        val updatedHands = cur.hands.mapIndexed { idx, hand ->
            if (idx == seatIndex) hand.filterNot { it == card } else hand
        }
        val updatedSpadesBroken = cur.spadesBroken || card.suit == Suit.SPADES
        val updatedTrick = cur.currentTrick + TrickPlay(seatIndex = seatIndex, card = card)

        if (updatedTrick.size < cur.mode.seatCount) {
            val nextTurn = (seatIndex + 1) % cur.mode.seatCount
            val banner = if (nextTurn == 0) {
                "${cur.seatNames[seatIndex]} played ${card.displayName} • Your turn"
            } else {
                "${cur.seatNames[seatIndex]} played ${card.displayName}"
            }
            _state.value = cur.copy(
                hands = updatedHands,
                spadesBroken = updatedSpadesBroken,
                currentTrick = updatedTrick,
                turnSeat = nextTurn,
                statusBanner = banner,
            )
            scheduleBotIfNeeded()
        } else {
            val winningPlay = SpadesEngine.determineTrickWinner(updatedTrick)
            val winnerName = cur.seatNames.getOrElse(winningPlay.seatIndex) { "Winner" }
            _state.value = cur.copy(
                hands = updatedHands,
                spadesBroken = updatedSpadesBroken,
                currentTrick = updatedTrick,
                turnSeat = -1,
                statusBanner = "$winnerName wins the trick with ${winningPlay.card.displayName}",
            )
            botJob?.cancel()
            botJob = viewModelScope.launch {
                delay(1650L)
                resolveCompletedTrick()
            }
        }
    }

    private fun resolveCompletedTrick() {
        val cur = _state.value
        if (cur.currentTrick.size < cur.mode.seatCount) return
        val winningPlay = SpadesEngine.determineTrickWinner(cur.currentTrick)
        val winnerSeat = winningPlay.seatIndex
        val updatedTricks = cur.seatTricks.toMutableList().apply {
            this[winnerSeat] = this[winnerSeat] + 1
        }
        val roundFinished = cur.hands.all { it.isEmpty() }
        if (roundFinished) {
            val summary = SpadesEngine.scoreRound(
                mode = cur.mode,
                seatBids = cur.seatBids,
                seatTricks = updatedTricks,
                currentTeamScores = cur.teamScores,
                currentTeamBags = cur.teamBags,
                roundNumber = cur.roundNumber,
            )
            val newScores = summary.teamDeltas.map { it.newTotalScore }
            val newBags = summary.teamDeltas.map { it.newBags }
            val winnerTeam = SpadesEngine.determineMatchWinner(newScores, cur.targetScore)
            val nextPhase = if (winnerTeam != -1) RoundPhase.MATCH_OVER else RoundPhase.ROUND_OVER

            _state.value = cur.copy(
                seatTricks = updatedTricks,
                teamScores = newScores,
                teamBags = newBags,
                currentTrick = emptyList(),
                lastTrick = cur.currentTrick,
                lastTrickWinnerSeat = winnerSeat,
                turnSeat = -1,
                phase = nextPhase,
                winnerTeam = winnerTeam,
                lastRoundSummary = summary,
                statusBanner = "${cur.seatNames[winnerSeat]} took the final trick!",
            )
            if (nextPhase == RoundPhase.MATCH_OVER) {
                onMatchCompleted?.invoke(winnerTeam == 0)
            }
        } else {
            val banner = "${cur.seatNames[winnerSeat]} won with ${winningPlay.card.displayName}"
            _state.value = cur.copy(
                seatTricks = updatedTricks,
                currentTrick = emptyList(),
                lastTrick = cur.currentTrick,
                lastTrickWinnerSeat = winnerSeat,
                turnSeat = winnerSeat,
                statusBanner = banner,
            )
            scheduleBotIfNeeded()
        }
    }

    private fun scheduleBotIfNeeded() {
        botJob?.cancel()
        val cur = _state.value
        val seat = cur.turnSeat
        if (seat <= 0) return
        if (cur.phase != RoundPhase.BIDDING && cur.phase != RoundPhase.PLAYING) return

        botJob = viewModelScope.launch {
            delay(650L)
            val latest = _state.value
            if (latest.turnSeat != seat) return@launch
            when (latest.phase) {
                RoundPhase.BIDDING -> {
                    val botBid = SpadesEngine.chooseBotBid(
                        hand = latest.hands.getOrElse(seat) { emptyList() },
                        mode = latest.mode,
                        seatIndex = seat,
                        existingBids = latest.seatBids,
                    )
                    applyBid(seat, botBid)
                }
                RoundPhase.PLAYING -> {
                    val botCard = SpadesEngine.chooseBotCard(
                        hand = latest.hands.getOrElse(seat) { emptyList() },
                        currentTrick = latest.currentTrick,
                        spadesBroken = latest.spadesBroken,
                        seatIndex = seat,
                        seatBids = latest.seatBids,
                        seatTricks = latest.seatTricks,
                        mode = latest.mode,
                    )
                    applyCardPlay(seat, botCard)
                }
                else -> Unit
            }
        }
    }

    fun resetMatch() {
        botJob?.cancel()
        botJob = null
        _state.value = SoloGameState()
    }

    override fun onCleared() {
        super.onCleared()
        botJob?.cancel()
    }
}
