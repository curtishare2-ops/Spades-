package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.GoogleSignInButton
import com.example.spades.GameMode
import com.example.ui.components.CartoonAnimal
import com.example.ui.components.CartoonAnimalAvatar
import com.example.ui.components.CartoonButton
import com.example.ui.components.CartoonCard
import com.example.ui.components.CartoonPillChip
import com.example.ui.theme.LocalSpadesColors
import kotlinx.coroutines.launch

@Composable
fun WelcomeAuthScreen(
    onAuthSuccess: () -> Unit,
    onPlaySolo: (GameMode, Int) -> Unit,
) {
    val colors = LocalSpadesColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var selectedMode by remember { mutableStateOf(GameMode.PARTNERSHIP_2V2) }
    var selectedTarget by remember { mutableIntStateOf(250) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Bright Storybook Hero Banner with thick espresso outline & offset shadow
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .height(215.dp)
                    .drawBehind {
                        drawRoundRect(
                            color = colors.cartoonInk.copy(alpha = 0.28f),
                            topLeft = Offset(0f, 5.dp.toPx()),
                            size = size,
                            cornerRadius = CornerRadius(26.dp.toPx(), 26.dp.toPx()),
                        )
                    }
                    .clip(RoundedCornerShape(26.dp))
                    .border(3.dp, colors.cartoonInk, RoundedCornerShape(26.dp)),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_cartoon_hero),
                    contentDescription = "Sunny cartoon Spades tabletop",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    colors.cartoonInk.copy(alpha = 0.72f),
                                )
                            )
                        )
                        .padding(18.dp),
                ) {
                    Column(
                        modifier = Modifier.align(Alignment.BottomStart),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displaySmall,
                            color = colors.goldAccent,
                        )
                        Text(
                            text = stringResource(R.string.tagline_club),
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                        )
                    }
                }
            }

            // Cute Animal Crew Strip
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CartoonAnimalAvatar(CartoonAnimal.SHIBA, size = 48.dp, isTurn = false)
                CartoonAnimalAvatar(CartoonAnimal.FOX, size = 48.dp, isTurn = false)
                CartoonAnimalAvatar(CartoonAnimal.OWL, size = 48.dp, isTurn = false)
                CartoonAnimalAvatar(CartoonAnimal.BEAR, size = 48.dp, isTurn = false)
            }

            // Offline Single Player vs Bot Card (Fastest way to jump right in!)
            CartoonCard(
                modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
                containerColor = MaterialTheme.colorScheme.surface,
                contentPadding = PaddingValues(18.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.greenSoft,
                        border = BorderStroke(2.dp, colors.cartoonInk),
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.SmartToy,
                                contentDescription = null,
                                tint = colors.greenDark,
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Play Solo vs Bots",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.cartoonInk,
                        )
                        Text(
                            text = "Jump straight into a sunny game offline!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkMuted,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CartoonPillChip(
                        text = "2v2 Teams",
                        selected = selectedMode == GameMode.PARTNERSHIP_2V2,
                        onClick = { selectedMode = GameMode.PARTNERSHIP_2V2 },
                        selectedColor = colors.skyAccent,
                        leadingIcon = { Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.weight(1f).testTag("welcome_mode_2v2"),
                    )
                    CartoonPillChip(
                        text = "1v1 Duel",
                        selected = selectedMode == GameMode.DUEL_1V1,
                        onClick = { selectedMode = GameMode.DUEL_1V1 },
                        selectedColor = colors.skyAccent,
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.weight(1f).testTag("welcome_mode_1v1"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(250, 500).forEach { pts ->
                        CartoonPillChip(
                            text = "Play to $pts",
                            selected = selectedTarget == pts,
                            onClick = { selectedTarget = pts },
                            selectedColor = colors.goldAccent,
                            selectedTextColor = colors.cartoonInk,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                CartoonButton(
                    onClick = { onPlaySolo(selectedMode, selectedTarget) },
                    containerColor = colors.greenAccent,
                    shadowColor = colors.greenDark,
                    contentColor = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("welcome_play_solo_button"),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Text(
                        text = "  " + stringResource(R.string.play_solo_offline),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                }
            }

            // Multiplayer & Friends with Google Sign-In Card
            CartoonCard(
                modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp),
                containerColor = colors.goldSoft,
                contentPadding = PaddingValues(18.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.cardIvory,
                        border = BorderStroke(2.dp, colors.cartoonInk),
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = null,
                                tint = colors.skyDark,
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Play With Friends",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.cartoonInk,
                        )
                        Text(
                            text = "Sign in with Google to find friends & host tables",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkMuted,
                        )
                    }
                }

                GoogleSignInButton(
                    onAuthSuccess = onAuthSuccess,
                    onAuthError = { message ->
                        scope.launch { snackbarHostState.showSnackbar(message) }
                    },
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Nil bids • 10-bag penalties • Easy one-tap play",
                style = MaterialTheme.typography.labelSmall,
                color = colors.inkMuted,
                textAlign = TextAlign.Center,
            )
        }
    }
}
