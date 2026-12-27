package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppLanguage
import com.example.data.QuestionSourceMode
import com.example.data.QuizCategory
import com.example.data.RoomPlayer
import com.example.ui.components.ArenaBackdrop
import com.example.ui.components.AvatarBadgeCircle
import com.example.ui.components.BrandTopBar
import com.example.ui.components.DockedChatAndReactionBar
import com.example.ui.components.FloatingEmojiBubble
import com.example.ui.components.GlassCard
import com.example.ui.components.PrimaryGlowButton
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmGold
import com.example.viewmodel.QuizUiState
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LobbyScreen(
    state: QuizUiState,
    onToggleLanguage: () -> Unit,
    onLeave: () -> Unit,
    onDeleteRoom: () -> Unit,
    onCategoryChange: (QuizCategory) -> Unit,
    onQuestionModeSelect: (QuestionSourceMode) -> Unit,
    onStartGame: () -> Unit,
    onPlayClassicInstead: () -> Unit,
    onDismissBanner: () -> Unit,
    onToggleChat: (Boolean) -> Unit,
    onSendMessage: (String) -> Unit,
    onSendReaction: (String) -> Unit
) {
    BackHandler { onLeave() }

    val room = state.activeRoom ?: return
    val s = state.strings
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var copiedFeedback by remember { mutableStateOf(false) }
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

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(1800L)
            copiedFeedback = false
        }
    }

    ArenaBackdrop {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BrandTopBar(
                    language = state.language,
                    onToggleLanguage = onToggleLanguage,
                    leadingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onLeave,
                                modifier = Modifier.testTag("leave_lobby_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = s.leaveRoom,
                                    tint = TextPrimary
                                )
                            }
                            Column {
                                Text(
                                    text = s.appTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Round #${room.roundNumber} • ${room.categoryEnum().title(state.language)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    modifier = Modifier.widthIn(max = 640.dp)
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 600.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (state.statusBanner != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = CoralDanger.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, CoralDanger.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lobby_status_banner")
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = state.statusBanner,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = onDismissBanner,
                                        modifier = Modifier.testTag("dismiss_lobby_banner_button")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Dismiss",
                                            tint = TextPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                if (state.isHost && state.questionMode == QuestionSourceMode.AI_FRESH) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(top = 4.dp)
                                    ) {
                                        TextButton(
                                            onClick = onPlayClassicInstead,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("switch_classic_and_start_button")
                                        ) {
                                            Text(
                                                text = if (state.language == AppLanguage.HI) {
                                                    "क्लासिक से तुरंत खेलें"
                                                } else {
                                                    "Play Classic Instead"
                                                },
                                                color = WarmGold,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bold 6-char room code hero card
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 26.dp,
                        elevated = true,
                        accentBorder = ElectricCyan
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = s.roomCodeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan,
                                letterSpacing = 2.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = room.roomCode,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 38.sp,
                                letterSpacing = 8.sp,
                                color = TextPrimary,
                                modifier = Modifier.testTag("lobby_room_code")
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(room.roomCode))
                                        copiedFeedback = true
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (copiedFeedback) EmeraldSuccess.copy(alpha = 0.24f) else ElectricCyan.copy(alpha = 0.18f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (copiedFeedback) EmeraldSuccess else ElectricCyan.copy(alpha = 0.6f)
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("copy_room_code_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (copiedFeedback) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                            contentDescription = s.copyCode,
                                            tint = if (copiedFeedback) EmeraldSuccess else ElectricCyan,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (copiedFeedback) s.codeCopied else s.copyCode,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = TextPrimary
                                        )
                                    }
                                }

                                Surface(
                                    onClick = {
                                        val shareText = "Join my Team Quiz battle! Room code: ${room.roomCode} (${room.categoryEnum().title(state.language)})"
                                        val sendIntent = Intent().apply {
                                            action = Intent.ACTION_SEND
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                            type = "text/plain"
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, s.shareCode))
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = ElectricViolet.copy(alpha = 0.22f),
                                    border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.65f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("share_room_code_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Share,
                                            contentDescription = s.shareCode,
                                            tint = ElectricViolet,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = s.shareCode,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 6 Live Player Slots filling up in real time
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${s.playersTitle} (${state.players.size}/${room.maxPlayers})",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = s.matchSettingsSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (rowIdx in 0 until 3) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                for (colIdx in 0 until 2) {
                                    val slotIndex = rowIdx * 2 + colIdx
                                    val player = state.players.getOrNull(slotIndex)
                                    val burst = if (player != null) {
                                        state.activeBursts.lastOrNull { it.senderUid == player.uid }
                                    } else null
                                    PlayerLobbySlotCard(
                                        slotNumber = slotIndex + 1,
                                        player = player,
                                        isYou = player?.uid == state.currentUserId,
                                        hostLabel = s.hostBadge,
                                        youLabel = s.youBadge,
                                        openLabel = s.waitingSlot,
                                        reactionEmoji = burst?.emoji,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // Host category & question mode switcher inside lobby
                    if (state.isHost) {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = s.chooseCategory,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextSecondary
                                )
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    QuizCategory.entries.forEach { cat ->
                                        CategoryChip(
                                            category = cat,
                                            label = cat.title(state.language),
                                            selected = room.categoryEnum() == cat,
                                            onClick = { onCategoryChange(cat) }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                QuestionModeSelector(
                                    language = state.language,
                                    selectedMode = state.questionMode,
                                    unseenInCategory = state.unseenInSelectedCategory,
                                    totalInCategory = state.totalInSelectedCategory,
                                    seenTotal = state.seenQuestionCount,
                                    onSelectMode = onQuestionModeSelect
                                )
                            }
                        }
                    }

                    // Host Start Game button or Guest waiting state
                    if (state.isHost) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (state.isGeneratingAiQuestions) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = ElectricCyan.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 10.dp)
                                        .testTag("ai_generating_banner")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = ElectricCyan,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = ElectricCyan,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (state.language == AppLanguage.HI) {
                                                "AI 10 नए हिंदी + English सवाल बना रहा है..."
                                            } else {
                                                "Generating 10 fresh bilingual questions..."
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = TextPrimary
                                        )
                                    }
                                }
                            }
                            PrimaryGlowButton(
                                text = s.startGame,
                                isLoading = state.isBusy,
                                onClick = onStartGame,
                                testTag = "start_game_button",
                                colors = listOf(EmeraldSuccess, ElectricCyan),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = InkOnAccent,
                                        modifier = Modifier.size(24.dp)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = s.needMoreHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted
                            )
                            TextButton(
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .padding(top = 4.dp)
                                    .testTag("delete_active_room_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete room",
                                    tint = CoralDanger,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (state.language == AppLanguage.HI) {
                                        "रूम बंद करें / डिलीट करें"
                                    } else {
                                        "Close & Delete Room"
                                    },
                                    color = CoralDanger,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    } else {
                        GlassCard(modifier = Modifier.fillMaxWidth(), accentBorder = ElectricViolet.copy(alpha = 0.5f)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.HourglassTop,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = s.waitingForHost,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                    }

                    // Space so scroll content sits comfortably above docked chat bar
                    Spacer(Modifier.height(84.dp))
                }
            }

            DockedChatAndReactionBar(
                strings = s,
                currentUserId = state.currentUserId,
                messages = state.messages,
                isChatOpen = state.isChatOpen,
                unreadCount = state.unreadMessages,
                onToggleChat = onToggleChat,
                onSendMessage = onSendMessage,
                onSendReaction = onSendReaction,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 600.dp)
            )
        }
    }
}

@Composable
private fun PlayerLobbySlotCard(
    slotNumber: Int,
    player: RoomPlayer?,
    isYou: Boolean,
    hostLabel: String,
    youLabel: String,
    openLabel: String,
    reactionEmoji: String?,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "slot_pulse_$slotNumber")
    val emptyAlpha by pulseTransition.animateFloat(
        initialValue = 0.42f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    Box(modifier = modifier) {
        if (player != null) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                accentBorder = when {
                    player.isHostRole() -> WarmGold.copy(alpha = 0.7f)
                    isYou -> ElectricCyan.copy(alpha = 0.65f)
                    else -> ElectricViolet.copy(alpha = 0.4f)
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AvatarBadgeCircle(
                        avatarId = player.avatarId,
                        size = 44.dp,
                        selected = isYou,
                        showHostCrown = player.isHostRole()
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = player.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (player.isHostRole()) {
                                MiniBadge(text = hostLabel, color = WarmGold)
                            }
                            if (isYou) {
                                MiniBadge(text = youLabel, color = ElectricCyan)
                            }
                            if (!player.isHostRole() && !isYou) {
                                Text(
                                    text = "#$slotNumber",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .alpha(emptyAlpha)
                    .clip(RoundedCornerShape(18.dp))
                    .background(ObsidianBg.copy(alpha = 0.45f))
                    .border(
                        1.dp,
                        Brush.linearGradient(listOf(GlassBorder, ElectricCyan.copy(alpha = 0.16f))),
                        RoundedCornerShape(18.dp)
                    )
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .border(1.dp, GlassBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = openLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                        maxLines = 1
                    )
                }
            }
        }

        // Floating reaction bubble right beside sender's avatar
        AnimatedVisibility(
            visible = reactionEmoji != null,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-4).dp, y = (-12).dp)
        ) {
            if (reactionEmoji != null) {
                FloatingEmojiBubble(emoji = reactionEmoji)
            }
        }
    }
}

@Composable
private fun MiniBadge(text: String, color: androidx.compose.ui.graphics.Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.2f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontSize = 9.sp,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}
