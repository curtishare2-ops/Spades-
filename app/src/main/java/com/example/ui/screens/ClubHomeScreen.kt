package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.signOut
import com.example.data.FriendRequest
import com.example.data.FriendRequestStatus
import com.example.data.MatchStatus
import com.example.data.SpadesMatch
import com.example.data.UserProfile
import com.example.spades.GameMode
import com.example.ui.components.CartoonAnimal
import com.example.ui.components.CartoonAnimalAvatar
import com.example.ui.components.CartoonButton
import com.example.ui.components.CartoonCard
import com.example.ui.components.CartoonPillChip
import com.example.ui.theme.LocalSpadesColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClubHomeScreen(
    viewModel: ClubViewModel,
    onPlaySolo: (GameMode, Int) -> Unit,
    onOpenMatch: (String) -> Unit,
) {
    val colors = LocalSpadesColors.current
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val requestsState by viewModel.friendRequestsState.collectAsStateWithLifecycle()
    val matchesState by viewModel.matchesState.collectAsStateWithLifecycle()
    val actionFeedback by viewModel.actionFeedback.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateTableDialog by remember { mutableStateOf(false) }
    var showJoinRoomDialog by remember { mutableStateOf(false) }
    var preselectedInviteFriendUid by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    BackHandler(enabled = selectedTab != 0) { selectedTab = 0 }

    LaunchedEffect(actionFeedback) {
        val msg = actionFeedback ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    val pendingIncomingCount = (requestsState as? UiState.Success)?.data
        ?.count { it.toUserId == viewModel.currentUserId && FriendRequestStatus.fromRaw(it.status) == FriendRequestStatus.PENDING }
        ?: 0

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 700.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = when (selectedTab) {
                                    0 -> "Spades Club"
                                    1 -> "Friends"
                                    else -> "Club Card"
                                },
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.cartoonInk,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = colors.goldSoft,
                    ),
                )
            },
            bottomBar = {
                if (!isWide) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.border(
                            width = 2.dp,
                            color = colors.cartoonInk,
                        ),
                    ) {
                        val itemColors = NavigationBarItemDefaults.colors(
                            selectedIconColor = colors.cartoonInk,
                            selectedTextColor = colors.cartoonInk,
                            indicatorColor = colors.goldAccent,
                            unselectedIconColor = colors.inkMuted,
                            unselectedTextColor = colors.inkMuted,
                        )
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            colors = itemColors,
                            icon = { Icon(if (selectedTab == 0) Icons.Filled.Style else Icons.Outlined.Style, stringResource(R.string.tab_play)) },
                            label = { Text(stringResource(R.string.tab_play), style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.testTag("nav_tab_tables"),
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            colors = itemColors,
                            icon = { Icon(if (selectedTab == 1) Icons.Filled.Groups else Icons.Outlined.Groups, stringResource(R.string.tab_friends)) },
                            label = {
                                Text(
                                    if (pendingIncomingCount > 0) "Friends ($pendingIncomingCount)"
                                    else stringResource(R.string.tab_friends),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            modifier = Modifier.testTag("nav_tab_friends"),
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            colors = itemColors,
                            icon = { Icon(if (selectedTab == 2) Icons.Filled.Person else Icons.Outlined.Person, stringResource(R.string.tab_profile)) },
                            label = { Text(stringResource(R.string.tab_profile), style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.testTag("nav_tab_profile"),
                        )
                    }
                }
            },
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (isWide) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        NavigationRailItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = { Icon(if (selectedTab == 0) Icons.Filled.Style else Icons.Outlined.Style, null) },
                            label = { Text(stringResource(R.string.tab_play)) },
                        )
                        NavigationRailItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = { Icon(if (selectedTab == 1) Icons.Filled.Groups else Icons.Outlined.Groups, null) },
                            label = { Text(stringResource(R.string.tab_friends)) },
                        )
                        NavigationRailItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            icon = { Icon(if (selectedTab == 2) Icons.Filled.Person else Icons.Outlined.Person, null) },
                            label = { Text(stringResource(R.string.tab_profile)) },
                        )
                    }
                }

                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    when (selectedTab) {
                        0 -> TablesTabContent(
                            matchesState = matchesState,
                            currentUserId = viewModel.currentUserId,
                            onPlaySolo = onPlaySolo,
                            onOpenCreateTable = {
                                preselectedInviteFriendUid = null
                                showCreateTableDialog = true
                            },
                            onOpenJoinByCode = { showJoinRoomDialog = true },
                            onOpenMatch = onOpenMatch,
                            onJoinInvite = { roomCode -> viewModel.joinMatch(roomCode, onOpenMatch) },
                        )
                        1 -> FriendsTabContent(
                            viewModel = viewModel,
                            profileState = profileState,
                            requestsState = requestsState,
                            onCopyCode = { code ->
                                copyToClipboard(context, "Friend Code", code)
                                scope.launch { snackbarHostState.showSnackbar("Copied Friend Code $code") }
                            },
                            onInviteFriend = { friendUid ->
                                preselectedInviteFriendUid = friendUid
                                showCreateTableDialog = true
                            },
                        )
                        else -> ProfileTabContent(
                            profileState = profileState,
                            onCopyCode = { code ->
                                copyToClipboard(context, "Friend Code", code)
                                scope.launch { snackbarHostState.showSnackbar("Copied Friend Code $code") }
                            },
                            onSignOut = {
                                val cm = CredentialManager.create(context)
                                signOut(cm, scope)
                            },
                        )
                    }
                }
            }
        }
    }

    if (showCreateTableDialog) {
        CreateTableDialog(
            onDismiss = { showCreateTableDialog = false },
            onCreate = { mode, target ->
                showCreateTableDialog = false
                viewModel.createMultiplayerMatch(mode, target, preselectedInviteFriendUid, onOpenMatch)
            },
        )
    }

    if (showJoinRoomDialog) {
        JoinRoomDialog(
            onDismiss = { showJoinRoomDialog = false },
            onJoin = { code ->
                showJoinRoomDialog = false
                viewModel.joinMatch(code, onOpenMatch)
            },
        )
    }
}

@Composable
private fun TablesTabContent(
    matchesState: UiState<List<SpadesMatch>>,
    currentUserId: String,
    onPlaySolo: (GameMode, Int) -> Unit,
    onOpenCreateTable: () -> Unit,
    onOpenJoinByCode: () -> Unit,
    onOpenMatch: (String) -> Unit,
    onJoinInvite: (String) -> Unit,
) {
    val colors = LocalSpadesColors.current
    var soloMode by remember { mutableStateOf(GameMode.PARTNERSHIP_2V2) }
    var soloTarget by remember { mutableIntStateOf(250) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 640.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(2.5.dp, colors.cartoonInk, RoundedCornerShape(22.dp)),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_cartoon_hero),
                    contentDescription = "Sunny cartoon Spades table",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(colors.cartoonInk.copy(alpha = 0.72f), Color.Transparent)
                            )
                        )
                        .padding(18.dp),
                ) {
                    Column(modifier = Modifier.align(Alignment.CenterStart)) {
                        Text(
                            text = "Let's Play!",
                            style = MaterialTheme.typography.displaySmall.copy(fontSize = 30.sp),
                            color = colors.goldAccent,
                        )
                        Text(
                            text = "Play bots solo or invite friends to your table.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                        )
                    }
                }
            }
        }

        item {
            CartoonCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.SmartToy, contentDescription = null, tint = colors.greenDark)
                    Text("Single Player vs Bots", style = MaterialTheme.typography.titleLarge)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    CartoonPillChip(
                        text = "2v2 Teams",
                        selected = soloMode == GameMode.PARTNERSHIP_2V2,
                        onClick = { soloMode = GameMode.PARTNERSHIP_2V2 },
                        selectedColor = colors.skyAccent,
                        modifier = Modifier.weight(1f).testTag("home_solo_2v2"),
                    )
                    CartoonPillChip(
                        text = "1v1 Duel",
                        selected = soloMode == GameMode.DUEL_1V1,
                        onClick = { soloMode = GameMode.DUEL_1V1 },
                        selectedColor = colors.skyAccent,
                        modifier = Modifier.weight(1f).testTag("home_solo_1v1"),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(250, 500).forEach { pts ->
                        CartoonPillChip(
                            text = "To $pts pts",
                            selected = soloTarget == pts,
                            onClick = { soloTarget = pts },
                            selectedColor = colors.goldAccent,
                            selectedTextColor = colors.cartoonInk,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                CartoonButton(
                    onClick = { onPlaySolo(soloMode, soloTarget) },
                    containerColor = colors.greenAccent,
                    shadowColor = colors.greenDark,
                    contentColor = Color.White,
                    modifier = Modifier.fillMaxWidth().testTag("home_start_solo_button"),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Text("  " + stringResource(R.string.play_solo_offline), style = MaterialTheme.typography.titleMedium, color = Color.White)
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CartoonButton(
                    onClick = onOpenCreateTable,
                    containerColor = colors.goldAccent,
                    shadowColor = colors.goldDark,
                    modifier = Modifier.weight(1f).testTag("create_table_button"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Host Table", style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                CartoonButton(
                    onClick = onOpenJoinByCode,
                    containerColor = colors.skyAccent,
                    shadowColor = colors.skyDark,
                    contentColor = Color.White,
                    modifier = Modifier.weight(1f).testTag("join_room_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Join Code", style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1)
                }
            }
        }

        item {
            Text(
                text = "Your Tables & Invites",
                style = MaterialTheme.typography.titleLarge,
                color = colors.cartoonInk,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        when (matchesState) {
            is UiState.Loading -> item {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.greenAccent)
                }
            }
            is UiState.Error -> item {
                CartoonCard(containerColor = colors.coralSoft, borderColor = colors.coralDark) {
                    Text(matchesState.message, color = colors.coralDark, style = MaterialTheme.typography.bodyLarge)
                }
            }
            is UiState.Success -> {
                val activeMatches = matchesState.data
                if (activeMatches.isEmpty()) {
                    item {
                        CartoonCard(containerColor = colors.cardIvory) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Outlined.Style, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.size(34.dp))
                                Text("No friend tables yet!", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Tap Host Table or ask a friend for their room code.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.inkMuted,
                                )
                            }
                        }
                    }
                } else {
                    items(activeMatches, key = { it.roomCode }) { match ->
                        val isMember = currentUserId in match.memberUids
                        val status = MatchStatus.fromRaw(match.status)
                        val mode = GameMode.fromNameSafe(match.mode)
                        CartoonCard(contentPadding = PaddingValues(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Table ${match.roomCode} • ${mode.title}", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = match.lastActionNote.ifBlank { status.name },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${match.memberUids.size}/${mode.seatCount} seated • ${status.name}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.skyDark,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                if (isMember) {
                                    CartoonButton(
                                        onClick = { onOpenMatch(match.roomCode) },
                                        containerColor = colors.greenAccent,
                                        shadowColor = colors.greenDark,
                                        contentColor = Color.White,
                                        modifier = Modifier.testTag("open_match_${match.roomCode}"),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    ) {
                                        Text(if (status == MatchStatus.FINISHED) "View" else "Enter", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                    }
                                } else {
                                    CartoonButton(
                                        onClick = { onJoinInvite(match.roomCode) },
                                        containerColor = colors.goldAccent,
                                        shadowColor = colors.goldDark,
                                        modifier = Modifier.testTag("accept_invite_${match.roomCode}"),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    ) {
                                        Text("Join", style = MaterialTheme.typography.labelLarge)
                                    }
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
private fun FriendsTabContent(
    viewModel: ClubViewModel,
    profileState: UiState<UserProfile?>,
    requestsState: UiState<List<FriendRequest>>,
    onCopyCode: (String) -> Unit,
    onInviteFriend: (String) -> Unit,
) {
    val colors = LocalSpadesColors.current
    val searchResult by viewModel.searchResult.collectAsStateWithLifecycle()
    val searchMessage by viewModel.searchMessage.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

    val profile = (profileState as? UiState.Success)?.data
    val requests = (requestsState as? UiState.Success)?.data.orEmpty()
    val incoming = requests.filter {
        it.toUserId == viewModel.currentUserId && FriendRequestStatus.fromRaw(it.status) == FriendRequestStatus.PENDING
    }
    val sent = requests.filter {
        it.fromUserId == viewModel.currentUserId && FriendRequestStatus.fromRaw(it.status) == FriendRequestStatus.PENDING
    }
    val friends = requests.filter {
        FriendRequestStatus.fromRaw(it.status) == FriendRequestStatus.ACCEPTED
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 640.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            CartoonCard(containerColor = colors.goldSoft, contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Your Friend Code", style = MaterialTheme.typography.labelLarge, color = colors.inkMuted)
                        Text(
                            text = profile?.friendCode ?: "Loading…",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.cartoonInk,
                        )
                    }
                    if (profile != null) {
                        CartoonButton(
                            onClick = { onCopyCode(profile.friendCode) },
                            containerColor = colors.cardIvory,
                            shadowColor = colors.creamShadow,
                            modifier = Modifier.testTag("copy_my_friend_code"),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.copy_code), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        item {
            CartoonCard(contentPadding = PaddingValues(16.dp)) {
                Text("Find Friends", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.find_friends_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("friend_search_input"),
                    trailingIcon = {
                        IconButton(
                            onClick = { viewModel.searchFriend(query) },
                            enabled = !isSearching && query.isNotBlank(),
                            modifier = Modifier.testTag("friend_search_button"),
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Search friend")
                        }
                    },
                )
                CartoonButton(
                    onClick = { viewModel.searchFriend(query) },
                    enabled = !isSearching && query.isNotBlank(),
                    containerColor = colors.skyAccent,
                    shadowColor = colors.skyDark,
                    contentColor = Color.White,
                    modifier = Modifier.fillMaxWidth().testTag("friend_lookup_submit"),
                ) {
                    if (isSearching) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Text("Search Player", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }

                searchResult?.let { found ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.greenSoft,
                        border = BorderStroke(2.dp, colors.cartoonInk),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                CartoonAnimalAvatar(CartoonAnimal.forSeat(found.userId, 0, false), size = 40.dp, isTurn = false)
                                Column {
                                    Text(found.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text("Code: ${found.friendCode}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            CartoonButton(
                                onClick = { viewModel.sendFriendRequest(found) },
                                containerColor = colors.greenAccent,
                                shadowColor = colors.greenDark,
                                contentColor = Color.White,
                                modifier = Modifier.testTag("send_friend_request_button"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add", style = MaterialTheme.typography.labelLarge, color = Color.White)
                            }
                        }
                    }
                }

                searchMessage?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodyMedium, color = colors.inkMuted)
                }
            }
        }

        if (incoming.isNotEmpty()) {
            item { Text("Incoming Requests", style = MaterialTheme.typography.titleLarge) }
            items(incoming, key = { it.id }) { req ->
                CartoonCard(contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                            CartoonAnimalAvatar(CartoonAnimal.forSeat(req.fromUserId, 0, false), size = 40.dp, isTurn = false)
                            Column {
                                Text(req.fromDisplayName, style = MaterialTheme.typography.titleMedium)
                                Text("Code: ${req.fromFriendCode}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconButton(
                                onClick = { viewModel.respondToRequest(req.id, accept = false) },
                                modifier = Modifier.testTag("decline_req_${req.id}"),
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Decline", tint = colors.coralDark)
                            }
                            CartoonButton(
                                onClick = { viewModel.respondToRequest(req.id, accept = true) },
                                containerColor = colors.greenAccent,
                                shadowColor = colors.greenDark,
                                contentColor = Color.White,
                                modifier = Modifier.testTag("accept_req_${req.id}"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Accept", color = Color.White, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        if (sent.isNotEmpty()) {
            item { Text("Pending Sent", style = MaterialTheme.typography.titleMedium, color = colors.inkMuted) }
            items(sent, key = { it.id }) { req ->
                CartoonCard(containerColor = colors.cardIvory, contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(req.toDisplayName, style = MaterialTheme.typography.titleMedium)
                            Text("Waiting • ${req.toFriendCode}", style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
                        }
                        IconButton(onClick = { viewModel.removeFriend(req.id) }) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel request")
                        }
                    }
                }
            }
        }

        item { Text("Friends (${friends.size})", style = MaterialTheme.typography.titleLarge) }

        if (friends.isEmpty()) {
            item {
                CartoonCard {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Outlined.Groups, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.size(34.dp))
                        Text("No friends added yet!", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Share your Friend Code or search their Google Email above.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkMuted,
                        )
                    }
                }
            }
        } else {
            items(friends, key = { it.id }) { req ->
                val isFromMe = req.fromUserId == viewModel.currentUserId
                val friendUid = if (isFromMe) req.toUserId else req.fromUserId
                val friendName = if (isFromMe) req.toDisplayName else req.fromDisplayName
                val friendFirstName = friendName.trim().split(Regex("\\s+")).firstOrNull() ?: friendName
                val friendCode = if (isFromMe) req.toFriendCode else req.fromFriendCode
                CartoonCard(contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                            CartoonAnimalAvatar(CartoonAnimal.forSeat(friendUid, 0, false), size = 42.dp, isTurn = false)
                            Column {
                                Text(friendFirstName, style = MaterialTheme.typography.titleMedium)
                                Text("Code: $friendCode", style = MaterialTheme.typography.labelSmall, color = colors.inkMuted)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            CartoonButton(
                                onClick = { onInviteFriend(friendUid) },
                                containerColor = colors.goldAccent,
                                shadowColor = colors.goldDark,
                                modifier = Modifier.testTag("invite_friend_$friendUid"),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            ) {
                                Text("Play", style = MaterialTheme.typography.labelLarge)
                            }
                            IconButton(onClick = { viewModel.removeFriend(req.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove friend")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileTabContent(
    profileState: UiState<UserProfile?>,
    onCopyCode: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    val colors = LocalSpadesColors.current
    val profile = (profileState as? UiState.Success)?.data
    val myAnimal = CartoonAnimal.forSeat(profile?.userId ?: "HUMAN_YOU", 0, false)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 560.dp)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CartoonCard(containerColor = colors.goldSoft, contentPadding = PaddingValues(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CartoonAnimalAvatar(myAnimal, size = 64.dp, isTurn = false)
                Column {
                    Text(profile?.displayName ?: "Club Member", style = MaterialTheme.typography.headlineSmall)
                    profile?.email?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.inkMuted)
                    }
                }
            }
            if (profile != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Code: ${profile.friendCode}", style = MaterialTheme.typography.titleMedium)
                    CartoonButton(
                        onClick = { onCopyCode(profile.friendCode) },
                        containerColor = colors.cardIvory,
                        shadowColor = colors.creamShadow,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(stringResource(R.string.copy_code), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("Solo Wins", "${profile?.soloWins ?: 0}", colors.greenSoft, Modifier.weight(1f))
            StatTile("Online Wins", "${profile?.multiplayerWins ?: 0}", colors.skySoft, Modifier.weight(1f))
            StatTile("Games", "${profile?.gamesPlayed ?: 0}", colors.lavenderSoft, Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.weight(1f))

        CartoonButton(
            onClick = onSignOut,
            containerColor = colors.coralAccent,
            shadowColor = colors.coralDark,
            contentColor = Color.White,
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("sign_out_button"),
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = Color.White)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.sign_out), color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, bgColor: Color, modifier: Modifier = Modifier) {
    CartoonCard(
        modifier = modifier,
        containerColor = bgColor,
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(12.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(value, style = MaterialTheme.typography.headlineMedium)
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun CreateTableDialog(
    onDismiss: () -> Unit,
    onCreate: (GameMode, Int) -> Unit,
) {
    val colors = LocalSpadesColors.current
    var mode by remember { mutableStateOf(GameMode.PARTNERSHIP_2V2) }
    var target by remember { mutableIntStateOf(250) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = { Text(stringResource(R.string.create_table), style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Empty seats auto-fill with Bot 1, Bot 2, Bot 3.", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    CartoonPillChip("2v2", mode == GameMode.PARTNERSHIP_2V2, { mode = GameMode.PARTNERSHIP_2V2 }, modifier = Modifier.weight(1f))
                    CartoonPillChip("1v1", mode == GameMode.DUEL_1V1, { mode = GameMode.DUEL_1V1 }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(250, 500).forEach { pts ->
                        CartoonPillChip("To $pts", target == pts, { target = pts }, selectedColor = colors.goldAccent, selectedTextColor = colors.cartoonInk, modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = {
            CartoonButton(
                onClick = { onCreate(mode, target) },
                containerColor = colors.greenAccent,
                shadowColor = colors.greenDark,
                contentColor = Color.White,
                modifier = Modifier.testTag("confirm_create_table"),
            ) {
                Text("Create", color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun JoinRoomDialog(
    onDismiss: () -> Unit,
    onJoin: (String) -> Unit,
) {
    val colors = LocalSpadesColors.current
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = { Text(stringResource(R.string.join_table), style = MaterialTheme.typography.headlineSmall) },
        text = {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.uppercase() },
                label = { Text("Room Code (e.g. SP7K2M)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("join_room_code_input"),
            )
        },
        confirmButton = {
            CartoonButton(
                onClick = { onJoin(code) },
                enabled = code.trim().length >= 4,
                containerColor = colors.skyAccent,
                shadowColor = colors.skyDark,
                contentColor = Color.White,
                modifier = Modifier.testTag("confirm_join_room"),
            ) {
                Text("Join", color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun copyToClipboard(context: Context, label: String, value: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
}
