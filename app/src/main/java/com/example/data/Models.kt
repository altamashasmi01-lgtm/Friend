package com.example.data

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsCricket
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.AvatarAmber
import com.example.ui.theme.AvatarIndigo
import com.example.ui.theme.AvatarLime
import com.example.ui.theme.AvatarOrange
import com.example.ui.theme.AvatarPink
import com.example.ui.theme.AvatarTeal
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.WarmGold
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppLanguage(val code: String) {
    EN("EN"),
    HI("HI");

    companion object {
        fun fromRaw(raw: String?): AppLanguage =
            entries.firstOrNull { it.name == raw } ?: EN
    }
}

enum class QuizCategory(
    val id: String,
    val assetFile: String,
    val titleEn: String,
    val titleHi: String,
    val subtitleEn: String,
    val subtitleHi: String,
    val accent: Color,
    val icon: ImageVector
) {
    GENERAL_KNOWLEDGE(
        id = "GENERAL_KNOWLEDGE",
        assetFile = "questions/general_knowledge.json",
        titleEn = "General Knowledge",
        titleHi = "सामान्य ज्ञान",
        subtitleEn = "World facts & science",
        subtitleHi = "दुनिया और विज्ञान",
        accent = ElectricCyan,
        icon = Icons.Rounded.Explore
    ),
    CRICKET(
        id = "CRICKET",
        assetFile = "questions/cricket.json",
        titleEn = "Cricket",
        titleHi = "क्रिकेट",
        subtitleEn = "IPL, World Cups & legends",
        subtitleHi = "IPL, वर्ल्ड कप और दिग्गज",
        accent = EmeraldSuccess,
        icon = Icons.Rounded.SportsCricket
    ),
    BOLLYWOOD(
        id = "BOLLYWOOD",
        assetFile = "questions/bollywood.json",
        titleEn = "Bollywood & Music",
        titleHi = "बॉलीवुड और संगीत",
        subtitleEn = "Movies, icons & hits",
        subtitleHi = "फिल्में, सितारे और गाने",
        accent = AvatarPink,
        icon = Icons.Rounded.MusicNote
    ),
    RIDDLES(
        id = "RIDDLES",
        assetFile = "questions/riddles.json",
        titleEn = "Riddles",
        titleHi = "पहेलियाँ",
        subtitleEn = "Quick brain teasers",
        subtitleHi = "दिमागी पहेलियाँ",
        accent = ElectricViolet,
        icon = Icons.Rounded.Psychology
    ),
    MIXED_FUN(
        id = "MIXED_FUN",
        assetFile = "questions/mixed_fun.json",
        titleEn = "Mixed Fun",
        titleHi = "मिक्स मज़ा",
        subtitleEn = "Food, games & pop culture",
        subtitleHi = "खाना, खेल और मस्ती",
        accent = WarmGold,
        icon = Icons.Rounded.AutoAwesome
    );

    fun title(lang: AppLanguage): String = if (lang == AppLanguage.HI) titleHi else titleEn
    fun subtitle(lang: AppLanguage): String = if (lang == AppLanguage.HI) subtitleHi else subtitleEn

    companion object {
        fun fromRaw(raw: String?): QuizCategory =
            entries.firstOrNull { it.name == raw } ?: GENERAL_KNOWLEDGE
    }
}

enum class RoomStatus {
    LOBBY,
    PLAYING,
    REVEAL,
    FINISHED;

    companion object {
        fun fromRaw(raw: String?): RoomStatus =
            entries.firstOrNull { it.name == raw } ?: LOBBY
    }
}

enum class AppScreen {
    HOME,
    LOBBY,
    GAME,
    PODIUM
}

data class AvatarBadge(
    val id: String,
    val labelEn: String,
    val labelHi: String,
    val primaryColor: Color,
    val secondaryColor: Color,
    val icon: ImageVector
)

val AvatarBadges: List<AvatarBadge> = listOf(
    AvatarBadge("bolt", "Bolt", "बिजली", ElectricCyan, AvatarIndigo, Icons.Rounded.Bolt),
    AvatarBadge("crown", "Crown", "ताज", WarmGold, AvatarOrange, Icons.Rounded.WorkspacePremium),
    AvatarBadge("rocket", "Rocket", "रॉकेट", ElectricViolet, AvatarPink, Icons.Rounded.RocketLaunch),
    AvatarBadge("flame", "Blaze", "अग्नि", AvatarOrange, Color(0xFFF43F5E), Icons.Rounded.LocalFireDepartment),
    AvatarBadge("star", "Nova", "तारा", AvatarAmber, ElectricViolet, Icons.Rounded.Star),
    AvatarBadge("shield", "Titan", "कवच", EmeraldSuccess, AvatarTeal, Icons.Rounded.Shield),
    AvatarBadge("trophy", "Champ", "चैंप", WarmGold, ElectricCyan, Icons.Rounded.EmojiEvents),
    AvatarBadge("spark", "Spark", "चमक", AvatarPink, ElectricViolet, Icons.Rounded.AutoAwesome),
    AvatarBadge("cricket", "Striker", "स्ट्राइकर", AvatarLime, EmeraldSuccess, Icons.Rounded.SportsCricket),
    AvatarBadge("music", "Maestro", "उस्ताद", AvatarIndigo, ElectricCyan, Icons.Rounded.MusicNote),
    AvatarBadge("mind", "Sage", "ज्ञानी", AvatarTeal, ElectricViolet, Icons.Rounded.Psychology),
    AvatarBadge("explore", "Scout", "खोजी", ElectricCyan, EmeraldSuccess, Icons.Rounded.Explore)
)

fun avatarBadgeById(id: String): AvatarBadge =
    AvatarBadges.firstOrNull { it.id == id } ?: AvatarBadges.first()

val QuickReactionEmojis = listOf("🔥", "😂", "👏", "😱")

data class QuizQuestion(
    val id: String,
    val category: QuizCategory,
    val questionEn: String,
    val questionHi: String,
    val optionsEn: List<String>,
    val optionsHi: List<String>,
    val correctIndex: Int,
    val explanationEn: String,
    val explanationHi: String
) {
    fun text(lang: AppLanguage): String = if (lang == AppLanguage.HI) questionHi else questionEn
    fun options(lang: AppLanguage): List<String> = if (lang == AppLanguage.HI) optionsHi else optionsEn
    fun explanation(lang: AppLanguage): String = if (lang == AppLanguage.HI) explanationHi else explanationEn

    fun withBalancedShuffledOptions(
        targetCorrectIndex: Int,
        random: kotlin.random.Random
    ): QuizQuestion {
        if (optionsEn.size != 4 || optionsHi.size != 4 || correctIndex !in 0..3 || targetCorrectIndex !in 0..3) {
            return this
        }
        val wrongIndices = (0..3).filter { it != correctIndex }.shuffled(random)
        val newToOld = IntArray(4)
        var wrongCursor = 0
        for (newIdx in 0..3) {
            newToOld[newIdx] = if (newIdx == targetCorrectIndex) {
                correctIndex
            } else {
                wrongIndices[wrongCursor++]
            }
        }
        return copy(
            optionsEn = newToOld.map { optionsEn[it] },
            optionsHi = newToOld.map { optionsHi[it] },
            correctIndex = targetCorrectIndex
        )
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val avatarId: String = "bolt",
    val preferredLang: String = "EN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Room(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val category: String = QuizCategory.GENERAL_KNOWLEDGE.name,
    val questionCount: Int = 10,
    val secondsPerQuestion: Int = 30,
    val questionIds: List<String> = emptyList(),
    val status: String = RoomStatus.LOBBY.name,
    val currentQuestionIndex: Int = 0,
    val questionStartedAtMs: Long = 0L,
    val roundNumber: Int = 1,
    val memberUids: List<String> = emptyList(),
    val maxPlayers: Int = 6,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): QuizCategory = QuizCategory.fromRaw(category)
    fun statusEnum(): RoomStatus = RoomStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class RoomPlayer(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val uid: String = "",
    val displayName: String = "",
    val avatarId: String = "bolt",
    val role: String = "PLAYER",
    val score: Int = 0,
    val correctCount: Int = 0,
    val answeredCount: Int = 0,
    val totalResponseMs: Long = 0L,
    val streak: Int = 0,
    val lastQuestionIndex: Int = -1,
    val lastAnswerIndex: Int = -1,
    val lastAnswerCorrect: Boolean = false,
    val lastPointsEarned: Int = 0,
    val lastReactionEmoji: String = "",
    val lastReactionNonce: Int = 0,
    val lastReactionAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isHostRole(): Boolean = role == "HOST"
    fun accuracyPercent(totalQuestions: Int): Int {
        if (totalQuestions <= 0) return 0
        return ((correctCount.toFloat() / totalQuestions.toFloat()) * 100f).toInt().coerceIn(0, 100)
    }
    fun avgSecondsPerAnswer(): Float {
        if (answeredCount <= 0) return 0f
        return (totalResponseMs.toFloat() / answeredCount.toFloat()) / 1000f
    }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderAvatarId: String = "bolt",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class ReactionBurst(
    val id: String,
    val senderUid: String,
    val senderName: String,
    val emoji: String
)

enum class QuestionSourceMode {
    AI_FRESH,
    CLASSIC_BANK
}

@Keep
@IgnoreExtraProperties
data class RoomQuestionDoc(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val questionId: String = "",
    val category: String = QuizCategory.MIXED_FUN.name,
    val questionEn: String = "",
    val questionHi: String = "",
    val optionsEn: List<String> = emptyList(),
    val optionsHi: List<String> = emptyList(),
    val correctIndex: Int = 0,
    val explanationEn: String = "",
    val explanationHi: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toQuizQuestion(): QuizQuestion = QuizQuestion(
        id = questionId.ifBlank { id },
        category = QuizCategory.fromRaw(category),
        questionEn = questionEn,
        questionHi = questionHi,
        optionsEn = optionsEn,
        optionsHi = optionsHi,
        correctIndex = correctIndex.coerceIn(0, 3),
        explanationEn = explanationEn,
        explanationHi = explanationHi
    )
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
