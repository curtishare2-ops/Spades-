package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.example.ui.theme.LocalSpadesColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClubHomeScreen(
    viewModel: ClubViewModel,
    onPlaySolo: (GameMode, Int) -> Unit,
    onOpenMatch: (String) -> Unit,
) {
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

    BackHandler(enabled = selectedTab != 0) {
        selectedTab = 0
    }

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
                        Text(
                            text = when (selectedTab) {
                                0 -> "Spades Club"
                                1 -> "Friends"
                                else -> "Club Card"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            },
            bottomBar = {
                if (!isWide) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == 0) Icons.Filled.Style else Icons.Outlined.Style,
                                    contentDescription = stringResource(R.string.tab_play),
                                )
                            },
                            label = { Text(stringResource(R.string.tab_play)) },
                            modifier = Modifier.testTag("nav_tab_tables"),
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == 1) Icons.Filled.Groups else Icons.Outlined.Groups,
                                    contentDescription = stringResource(R.string.tab_friends),
                                )
                            },
                            label = {
                                Text(
                                    if (pendingIncomingCount > 0) "Friends ($pendingIncomingCount)"
                                    else stringResource(R.string.tab_friends)
                                )
                            },
                            modifier = Modifier.testTag("nav_tab_friends"),
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == 2) Icons.Filled.Person else Icons.Outlined.Person,
                                    contentDescription = stringResource(R.string.tab_profile),
                                )
                            },
                            label = { Text(stringResource(R.string.tab_profile)) },
                            modifier = Modifier.testTag("nav_tab_profile"),
                        )
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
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

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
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
                            onJoinInvite = { roomCode ->
                                viewModel.joinMatch(roomCode, onOpenMatch)
                            },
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
    val spadesColors = LocalSpadesColors.current
    var soloMode by remember { mutableStateOf(GameMode.PARTNERSHIP_2V2) }
    var soloTarget by remember { mutableIntStateOf(250) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 640.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(20.dp)),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_club_banner),
                    contentDescription = "Club tabletop banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                                    spadesColors.feltDeep.copy(alpha = 0.3f),
                                )
                            )
                        )
                        .padding(18.dp),
                ) {
                    Column(modifier = Modifier.align(Alignment.CenterStart)) {
                        Text(
                            text = "Take a Seat",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Challenge smart bots solo or host a live table with friends.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
        }

        // Single Player Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.SmartToy, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text("Single Player vs Bot", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = soloMode == GameMode.PARTNERSHIP_2V2,
                            onClick = { soloMode = GameMode.PARTNERSHIP_2V2 },
                            label = { Text("2v2 Partnership") },
                            modifier = Modifier.weight(1f).testTag("home_solo_2v2"),
                        )
                        FilterChip(
                            selected = soloMode == GameMode.DUEL_1V1,
                            onClick = { soloMode = GameMode.DUEL_1V1 },
                            label = { Text("1v1 Duel") },
                            modifier = Modifier.weight(1f).testTag("home_solo_1v1"),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(250, 500).forEach { pts ->
                            FilterChip(
                                selected = soloTarget == pts,
                                onClick = { soloTarget = pts },
                                label = { Text("Target $pts") },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Button(
                        onClick = { onPlaySolo(soloMode, soloTarget) },
                        modifier = Modifier.fillMaxWidth().testTag("home_start_solo_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(stringResource(R.string.play_solo_offline))
                    }
                }
            }
        }

        // Multiplayer Actions Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onOpenCreateTable,
                    modifier = Modifier.weight(1f).height(50.dp).testTag("create_table_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.create_table), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onOpenJoinByCode,
                    modifier = Modifier.weight(1f).height(50.dp).testTag("join_room_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Join Code", maxLines = 1)
                }
            }
        }

        item {
            Text(
                text = "Your Tables & Invites",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        when (matchesState) {
            is UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(
                            text = matchesState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
            is UiState.Success -> {
                val activeMatches = matchesState.data
                if (activeMatches.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Style,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(34.dp),
                                )
                                Text("No active friend tables yet", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Create a table or ask a friend for their 6-character room code.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(activeMatches, key = { it.roomCode }) { match ->
                        val isMember = currentUserId in match.memberUids
                        val status = MatchStatus.fromRaw(match.status)
                        val mode = GameMode.fromNameSafe(match.mode)
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = "Table ${match.roomCode} • ${mode.title}",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = match.lastActionNote.ifBlank { status.name },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${match.memberUids.size}/${mode.seatCount} seated • ${status.name}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                if (isMember) {
                                    FilledTonalButton(
                                        onClick = { onOpenMatch(match.roomCode) },
                                        modifier = Modifier.testTag("open_match_${match.roomCode}"),
                                    ) {
                                        Text(if (status == MatchStatus.FINISHED) "View" else "Enter")
                                    }
                                } else {
                                    Button(
                                        onClick = { onJoinInvite(match.roomCode) },
                                        modifier = Modifier.testTag("accept_invite_${match.roomCode}"),
                                    ) {
                                        Text("Join")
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
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 640.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // My Friend Code card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Your Friend Code", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = profile?.friendCode ?: "Loading…",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (profile != null) {
                        FilledTonalButton(
                            onClick = { onCopyCode(profile.friendCode) },
                            modifier = Modifier.testTag("copy_my_friend_code"),
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.copy_code))
                        }
                    }
                }
            }
        }

        // Find Friend Search Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Find Friends", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text(stringResource(R.string.find_friends_hint)) },
                        singleLine = true,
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
                    Button(
                        onClick = { viewModel.searchFriend(query) },
                        enabled = !isSearching && query.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().testTag("friend_lookup_submit"),
                    ) {
                        if (isSearching) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Search Player")
                        }
                    }

                    searchResult?.let { found ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(found.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text("Code: ${found.friendCode}", style = MaterialTheme.typography.labelSmall)
                                }
                                Button(
                                    onClick = { viewModel.sendFriendRequest(found) },
                                    modifier = Modifier.testTag("send_friend_request_button"),
                                ) {
                                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.send_friend_request))
                                }
                            }
                        }
                    }

                    searchMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (incoming.isNotEmpty()) {
            item {
                Text("Incoming Requests", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            items(incoming, key = { it.id }) { req ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(req.fromDisplayName, style = MaterialTheme.typography.titleMedium)
                            Text("Code: ${req.fromFriendCode}", style = MaterialTheme.typography.labelSmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconButton(
                                onClick = { viewModel.respondToRequest(req.id, accept = false) },
                                modifier = Modifier.testTag("decline_req_${req.id}"),
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Decline", tint = MaterialTheme.colorScheme.error)
                            }
                            FilledTonalButton(
                                onClick = { viewModel.respondToRequest(req.id, accept = true) },
                                modifier = Modifier.testTag("accept_req_${req.id}"),
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Accept")
                            }
                        }
                    }
                }
            }
        }

        if (sent.isNotEmpty()) {
            item {
                Text("Pending Sent", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(sent, key = { it.id }) { req ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(req.toDisplayName, style = MaterialTheme.typography.titleMedium)
                            Text("Awaiting acceptance • ${req.toFriendCode}", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = { viewModel.removeFriend(req.id) }) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel request")
                        }
                    }
                }
            }
        }

        item {
            Text("Friends (${friends.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
        }

        if (friends.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(34.dp))
                        Text("No friends added yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Share your Friend Code or search by your friend's Google Email above.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(friends, key = { it.id }) { req ->
                val isFromMe = req.fromUserId == viewModel.currentUserId
                val friendUid = if (isFromMe) req.toUserId else req.fromUserId
                val friendName = if (isFromMe) req.toDisplayName else req.fromDisplayName
                val friendCode = if (isFromMe) req.toFriendCode else req.fromFriendCode
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(friendName, style = MaterialTheme.typography.titleMedium)
                            Text("Code: $friendCode", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            FilledTonalButton(
                                onClick = { onInviteFriend(friendUid) },
                                modifier = Modifier.testTag("invite_friend_$friendUid"),
                            ) {
                                Text("Play")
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
    val profile = (profileState as? UiState.Success)?.data
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 560.dp)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(52.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Column {
                        Text(
                            text = profile?.displayName ?: "Club Member",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        profile?.email?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (profile != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Friend Code: ${profile.friendCode}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        TextButton(onClick = { onCopyCode(profile.friendCode) }) {
                            Text(stringResource(R.string.copy_code))
                        }
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("Solo Wins", "${profile?.soloWins ?: 0}", Modifier.weight(1f))
            StatTile("Online Wins", "${profile?.multiplayerWins ?: 0}", Modifier.weight(1f))
            StatTile("Games", "${profile?.gamesPlayed ?: 0}", Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.weight(1f))

        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button"),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.sign_out), color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CreateTableDialog(
    onDismiss: () -> Unit,
    onCreate: (GameMode, Int) -> Unit,
) {
    var mode by remember { mutableStateOf(GameMode.PARTNERSHIP_2V2) }
    var target by remember { mutableIntStateOf(250) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.create_table), style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Select table format (empty seats can be filled with bots).", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChip(
                        selected = mode == GameMode.PARTNERSHIP_2V2,
                        onClick = { mode = GameMode.PARTNERSHIP_2V2 },
                        label = { Text("2v2") },
                        modifier = Modifier.weight(1f),
                    )
                    FilterChip(
                        selected = mode == GameMode.DUEL_1V1,
                        onClick = { mode = GameMode.DUEL_1V1 },
                        label = { Text("1v1") },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(250, 500).forEach { pts ->
                        FilterChip(
                            selected = target == pts,
                            onClick = { target = pts },
                            label = { Text("To $pts") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(mode, target) },
                modifier = Modifier.testTag("confirm_create_table"),
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun JoinRoomDialog(
    onDismiss: () -> Unit,
    onJoin: (String) -> Unit,
) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.join_table), style = MaterialTheme.typography.headlineSmall) },
        text = {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.uppercase() },
                label = { Text("Room Code (e.g. SP7K2M)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("join_room_code_input"),
            )
        },
        confirmButton = {
            Button(
                onClick = { onJoin(code) },
                enabled = code.trim().length >= 4,
                modifier = Modifier.testTag("confirm_join_room"),
            ) {
                Text("Join")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

private fun copyToClipboard(context: Context, label: String, value: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
}
