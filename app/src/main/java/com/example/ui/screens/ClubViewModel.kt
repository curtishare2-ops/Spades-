package com.example.ui.screens

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FriendRequest
import com.example.data.FriendRequestStatus
import com.example.data.LeaveLobbyOutcome
import com.example.data.PlayerLookup
import com.example.data.SpadesMatch
import com.example.data.SpadesRepository
import com.example.data.UserProfile
import com.example.spades.Card
import com.example.spades.GameMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class ClubViewModel(
    private val repository: SpadesRepository,
    val currentUserId: String,
) : ViewModel() {

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error -> emit(UiState.Error(unwrapFirestoreMessage(error, "Failed to load profile"))) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val friendRequestsState: StateFlow<UiState<List<FriendRequest>>> = repository.observeFriendRequests(currentUserId)
        .map<List<FriendRequest>, UiState<List<FriendRequest>>> { UiState.Success(it) }
        .catch { error -> emit(UiState.Error(unwrapFirestoreMessage(error, "Failed to load friends"))) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val matchesState: StateFlow<UiState<List<SpadesMatch>>> = repository.observeMyMatches(currentUserId)
        .map<List<SpadesMatch>, UiState<List<SpadesMatch>>> { UiState.Success(it) }
        .catch { error -> emit(UiState.Error(unwrapFirestoreMessage(error, "Failed to load tables"))) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    private val _searchResult = MutableStateFlow<PlayerLookup?>(null)
    val searchResult: StateFlow<PlayerLookup?> = _searchResult.asStateFlow()

    private val _searchMessage = MutableStateFlow<String?>(null)
    val searchMessage: StateFlow<String?> = _searchMessage.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _actionFeedback = MutableStateFlow<String?>(null)
    val actionFeedback: StateFlow<String?> = _actionFeedback.asStateFlow()

    init {
        viewModelScope.launch {
            val res = repository.ensureUserProfile()
            res.onFailure { e ->
                _actionFeedback.value = e.localizedMessage ?: "Unable to sync profile"
            }
        }
    }

    fun clearFeedback() {
        _actionFeedback.value = null
    }

    fun searchFriend(query: String) {
        viewModelScope.launch {
            _isSearching.value = true
            _searchMessage.value = null
            _searchResult.value = null
            repository.findPlayer(query).fold(
                onSuccess = { lookup ->
                    _searchResult.value = lookup
                    if (lookup == null && query.isNotBlank()) {
                        _searchMessage.value = "No player found for \"$query\". Ask them for their Friend Code or Google Email."
                    }
                },
                onFailure = { e ->
                    _searchMessage.value = e.localizedMessage ?: "Search failed"
                },
            )
            _isSearching.value = false
        }
    }

    fun sendFriendRequest(target: PlayerLookup) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.sendFriendRequest(profile, target).fold(
                onSuccess = {
                    _actionFeedback.value = "Friend request sent to ${target.displayName}"
                    _searchResult.value = null
                    _searchMessage.value = null
                },
                onFailure = { e ->
                    _actionFeedback.value = e.localizedMessage ?: "Could not send request"
                },
            )
        }
    }

    fun respondToRequest(requestId: String, accept: Boolean) {
        viewModelScope.launch {
            repository.respondToFriendRequest(requestId, accept).fold(
                onSuccess = {
                    _actionFeedback.value = if (accept) "Friend added!" else "Request declined"
                },
                onFailure = { e ->
                    _actionFeedback.value = e.localizedMessage ?: "Action failed"
                },
            )
        }
    }

    fun removeFriend(requestId: String) {
        viewModelScope.launch {
            repository.removeFriendship(requestId).fold(
                onSuccess = { _actionFeedback.value = "Removed from friends" },
                onFailure = { e -> _actionFeedback.value = e.localizedMessage ?: "Could not remove friend" },
            )
        }
    }

    fun createMultiplayerMatch(
        mode: GameMode,
        targetScore: Int,
        invitedFriendUid: String? = null,
        onMatchCreated: (String) -> Unit,
    ) {
        val profile = (profileState.value as? UiState.Success)?.data ?: run {
            _actionFeedback.value = "Profile is still syncing, please try again."
            return
        }
        viewModelScope.launch {
            repository.createMatch(profile, mode, targetScore, invitedFriendUid).fold(
                onSuccess = { roomCode -> onMatchCreated(roomCode) },
                onFailure = { e -> _actionFeedback.value = e.localizedMessage ?: "Failed to create table" },
            )
        }
    }

    fun joinMatch(roomCode: String, onJoined: (String) -> Unit) {
        val profile = (profileState.value as? UiState.Success)?.data
        val myName = profile?.displayName ?: "Player"
        viewModelScope.launch {
            repository.joinMatchByCode(roomCode, myName).fold(
                onSuccess = { code -> onJoined(code) },
                onFailure = { e -> _actionFeedback.value = e.localizedMessage ?: "Could not join room" },
            )
        }
    }

    fun recordSoloWin(won: Boolean) {
        viewModelScope.launch {
            repository.recordGameResult(solo = true, won = won)
        }
    }

    fun recordMultiplayerWin(won: Boolean) {
        viewModelScope.launch {
            repository.recordGameResult(solo = false, won = won)
        }
    }

    fun observeSingleMatch(matchId: String) = repository.observeMatch(matchId)
        .map<SpadesMatch?, UiState<SpadesMatch?>> { UiState.Success(it) }
        .catch { error -> emit(UiState.Error(unwrapFirestoreMessage(error, "Failed to sync table"))) }

    fun inviteFriendToMatch(match: SpadesMatch, friendUid: String, friendName: String) {
        viewModelScope.launch {
            repository.inviteFriendToMatch(match, friendUid, friendName).fold(
                onSuccess = { _actionFeedback.value = "Invited $friendName to ${match.roomCode}" },
                onFailure = { e -> _actionFeedback.value = e.localizedMessage ?: "Invite failed" },
            )
        }
    }

    fun startMatchFromLobby(match: SpadesMatch) {
        viewModelScope.launch {
            repository.startMatchFromLobby(match).onFailure { e ->
                _actionFeedback.value = e.localizedMessage ?: "Unable to start match"
            }
        }
    }

    fun submitMatchBid(match: SpadesMatch, seatIndex: Int, bid: Int) {
        viewModelScope.launch {
            repository.submitMatchBid(match, seatIndex, bid).onFailure { e ->
                _actionFeedback.value = e.localizedMessage ?: "Bid failed"
            }
        }
    }

    fun submitMatchCard(match: SpadesMatch, seatIndex: Int, card: Card) {
        viewModelScope.launch {
            repository.submitMatchCard(match, seatIndex, card).onFailure { e ->
                _actionFeedback.value = e.localizedMessage ?: "Card play failed"
            }
        }
    }

    fun startNextMatchRound(match: SpadesMatch) {
        viewModelScope.launch {
            repository.startNextMatchRound(match).onFailure { e ->
                _actionFeedback.value = e.localizedMessage ?: "Could not deal next round"
            }
        }
    }

    fun cancelWaitingMatch(matchId: String, onCancelled: () -> Unit) {
        viewModelScope.launch {
            repository.cancelWaitingMatch(matchId).fold(
                onSuccess = { onCancelled() },
                onFailure = { e -> _actionFeedback.value = e.localizedMessage ?: "Could not close table" },
            )
        }
    }

    fun leaveWaitingMatch(roomCode: String, onComplete: (left: Boolean) -> Unit) {
        viewModelScope.launch {
            repository.leaveWaitingMatch(roomCode).fold(
                onSuccess = { outcome ->
                    _actionFeedback.value = when (outcome) {
                        is LeaveLobbyOutcome.ClosedRoom -> "Table $roomCode closed"
                        is LeaveLobbyOutcome.TransferredHost -> "Left table $roomCode • ${outcome.newHostFirstName} is now host"
                        is LeaveLobbyOutcome.LeftTable -> "Left table $roomCode"
                        is LeaveLobbyOutcome.MatchAlreadyStarted -> null
                    }
                    onComplete(true)
                },
                onFailure = { e ->
                    _actionFeedback.value = e.localizedMessage ?: "Could not leave table"
                    onComplete(false)
                },
            )
        }
    }

    fun acceptedFriends(): List<FriendSummary> {
        val requests = (friendRequestsState.value as? UiState.Success)?.data.orEmpty()
        return requests
            .filter { FriendRequestStatus.fromRaw(it.status) == FriendRequestStatus.ACCEPTED }
            .map { req ->
                if (req.fromUserId == currentUserId) {
                    FriendSummary(req.id, req.toUserId, req.toDisplayName, req.toFriendCode)
                } else {
                    FriendSummary(req.id, req.fromUserId, req.fromDisplayName, req.fromFriendCode)
                }
            }
    }

    private fun unwrapFirestoreMessage(error: Throwable, fallback: String): String {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, fallback, rootError)
        return rootError.localizedMessage ?: fallback
    }

    private companion object {
        const val TAG = "ClubViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}

data class FriendSummary(
    val requestId: String,
    val userId: String,
    val displayName: String,
    val friendCode: String,
)
