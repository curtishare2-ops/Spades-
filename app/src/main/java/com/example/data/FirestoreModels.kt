package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val friendCode: String = "",
    val email: String? = null,
    val soloWins: Int = 0,
    val multiplayerWins: Int = 0,
    val gamesPlayed: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PlayerLookup(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val friendCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class FriendRequestStatus {
    PENDING,
    ACCEPTED,
    DECLINED;

    companion object {
        fun fromRaw(raw: String): FriendRequestStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class FriendRequest(
    @DocumentId val id: String = "",
    val fromUserId: String = "",
    val fromDisplayName: String = "",
    val fromFriendCode: String = "",
    val toUserId: String = "",
    val toDisplayName: String = "",
    val toFriendCode: String = "",
    val memberUids: List<String> = emptyList(),
    val status: String = FriendRequestStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class MatchStatus {
    WAITING,
    BIDDING,
    PLAYING,
    ROUND_OVER,
    FINISHED;

    companion object {
        fun fromRaw(raw: String): MatchStatus =
            entries.firstOrNull { it.name == raw } ?: WAITING
    }
}

@Keep
@IgnoreExtraProperties
data class SpadesMatch(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val hostId: String = "",
    val mode: String = "PARTNERSHIP_2V2",
    val targetScore: Int = 250,
    val status: String = MatchStatus.WAITING.name,
    val memberUids: List<String> = emptyList(),
    val invitedUids: List<String> = emptyList(),
    val visibleToUids: List<String> = emptyList(),
    val seatUids: List<String> = emptyList(),
    val seatNames: List<String> = emptyList(),
    val seatBids: List<Int> = emptyList(),
    val seatTricks: List<Int> = emptyList(),
    val teamScores: List<Int> = listOf(0, 0),
    val teamBags: List<Int> = listOf(0, 0),
    val hands: Map<String, List<String>> = emptyMap(),
    val currentTrickSeatIndices: List<Int> = emptyList(),
    val currentTrickCards: List<String> = emptyList(),
    val lastTrickCards: List<String> = emptyList(),
    val lastTrickWinnerSeat: Int = -1,
    val dealerSeat: Int = 0,
    val turnSeat: Int = 0,
    val roundNumber: Int = 1,
    val spadesBroken: Boolean = false,
    val winnerTeam: Int = -1,
    val lastActionNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
