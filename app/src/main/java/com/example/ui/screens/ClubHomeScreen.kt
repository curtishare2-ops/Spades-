package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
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
import com.example.ui.components.PlayerAnimal
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.SpadeEmblemBadge
import com.example.ui.components.SpadesCard
import com.example.ui.components.SpadesHeroBanner
import com.example.ui.components.SpadesOutlinedButton
import com.example.ui.components.SpadesPrimaryButton
import com.example.ui.components.SpadesSegmentedChip
import com.example.ui.components.SpadesTonalButton
import com.example.ui.theme.LocalSpadesColors
import com.example.ui.theme.MonoCodeFamily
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SpadeEmblemBadge(size = 32.dp)
                            Text(
                                text = when (selectedTab) {
                                    0 -> stringResource(R.string.app_name)
                                    1 -> stringResource(R.string.tab_friends)
                                    else -> stringResource(R.string.tab_profile)
                                },
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            },
            bottomBar = {
                if (!isWide) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            tonalElevation = 0.dp,
                        ) {
                            val itemColors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                colors = itemColors,
                                icon = { Icon(if (selectedTab == 0) Icons.Filled.Style else Icons.Outlined.Style, stringResource(R.string.tab_play)) },
                                label = {
                                    Text(
                                        text = stringResource(R.string.tab_play),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                },
                                modifier = Modifier.testTag("nav_tab_tables"),
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                colors = itemColors,
                                icon = { Icon(if (selectedTab == 1) Icons.Filled.Groups else Icons.Outlined.Groups, stringResource(R.string.tab_friends)) },
                                label = {
                                    Text(
                                        text = if (pendingIncomingCount > 0) "Friends ($pendingIncomingCount)"
                                        else stringResource(R.string.tab_friends),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                },
                                modifier = Modifier.testTag("nav_tab_friends"),
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                colors = itemColors,
                                icon = { Icon(if (selectedTab == 2) Icons.Filled.Person else Icons.Outlined.Person, stringResource(R.string.tab_profile)) },
                                label = {
                                    Text(
                                        text = stringResource(R.string.tab_profile),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                },
                                modifier = Modifier.testTag("nav_tab_profile"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (isWide) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        val railColors = NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        NavigationRailItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            colors = railColors,
                            icon = { Icon(if (selectedTab == 0) Icons.Filled.Style else Icons.Outlined.Style, null) },
                            label = { Text(stringResource(R.string.tab_play), maxLines = 1, softWrap = false) },
                        )
                        NavigationRailItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            colors = railColors,
                            icon = { Icon(if (selectedTab == 1) Icons.Filled.Groups else Icons.Outlined.Groups, null) },
                            label = { Text(stringResource(R.string.tab_friends), maxLines = 1, softWrap = false) },
                        )
                        NavigationRailItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            colors = railColors,
                            icon = { Icon(if (selectedTab == 2) Icons.Filled.Person else Icons.Outlined.Person, null) },
                            label = { Text(stringResource(R.string.tab_profile), maxLines = 1, softWrap = false) },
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
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 640.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SpadesHeroBanner(height = 136.dp) {
                Column(
                    modifier = Modifier.align(Alignment.CenterStart).fillMaxWidth(0.70f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Ready to Play",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = "Practice against bots or host a live table.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        maxLines = 2,
                    )
                }
            }
        }

        item {
            SpadesCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.SmartToy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Solo vs Bots",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SpadesSegmentedChip(
                        text = "2v2 Teams",
                        selected = soloMode == GameMode.PARTNERSHIP_2V2,
                        onClick = { soloMode = GameMode.PARTNERSHIP_2V2 },
                        modifier = Modifier.weight(1f).testTag("home_solo_2v2"),
                    )
                    SpadesSegmentedChip(
                        text = "1v1 Duel",
                        selected = soloMode == GameMode.DUEL_1V1,
                        onClick = { soloMode = GameMode.DUEL_1V1 },
                        modifier = Modifier.weight(1f).testTag("home_solo_1v1"),
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    listOf(250, 500).forEach { pts ->
                        SpadesSegmentedChip(
                            text = "Play to $pts",
                            selected = soloTarget == pts,
                            onClick = { soloTarget = pts },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                SpadesPrimaryButton(
                    onClick = { onPlaySolo(soloMode, soloTarget) },
                    modifier = Modifier.fillMaxWidth().testTag("home_start_solo_button"),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.play_solo_offline),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SpadesTonalButton(
                    onClick = onOpenCreateTable,
                    containerColor = colors.goldContainer,
                    contentColor = colors.onGoldContainer,
                    modifier = Modifier.weight(1f).testTag("create_table_button"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Host Table",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                SpadesOutlinedButton(
                    onClick = onOpenJoinByCode,
                    modifier = Modifier.weight(1f).testTag("join_room_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Join Code",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        item {
            Text(
                text = "Your Tables",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        when (matchesState) {
            is UiState.Loading -> item {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> item {
                SpadesCard(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                ) {
                    Text(matchesState.message, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                }
            }
            is UiState.Success -> {
                val activeMatches = matchesState.data
                if (activeMatches.isEmpty()) {
                    item {
                        SpadesCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.Style,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(30.dp),
                                )
                                Text("No active tables", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Host a table or join with a friend's room code.",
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
                        SpadesCard(contentPadding = PaddingValues(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "Table ${match.roomCode} • ${mode.title}",
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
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
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                if (isMember) {
                                    SpadesPrimaryButton(
                                        onClick = { onOpenMatch(match.roomCode) },
                                        modifier = Modifier.testTag("open_match_${match.roomCode}"),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    ) {
                                        Text(
                                            text = if (status == MatchStatus.FINISHED) "View" else "Enter",
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                } else {
                                    SpadesTonalButton(
                                        onClick = { onJoinInvite(match.roomCode) },
                                        containerColor = colors.goldContainer,
                                        contentColor = colors.onGoldContainer,
                                        modifier = Modifier.testTag("accept_invite_${match.roomCode}"),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                    ) {
                                        Text(
                                            text = "Join",
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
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
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 640.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SpadesCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                borderColor = colors.goldAccent.copy(alpha = 0.35f),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Friend Code",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Text(
                            text = profile?.friendCode ?: "Loading…",
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoCodeFamily),
                            color = colors.goldAccent,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    if (profile != null) {
                        SpadesTonalButton(
                            onClick = { onCopyCode(profile.friendCode) },
                            modifier = Modifier.testTag("copy_my_friend_code"),
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.copy_code),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }

        item {
            SpadesCard {
                Text("Find Friends", style = MaterialTheme.typography.titleLarge, maxLines = 1, softWrap = false)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.find_friends_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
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
                SpadesPrimaryButton(
                    onClick = { viewModel.searchFriend(query) },
                    enabled = !isSearching && query.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().testTag("friend_lookup_submit"),
                ) {
                    if (isSearching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Text(
                            text = "Search Player",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                searchResult?.let { found ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                PlayerAvatar(PlayerAnimal.forSeat(found.userId, 0, false), size = 40.dp, isTurn = false)
                                Column {
                                    Text(found.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("Code ${found.friendCode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            SpadesPrimaryButton(
                                onClick = { viewModel.sendFriendRequest(found) },
                                modifier = Modifier.testTag("send_friend_request_button"),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                searchMessage?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (incoming.isNotEmpty()) {
            item { Text("Incoming Requests", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(incoming, key = { it.id }) { req ->
                SpadesCard(contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            PlayerAvatar(PlayerAnimal.forSeat(req.fromUserId, 0, false), size = 40.dp, isTurn = false)
                            Column {
                                Text(req.fromDisplayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Code ${req.fromFriendCode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { viewModel.respondToRequest(req.id, accept = false) },
                                modifier = Modifier.testTag("decline_req_${req.id}"),
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Decline", tint = MaterialTheme.colorScheme.error)
                            }
                            SpadesPrimaryButton(
                                onClick = { viewModel.respondToRequest(req.id, accept = true) },
                                modifier = Modifier.testTag("accept_req_${req.id}"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Accept", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }

        if (sent.isNotEmpty()) {
            item { Text("Pending Sent", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(sent, key = { it.id }) { req ->
                SpadesCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(req.toDisplayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Pending • ${req.toFriendCode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                        }
                        IconButton(onClick = { viewModel.removeFriend(req.id) }) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel request")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Friends (${friends.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (friends.isEmpty()) {
            item {
                SpadesCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Outlined.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(30.dp))
                        Text("No friends yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Share your Friend Code or search by email above.",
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
                val friendFirstName = friendName.trim().split(Regex("\\s+")).firstOrNull() ?: friendName
                val friendCode = if (isFromMe) req.toFriendCode else req.fromFriendCode
                SpadesCard(contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            PlayerAvatar(PlayerAnimal.forSeat(friendUid, 0, false), size = 40.dp, isTurn = false)
                            Column {
                                Text(friendFirstName, style = MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                Text("Code $friendCode", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            SpadesTonalButton(
                                onClick = { onInviteFriend(friendUid) },
                                containerColor = colors.goldContainer,
                                contentColor = colors.onGoldContainer,
                                modifier = Modifier.testTag("invite_friend_$friendUid"),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                Text("Play", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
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
    val myAnimal = PlayerAnimal.forSeat(profile?.userId ?: "HUMAN_YOU", 0, false)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 560.dp)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SpadesCard(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            borderColor = colors.goldAccent.copy(alpha = 0.35f),
            contentPadding = PaddingValues(18.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                PlayerAvatar(myAnimal, size = 60.dp, isTurn = false)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile?.displayName ?: "Club Member",
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    profile?.email?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (profile != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = profile.friendCode,
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoCodeFamily),
                        color = colors.goldAccent,
                        maxLines = 1,
                        softWrap = false,
                    )
                    SpadesTonalButton(
                        onClick = { onCopyCode(profile.friendCode) },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.copy_code),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            StatTile("Solo Wins", "${profile?.soloWins ?: 0}", colors.emeraldAccent, Modifier.weight(1f))
            StatTile("Online Wins", "${profile?.multiplayerWins ?: 0}", colors.goldAccent, Modifier.weight(1f))
            StatTile("Games", "${profile?.gamesPlayed ?: 0}", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.weight(1f))

        SpadesOutlinedButton(
            onClick = onSignOut,
            contentColor = MaterialTheme.colorScheme.error,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("sign_out_button"),
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.sign_out),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    SpadesCard(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = accent,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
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
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(R.string.create_table),
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                softWrap = false,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Open seats auto-fill with Bot 1, Bot 2, Bot 3 when you start.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    SpadesSegmentedChip("2v2 Teams", mode == GameMode.PARTNERSHIP_2V2, { mode = GameMode.PARTNERSHIP_2V2 }, modifier = Modifier.weight(1f))
                    SpadesSegmentedChip("1v1 Duel", mode == GameMode.DUEL_1V1, { mode = GameMode.DUEL_1V1 }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(250, 500).forEach { pts ->
                        SpadesSegmentedChip("To $pts pts", target == pts, { target = pts }, modifier = Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = {
            SpadesPrimaryButton(
                onClick = { onCreate(mode, target) },
                modifier = Modifier.testTag("confirm_create_table"),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Text("Create", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", maxLines = 1, softWrap = false)
            }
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
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(R.string.join_table),
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                softWrap = false,
            )
        },
        text = {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.uppercase() },
                label = { Text("Room Code (e.g. SP7K2M)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("join_room_code_input"),
            )
        },
        confirmButton = {
            SpadesPrimaryButton(
                onClick = { onJoin(code) },
                enabled = code.trim().length >= 4,
                modifier = Modifier.testTag("confirm_join_room"),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Text("Join", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", maxLines = 1, softWrap = false)
            }
        },
    )
}

private fun copyToClipboard(context: Context, label: String, value: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
}
