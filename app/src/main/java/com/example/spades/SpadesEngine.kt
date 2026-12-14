package com.example.spades

import kotlin.math.roundToInt
import kotlin.random.Random

object SpadesEngine {

    fun createShuffledDeck(random: Random = Random.Default): List<Card> {
        val deck = buildList {
            for (suit in Suit.entries) {
                for (rank in Rank.entries) {
                    add(Card(rank, suit))
                }
            }
        }
        return deck.shuffled(random)
    }

    fun dealHands(mode: GameMode, random: Random = Random.Default): List<List<Card>> {
        val deck = createShuffledDeck(random)
        val seatCount = mode.seatCount
        val hands = MutableList(seatCount) { mutableListOf<Card>() }
        val totalCardsToDeal = seatCount * 13
        for (i in 0 until totalCardsToDeal) {
            hands[i % seatCount].add(deck[i])
        }
        return hands.map { it.sorted() }
    }

    fun legalCards(
        hand: List<Card>,
        leadSuit: Suit?,
        spadesBroken: Boolean,
    ): List<Card> {
        if (hand.isEmpty()) return emptyList()
        if (leadSuit == null) {
            if (spadesBroken || hand.all { it.suit == Suit.SPADES }) {
                return hand
            }
            val nonSpades = hand.filter { it.suit != Suit.SPADES }
            return nonSpades.ifEmpty { hand }
        }
        val matchingSuit = hand.filter { it.suit == leadSuit }
        return matchingSuit.ifEmpty { hand }
    }

    fun canPlayCard(
        card: Card,
        hand: List<Card>,
        leadSuit: Suit?,
        spadesBroken: Boolean,
    ): Boolean = legalCards(hand, leadSuit, spadesBroken).any { it == card }

    fun determineTrickWinner(trickPlays: List<TrickPlay>): TrickPlay {
        require(trickPlays.isNotEmpty()) { "Trick must contain at least one play" }
        val leadSuit = trickPlays.first().card.suit
        val spadesPlayed = trickPlays.filter { it.card.suit == Suit.SPADES }
        return if (spadesPlayed.isNotEmpty()) {
            spadesPlayed.maxBy { it.card.rank.value }
        } else {
            trickPlays.filter { it.card.suit == leadSuit }.maxBy { it.card.rank.value }
        }
    }

    fun teamForSeat(seatIndex: Int, mode: GameMode): Int =
        if (mode == GameMode.DUEL_1V1) seatIndex % 2 else seatIndex % 2

    fun seatsForTeam(teamIndex: Int, mode: GameMode): List<Int> =
        if (mode == GameMode.DUEL_1V1) listOf(teamIndex)
        else if (teamIndex == 0) listOf(0, 2) else listOf(1, 3)

    fun scoreRound(
        mode: GameMode,
        seatBids: List<Int>,
        seatTricks: List<Int>,
        currentTeamScores: List<Int>,
        currentTeamBags: List<Int>,
        roundNumber: Int,
    ): RoundSummary {
        val deltas = (0..1).map { teamIndex ->
            val teamSeats = seatsForTeam(teamIndex, mode)
            var nilScore = 0
            var regularBid = 0
            var regularTricks = 0
            var failedNilTricks = 0

            for (seat in teamSeats) {
                val bid = seatBids.getOrElse(seat) { 0 }.coerceAtLeast(0)
                val tricks = seatTricks.getOrElse(seat) { 0 }.coerceAtLeast(0)
                if (bid == 0) {
                    if (tricks == 0) {
                        nilScore += 100
                    } else {
                        nilScore -= 100
                        failedNilTricks += tricks
                    }
                } else {
                    regularBid += bid
                    regularTricks += tricks
                }
            }

            var contractPoints = 0
            var newOvertricks = failedNilTricks
            if (regularBid > 0) {
                if (regularTricks >= regularBid) {
                    val overtricks = regularTricks - regularBid
                    contractPoints = regularBid * 10 + overtricks
                    newOvertricks += overtricks
                } else {
                    contractPoints = -(regularBid * 10)
                }
            }

            var updatedBags = currentTeamBags.getOrElse(teamIndex) { 0 } + newOvertricks
            var bagPenalty = 0
            while (updatedBags >= 10) {
                bagPenalty -= 100
                updatedBags -= 10
            }

            val totalRoundPoints = contractPoints + nilScore + bagPenalty
            val newTotalScore = currentTeamScores.getOrElse(teamIndex) { 0 } + totalRoundPoints

            TeamRoundDelta(
                teamIndex = teamIndex,
                bidTotal = regularBid,
                tricksWon = teamSeats.sumOf { seatTricks.getOrElse(it) { 0 } },
                roundPoints = totalRoundPoints,
                nilBonusOrPenalty = nilScore,
                bagPenalty = bagPenalty,
                newTotalScore = newTotalScore,
                newBags = updatedBags,
            )
        }
        return RoundSummary(roundNumber = roundNumber, teamDeltas = deltas)
    }

    fun determineMatchWinner(teamScores: List<Int>, targetScore: Int): Int {
        val s0 = teamScores.getOrElse(0) { 0 }
        val s1 = teamScores.getOrElse(1) { 0 }
        if (s0 < targetScore && s1 < targetScore) return -1
        if (s0 == s1) return -1
        return if (s0 > s1) 0 else 1
    }

    fun chooseBotBid(
        hand: List<Card>,
        mode: GameMode,
        seatIndex: Int,
        existingBids: List<Int>,
    ): Int {
        if (hand.isEmpty()) return 1
        var estimate = 0.0
        val spades = hand.filter { it.suit == Suit.SPADES }
        val bySuit = hand.groupBy { it.suit }

        for (suit in listOf(Suit.HEARTS, Suit.CLUBS, Suit.DIAMONDS)) {
            val cards = bySuit[suit].orEmpty()
            if (cards.isEmpty() && spades.size >= 2) {
                estimate += 0.75
            } else if (cards.size == 1 && spades.size >= 3) {
                estimate += 0.45
            }
            if (cards.any { it.rank == Rank.ACE }) estimate += 0.95
            if (cards.any { it.rank == Rank.KING } && cards.size >= 2) estimate += 0.7
            if (cards.any { it.rank == Rank.QUEEN } && cards.size >= 3) estimate += 0.35
        }

        if (spades.any { it.rank == Rank.ACE }) estimate += 1.0
        if (spades.any { it.rank == Rank.KING }) estimate += 0.85
        if (spades.any { it.rank == Rank.QUEEN }) estimate += 0.7
        if (spades.any { it.rank == Rank.JACK }) estimate += 0.45
        if (spades.size > 3) {
            estimate += (spades.size - 3) * 0.65
        }

        val hasHighSpade = spades.any { it.rank.value >= Rank.QUEEN.value }
        val hasSideAce = hand.any { it.suit != Suit.SPADES && it.rank == Rank.ACE }
        val rounded = estimate.roundToInt()

        if (rounded == 0 && !hasHighSpade && !hasSideAce && spades.size <= 2) {
            return 0
        }

        val clamped = rounded.coerceIn(1, 13)
        if (mode == GameMode.PARTNERSHIP_2V2) {
            val partnerSeat = (seatIndex + 2) % 4
            val partnerBid = existingBids.getOrElse(partnerSeat) { -1 }
            if (partnerBid >= 0) {
                val maxSafe = (13 - partnerBid).coerceAtLeast(1)
                return clamped.coerceAtMost(maxSafe)
            }
        }
        return clamped
    }

    fun chooseBotCard(
        hand: List<Card>,
        currentTrick: List<TrickPlay>,
        spadesBroken: Boolean,
        seatIndex: Int,
        seatBids: List<Int>,
        seatTricks: List<Int>,
        mode: GameMode,
    ): Card {
        val leadSuit = currentTrick.firstOrNull()?.card?.suit
        val legal = legalCards(hand, leadSuit, spadesBroken)
        if (legal.size == 1) return legal.first()

        val myBid = seatBids.getOrElse(seatIndex) { 1 }
        val isNil = myBid == 0
        val teamSeats = seatsForTeam(teamForSeat(seatIndex, mode), mode)
        val teamBid = teamSeats.sumOf { seatBids.getOrElse(it) { 0 }.coerceAtLeast(0) }
        val teamTricks = teamSeats.sumOf { seatTricks.getOrElse(it) { 0 } }
        val teamAlreadyMetBid = teamBid > 0 && teamTricks >= teamBid

        // Leading a trick
        if (currentTrick.isEmpty()) {
            if (isNil || teamAlreadyMetBid) {
                // Lead lowest non-spade card from longest suit to shed safely
                return legal.minWith(compareBy<Card> { it.suit == Suit.SPADES }.thenBy { it.rank.value })
            }
            // Lead non-spade Ace if we hold one
            val sideAce = legal.firstOrNull { it.suit != Suit.SPADES && it.rank == Rank.ACE }
            if (sideAce != null) return sideAce

            // Lead King of a short side suit if Ace not held, or high Spade if broken & dominant
            val highSpade = legal.filter { it.suit == Suit.SPADES }.maxByOrNull { it.rank.value }
            if (spadesBroken && highSpade != null && highSpade.rank.value >= Rank.KING.value) {
                return highSpade
            }

            val sideKing = legal.filter { it.suit != Suit.SPADES && it.rank == Rank.KING }.firstOrNull()
            if (sideKing != null) return sideKing

            return legal.minWith(compareBy<Card> { it.suit == Suit.SPADES }.thenBy { it.rank.value })
        }

        // Following a trick
        val currentWinner = determineTrickWinner(currentTrick)
        val partnerSeat = if (mode == GameMode.PARTNERSHIP_2V2) (seatIndex + 2) % 4 else -1
        val partnerCurrentlyWinning = partnerSeat != -1 && currentWinner.seatIndex == partnerSeat
        val isLastToPlay = currentTrick.size == mode.seatCount - 1

        val winningCandidates = legal.filter { candidate ->
            beats(candidate, currentWinner.card, leadSuit!!)
        }
        val losingCandidates = legal.filter { candidate ->
            !beats(candidate, currentWinner.card, leadSuit!!)
        }

        if (isNil) {
            // Dump the highest losing card safely; if forced to win, win as cheaply as possible
            return losingCandidates.maxWithOrNull(compareBy<Card> { it.suit == Suit.SPADES }.thenBy { it.rank.value })
                ?: winningCandidates.minBy { it.rank.value }
        }

        if (partnerCurrentlyWinning) {
            val partnerStrong = currentWinner.card.suit == Suit.SPADES ||
                currentWinner.card.rank.value >= Rank.KING.value
            if (isLastToPlay || partnerStrong || teamAlreadyMetBid) {
                return losingCandidates.minWithOrNull(compareBy<Card> { it.suit == Suit.SPADES }.thenBy { it.rank.value })
                    ?: legal.minBy { it.rank.value }
            }
        }

        if (teamAlreadyMetBid) {
            return losingCandidates.maxWithOrNull(compareBy<Card> { it.suit != Suit.SPADES }.thenBy { it.rank.value })
                ?: winningCandidates.minBy { it.rank.value }
        }

        if (winningCandidates.isNotEmpty()) {
            // Prefer winning with lead suit cheaply before spending a Spade trump
            return winningCandidates.minWith(
                compareBy<Card> { it.suit == Suit.SPADES && leadSuit != Suit.SPADES }
                    .thenBy { it.rank.value }
            )
        }

        // Cannot win: discard lowest non-spade from shortest suit
        val suitCounts = hand.groupingBy { it.suit }.eachCount()
        return legal.minWith(
            compareBy<Card> { it.suit == Suit.SPADES }
                .thenBy { it.rank.value }
                .thenBy { suitCounts[it.suit] ?: 13 }
        )
    }

    private fun beats(candidate: Card, currentWinning: Card, leadSuit: Suit): Boolean {
        if (candidate.suit == Suit.SPADES && currentWinning.suit != Suit.SPADES) return true
        if (candidate.suit != Suit.SPADES && currentWinning.suit == Suit.SPADES) return false
        if (candidate.suit == currentWinning.suit) return candidate.rank.value > currentWinning.rank.value
        return candidate.suit == leadSuit && currentWinning.suit != leadSuit && currentWinning.suit != Suit.SPADES
    }
}
