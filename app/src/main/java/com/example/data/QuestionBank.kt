package com.example.data

import android.content.Context
import org.json.JSONArray

data class PickedQuestionsResult(
    val ids: List<String>,
    val categoryReset: Boolean
)

class QuestionBank(context: Context) {

    private val allQuestionsById: Map<String, QuizQuestion>
    private val questionsByCategory: Map<QuizCategory, List<QuizQuestion>>

    init {
        val loaded = mutableListOf<QuizQuestion>()
        val byCategory = mutableMapOf<QuizCategory, List<QuizQuestion>>()

        QuizCategory.entries.forEach { category ->
            val rawJson = context.applicationContext.assets.open(category.assetFile)
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
            val array = JSONArray(rawJson)
            val categoryList = mutableListOf<QuizQuestion>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val optsEn = obj.getJSONArray("optionsEn").let { arr ->
                    List(arr.length()) { idx -> arr.getString(idx) }
                }
                val optsHi = obj.getJSONArray("optionsHi").let { arr ->
                    List(arr.length()) { idx -> arr.getString(idx) }
                }
                val q = QuizQuestion(
                    id = obj.getString("id"),
                    category = QuizCategory.fromRaw(obj.getString("category")),
                    questionEn = obj.getString("questionEn"),
                    questionHi = obj.getString("questionHi"),
                    optionsEn = optsEn,
                    optionsHi = optsHi,
                    correctIndex = obj.getInt("correctIndex"),
                    explanationEn = obj.getString("explanationEn"),
                    explanationHi = obj.getString("explanationHi")
                )
                categoryList.add(q)
                loaded.add(q)
            }
            byCategory[category] = categoryList
        }

        allQuestionsById = loaded.associateBy { it.id }
        questionsByCategory = byCategory
    }

    fun totalCount(): Int = allQuestionsById.size

    fun totalCountForCategory(category: QuizCategory): Int =
        if (category == QuizCategory.MIXED_FUN) allQuestionsById.size
        else questionsByCategory[category].orEmpty().size

    fun unseenCount(category: QuizCategory, seenIds: Set<String>): Int {
        val pool = if (category == QuizCategory.MIXED_FUN) {
            allQuestionsById.keys
        } else {
            questionsByCategory[category].orEmpty().map { it.id }
        }
        return pool.count { it !in seenIds }
    }

    fun allIdsForCategory(category: QuizCategory): List<String> =
        if (category == QuizCategory.MIXED_FUN) allQuestionsById.keys.toList()
        else questionsByCategory[category].orEmpty().map { it.id }

    fun pickQuestionIds(category: QuizCategory, count: Int = 10): List<String> =
        pickFreshQuestionIds(category, emptySet(), count).ids

    fun pickFreshQuestionIds(
        category: QuizCategory,
        seenIds: Set<String>,
        count: Int = 10
    ): PickedQuestionsResult {
        val fullPool = if (category == QuizCategory.MIXED_FUN) {
            allQuestionsById.values.toList()
        } else {
            questionsByCategory[category].orEmpty()
        }
        val unseen = fullPool.filter { it.id !in seenIds }.shuffled()
        return if (unseen.size >= count) {
            PickedQuestionsResult(
                ids = unseen.take(count).map { it.id },
                categoryReset = false
            )
        } else {
            val remainder = fullPool.filter { it.id in seenIds }.shuffled()
            PickedQuestionsResult(
                ids = (unseen + remainder).take(count).map { it.id },
                categoryReset = true
            )
        }
    }

    fun resolveQuestions(
        ids: List<String>,
        syncedAiQuestions: Map<String, QuizQuestion> = emptyMap(),
        roomCode: String = "",
        roundNumber: Int = 1
    ): List<QuizQuestion> {
        val raw = ids.mapNotNull { id -> syncedAiQuestions[id] ?: allQuestionsById[id] }
        if (roomCode.isBlank() || raw.isEmpty()) return raw

        val batchRng = kotlin.random.Random(stableSeed("$roomCode:$roundNumber"))
        val targetSlots = List(raw.size) { it % 4 }.shuffled(batchRng)

        return raw.mapIndexed { idx, q ->
            if (q.id in syncedAiQuestions) {
                q
            } else {
                val qRng = kotlin.random.Random(stableSeed("$roomCode:$roundNumber:${q.id}"))
                q.withBalancedShuffledOptions(targetSlots[idx], qRng)
            }
        }
    }

    private fun stableSeed(key: String): Long {
        var hash = -3750763034362895579L
        for (ch in key) {
            hash = hash xor ch.code.toLong()
            hash *= 1099511628211L
        }
        return hash
    }
}
