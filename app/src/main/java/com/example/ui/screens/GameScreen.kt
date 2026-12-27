package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.RoomPlayer
import com.example.data.RoomStatus
import com.example.ui.components.ArenaBackdrop
import com.example.ui.components.AvatarBadgeCircle
import com.example.ui.components.BrandTopBar
import com.example.ui.components.CountdownRing
import com.example.ui.components.DockedChatAndReactionBar
import com.example.ui.components.FloatingEmojiBubble
import com.example.ui.components.GlassCard
import com.example.ui.components.PrimaryGlowButton
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurfaceElevated
import com.example.ui.theme.InkOnAccent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverRank
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmGold
import com.example.viewmodel.QuizUiState

@Composable
fun GameScreen(
    state: QuizUiState,
    onToggleLanguage: () -> Unit,
    onSelectOption: (Int) -> Unit,
    onNextQuestion: () -> Unit,
    onLeave: () -> Unit,
    onDeleteRoom: () -> Unit,
    onToggleChat: (Boolean) -> Unit,
    onSendMessage: (String) -> Unit,
    onSendReaction: (String) -> Unit
) {
    BackHandler { onLeave() }

    val room = state.activeRoom ?: return
    val question = state.currentQuestion ?: return
    val s = state.strings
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

    val isReveal = room.statusEnum() == RoomStatus.REVEAL
    val totalQs = room.questionIds.size.coerceAtLeast(1)
    val qIndex = room.currentQuestionIndex
    val hasAnswered = state.answeredQuestionIndex == qIndex ||
        state.currentPlayer?.lastQuestionIndex == qIndex
    val selectedOption = state.selectedOptionForCurrentQ
        ?: state.currentPlayer?.takeIf { it.lastQuestionIndex == qIndex }?.lastAnswerIndex?.takeIf { it >= 0 }
    val isLastQuestion = qIndex >= totalQs - 1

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
                    trailingAction = if (state.isHost) {
                        {
                            IconButton(
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier.testTag("delete_game_room_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = if (state.language == com.example.data.AppLanguage.HI) "रूम डिलीट करें" else "Delete room",
                                    tint = CoralDanger,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    } else null,
                    leadingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onLeave,
                                modifier = Modifier.testTag("leave_game_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ExitToApp,
                                    contentDescription = s.leaveRoom,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "${s.questionPrefix} ${qIndex + 1} / $totalQs",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "${room.roomCode} • ${question.category.title(state.language)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = question.category.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    modifier = Modifier.widthIn(max = 640.dp)
                )

                // Sleek question progress pill bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    repeat(totalQs) { idx ->
                        val barColor = when {
                            idx < qIndex -> EmeraldSuccess
                            idx == qIndex -> ElectricCyan
                            else -> Color.White.copy(alpha = 0.14f)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(barColor)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 600.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Live player avatars strip with floating emoji bursts & answered badges
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 2.dp, end = 4.dp)
                    ) {
                        itemsIndexed(state.players, key = { _, p -> p.uid }) { rankIdx, player ->
                            val answeredThisQ = player.lastQuestionIndex == qIndex
                            val burst = state.activeBursts.lastOrNull { it.senderUid == player.uid }
                            PlayerStripBadge(
                                rank = rankIdx + 1,
                                player = player,
                                answered = answeredThisQ,
                                isReveal = isReveal,
                                reactionEmoji = burst?.emoji
                            )
                        }
                    }

                    // Glowing circular 15-second countdown ring + question status
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val me = state.currentPlayer
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${me?.score ?: 0} ${s.ptsUnit}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                color = WarmGold
                            )
                            if ((me?.streak ?: 0) >= 2) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = WarmGold,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = "${me?.streak}x streak",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = WarmGold
                                    )
                                }
                            }
                        }

                        CountdownRing(
                            remainingSeconds = if (isReveal) 0f else state.remainingSeconds,
                            totalSeconds = room.secondsPerQuestion,
                            size = 82.dp
                        )

                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            val badgeText = when {
                                isReveal && selectedOption == question.correctIndex -> s.correctLabel
                                isReveal && selectedOption != null -> s.wrongLabel
                                isReveal -> s.timesUpLabel
                                hasAnswered -> s.lockedIn
                                else -> "${state.players.count { it.lastQuestionIndex == qIndex }}/${state.players.size}"
                            }
                            val badgeColor = when {
                                isReveal && selectedOption == question.correctIndex -> EmeraldSuccess
                                isReveal -> CoralDanger
                                hasAnswered -> ElectricCyan
                                else -> TextSecondary
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = badgeColor.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeColor,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    // Question Card
                    AnimatedContent(
                        targetState = question.id to state.language,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "question_switch"
                    ) { _ ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 24.dp,
                            elevated = true,
                            accentBorder = ElectricViolet.copy(alpha = 0.55f)
                        ) {
                            Text(
                                text = question.text(state.language),
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                                textAlign = TextAlign.Center,
                                lineHeight = 28.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 22.dp)
                            )
                        }
                    }

                    // 4 thumb-friendly animated answer options
                    val labels = listOf("A", "B", "C", "D")
                    val opts = question.options(state.language)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        opts.forEachIndexed { idx, optText ->
                            val isSelected = selectedOption == idx
                            val isCorrect = idx == question.correctIndex
                            val stateStyle = when {
                                isReveal && isCorrect -> OptionVisualState.CORRECT
                                isReveal && isSelected && !isCorrect -> OptionVisualState.WRONG
                                !isReveal && isSelected -> OptionVisualState.SELECTED
                                isReveal -> OptionVisualState.DIMMED
                                else -> OptionVisualState.IDLE
                            }
                            AnswerOptionButton(
                                label = labels.getOrElse(idx) { "${idx + 1}" },
                                text = optText,
                                visualState = stateStyle,
                                enabled = !isReveal && !hasAnswered,
                                onClick = { onSelectOption(idx) },
                                testTag = "option_button_$idx"
                            )
                        }
                    }

                    // Post-question explanation & animated live leaderboard reveal
                    AnimatedVisibility(
                        visible = isReveal,
                        enter = fadeIn() + scaleIn(initialScale = 0.96f),
                        exit = fadeOut()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            val earned = state.currentPlayer?.takeIf { it.lastQuestionIndex == qIndex }?.lastPointsEarned ?: 0
                            val wasCorrect = selectedOption == question.correctIndex
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 20.dp,
                                accentBorder = if (wasCorrect) EmeraldSuccess else CoralDanger
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background((if (wasCorrect) EmeraldSuccess else WarmGold).copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lightbulb,
                                            contentDescription = null,
                                            tint = if (wasCorrect) EmeraldSuccess else WarmGold,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        if (wasCorrect && earned > 0) {
                                            Text(
                                                text = "+$earned ${s.ptsUnit} (1000 + ${earned - 1000} ${s.speedBonus})",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = EmeraldSuccess,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            text = question.explanation(state.language),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary
                                        )
                                    }
                                }
                            }

                            // Animated Live Leaderboard with rank-shift transitions
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 22.dp,
                                elevated = true
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.EmojiEvents,
                                            contentDescription = null,
                                            tint = WarmGold,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = s.liveLeaderboard,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = TextPrimary
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    // Fixed-height nested LazyColumn with animateItem() for crisp rank-shift animations
                                    val boardHeight = (state.players.size * 54 + 8).coerceAtMost(320).dp
                                    LazyColumn(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(boardHeight),
                                        userScrollEnabled = false,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        itemsIndexed(
                                            items = state.players,
                                            key = { _, p -> p.uid }
                                        ) { rankIdx, p ->
                                            val prevRank = state.previousRanks[p.uid] ?: rankIdx
                                            val delta = prevRank - rankIdx // >0 moved UP
                                            LeaderboardRankRow(
                                                rank = rankIdx + 1,
                                                player = p,
                                                rankDelta = delta,
                                                ptsUnit = s.ptsUnit,
                                                modifier = Modifier.animateItem(
                                                    placementSpec = spring(dampingRatio = 0.7f, stiffness = 350f)
                                                )
                                            )
                                        }
                                    }
                                }
                            }

                            if (state.isHost) {
                                PrimaryGlowButton(
                                    text = if (isLastQuestion) s.showPodium else s.nextQuestion,
                                    onClick = onNextQuestion,
                                    testTag = "next_question_button",
                                    colors = if (isLastQuestion) listOf(WarmGold, ElectricViolet) else listOf(ElectricCyan, ElectricViolet),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (isLastQuestion) Icons.Rounded.EmojiEvents else Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = null,
                                            tint = InkOnAccent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                Text(
                                    text = s.waitingNextHost,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ElectricCyan,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(86.dp))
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

private enum class OptionVisualState {
    IDLE, SELECTED, CORRECT, WRONG, DIMMED
}

@Composable
private fun AnswerOptionButton(
    label: String,
    text: String,
    visualState: OptionVisualState,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 500f),
        label = "opt_scale"
    )
    val bgColor by animateColorAsState(
        targetValue = when (visualState) {
            OptionVisualState.IDLE -> GlassSurfaceElevated
            OptionVisualState.SELECTED -> ElectricCyan.copy(alpha = 0.22f)
            OptionVisualState.CORRECT -> EmeraldSuccess.copy(alpha = 0.26f)
            OptionVisualState.WRONG -> CoralDanger.copy(alpha = 0.24f)
            OptionVisualState.DIMMED -> ObsidianBg.copy(alpha = 0.55f)
        },
        label = "opt_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when (visualState) {
            OptionVisualState.IDLE -> GlassBorder
            OptionVisualState.SELECTED -> ElectricCyan
            OptionVisualState.CORRECT -> EmeraldSuccess
            OptionVisualState.WRONG -> CoralDanger
            OptionVisualState.DIMMED -> Color.White.copy(alpha = 0.08f)
        },
        label = "opt_border"
    )

    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(shape)
            .background(bgColor)
            .border(BorderStroke(if (visualState == OptionVisualState.IDLE || visualState == OptionVisualState.DIMMED) 1.dp else 1.8.dp, borderColor), shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = ElectricCyan),
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    when (visualState) {
                        OptionVisualState.CORRECT -> EmeraldSuccess
                        OptionVisualState.WRONG -> CoralDanger
                        OptionVisualState.SELECTED -> ElectricCyan
                        else -> Color.White.copy(alpha = 0.08f)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = if (visualState == OptionVisualState.IDLE || visualState == OptionVisualState.DIMMED) TextPrimary else InkOnAccent
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = if (visualState == OptionVisualState.DIMMED) TextSecondary else TextPrimary,
            modifier = Modifier.weight(1f)
        )
        if (visualState == OptionVisualState.CORRECT) {
            Icon(Icons.Rounded.Check, contentDescription = "Correct", tint = EmeraldSuccess, modifier = Modifier.size(22.dp))
        } else if (visualState == OptionVisualState.WRONG) {
            Icon(Icons.Rounded.Close, contentDescription = "Wrong", tint = CoralDanger, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun PlayerStripBadge(
    rank: Int,
    player: RoomPlayer,
    answered: Boolean,
    isReveal: Boolean,
    reactionEmoji: String?
) {
    Box(contentAlignment = Alignment.TopCenter) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(56.dp)
        ) {
            Box {
                AvatarBadgeCircle(
                    avatarId = player.avatarId,
                    size = 42.dp,
                    selected = rank == 1 && player.score > 0
                )
                if (answered) {
                    val statusColor = when {
                        isReveal && player.lastAnswerCorrect -> EmeraldSuccess
                        isReveal -> CoralDanger
                        else -> ElectricCyan
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                            .border(1.5.dp, ObsidianBg, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isReveal && !player.lastAnswerCorrect) Icons.Rounded.Close else Icons.Rounded.Check,
                            contentDescription = null,
                            tint = InkOnAccent,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = player.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = if (rank == 1) WarmGold else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 10.sp
            )
        }
        AnimatedVisibility(
            visible = reactionEmoji != null,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier.offset(y = (-16).dp)
        ) {
            if (reactionEmoji != null) {
                FloatingEmojiBubble(emoji = reactionEmoji)
            }
        }
    }
}

@Composable
private fun LeaderboardRankRow(
    rank: Int,
    player: RoomPlayer,
    rankDelta: Int,
    ptsUnit: String,
    modifier: Modifier = Modifier
) {
    val rankColor = when (rank) {
        1 -> WarmGold
        2 -> SilverRank
        3 -> Color(0xFFEA8A47)
        else -> TextMuted
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (rank == 1) WarmGold.copy(alpha = 0.14f) else ObsidianBg.copy(alpha = 0.55f))
            .border(1.dp, if (rank == 1) WarmGold.copy(alpha = 0.55f) else GlassBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "#$rank",
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = rankColor,
            modifier = Modifier.width(28.dp)
        )
        AvatarBadgeCircle(avatarId = player.avatarId, size = 30.dp)
        Spacer(Modifier.width(10.dp))
        Text(
            text = player.displayName,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (rankDelta > 0) {
            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Rank up", tint = EmeraldSuccess, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        } else if (rankDelta < 0) {
            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Rank down", tint = CoralDanger, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = "${player.score} $ptsUnit",
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = if (rank == 1) WarmGold else ElectricCyan
        )
    }
}
