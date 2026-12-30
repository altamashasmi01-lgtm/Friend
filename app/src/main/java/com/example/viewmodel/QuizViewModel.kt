package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccessGateStore
import com.example.data.AiQuestionGenerator
import com.example.data.AppLanguage
import com.example.data.AppScreen
import com.example.data.ChatMessage
import com.example.data.JoinRoomFailure
import com.example.data.QuestionBank
import com.example.data.QuestionSourceMode
import com.example.data.QuizCategory
import com.example.data.QuizQuestion
import com.example.data.QuizRepository
import com.example.data.ReactionBurst
import com.example.data.Room
import com.example.data.RoomPlayer
import com.example.data.RoomStatus
import com.example.data.stringsFor
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class QuizUiState(
    val currentUserId: String = "",
    val screen: AppScreen = AppScreen.HOME,
    val language: AppLanguage = AppLanguage.EN,
    val displayName: String = "",
    val avatarId: String = "bolt",
    val selectedCategory: QuizCategory = QuizCategory.MIXED_FUN,
    val questionMode: QuestionSourceMode = QuestionSourceMode.CLASSIC_BANK,
    val seenQuestionCount: Int = 0,
    val unseenInSelectedCategory: Int = 3000,
    val totalInSelectedCategory: Int = 3000,
    val totalBankQuestions: Int = 3000,
    val isGeneratingAiQuestions: Boolean = false,
    val joinCodeInput: String = "",
    val isBusy: Boolean = false,
    val statusBanner: String? = null,
    val recentRooms: List<Room> = emptyList(),
    val activeRoom: Room? = null,
    val players: List<RoomPlayer> = emptyList(),
    val previousRanks: Map<String, Int> = emptyMap(),
    val messages: List<ChatMessage> = emptyList(),
    val activeQuestions: List<QuizQuestion> = emptyList(),
    val remainingSeconds: Float = 30f,
    val selectedOptionForCurrentQ: Int? = null,
    val answeredQuestionIndex: Int = -1,
    val lastPointsDelta: Int = 0,
    val isChatOpen: Boolean = false,
    val unreadMessages: Int = 0,
    val activeBursts: List<ReactionBurst> = emptyList()
) {
    val strings get() = stringsFor(language)
    val currentPlayer: RoomPlayer? get() = players.firstOrNull { it.uid == currentUserId }
    val isHost: Boolean get() = activeRoom?.hostUid == currentUserId
    val currentQuestion: QuizQuestion?
        get() {
            val room = activeRoom ?: return null
            return activeQuestions.getOrNull(room.currentQuestionIndex)
        }
}

class QuizViewModel(
    private val repository: QuizRepository,
    private val questionBank: QuestionBank,
    private val aiGenerator: AiQuestionGenerator,
    private val accessGateStore: AccessGateStore,
    private val currentUserId: String,
    initialDisplayName: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        QuizUiState(
            currentUserId = currentUserId,
            displayName = initialDisplayName.take(24),
            totalBankQuestions = questionBank.totalCount(),
            seenQuestionCount = accessGateStore.getSeenQuestionIds().size,
            unseenInSelectedCategory = questionBank.unseenCount(
                QuizCategory.MIXED_FUN,
                accessGateStore.getSeenQuestionIds()
            ),
            totalInSelectedCategory = questionBank.totalCountForCategory(QuizCategory.MIXED_FUN)
        )
    )
    val uiState: StateFlow<QuizUiState> = _uiState.asStateFlow()

    private var recentRoomsJob: Job? = null
    private var roomJob: Job? = null
    private var playersJob: Job? = null
    private var messagesJob: Job? = null
    private var roomQuestionsJob: Job? = null
    private var timerJob: Job? = null

    private var syncedAiQuestions: Map<String, QuizQuestion> = emptyMap()
    private val seenReactionNonces = mutableMapOf<String, Int>()
    private var lastObservedMessageCount = 0
    private var lastObservedQuestionKey = ""
    private var lastAutoRevealedKey = ""

    init {
        loadProfile()
        observeRecentRooms()
    }

    private fun refreshAntiRepeatCounts(category: QuizCategory = _uiState.value.selectedCategory) {
        val seen = accessGateStore.getSeenQuestionIds()
        _uiState.update {
            it.copy(
                seenQuestionCount = seen.size,
                unseenInSelectedCategory = questionBank.unseenCount(category, seen),
                totalInSelectedCategory = questionBank.totalCountForCategory(category),
                totalBankQuestions = questionBank.totalCount()
            )
        }
    }

    private fun loadProfile() {
        viewModelScope.launch {
            repository.loadUserProfile(currentUserId).onSuccess { profile ->
                if (profile != null) {
                    _uiState.update { state ->
                        state.copy(
                            displayName = profile.displayName.ifBlank { state.displayName },
                            avatarId = profile.avatarId.ifBlank { state.avatarId },
                            language = AppLanguage.fromRaw(profile.preferredLang)
                        )
                    }
                }
            }
        }
    }

    private fun observeRecentRooms() {
        recentRoomsJob?.cancel()
        recentRoomsJob = viewModelScope.launch {
            repository.observeRecentRooms(currentUserId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "Failed observing recent rooms", fsError ?: error)
                }
                .collect { rooms ->
                    _uiState.update { it.copy(recentRooms = rooms) }
                }
        }
    }

    fun toggleLanguage() {
        val next = if (_uiState.value.language == AppLanguage.EN) AppLanguage.HI else AppLanguage.EN
        _uiState.update { it.copy(language = next) }
        val name = _uiState.value.displayName.trim()
        if (name.isNotEmpty()) {
            viewModelScope.launch {
                repository.saveUserProfile(name, _uiState.value.avatarId, next)
            }
        }
    }

    fun updateDisplayName(name: String) {
        _uiState.update { it.copy(displayName = name.take(24), statusBanner = null) }
    }

    fun selectAvatar(avatarId: String) {
        _uiState.update { it.copy(avatarId = avatarId) }
    }

    fun selectQuestionMode(mode: QuestionSourceMode) {
        _uiState.update { it.copy(questionMode = mode, statusBanner = null) }
    }

    fun resetSeenQuestions() {
        accessGateStore.clearAllSeenQuestions()
        refreshAntiRepeatCounts()
        setBanner(
            if (_uiState.value.language == AppLanguage.HI) {
                "सवाल हिस्ट्री रीसेट हो गई — अब सभी ${questionBank.totalCount()} रोस्ट सवाल फिर से नए हैं!"
            } else {
                "Question history cleared — all ${questionBank.totalCount()} roast questions are fresh again!"
            }
        )
    }

    fun selectCategory(category: QuizCategory) {
        _uiState.update { it.copy(selectedCategory = category) }
        refreshAntiRepeatCounts(category)
        val room = _uiState.value.activeRoom
        if (room != null && room.hostUid == currentUserId && room.statusEnum() == RoomStatus.LOBBY) {
            viewModelScope.launch {
                val ids = pickClassicFreshIds(category, room.questionCount)
                repository.updateRoomCategory(room.roomCode, category, ids)
                    .onFailure { err -> setBanner(err.localizedMessage ?: "Failed updating category") }
            }
        }
    }

    private fun pickClassicFreshIds(category: QuizCategory, count: Int): List<String> {
        val seen = accessGateStore.getSeenQuestionIds()
        val picked = questionBank.pickFreshQuestionIds(category, seen, count)
        if (picked.categoryReset) {
            accessGateStore.resetSeenForCategory(questionBank.allIdsForCategory(category))
        }
        return picked.ids
    }

    fun updateJoinCode(input: String) {
        val filtered = input.uppercase().filter { it.isLetterOrDigit() }.take(6)
        _uiState.update { it.copy(joinCodeInput = filtered, statusBanner = null) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    private fun setBanner(msg: String) {
        _uiState.update { it.copy(statusBanner = msg) }
    }

    fun createRoom() {
        val state = _uiState.value
        val name = state.displayName.trim()
        if (name.isEmpty()) {
            setBanner(state.strings.enterValidName)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusBanner = null) }
            repository.saveUserProfile(name, state.avatarId, state.language)
            val questionIds = pickClassicFreshIds(state.selectedCategory, 10)
            repository.createRoom(
                displayName = name,
                avatarId = state.avatarId,
                category = state.selectedCategory,
                questionIds = questionIds,
                questionCount = 10,
                secondsPerQuestion = 30
            ).onSuccess { code ->
                attachToRoom(code)
            }.onFailure { err ->
                setBanner(err.localizedMessage ?: "Could not create room")
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun joinRoom(overrideCode: String? = null) {
        val state = _uiState.value
        val name = state.displayName.trim()
        if (name.isEmpty()) {
            setBanner(state.strings.enterValidName)
            return
        }
        val code = (overrideCode ?: state.joinCodeInput).trim().uppercase()
        if (code.length != 6) {
            setBanner(state.strings.enterValidCode)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusBanner = null) }
            repository.saveUserProfile(name, state.avatarId, state.language)
            repository.joinRoom(code, name, state.avatarId)
                .onSuccess { joinedCode ->
                    _uiState.update { it.copy(joinCodeInput = "") }
                    attachToRoom(joinedCode)
                }
                .onFailure { err ->
                    val message = when (err) {
                        is JoinRoomFailure.NotFound -> state.strings.roomNotFound
                        is JoinRoomFailure.Full -> state.strings.roomFull
                        is JoinRoomFailure.AlreadyStarted -> state.strings.roomAlreadyStarted
                        else -> err.localizedMessage ?: "Unable to join room"
                    }
                    setBanner(message)
                }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun attachToRoom(roomCode: String) {
        detachRoomListeners()
        syncedAiQuestions = emptyMap()
        seenReactionNonces.clear()
        lastObservedMessageCount = 0
        lastObservedQuestionKey = ""
        lastAutoRevealedKey = ""

        roomQuestionsJob = viewModelScope.launch {
            repository.observeRoomQuestions(roomCode, currentUserId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "Room questions listener error", fsError ?: error)
                }
                .collect { aiMap ->
                    syncedAiQuestions = aiMap
                    val room = _uiState.value.activeRoom ?: return@collect
                    val resolved = questionBank.resolveQuestions(room.questionIds, syncedAiQuestions, room.roomCode, room.roundNumber)
                    _uiState.update { it.copy(activeQuestions = resolved) }
                }
        }

        roomJob = viewModelScope.launch {
            repository.observeRoom(roomCode, currentUserId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "Room listener error", fsError ?: error)
                    setBanner(fsError?.localizedMessage ?: "Connection interrupted")
                }
                .collect { room ->
                    if (room == null) {
                        if (_uiState.value.activeRoom != null) {
                            val lang = _uiState.value.language
                            detachRoomListeners()
                            refreshAntiRepeatCounts()
                            _uiState.update {
                                it.copy(
                                    screen = AppScreen.HOME,
                                    activeRoom = null,
                                    players = emptyList(),
                                    messages = emptyList(),
                                    activeQuestions = emptyList(),
                                    isChatOpen = false,
                                    unreadMessages = 0,
                                    activeBursts = emptyList(),
                                    selectedOptionForCurrentQ = null,
                                    answeredQuestionIndex = -1,
                                    lastPointsDelta = 0,
                                    isGeneratingAiQuestions = false,
                                    isBusy = false,
                                    statusBanner = if (lang == AppLanguage.HI) {
                                        "होस्ट ने यह रूम बंद कर दिया है।"
                                    } else {
                                        "The host closed this room."
                                    }
                                )
                            }
                        }
                        return@collect
                    }
                    val resolvedQuestions = questionBank.resolveQuestions(room.questionIds, syncedAiQuestions, room.roomCode, room.roundNumber)
                    val targetScreen = when (room.statusEnum()) {
                        RoomStatus.LOBBY -> AppScreen.LOBBY
                        RoomStatus.PLAYING, RoomStatus.REVEAL -> AppScreen.GAME
                        RoomStatus.FINISHED -> AppScreen.PODIUM
                    }
                    val questionKey = "${room.roundNumber}_${room.currentQuestionIndex}"
                    val questionChanged = questionKey != lastObservedQuestionKey
                    if (questionChanged) {
                        lastObservedQuestionKey = questionKey
                    }

                    if (room.statusEnum() == RoomStatus.PLAYING) {
                        accessGateStore.markQuestionsSeen(room.questionIds)
                        refreshAntiRepeatCounts(room.categoryEnum())
                    }

                    _uiState.update { prev ->
                        prev.copy(
                            activeRoom = room,
                            selectedCategory = room.categoryEnum(),
                            activeQuestions = resolvedQuestions,
                            screen = targetScreen,
                            selectedOptionForCurrentQ = if (questionChanged) null else prev.selectedOptionForCurrentQ,
                            answeredQuestionIndex = if (questionChanged) -1 else prev.answeredQuestionIndex,
                            lastPointsDelta = if (questionChanged) 0 else prev.lastPointsDelta
                        )
                    }
                    syncCountdownTimer(room)
                }
        }

        playersJob = viewModelScope.launch {
            repository.observePlayers(roomCode, currentUserId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "Players listener error", fsError ?: error)
                }
                .collect { players ->
                    val oldRanks = _uiState.value.players.mapIndexed { idx, p -> p.uid to idx }.toMap()
                    val now = System.currentTimeMillis()
                    val newBursts = mutableListOf<ReactionBurst>()
                    players.forEach { p ->
                        val prevNonce = seenReactionNonces[p.uid]
                        if (prevNonce == null) {
                            seenReactionNonces[p.uid] = p.lastReactionNonce
                        } else if (p.lastReactionNonce > prevNonce && p.lastReactionEmoji.isNotBlank()) {
                            seenReactionNonces[p.uid] = p.lastReactionNonce
                            if (now - p.lastReactionAtMs < 15_000L) {
                                newBursts.add(
                                    ReactionBurst(
                                        id = "${p.uid}_${p.lastReactionNonce}",
                                        senderUid = p.uid,
                                        senderName = p.displayName,
                                        emoji = p.lastReactionEmoji
                                    )
                                )
                            }
                        }
                    }

                    _uiState.update { state ->
                        state.copy(
                            players = players,
                            previousRanks = if (oldRanks.isNotEmpty()) oldRanks else state.previousRanks
                        )
                    }

                    newBursts.forEach { enqueueReactionBurst(it) }
                    maybeAutoRevealIfAllAnswered()
                }
        }

        messagesJob = viewModelScope.launch {
            repository.observeMessages(roomCode, currentUserId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "Chat listener error", fsError ?: error)
                }
                .collect { msgs ->
                    val added = (msgs.size - lastObservedMessageCount).coerceAtLeast(0)
                    val isInitial = lastObservedMessageCount == 0
                    lastObservedMessageCount = msgs.size
                    _uiState.update { state ->
                        state.copy(
                            messages = msgs,
                            unreadMessages = if (state.isChatOpen || isInitial) 0 else state.unreadMessages + added
                        )
                    }
                }
        }
    }

    private fun enqueueReactionBurst(burst: ReactionBurst) {
        _uiState.update { state ->
            state.copy(activeBursts = (state.activeBursts + burst).takeLast(12))
        }
        viewModelScope.launch {
            delay(2300L)
            _uiState.update { state ->
                state.copy(activeBursts = state.activeBursts.filterNot { it.id == burst.id })
            }
        }
    }

    private fun syncCountdownTimer(room: Room) {
        timerJob?.cancel()
        if (room.statusEnum() != RoomStatus.PLAYING) {
            _uiState.update { it.copy(remainingSeconds = 0f) }
            return
        }
        val totalMs = room.secondsPerQuestion * 1000L
        timerJob = viewModelScope.launch {
            while (true) {
                val elapsed = (System.currentTimeMillis() - room.questionStartedAtMs).coerceAtLeast(0L)
                val remainingMs = (totalMs - elapsed).coerceAtLeast(0L)
                _uiState.update { it.copy(remainingSeconds = remainingMs / 1000f) }
                if (remainingMs == 0L) {
                    val key = "${room.roundNumber}_${room.currentQuestionIndex}"
                    if (room.hostUid == currentUserId && lastAutoRevealedKey != key) {
                        lastAutoRevealedKey = key
                        repository.revealQuestion(room.roomCode)
                    }
                    break
                }
                delay(60L)
            }
        }
    }

    private fun maybeAutoRevealIfAllAnswered() {
        val state = _uiState.value
        val room = state.activeRoom ?: return
        if (room.hostUid != currentUserId || room.statusEnum() != RoomStatus.PLAYING) return
        if (state.players.isEmpty()) return
        val allAnswered = state.players.all { it.lastQuestionIndex == room.currentQuestionIndex }
        val key = "${room.roundNumber}_${room.currentQuestionIndex}"
        if (allAnswered && lastAutoRevealedKey != key) {
            lastAutoRevealedKey = key
            viewModelScope.launch {
                delay(450L)
                repository.revealQuestion(room.roomCode)
            }
        }
    }

    fun startGame() {
        val state = _uiState.value
        val room = state.activeRoom ?: return
        if (!state.isHost) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusBanner = null) }
            if (state.questionMode == QuestionSourceMode.AI_FRESH) {
                _uiState.update { it.copy(isGeneratingAiQuestions = true) }
                val avoidPrompts = state.activeQuestions.map { it.questionHi.ifBlank { it.questionEn } }
                val aiResult = aiGenerator.generateFreshQuestions(
                    category = room.categoryEnum(),
                    count = room.questionCount,
                    avoidPrompts = avoidPrompts,
                    roundNumber = room.roundNumber
                )
                _uiState.update { it.copy(isGeneratingAiQuestions = false) }
                val freshQuestions = aiResult.getOrElse { err ->
                    setBanner(
                        if (state.language == AppLanguage.HI) {
                            "AI सवाल नहीं बन पाए: ${err.localizedMessage}. Classic मोड चुनें या दोबारा कोशिश करें।"
                        } else {
                            "AI generation failed: ${err.localizedMessage}. Retry or switch to Classic mode."
                        }
                    )
                    _uiState.update { it.copy(isBusy = false) }
                    return@launch
                }
                repository.saveRoomQuestions(room.roomCode, freshQuestions)
                    .onFailure { err ->
                        setBanner(err.localizedMessage ?: "Failed syncing AI questions to room")
                        _uiState.update { it.copy(isBusy = false) }
                        return@launch
                    }
                syncedAiQuestions = syncedAiQuestions + freshQuestions.associateBy { it.id }
                repository.startGame(room.roomCode, freshQuestions.map { it.id })
                    .onFailure { setBanner(it.localizedMessage ?: "Could not start game") }
            } else {
                val ids = pickClassicFreshIds(room.categoryEnum(), room.questionCount)
                accessGateStore.markQuestionsSeen(ids)
                refreshAntiRepeatCounts(room.categoryEnum())
                repository.startGame(room.roomCode, ids)
                    .onFailure { setBanner(it.localizedMessage ?: "Could not start game") }
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun submitAnswer(optionIndex: Int) {
        val state = _uiState.value
        val room = state.activeRoom ?: return
        val question = state.currentQuestion ?: return
        val player = state.currentPlayer ?: return
        if (room.statusEnum() != RoomStatus.PLAYING) return
        if (state.answeredQuestionIndex == room.currentQuestionIndex || player.lastQuestionIndex == room.currentQuestionIndex) return

        val responseMs = (System.currentTimeMillis() - room.questionStartedAtMs)
            .coerceIn(0L, room.secondsPerQuestion * 1000L)
        val isCorrect = optionIndex == question.correctIndex

        _uiState.update {
            it.copy(
                selectedOptionForCurrentQ = optionIndex,
                answeredQuestionIndex = room.currentQuestionIndex
            )
        }

        viewModelScope.launch {
            repository.submitAnswer(
                roomCode = room.roomCode,
                currentPlayer = player,
                questionIndex = room.currentQuestionIndex,
                selectedIndex = optionIndex,
                isCorrect = isCorrect,
                responseMs = responseMs,
                secondsPerQuestion = room.secondsPerQuestion
            ).onSuccess { delta ->
                _uiState.update { it.copy(lastPointsDelta = delta) }
            }.onFailure { err ->
                setBanner(err.localizedMessage ?: "Could not submit answer")
            }
        }
    }

    fun advanceNextQuestion() {
        val state = _uiState.value
        val room = state.activeRoom ?: return
        if (!state.isHost) return
        viewModelScope.launch {
            repository.advanceQuestion(
                roomCode = room.roomCode,
                nextIndex = room.currentQuestionIndex + 1,
                totalQuestions = room.questionIds.size.coerceAtLeast(1)
            ).onFailure { setBanner(it.localizedMessage ?: "Could not advance question") }
        }
    }

    fun sendReaction(emoji: String) {
        val state = _uiState.value
        val room = state.activeRoom ?: return
        val player = state.currentPlayer ?: return
        viewModelScope.launch {
            repository.sendReaction(room.roomCode, player, emoji)
        }
    }

    fun sendChatMessage(text: String) {
        val state = _uiState.value
        val room = state.activeRoom ?: return
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.sendMessage(
                roomCode = room.roomCode,
                displayName = state.displayName.ifBlank { state.currentPlayer?.displayName ?: "Player" },
                avatarId = state.avatarId,
                text = text
            ).onFailure { setBanner(it.localizedMessage ?: "Message failed to send") }
        }
    }

    fun toggleChat(open: Boolean) {
        _uiState.update {
            it.copy(
                isChatOpen = open,
                unreadMessages = if (open) 0 else it.unreadMessages
            )
        }
    }

    fun playAgain() {
        val state = _uiState.value
        val room = state.activeRoom ?: return
        if (!state.isHost) return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val freshIds = pickClassicFreshIds(room.categoryEnum(), room.questionCount)
            repository.playAgain(room, state.players, freshIds)
                .onFailure { setBanner(it.localizedMessage ?: "Could not restart match") }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun switchToClassicAndStart() {
        _uiState.update { it.copy(questionMode = QuestionSourceMode.CLASSIC_BANK, statusBanner = null) }
        startGame()
    }

    fun deleteActiveRoom() {
        val room = _uiState.value.activeRoom ?: return
        deleteRoom(room)
    }

    fun deleteRoom(room: Room) {
        val isActive = _uiState.value.activeRoom?.roomCode == room.roomCode
        val lang = _uiState.value.language
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, statusBanner = null) }
            if (room.hostUid == currentUserId) {
                repository.deleteRoom(room)
                    .onSuccess {
                        if (isActive) {
                            detachRoomListeners()
                            refreshAntiRepeatCounts()
                            _uiState.update {
                                it.copy(
                                    screen = AppScreen.HOME,
                                    activeRoom = null,
                                    players = emptyList(),
                                    messages = emptyList(),
                                    activeQuestions = emptyList(),
                                    isChatOpen = false,
                                    unreadMessages = 0,
                                    activeBursts = emptyList(),
                                    selectedOptionForCurrentQ = null,
                                    answeredQuestionIndex = -1,
                                    lastPointsDelta = 0,
                                    isGeneratingAiQuestions = false
                                )
                            }
                        }
                        setBanner(
                            if (lang == AppLanguage.HI) {
                                "रूम ${room.roomCode} डिलीट हो गया।"
                            } else {
                                "Room ${room.roomCode} deleted."
                            }
                        )
                    }
                    .onFailure { err ->
                        setBanner(err.localizedMessage ?: "Could not delete room")
                    }
            } else {
                repository.leaveRoom(room)
                    .onSuccess {
                        if (isActive) {
                            leaveToHome()
                        } else {
                            setBanner(
                                if (lang == AppLanguage.HI) {
                                    "आप रूम ${room.roomCode} से बाहर निकल गए।"
                                } else {
                                    "Left room ${room.roomCode}."
                                }
                            )
                        }
                    }
                    .onFailure { err ->
                        setBanner(err.localizedMessage ?: "Could not leave room")
                    }
            }
            _uiState.update { it.copy(isBusy = false) }
        }
    }

    fun leaveToHome() {
        val room = _uiState.value.activeRoom
        detachRoomListeners()
        refreshAntiRepeatCounts()
        _uiState.update {
            it.copy(
                screen = AppScreen.HOME,
                activeRoom = null,
                players = emptyList(),
                messages = emptyList(),
                isChatOpen = false,
                unreadMessages = 0,
                activeBursts = emptyList(),
                selectedOptionForCurrentQ = null,
                answeredQuestionIndex = -1,
                lastPointsDelta = 0,
                isGeneratingAiQuestions = false
            )
        }
        if (room != null && room.hostUid != currentUserId) {
            viewModelScope.launch {
                repository.leaveRoom(room)
            }
        }
    }

    fun detachRoomListeners() {
        roomJob?.cancel(); roomJob = null
        playersJob?.cancel(); playersJob = null
        messagesJob?.cancel(); messagesJob = null
        roomQuestionsJob?.cancel(); roomQuestionsJob = null
        timerJob?.cancel(); timerJob = null
    }

    override fun onCleared() {
        super.onCleared()
        recentRoomsJob?.cancel()
        detachRoomListeners()
    }

    private companion object {
        const val TAG = "QuizViewModel"
    }
}
