package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AppLanguage
import com.example.data.RoomPlayer
import com.example.ui.components.AvatarBadgeCircle
import com.example.ui.components.BrandTopBar
import com.example.ui.components.ConfettiCanvas
import com.example.ui.components.GlassCard
import com.example.ui.components.PrimaryGlowButton
import com.example.ui.theme.BronzeRank
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverRank
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmGold
import com.example.viewmodel.QuizUiState
import java.util.Locale

@Composable
fun PodiumScreen(
    state: QuizUiState,
    onToggleLanguage: () -> Unit,
    onPlayAgain: () -> Unit,
    onGoHome: () -> Unit,
    onDeleteRoom: () -> Unit
) {
    BackHandler { onGoHome() }

    val room = state.activeRoom ?: return
    val s = state.strings
    val totalQs = room.questionIds.size.coerceAtLeast(1)
    var podiumRevealed by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        DeleteRoomConfirmDialog(
            roomCode = room.roomCode,
            isHost = state.isHost,
            language = state.language,
            onConfirm = {
                showDeleteConfirm = false
                onDeleteRoom()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    LaunchedEffect(Unit) {
        podiumRevealed = true
    }

    val first = state.players.getOrNull(0)
    val second = state.players.getOrNull(1)
    val third = state.players.getOrNull(2)

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
        val previewPainter = if (LocalInspectionMode.current) {
            painterResource(R.drawable.img_podium_bg)
        } else null
        AsyncImage(
            model = R.drawable.img_podium_bg,
            contentDescription = "Victory podium arena backdrop",
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ObsidianBg.copy(alpha = 0.52f),
                            ObsidianBg.copy(alpha = 0.38f),
                            ObsidianBg.copy(alpha = 0.88f)
                        )
                    )
                )
        )

        // Live celebratory confetti particle shower
        ConfettiCanvas()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BrandTopBar(
                language = state.language,
                onToggleLanguage = onToggleLanguage,
                trailingText = "${room.roomCode} • ${room.categoryEnum().title(state.language)}",
                trailingAction = if (state.isHost) {
                    {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("delete_podium_room_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = if (state.language == AppLanguage.HI) "रूम डिलीट करें" else "Delete room",
                                tint = CoralDanger,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                } else null,
                modifier = Modifier.widthIn(max = 640.dp)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = s.podiumTitle,
                    style = MaterialTheme.typography.displayMedium,
                    color = WarmGold,
                    textAlign = TextAlign.Center
                )
                if (first != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${s.championLabel}: ${first.displayName}",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(Modifier.height(22.dp))

                // Animated 2nd — 1st — 3rd Podium Pillars
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.Bottom
                ) {
                    PodiumPillar(
                        rank = 2,
                        player = second,
                        targetHeight = if (podiumRevealed) 118.dp else 18.dp,
                        accent = SilverRank,
                        ptsUnit = s.ptsUnit,
                        modifier = Modifier.weight(1f)
                    )
                    PodiumPillar(
                        rank = 1,
                        player = first,
                        targetHeight = if (podiumRevealed) 162.dp else 18.dp,
                        accent = WarmGold,
                        ptsUnit = s.ptsUnit,
                        modifier = Modifier.weight(1.12f)
                    )
                    PodiumPillar(
                        rank = 3,
                        player = third,
                        targetHeight = if (podiumRevealed) 92.dp else 18.dp,
                        accent = BronzeRank,
                        ptsUnit = s.ptsUnit,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(20.dp))

                // Full 6-player scoreboard with accuracy & speed stats
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 24.dp,
                    elevated = true
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = s.fullScoreboard,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(10.dp))
                        state.players.forEachIndexed { idx, p ->
                            FinalScoreRow(
                                rank = idx + 1,
                                player = p,
                                totalQuestions = totalQs,
                                accuracyLabel = s.accuracyLabel,
                                speedLabel = s.avgSpeedLabel,
                                ptsUnit = s.ptsUnit
                            )
                            if (idx < state.players.lastIndex) {
                                Spacer(Modifier.height(8.dp))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }

            // Bottom Action Bar: Play Again in same room + Home
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onGoHome,
                    shape = RoundedCornerShape(18.dp),
                    color = ObsidianBg.copy(alpha = 0.8f),
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("podium_home_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Home, contentDescription = s.backHome, tint = TextPrimary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = s.backHome,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                }

                if (state.isHost) {
                    PrimaryGlowButton(
                        text = s.playAgain,
                        isLoading = state.isBusy,
                        onClick = onPlayAgain,
                        testTag = "play_again_button",
                        colors = listOf(WarmGold, ElectricViolet),
                        leadingIcon = {
                            Icon(Icons.Rounded.Replay, contentDescription = null, tint = InkOnAccent, modifier = Modifier.size(20.dp))
                        },
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    GlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp),
                        cornerRadius = 18.dp,
                        accentBorder = ElectricCyan.copy(alpha = 0.45f)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = s.waitingForHost,
                                style = MaterialTheme.typography.labelMedium,
                                color = ElectricCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PodiumPillar(
    rank: Int,
    player: RoomPlayer?,
    targetHeight: Dp,
    accent: Color,
    ptsUnit: String,
    modifier: Modifier = Modifier
) {
    val animatedHeight by animateDpAsState(
        targetValue = targetHeight,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 200f),
        label = "pillar_$rank"
    )
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (player != null) {
            if (rank == 1) {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = "Crown",
                    tint = WarmGold,
                    modifier = Modifier.size(30.dp)
                )
            }
            AvatarBadgeCircle(
                avatarId = player.avatarId,
                size = if (rank == 1) 66.dp else 54.dp,
                selected = rank == 1
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = player.displayName,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${player.score} $ptsUnit",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = accent
            )
            Spacer(Modifier.height(6.dp))
        } else {
            Spacer(Modifier.height(64.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(animatedHeight)
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.42f), ObsidianBg.copy(alpha = 0.78f))
                    )
                )
                .border(
                    width = 1.5.dp,
                    brush = Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.15f))),
                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
                ),
            contentAlignment = Alignment.TopCenter
        ) {
            Text(
                text = "$rank",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (rank == 1) 34.sp else 26.sp,
                color = accent,
                modifier = Modifier.padding(top = 12.dp)
            )
        }
    }
}

@Composable
private fun FinalScoreRow(
    rank: Int,
    player: RoomPlayer,
    totalQuestions: Int,
    accuracyLabel: String,
    speedLabel: String,
    ptsUnit: String
) {
    val rankColor = when (rank) {
        1 -> WarmGold
        2 -> SilverRank
        3 -> BronzeRank
        else -> TextMuted
    }
    val accuracy = player.accuracyPercent(totalQuestions)
    val avgSec = String.format(Locale.US, "%.1f", player.avgSecondsPerAnswer())

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (rank == 1) WarmGold.copy(alpha = 0.14f) else ObsidianBg.copy(alpha = 0.6f))
            .border(1.dp, if (rank == 1) WarmGold.copy(alpha = 0.5f) else GlassBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "#$rank",
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = rankColor,
            modifier = Modifier.width(30.dp)
        )
        AvatarBadgeCircle(avatarId = player.avatarId, size = 38.dp, selected = rank == 1)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = player.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.TrackChanges, contentDescription = accuracyLabel, tint = EmeraldSuccess, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "$accuracy%",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Speed, contentDescription = speedLabel, tint = ElectricCyan, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "${avgSec}s",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }
        Text(
            text = "${player.score} $ptsUnit",
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = if (rank == 1) WarmGold else ElectricCyan
        )
    }
}
