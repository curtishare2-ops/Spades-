package com.example.data

import android.content.Context
import com.example.R
import com.example.spades.Card
import com.example.spades.GameMode
import com.example.spades.SpadesEngine
import com.example.spades.Suit
import com.example.spades.TrickPlay
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import kotlin.random.Random

class SpadesRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun deriveFriendCode(uid: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray())
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val chars = (0 until 6).map { idx ->
            alphabet[(digest[idx].toInt() and 0xFF) % alphabet.length]
        }.joinToString("")
        return "SC$chars"
    }

    fun hashEmail(email: String): String {
        val normalized = email.trim().lowercase()
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    suspend fun ensureUserProfile(): Result<UserProfile> {
        var currentPath = "users"
        return try {
            val user = auth.currentUser ?: error("Not signed in")
            val uid = user.uid
            currentPath = "users/$uid"
            val userRef = db.collection("users").document(uid)
            val existing = userRef.get().await()
            val displayName = (user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore('@')
                ?: "Spades Player").take(50)
            val email = user.email?.take(120)

            val profile = if (existing.exists()) {
                val parsed = existing.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(userId = uid)
                if (parsed.displayName != displayName || (email != null && parsed.email != email)) {
                    val updates = buildMap<String, Any> {
                        put("displayName", displayName)
                        if (email != null) put("email", email)
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    userRef.update(updates).await()
                }
                parsed.copy(id = uid, displayName = displayName, email = email ?: parsed.email)
            } else {
                val friendCode = deriveFriendCode(uid)
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", displayName)
                    put("friendCode", friendCode)
                    if (email != null) put("email", email)
                    put("soloWins", 0)
                    put("multiplayerWins", 0)
                    put("gamesPlayed", 0)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                userRef.set(payload).await()
                UserProfile(
                    id = uid,
                    userId = uid,
                    displayName = displayName,
                    friendCode = friendCode,
                    email = email,
                )
            }

            // Upsert zero-PII friend_codes lookup
            val codeRef = db.collection("friend_codes").document(profile.friendCode)
            currentPath = codeRef.path
            val codeSnap = codeRef.get().await()
            if (!codeSnap.exists()) {
                codeRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to profile.displayName,
                        "friendCode" to profile.friendCode,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else if (codeSnap.getString("displayName") != profile.displayName) {
                codeRef.update(
                    mapOf(
                        "displayName" to profile.displayName,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            // Upsert zero-PII SHA-256 email_lookup if email is available
            if (!email.isNullOrBlank()) {
                val emailHash = hashEmail(email)
                val emailRef = db.collection("email_lookup").document(emailHash)
                currentPath = emailRef.path
                val emailSnap = emailRef.get().await()
                if (!emailSnap.exists()) {
                    emailRef.set(
                        mapOf(
                            "userId" to uid,
                            "displayName" to profile.displayName,
                            "friendCode" to profile.friendCode,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                } else if (emailSnap.getString("displayName") != profile.displayName) {
                    emailRef.update(
                        mapOf(
                            "displayName" to profile.displayName,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }

            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun recordGameResult(solo: Boolean, won: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val updates = buildMap<String, Any> {
                put("gamesPlayed", FieldValue.increment(1L))
                if (won) {
                    if (solo) put("soloWins", FieldValue.increment(1L))
                    else put("multiplayerWins", FieldValue.increment(1L))
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun findPlayer(query: String): Result<PlayerLookup?> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return Result.success(null)
        val uid = requireUserId()
        val isEmail = trimmed.contains("@")
        val path = if (isEmail) {
            "email_lookup/${hashEmail(trimmed)}"
        } else {
            val normalizedCode = trimmed.uppercase().replace(Regex("[^A-Z0-9_-]"), "")
            if (normalizedCode.isEmpty()) return Result.success(null)
            "friend_codes/$normalizedCode"
        }
        return try {
            val snap = db.document(path).get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                val entry = snap.toObject(PlayerLookup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (entry?.userId == uid) {
                    Result.failure(IllegalArgumentException("That's your own friend code!"))
                } else {
                    Result.success(entry)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeFriendRequests(userId: String): Flow<List<FriendRequest>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "friend_requests"
        emitAll(
            db.collection("friend_requests")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FriendRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendFriendRequest(
        fromProfile: UserProfile,
        target: PlayerLookup,
    ): Result<Unit> {
        val uid = requireUserId()
        if (target.userId == uid) {
            return Result.failure(IllegalArgumentException("Cannot add yourself as a friend"))
        }
        val pair = listOf(uid, target.userId).sorted()
        val requestId = "${pair[0]}_${pair[1]}"
        val path = "friend_requests/$requestId"
        return try {
            val ref = db.collection("friend_requests").document(requestId)
            val existing = ref.get().await()
            if (existing.exists()) {
                val status = existing.getString("status")
                if (status == FriendRequestStatus.DECLINED.name) {
                    ref.delete().await()
                } else {
                    return Result.failure(
                        IllegalStateException(
                            if (status == FriendRequestStatus.ACCEPTED.name) "You are already friends!"
                            else "A friend request is already pending."
                        )
                    )
                }
            }
            val payload = mapOf(
                "fromUserId" to uid,
                "fromDisplayName" to fromProfile.displayName.take(50),
                "fromFriendCode" to fromProfile.friendCode,
                "toUserId" to target.userId,
                "toDisplayName" to target.displayName.take(50),
                "toFriendCode" to target.friendCode,
                "memberUids" to listOf(uid, target.userId),
                "status" to FriendRequestStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToFriendRequest(requestId: String, accept: Boolean): Result<Unit> {
        val path = "friend_requests/$requestId"
        return try {
            requireUserId()
            require(requestId.isNotBlank()) { "Request ID must not be blank" }
            val nextStatus = if (accept) FriendRequestStatus.ACCEPTED.name else FriendRequestStatus.DECLINED.name
            db.collection("friend_requests").document(requestId)
                .update(
                    mapOf(
                        "status" to nextStatus,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFriendship(requestId: String): Result<Unit> {
        val path = "friend_requests/$requestId"
        return try {
            requireUserId()
            require(requestId.isNotBlank()) { "Request ID must not be blank" }
            db.collection("friend_requests").document(requestId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeMyMatches(userId: String): Flow<List<SpadesMatch>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "matches"
        emitAll(
            db.collection("matches")
                .whereArrayContains("visibleToUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SpadesMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMatch(matchId: String): Flow<SpadesMatch?> = flow {
        val uid = requireUserId()
        require(matchId.isNotBlank()) { "Match ID must not be blank" }
        val path = "matches/$matchId"
        emitAll(
            db.collection("matches").document(matchId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(SpadesMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createMatch(
        hostProfile: UserProfile,
        mode: GameMode,
        targetScore: Int,
        invitedFriendUid: String? = null,
    ): Result<String> {
        val uid = requireUserId()
        val roomCode = generateRoomCode()
        val path = "matches/$roomCode"
        return try {
            val seatCount = mode.seatCount
            val seatUids = MutableList(seatCount) { idx -> if (idx == 0) uid else "OPEN" }
            val seatNames = MutableList(seatCount) { idx ->
                if (idx == 0) hostProfile.displayName.take(40) else "Open Seat ${idx + 1}"
            }
            val invited = if (!invitedFriendUid.isNullOrBlank() && invitedFriendUid != uid) {
                listOf(invitedFriendUid)
            } else emptyList()
            val visibleTo = (listOf(uid) + invited).distinct()
            val handsMap = (0 until seatCount).associate { it.toString() to emptyList<String>() }

            val payload = mapOf(
                "roomCode" to roomCode,
                "hostId" to uid,
                "mode" to mode.name,
                "targetScore" to targetScore,
                "status" to MatchStatus.WAITING.name,
                "memberUids" to listOf(uid),
                "invitedUids" to invited,
                "visibleToUids" to visibleTo,
                "seatUids" to seatUids,
                "seatNames" to seatNames,
                "seatBids" to List(seatCount) { -1 },
                "seatTricks" to List(seatCount) { 0 },
                "teamScores" to listOf(0, 0),
                "teamBags" to listOf(0, 0),
                "hands" to handsMap,
                "currentTrickSeatIndices" to emptyList<Int>(),
                "currentTrickCards" to emptyList<String>(),
                "lastTrickCards" to emptyList<String>(),
                "lastTrickWinnerSeat" to -1,
                "dealerSeat" to 0,
                "turnSeat" to 1 % seatCount,
                "roundNumber" to 1,
                "spadesBroken" to false,
                "winnerTeam" to -1,
                "lastActionNote" to "${hostProfile.displayName} opened table $roomCode",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("matches").document(roomCode).set(payload).await()
            Result.success(roomCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinMatchByCode(roomCodeInput: String, myName: String): Result<String> {
        val uid = requireUserId()
        val roomCode = roomCodeInput.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "")
        if (roomCode.length < 4) {
            return Result.failure(IllegalArgumentException("Enter a valid room code"))
        }
        val path = "matches/$roomCode"
        return try {
            val ref = db.collection("matches").document(roomCode)
            val snap = ref.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("Room $roomCode not found"))
            }
            val match = snap.toObject(SpadesMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Invalid room data"))

            if (uid in match.memberUids) {
                return Result.success(roomCode)
            }
            if (match.status != MatchStatus.WAITING.name) {
                return Result.failure(IllegalStateException("Match $roomCode has already started"))
            }
            val openSeatIndex = match.seatUids.indexOfFirst { it == "OPEN" }
            if (openSeatIndex == -1) {
                return Result.failure(IllegalStateException("Table $roomCode is already full"))
            }
            val updatedSeatUids = match.seatUids.toMutableList().apply { this[openSeatIndex] = uid }
            val updatedSeatNames = match.seatNames.toMutableList().apply {
                this[openSeatIndex] = myName.ifBlank { "Player" }.take(40)
            }
            val updatedMembers = (match.memberUids + uid).distinct()
            val updatedVisible = (match.visibleToUids + uid).distinct()

            ref.update(
                mapOf(
                    "memberUids" to updatedMembers,
                    "visibleToUids" to updatedVisible,
                    "seatUids" to updatedSeatUids,
                    "seatNames" to updatedSeatNames,
                    "lastActionNote" to "${myName.ifBlank { "Player" }.take(30)} joined seat ${openSeatIndex + 1}",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(roomCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun inviteFriendToMatch(match: SpadesMatch, friendUid: String, friendName: String): Result<Unit> {
        val uid = requireUserId()
        val path = "matches/${match.roomCode}"
        return try {
            check(match.hostId == uid) { "Only the host can send table invites" }
            val updatedInvited = (match.invitedUids + friendUid).distinct().take(10)
            val updatedVisible = (match.visibleToUids + friendUid).distinct().take(14)
            db.collection("matches").document(match.roomCode).update(
                mapOf(
                    "invitedUids" to updatedInvited,
                    "visibleToUids" to updatedVisible,
                    "lastActionNote" to "Invited ${friendName.take(30)} to the table",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startMatchFromLobby(match: SpadesMatch): Result<Unit> {
        val uid = requireUserId()
        val path = "matches/${match.roomCode}"
        return try {
            check(match.hostId == uid) { "Only the host can start the match" }
            val mode = GameMode.fromNameSafe(match.mode)
            val updatedSeatUids = match.seatUids.mapIndexed { idx, s ->
                if (s == "OPEN") "BOT_$idx" else s
            }
            val updatedSeatNames = match.seatNames.mapIndexed { idx, name ->
                if (match.seatUids.getOrNull(idx) == "OPEN") {
                    val botNumber = match.seatUids.take(idx + 1).count { it == "OPEN" }
                    "Bot $botNumber"
                } else name
            }
            val hands = SpadesEngine.dealHands(mode)
            val handsMap = hands.mapIndexed { idx, cards -> idx.toString() to cards.map { it.code } }.toMap()
            val firstTurn = 1 % mode.seatCount

            db.collection("matches").document(match.roomCode).update(
                mapOf(
                    "status" to MatchStatus.BIDDING.name,
                    "seatUids" to updatedSeatUids,
                    "seatNames" to updatedSeatNames,
                    "seatBids" to List(mode.seatCount) { -1 },
                    "seatTricks" to List(mode.seatCount) { 0 },
                    "hands" to handsMap,
                    "dealerSeat" to 0,
                    "turnSeat" to firstTurn,
                    "roundNumber" to 1,
                    "spadesBroken" to false,
                    "lastActionNote" to "Cards dealt • ${updatedSeatNames[firstTurn]} bids first",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitMatchBid(match: SpadesMatch, seatIndex: Int, bid: Int): Result<Unit> {
        requireUserId()
        val path = "matches/${match.roomCode}"
        return try {
            val mode = GameMode.fromNameSafe(match.mode)
            val updatedBids = match.seatBids.toMutableList().apply { this[seatIndex] = bid.coerceIn(0, 13) }
            val allBid = updatedBids.none { it < 0 }
            val leadSeat = (match.dealerSeat + 1) % mode.seatCount
            val nextStatus = if (allBid) MatchStatus.PLAYING.name else MatchStatus.BIDDING.name
            val nextTurn = if (allBid) leadSeat else (seatIndex + 1) % mode.seatCount
            val bidLabel = if (bid == 0) "Nil" else bid.toString()
            val note = if (allBid) {
                "${match.seatNames[seatIndex]} bid $bidLabel • ${match.seatNames[nextTurn]} leads"
            } else {
                "${match.seatNames[seatIndex]} bid $bidLabel"
            }

            db.collection("matches").document(match.roomCode).update(
                mapOf(
                    "status" to nextStatus,
                    "seatBids" to updatedBids,
                    "turnSeat" to nextTurn,
                    "lastActionNote" to note.take(140),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitMatchCard(match: SpadesMatch, seatIndex: Int, card: Card): Result<Unit> {
        requireUserId()
        val path = "matches/${match.roomCode}"
        return try {
            val mode = GameMode.fromNameSafe(match.mode)
            val seatKey = seatIndex.toString()
            val updatedSeatHand = match.hands[seatKey].orEmpty().filterNot { it == card.code }
            val updatedHands = match.hands.toMutableMap().apply { put(seatKey, updatedSeatHand) }
            val updatedSpadesBroken = match.spadesBroken || card.suit == Suit.SPADES
            val trickSeatIndices = match.currentTrickSeatIndices + seatIndex
            val trickCardCodes = match.currentTrickCards + card.code

            if (trickCardCodes.size < mode.seatCount) {
                val nextTurn = (seatIndex + 1) % mode.seatCount
                db.collection("matches").document(match.roomCode).update(
                    mapOf(
                        "hands" to updatedHands,
                        "spadesBroken" to updatedSpadesBroken,
                        "currentTrickSeatIndices" to trickSeatIndices,
                        "currentTrickCards" to trickCardCodes,
                        "turnSeat" to nextTurn,
                        "lastActionNote" to "${match.seatNames[seatIndex]} played ${card.displayName}".take(140),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                val trickPlays = trickSeatIndices.zip(trickCardCodes).mapNotNull { (s, code) ->
                    Card.fromCode(code)?.let { TrickPlay(s, it) }
                }
                val winningPlay = SpadesEngine.determineTrickWinner(trickPlays)
                val winnerSeat = winningPlay.seatIndex
                val updatedTricks = match.seatTricks.toMutableList().apply { this[winnerSeat] = this[winnerSeat] + 1 }
                val roundFinished = updatedHands.values.all { it.isEmpty() }

                if (roundFinished) {
                    val summary = SpadesEngine.scoreRound(
                        mode = mode,
                        seatBids = match.seatBids,
                        seatTricks = updatedTricks,
                        currentTeamScores = match.teamScores,
                        currentTeamBags = match.teamBags,
                        roundNumber = match.roundNumber,
                    )
                    val newScores = summary.teamDeltas.map { it.newTotalScore }
                    val newBags = summary.teamDeltas.map { it.newBags }
                    val winnerTeam = SpadesEngine.determineMatchWinner(newScores, match.targetScore)
                    val nextStatus = if (winnerTeam != -1) MatchStatus.FINISHED.name else MatchStatus.ROUND_OVER.name

                    db.collection("matches").document(match.roomCode).update(
                        mapOf(
                            "status" to nextStatus,
                            "hands" to updatedHands,
                            "spadesBroken" to updatedSpadesBroken,
                            "seatTricks" to updatedTricks,
                            "teamScores" to newScores,
                            "teamBags" to newBags,
                            "currentTrickSeatIndices" to emptyList<Int>(),
                            "currentTrickCards" to emptyList<String>(),
                            "lastTrickCards" to trickCardCodes,
                            "lastTrickWinnerSeat" to winnerSeat,
                            "turnSeat" to winnerSeat,
                            "winnerTeam" to winnerTeam,
                            "lastActionNote" to "${match.seatNames[winnerSeat]} won the round's final trick!".take(140),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                } else {
                    db.collection("matches").document(match.roomCode).update(
                        mapOf(
                            "hands" to updatedHands,
                            "spadesBroken" to updatedSpadesBroken,
                            "seatTricks" to updatedTricks,
                            "currentTrickSeatIndices" to emptyList<Int>(),
                            "currentTrickCards" to emptyList<String>(),
                            "lastTrickCards" to trickCardCodes,
                            "lastTrickWinnerSeat" to winnerSeat,
                            "turnSeat" to winnerSeat,
                            "lastActionNote" to "${match.seatNames[winnerSeat]} won trick with ${winningPlay.card.displayName}".take(140),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startNextMatchRound(match: SpadesMatch): Result<Unit> {
        requireUserId()
        val path = "matches/${match.roomCode}"
        return try {
            val mode = GameMode.fromNameSafe(match.mode)
            val nextDealer = (match.dealerSeat + 1) % mode.seatCount
            val firstTurn = (nextDealer + 1) % mode.seatCount
            val hands = SpadesEngine.dealHands(mode)
            val handsMap = hands.mapIndexed { idx, cards -> idx.toString() to cards.map { it.code } }.toMap()

            db.collection("matches").document(match.roomCode).update(
                mapOf(
                    "status" to MatchStatus.BIDDING.name,
                    "seatBids" to List(mode.seatCount) { -1 },
                    "seatTricks" to List(mode.seatCount) { 0 },
                    "hands" to handsMap,
                    "currentTrickSeatIndices" to emptyList<Int>(),
                    "currentTrickCards" to emptyList<String>(),
                    "lastTrickCards" to emptyList<String>(),
                    "lastTrickWinnerSeat" to -1,
                    "dealerSeat" to nextDealer,
                    "turnSeat" to firstTurn,
                    "roundNumber" to match.roundNumber + 1,
                    "spadesBroken" to false,
                    "lastActionNote" to "Round ${match.roundNumber + 1} dealt • ${match.seatNames[firstTurn]} bids",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelWaitingMatch(matchId: String): Result<Unit> {
        val path = "matches/$matchId"
        return try {
            requireUserId()
            db.collection("matches").document(matchId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Atomically removes the current user from an unstarted (WAITING) lobby.
     * - Non-host: vacates their seat and removes them from member/visibility lists.
     * - Host with other seated humans: transfers hostId to the next seated human and notifies remaining players.
     * - Sole host: deletes the WAITING room document.
     */
    suspend fun leaveWaitingMatch(roomCode: String): Result<LeaveLobbyOutcome> {
        val path = "matches/$roomCode"
        return try {
            val uid = requireUserId()
            val ref = db.collection("matches").document(roomCode)
            val outcome = db.runTransaction { transaction ->
                val snap = transaction.get(ref)
                if (!snap.exists()) {
                    return@runTransaction LeaveLobbyOutcome.ClosedRoom
                }
                val current = snap.toObject(SpadesMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: return@runTransaction LeaveLobbyOutcome.ClosedRoom

                if (current.status != MatchStatus.WAITING.name) {
                    return@runTransaction LeaveLobbyOutcome.MatchAlreadyStarted
                }
                if (uid !in current.memberUids) {
                    return@runTransaction LeaveLobbyOutcome.LeftTable
                }

                val leavingSeatIndex = current.seatUids.indexOf(uid)
                val leavingFirstName = current.seatNames
                    .getOrNull(leavingSeatIndex)
                    ?.trim()
                    ?.split(Regex("\\s+"))
                    ?.firstOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: "Player"

                val remainingMembers = current.memberUids.filterNot { it == uid }
                val updatedSeatUids = current.seatUids.map { seatUid ->
                    if (seatUid == uid) "OPEN" else seatUid
                }
                val updatedSeatNames = current.seatNames.mapIndexed { idx, name ->
                    if (current.seatUids.getOrNull(idx) == uid) "Open Seat ${idx + 1}" else name
                }

                if (uid == current.hostId) {
                    if (remainingMembers.isEmpty()) {
                        transaction.delete(ref)
                        LeaveLobbyOutcome.ClosedRoom
                    } else {
                        val newHostUid = current.seatUids.firstOrNull { it in remainingMembers }
                            ?: remainingMembers.first()
                        val newHostSeat = current.seatUids.indexOf(newHostUid)
                        val newHostFirstName = current.seatNames
                            .getOrNull(newHostSeat)
                            ?.trim()
                            ?.split(Regex("\\s+"))
                            ?.firstOrNull()
                            ?.takeIf { it.isNotBlank() }
                            ?: "Player"
                        val updatedVisible = (current.visibleToUids.filterNot { it == uid } + remainingMembers).distinct()
                        transaction.update(
                            ref,
                            mapOf(
                                "hostId" to newHostUid,
                                "memberUids" to remainingMembers,
                                "visibleToUids" to updatedVisible,
                                "seatUids" to updatedSeatUids,
                                "seatNames" to updatedSeatNames,
                                "lastActionNote" to "$leavingFirstName left • $newHostFirstName is now host".take(140),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                        LeaveLobbyOutcome.TransferredHost(newHostFirstName)
                    }
                } else {
                    val updatedVisible = (current.visibleToUids.filterNot { it == uid } + remainingMembers).distinct()
                    transaction.update(
                        ref,
                        mapOf(
                            "memberUids" to remainingMembers,
                            "visibleToUids" to updatedVisible,
                            "seatUids" to updatedSeatUids,
                            "seatNames" to updatedSeatNames,
                            "lastActionNote" to "$leavingFirstName left the table".take(140),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    LeaveLobbyOutcome.LeftTable
                }
            }.await()
            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val suffix = (1..4).map { chars[Random.nextInt(chars.length)] }.joinToString("")
        return "SP$suffix"
    }
}

sealed class LeaveLobbyOutcome {
    data object LeftTable : LeaveLobbyOutcome()
    data class TransferredHost(val newHostFirstName: String) : LeaveLobbyOutcome()
    data object ClosedRoom : LeaveLobbyOutcome()
    data object MatchAlreadyStarted : LeaveLobbyOutcome()
}
