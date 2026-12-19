package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalSpadesColors
import kotlin.math.abs

enum class CartoonAnimal(val drawableRes: Int, val label: String) {
    SHIBA(R.drawable.avatar_shiba, "Happy Shiba"),
    FOX(R.drawable.avatar_fox, "Grinning Fox"),
    BEAR(R.drawable.avatar_bear, "Chill Bear"),
    OWL(R.drawable.avatar_owl, "Clever Owl");

    companion object {
        fun forSeat(seatUid: String, seatIndex: Int, isBot: Boolean): CartoonAnimal {
            if (!isBot && seatIndex == 0 && (seatUid == "HUMAN_YOU" || seatUid.isBlank())) {
                return SHIBA
            }
            if (isBot) {
                return when (seatIndex % 4) {
                    1 -> FOX
                    2 -> OWL
                    3 -> BEAR
                    else -> SHIBA
                }
            }
            val pool = listOf(SHIBA, FOX, BEAR, OWL)
            return pool[abs(seatUid.hashCode()) % pool.size]
        }
    }
}

@Composable
fun CartoonAnimalAvatar(
    animal: CartoonAnimal,
    size: Dp,
    isTurn: Boolean,
    modifier: Modifier = Modifier,
    ringAccent: Color? = null,
) {
    val colors = LocalSpadesColors.current
    val pulseTransition = rememberInfiniteTransition(label = "avatar_glow")
    val glowPulse by pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow_alpha",
    )
    val scalePulse by pulseTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "avatar_scale",
    )

    val activeBorderColor = if (isTurn) colors.goldAccent else (ringAccent ?: colors.cartoonInk)
    val scale = if (isTurn) scalePulse else 1f

    Box(
        modifier = modifier
            .size(size + 10.dp)
            .drawBehind {
                if (isTurn) {
                    drawCircle(
                        color = colors.goldAccent.copy(alpha = 0.42f * glowPulse),
                        radius = (this.size.minDimension / 2f) * glowPulse + 2.dp.toPx(),
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.7f * glowPulse),
                        radius = this.size.minDimension / 2f - 1.dp.toPx(),
                        style = Stroke(width = 2.5.dp.toPx()),
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Playful offset shadow
        Box(
            modifier = Modifier
                .size(size)
                .offset(y = 2.5.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(colors.cartoonInk.copy(alpha = 0.32f)),
        )
        // Avatar circle with thick soft cartoon border
        Box(
            modifier = Modifier
                .size(size)
                .scale(scale)
                .clip(CircleShape)
                .background(colors.cardIvory)
                .border(
                    width = if (isTurn) 3.5.dp else 2.5.dp,
                    color = activeBorderColor,
                    shape = CircleShape,
                )
                .padding(if (isTurn) 1.dp else 0.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(id = animal.drawableRes),
                contentDescription = animal.label,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
            )
            // Tiny crisp inner ink rim for storybook feel
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 1.5.dp,
                        color = colors.cartoonInk.copy(alpha = 0.45f),
                        shape = CircleShape,
                    ),
            )
        }
    }
}

@Composable
fun CartoonCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = LocalSpadesColors.current.cartoonInk,
    shadowColor: Color = LocalSpadesColors.current.cartoonInk.copy(alpha = 0.22f),
    cornerRadius: Dp = 22.dp,
    borderWidth: Dp = 2.5.dp,
    shadowOffsetY: Dp = 4.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .drawBehind {
                drawRoundRect(
                    color = shadowColor,
                    topLeft = Offset(0f, shadowOffsetY.toPx()),
                    size = Size(size.width, size.height),
                    cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx()),
                )
            },
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().let { Modifier },
            shape = RoundedCornerShape(cornerRadius),
            color = containerColor,
            border = BorderStroke(borderWidth, borderColor),
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content,
            )
        }
    }
}

@Composable
fun CartoonButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = LocalSpadesColors.current.goldAccent,
    shadowColor: Color = LocalSpadesColors.current.goldDark,
    contentColor: Color = LocalSpadesColors.current.cartoonInk,
    borderColor: Color = LocalSpadesColors.current.cartoonInk,
    cornerRadius: Dp = 18.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateDpAsState(
        targetValue = if (pressed && enabled) 3.dp else 0.dp,
        animationSpec = spring(stiffness = 600f),
        label = "cartoon_btn_press",
    )
    val baseShadowHeight = 4.dp

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .alpha(if (enabled) 1f else 0.55f)
            .drawBehind {
                drawRoundRect(
                    color = borderColor,
                    topLeft = Offset(0f, baseShadowHeight.toPx()),
                    size = Size(size.width, size.height - baseShadowHeight.toPx()),
                    cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx()),
                )
            }
            .padding(bottom = baseShadowHeight),
    ) {
        Box(
            modifier = Modifier
                .offset(y = pressOffset)
                .clip(RoundedCornerShape(cornerRadius))
                .background(containerColor)
                .border(2.5.dp, borderColor, RoundedCornerShape(cornerRadius))
                .clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
                .drawBehind {
                    // Glossy top highlight strip
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.28f),
                        topLeft = Offset(4.dp.toPx(), 3.dp.toPx()),
                        size = Size((size.width - 8.dp.toPx()).coerceAtLeast(0f), size.height * 0.30f),
                        cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx()),
                    )
                    // Bottom tactile bevel
                    drawRoundRect(
                        color = shadowColor.copy(alpha = 0.55f),
                        topLeft = Offset(0f, size.height - 5.dp.toPx()),
                        size = Size(size.width, 5.dp.toPx()),
                        cornerRadius = CornerRadius(0f, 0f),
                    )
                }
                .padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    content = content,
                )
            }
        }
    }
}

@Composable
fun CartoonPillChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedColor: Color = LocalSpadesColors.current.skyAccent,
    selectedTextColor: Color = Color.White,
    unselectedColor: Color = MaterialTheme.colorScheme.surface,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = LocalSpadesColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shiftY by animateDpAsState(if (pressed) 2.dp else 0.dp, label = "chip_press")

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .drawBehind {
                drawRoundRect(
                    color = colors.cartoonInk,
                    topLeft = Offset(0f, 3.dp.toPx()),
                    size = Size(size.width, size.height - 3.dp.toPx()),
                    cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                )
            }
            .padding(bottom = 3.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset(y = shiftY)
                .clip(RoundedCornerShape(16.dp))
                .background(if (selected) selectedColor else unselectedColor)
                .border(2.dp, colors.cartoonInk, RoundedCornerShape(16.dp))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.RadioButton,
                    onClick = onClick,
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (leadingIcon != null) {
                    CompositionLocalProvider(
                        LocalContentColor provides if (selected) selectedTextColor else colors.cartoonInk
                    ) {
                        leadingIcon()
                    }
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) selectedTextColor else colors.cartoonInk,
                    maxLines = 1,
                )
            }
        }
    }
}
