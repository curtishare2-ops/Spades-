package com.example.spades

enum class Suit(val code: Char, val symbol: String, val displayOrder: Int, val isRed: Boolean) {
    SPADES('S', "♠", 0, false),
    HEARTS('H', "♥", 1, true),
    CLUBS('C', "♣", 2, false),
    DIAMONDS('D', "♦", 3, true);

    companion object {
        fun fromCode(c: Char): Suit? = entries.firstOrNull { it.code == c }
    }
}

enum class Rank(val code: Char, val value: Int, val label: String) {
    TWO('2', 2, "2"),
    THREE('3', 3, "3"),
    FOUR('4', 4, "4"),
    FIVE('5', 5, "5"),
    SIX('6', 6, "6"),
    SEVEN('7', 7, "7"),
    EIGHT('8', 8, "8"),
    NINE('9', 9, "9"),
    TEN('T', 10, "10"),
    JACK('J', 11, "J"),
    QUEEN('Q', 12, "Q"),
    KING('K', 13, "K"),
    ACE('A', 14, "A");

    companion object {
        fun fromCode(c: Char): Rank? = entries.firstOrNull { it.code == c }
    }
}

data class Card(
    val rank: Rank,
    val suit: Suit,
) : Comparable<Card> {
    val code: String get() = "${rank.code}${suit.code}"

    val displayName: String get() = "${rank.label}${suit.symbol}"

    override fun compareTo(other: Card): Int {
        if (suit != other.suit) return suit.displayOrder.compareTo(other.suit.displayOrder)
        return other.rank.value.compareTo(rank.value)
    }

    companion object {
        fun fromCode(raw: String): Card? {
            if (raw.length != 2) return null
            val rank = Rank.fromCode(raw[0]) ?: return null
            val suit = Suit.fromCode(raw[1]) ?: return null
            return Card(rank, suit)
        }
    }
}

enum class GameMode(val title: String, val subtitle: String, val seatCount: Int) {
    DUEL_1V1("1v1 Head-to-Head", "You vs 1 rival • 13 tricks", 2),
    PARTNERSHIP_2V2("2v2 Partnership", "Classic 4-player teams • 13 tricks", 4);

    companion object {
        fun fromNameSafe(raw: String): GameMode =
            entries.firstOrNull { it.name == raw } ?: PARTNERSHIP_2V2
    }
}

enum class RoundPhase {
    BIDDING,
    PLAYING,
    ROUND_OVER,
    MATCH_OVER,
}

data class TrickPlay(
    val seatIndex: Int,
    val card: Card,
)

data class TeamRoundDelta(
    val teamIndex: Int,
    val bidTotal: Int,
    val tricksWon: Int,
    val roundPoints: Int,
    val nilBonusOrPenalty: Int,
    val bagPenalty: Int,
    val newTotalScore: Int,
    val newBags: Int,
)

data class RoundSummary(
    val roundNumber: Int,
    val teamDeltas: List<TeamRoundDelta>,
)

data class SoloGameState(
    val mode: GameMode = GameMode.PARTNERSHIP_2V2,
    val targetScore: Int = 250,
    val phase: RoundPhase = RoundPhase.BIDDING,
    val roundNumber: Int = 1,
    val seatNames: List<String> = listOf("You", "West Bot", "North Bot", "East Bot"),
    val hands: List<List<Card>> = emptyList(),
    val seatBids: List<Int> = listOf(-1, -1, -1, -1),
    val seatTricks: List<Int> = listOf(0, 0, 0, 0),
    val teamScores: List<Int> = listOf(0, 0),
    val teamBags: List<Int> = listOf(0, 0),
    val currentTrick: List<TrickPlay> = emptyList(),
    val lastTrick: List<TrickPlay> = emptyList(),
    val lastTrickWinnerSeat: Int = -1,
    val dealerSeat: Int = 0,
    val turnSeat: Int = 1,
    val spadesBroken: Boolean = false,
    val winnerTeam: Int = -1,
    val statusBanner: String = "Place your bid",
    val lastRoundSummary: RoundSummary? = null,
)
