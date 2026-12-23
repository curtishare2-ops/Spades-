package com.example

import com.example.spades.Card
import com.example.spades.GameMode
import com.example.spades.Rank
import com.example.spades.SpadesEngine
import com.example.spades.Suit
import com.example.spades.TrickPlay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SpadesEngineTest {

    @Test
    fun dealHands_deals13UniqueCardsPerSeat() {
        val hands2v2 = SpadesEngine.dealHands(GameMode.PARTNERSHIP_2V2, Random(42))
        assertEquals(4, hands2v2.size)
        assertTrue(hands2v2.all { it.size == 13 })
        assertEquals(52, hands2v2.flatten().toSet().size)

        val hands1v1 = SpadesEngine.dealHands(GameMode.DUEL_1V1, Random(7))
        assertEquals(2, hands1v1.size)
        assertTrue(hands1v1.all { it.size == 13 })
        assertEquals(26, hands1v1.flatten().toSet().size)
    }

    @Test
    fun legalCards_cannotLeadSpadeUntilBrokenUnlessOnlySpades() {
        val mixedHand = listOf(
            Card(Rank.ACE, Suit.SPADES),
            Card(Rank.KING, Suit.HEARTS),
            Card(Rank.FOUR, Suit.CLUBS),
        )
        val legalBeforeBroken = SpadesEngine.legalCards(mixedHand, leadSuit = null, spadesBroken = false)
        assertFalse(legalBeforeBroken.any { it.suit == Suit.SPADES })
        assertEquals(2, legalBeforeBroken.size)

        val legalAfterBroken = SpadesEngine.legalCards(mixedHand, leadSuit = null, spadesBroken = true)
        assertEquals(3, legalAfterBroken.size)

        val onlySpades = listOf(Card(Rank.TWO, Suit.SPADES), Card(Rank.ACE, Suit.SPADES))
        val legalOnlySpades = SpadesEngine.legalCards(onlySpades, leadSuit = null, spadesBroken = false)
        assertEquals(2, legalOnlySpades.size)
    }

    @Test
    fun determineTrickWinner_spadeBeatsHigherLeadSuit() {
        val trick = listOf(
            TrickPlay(0, Card(Rank.ACE, Suit.HEARTS)),
            TrickPlay(1, Card(Rank.TWO, Suit.SPADES)),
            TrickPlay(2, Card(Rank.KING, Suit.HEARTS)),
            TrickPlay(3, Card(Rank.QUEEN, Suit.DIAMONDS)),
        )
        val winner = SpadesEngine.determineTrickWinner(trick)
        assertEquals(1, winner.seatIndex)
    }

    @Test
    fun scoreRound_awardsOvertricksWithoutPenaltyAndSetsMissedBids() {
        val summary = SpadesEngine.scoreRound(
            mode = GameMode.PARTNERSHIP_2V2,
            seatBids = listOf(0, 4, 5, 3),
            seatTricks = listOf(0, 4, 7, 2),
            currentTeamScores = listOf(100, 120),
            currentTeamBags = listOf(8, 2),
            roundNumber = 3,
        )
        val team0 = summary.teamDeltas[0]
        // Team 0: Nil succeeded (+100), bid 5 made 7 (+52, no bag penalty even with 8 prior bags)
        assertEquals(100, team0.nilBonusOrPenalty)
        assertEquals(0, team0.bagPenalty)
        assertEquals(152, team0.roundPoints)
        assertEquals(252, team0.newTotalScore)
        assertEquals(0, team0.newBags)

        val team1 = summary.teamDeltas[1]
        // Team 1: Bid 7 made 6 -> -70 points, no bag penalty
        assertEquals(0, team1.bagPenalty)
        assertEquals(-70, team1.roundPoints)
        assertEquals(50, team1.newTotalScore)
        assertEquals(0, team1.newBags)
    }

    @Test
    fun botChoosesValidBidAndLegalCard() {
        val hands = SpadesEngine.dealHands(GameMode.PARTNERSHIP_2V2, Random(99))
        val bid = SpadesEngine.chooseBotBid(hands[1], GameMode.PARTNERSHIP_2V2, 1, listOf(-1, -1, -1, -1))
        assertTrue(bid in 0..13)

        val card = SpadesEngine.chooseBotCard(
            hand = hands[1],
            currentTrick = listOf(TrickPlay(0, hands[0].first())),
            spadesBroken = false,
            seatIndex = 1,
            seatBids = listOf(3, bid, 3, 3),
            seatTricks = listOf(0, 0, 0, 0),
            mode = GameMode.PARTNERSHIP_2V2,
        )
        assertTrue(
            SpadesEngine.canPlayCard(card, hands[1], hands[0].first().suit, spadesBroken = false)
        )
    }
}
