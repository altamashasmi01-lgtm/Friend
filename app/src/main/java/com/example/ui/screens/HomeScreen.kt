package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppLanguage
import com.example.data.AvatarBadges
import com.example.data.QuestionSourceMode
import com.example.data.QuizCategory
import com.example.data.Room
import com.example.ui.components.ArenaBackdrop
import com.example.ui.components.AvatarBadgeCircle
import com.example.ui.components.BrandTopBar
import com.example.ui.components.GlassCard
import com.example.ui.components.PrimaryGlowButton
import com.example.ui.components.StatPill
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    state: QuizUiState,
    onToggleLanguage: () -> Unit,
    onLockApp: () -> Unit,
    onSignOut: () -> Unit,
    onNameChange: (String) -> Unit,
    onAvatarSelect: (String) -> Unit,
    onCategorySelect: (QuizCategory) -> Unit,
    onQuestionModeSelect: (QuestionSourceMode) -> Unit,
    onResetSeen: () -> Unit,
    onJoinCodeChange: (String) -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: (String?) -> Unit,
    onDeleteRoom: (Room) -> Unit,
    onDismissBanner: () -> Unit
) {
    val s = state.strings
    var roomPendingAction by remember { mutableStateOf<Room?>(null) }

    roomPendingAction?.let { target ->
        val isHost = target.hostUid == state.currentUserId
        DeleteRoomConfirmDialog(
            roomCode = target.roomCode,
            isHost = isHost,
            language = state.language,
            onConfirm = {
                roomPendingAction = null
                onDeleteRoom(target)
            },
            onDismiss = { roomPendingAction = null }
        )
    }

    ArenaBackdrop {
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
                trailingText = s.tagline,
                onLockApp = onLockApp,
                onSignOut = onSignOut,
                modifier = Modifier.widthIn(max = 640.dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (state.statusBanner != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CoralDanger.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, CoralDanger.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = state.statusBanner,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onDismissBanner) {
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = TextPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                // Player identity card: Display name + stylish avatar badges
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AvatarBadgeCircle(
                                avatarId = state.avatarId,
                                size = 54.dp,
                                selected = true
                            )
                            Spacer(Modifier.width(12.dp))
                            OutlinedTextField(
                                value = state.displayName,
                                onValueChange = onNameChange,
                                label = { Text(s.displayNameLabel) },
                                placeholder = { Text(s.displayNamePlaceholder, color = TextMuted) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Person, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(20.dp))
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ElectricCyan,
                                    unfocusedBorderColor = GlassBorder,
                                    focusedLabelColor = ElectricCyan,
                                    unfocusedLabelColor = TextSecondary,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                    cursorColor = ElectricCyan,
                                    focusedContainerColor = ObsidianBg.copy(alpha = 0.5f),
                                    unfocusedContainerColor = ObsidianBg.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("display_name_input")
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = s.pickAvatar,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(end = 6.dp)
                        ) {
                            items(AvatarBadges, key = { it.id }) { badge ->
                                val isSelected = badge.id == state.avatarId
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onAvatarSelect(badge.id) }
                                        .padding(2.dp)
                                        .testTag("avatar_badge_${badge.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AvatarBadgeCircle(
                                        avatarId = badge.id,
                                        size = 46.dp,
                                        selected = isSelected
                                    )
                                }
                            }
                        }
                    }
                }

                // Create Private Room Card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentBorder = ElectricCyan.copy(alpha = 0.55f)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = s.createRoomTitle,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = s.createRoomSubtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            StatPill(label = s.matchSettingsSummary.substringBefore(" •"), accent = WarmGold)
                        }

                        Spacer(Modifier.height(14.dp))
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
                            QuizCategory.entries.forEach { category ->
                                val selected = category == state.selectedCategory
                                CategoryChip(
                                    category = category,
                                    label = category.title(state.language),
                                    selected = selected,
                                    onClick = { onCategorySelect(category) }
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
                            onSelectMode = onQuestionModeSelect,
                            onResetSeen = onResetSeen
                        )

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = s.matchSettingsSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        val createLabel = when (state.questionMode) {
                            QuestionSourceMode.AI_FRESH ->
                                if (state.language == AppLanguage.HI) "AI रूम बनाएं" else "Create AI Room"
                            QuestionSourceMode.CLASSIC_BANK ->
                                if (state.language == AppLanguage.HI) "क्लासिक रूम बनाएं" else "Create Classic Room"
                        }
                        PrimaryGlowButton(
                            text = createLabel,
                            isLoading = state.isBusy,
                            onClick = onCreateRoom,
                            testTag = "create_room_button",
                            leadingIcon = {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = InkOnAccent, modifier = Modifier.size(22.dp))
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Join Private Room Card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentBorder = ElectricViolet.copy(alpha = 0.5f)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = s.joinRoomTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = state.joinCodeInput,
                                onValueChange = onJoinCodeChange,
                                placeholder = {
                                    Text(
                                        s.joinRoomPlaceholder,
                                        color = TextMuted,
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Key, contentDescription = null, tint = ElectricViolet, modifier = Modifier.size(20.dp))
                                },
                                textStyle = TextStyle(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    letterSpacing = 3.sp,
                                    color = TextPrimary
                                ),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ElectricViolet,
                                    unfocusedBorderColor = GlassBorder,
                                    cursorColor = ElectricViolet,
                                    focusedContainerColor = ObsidianBg.copy(alpha = 0.6f),
                                    unfocusedContainerColor = ObsidianBg.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("join_code_input")
                            )
                            Spacer(Modifier.width(10.dp))
                            PrimaryGlowButton(
                                text = s.joinRoomBtn,
                                enabled = state.joinCodeInput.length == 6 && !state.isBusy,
                                onClick = { onJoinRoom(null) },
                                testTag = "join_room_button",
                                colors = listOf(ElectricViolet, ElectricCyan),
                                modifier = Modifier.width(112.dp)
                            )
                        }
                    }
                }

                // Active / Recent Rooms Quick Resume
                if (state.recentRooms.isNotEmpty()) {
                    Text(
                        text = s.yourRooms,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                    state.recentRooms.forEach { room ->
                        RecentRoomRow(
                            room = room,
                            isHost = room.hostUid == state.currentUserId,
                            language = state.language,
                            onClick = { onJoinRoom(room.roomCode) },
                            onDeleteOrLeave = { roomPendingAction = room }
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun CategoryChip(
    category: QuizCategory,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (selected) category.accent.copy(alpha = 0.22f) else ObsidianBg.copy(alpha = 0.55f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) category.accent else GlassBorder
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("category_chip_${category.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = category.icon,
                contentDescription = null,
                tint = if (selected) category.accent else TextSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) TextPrimary else TextSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
fun QuestionModeSelector(
    language: AppLanguage,
    selectedMode: QuestionSourceMode,
    unseenInCategory: Int,
    totalInCategory: Int,
    seenTotal: Int,
    onSelectMode: (QuestionSourceMode) -> Unit,
    onResetSeen: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isHi = language == AppLanguage.HI
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = if (isHi) "सवाल मोड चुनें" else "Question Mode",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ModeOptionPill(
                title = if (isHi) "बॉयज रोस्ट AI" else "Boys Roast AI",
                subtitle = if (isHi) "अनलिमिटेड खिल्सानी" else "Unlimited teasing",
                icon = Icons.Rounded.AutoAwesome,
                accent = ElectricCyan,
                selected = selectedMode == QuestionSourceMode.AI_FRESH,
                testTag = "mode_ai_fresh_button",
                onClick = { onSelectMode(QuestionSourceMode.AI_FRESH) },
                modifier = Modifier.weight(1f)
            )
            ModeOptionPill(
                title = if (isHi) "क्लासिक रोस्ट" else "Classic Roast",
                subtitle = if (isHi) "$unseenInCategory/$totalInCategory रोस्ट बाकी" else "$unseenInCategory/$totalInCategory roast Qs",
                icon = Icons.Rounded.MenuBook,
                accent = WarmGold,
                selected = selectedMode == QuestionSourceMode.CLASSIC_BANK,
                testTag = "mode_classic_bank_button",
                onClick = { onSelectMode(QuestionSourceMode.CLASSIC_BANK) },
                modifier = Modifier.weight(1f)
            )
        }
        if (selectedMode == QuestionSourceMode.CLASSIC_BANK && seenTotal > 0 && onResetSeen != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isHi) {
                        "देखे गए सवाल: $seenTotal (खत्म होने पर रीसेट)"
                    } else {
                        "Anti-repeat tracking $seenTotal seen"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                TextButton(
                    onClick = onResetSeen,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reset_seen_questions_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = if (isHi) "हिस्ट्री रीसेट करें" else "Reset history",
                        tint = WarmGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isHi) "रीसेट" else "Reset",
                        style = MaterialTheme.typography.labelMedium,
                        color = WarmGold,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeOptionPill(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) accent.copy(alpha = 0.2f) else ObsidianBg.copy(alpha = 0.55f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else GlassBorder
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else TextSecondary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) TextPrimary else TextSecondary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) accent else TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun DeleteRoomConfirmDialog(
    roomCode: String,
    isHost: Boolean,
    language: AppLanguage,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val isHi = language == AppLanguage.HI
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF131A2F),
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Text(
                text = when {
                    isHost && isHi -> "रूम $roomCode डिलीट करें?"
                    isHost -> "Delete Room $roomCode?"
                    isHi -> "रूम $roomCode छोड़ें?"
                    else -> "Leave Room $roomCode?"
                },
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = when {
                    isHost && isHi -> "यह रूम और इसकी चैट हमेशा के लिए हट जाएगी ताकि आप नया रूम साफ-सुथरे तरीके से बना सकें।"
                    isHost -> "This will permanently close and delete this room and its chat for all players."
                    isHi -> "आप इस रूम की लिस्ट से बाहर निकल जाएंगे।"
                    else -> "You will be removed from this room and your active rooms list."
                },
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_delete_room_button")
            ) {
                Text(
                    text = when {
                        isHost && isHi -> "डिलीट करें"
                        isHost -> "Delete"
                        isHi -> "छोड़ें"
                        else -> "Leave"
                    },
                    color = CoralDanger,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = if (isHi) "रद्द करें" else "Cancel",
                    color = TextSecondary
                )
            }
        }
    )
}

@Composable
private fun RecentRoomRow(
    room: Room,
    isHost: Boolean,
    language: AppLanguage,
    onClick: () -> Unit,
    onDeleteOrLeave: () -> Unit
) {
    val category = room.categoryEnum()
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("recent_room_${room.roomCode}"),
        cornerRadius = 18.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(category.accent.copy(alpha = 0.3f), ObsidianBg)
                            )
                        )
                        .border(1.dp, category.accent.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(category.icon, contentDescription = null, tint = category.accent, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = room.roomCode,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = 2.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = "${category.title(language)} • ${room.memberUids.size}/${room.maxPlayers}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = EmeraldSuccess.copy(alpha = 0.16f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = room.status,
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldSuccess
                        )
                        Spacer(Modifier.width(3.dp))
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = EmeraldSuccess,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onDeleteOrLeave,
                    modifier = Modifier.testTag("delete_room_${room.roomCode}")
                ) {
                    Icon(
                        imageVector = if (isHost) Icons.Rounded.DeleteOutline else Icons.AutoMirrored.Rounded.ExitToApp,
                        contentDescription = if (isHost) "Delete room" else "Leave room",
                        tint = if (isHost) CoralDanger else TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
