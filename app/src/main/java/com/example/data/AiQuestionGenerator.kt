package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.random.Random

private const val AI_TAG = "AiQuestionGen"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AiQuestionGenerator {

    private val questionSchema = Schema.obj(
        properties = mapOf(
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "questionEn" to Schema.string(description = "Short, clear MCQ question in English"),
                        "questionHi" to Schema.string(description = "Accurate Hindi (Devanagari) translation of the question"),
                        "optionsEn" to Schema.array(
                            items = Schema.string(),
                            description = "Exactly 4 distinct English options"
                        ),
                        "optionsHi" to Schema.array(
                            items = Schema.string(),
                            description = "Exactly 4 corresponding Hindi options in the exact same order"
                        ),
                        "correctIndex" to Schema.integer(description = "Zero-based index (0, 1, 2, or 3) of the single correct answer"),
                        "explanationEn" to Schema.string(description = "Crisp 1-line factual explanation in English"),
                        "explanationHi" to Schema.string(description = "Crisp 1-line factual explanation in Hindi (Devanagari)")
                    )
                ),
                description = "List of unique bilingual quiz questions"
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = questionSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(AI_TAG, "Primary model transient error; falling back to gemini-3.5-flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateFreshQuestions(
        category: QuizCategory,
        count: Int = 10,
        avoidPrompts: List<String> = emptyList(),
        roundNumber: Int = 1
    ): Result<List<QuizQuestion>> = try {
        val avoidBlock = if (avoidPrompts.isNotEmpty()) {
            val snippets = avoidPrompts.takeLast(16).joinToString("; ") { it.take(50) }
            "Do NOT repeat or closely paraphrase any of these recent topics/questions: $snippets."
        } else {
            "Pick fresh, creative, lesser-asked trivia that friends love to debate."
        }

        val prompt = """
            Generate exactly $count brand-new, fun, factually 100% accurate multiple-choice quiz questions for a friends battle game in category "${category.titleEn}".
            Round seed: ${roundNumber}_${Random.nextInt(10000, 99999)}.
            $avoidBlock
            Requirements:
            - Every question must be entertaining for a group of Indian friends aged 18-35.
            - Provide natural, accurate English AND natural Hindi (Devanagari script).
            - Each question has exactly 4 plausible, distinct options in English and 4 matching options in Hindi in the SAME order.
            - Never use positional options like "All of the above", "None of the above", or "Both A and B", and never refer to option letters in explanations.
            - Vary correctIndex across 0, 1, 2, and 3 (never default to 0) and ensure it is unambiguously correct.
            - Balance difficulty: 4 easy/fun, 4 medium, 2 clever/surprising.
            - Give a crisp 1-line explanation in both English and Hindi.
        """.trimIndent()

        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            return Result.failure(IllegalStateException("Gemini returned an empty response. Please retry."))
        }

        val root = JSONObject(rawJson)
        val arr = root.getJSONArray("questions")
        val batchPrefix = "ai_${System.currentTimeMillis() % 1_000_000}"
        val parsed = mutableListOf<QuizQuestion>()

        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val optsEnArr = obj.getJSONArray("optionsEn")
            val optsHiArr = obj.getJSONArray("optionsHi")
            if (optsEnArr.length() != 4 || optsHiArr.length() != 4) continue
            val optsEn = List(4) { idx -> optsEnArr.getString(idx).trim().take(120) }
            val optsHi = List(4) { idx -> optsHiArr.getString(idx).trim().take(120) }
            val qEn = obj.getString("questionEn").trim().take(280)
            val qHi = obj.getString("questionHi").trim().take(280)
            val expEn = obj.getString("explanationEn").trim().take(220)
            val expHi = obj.getString("explanationHi").trim().take(220)
            val correctIdx = obj.getInt("correctIndex").coerceIn(0, 3)

            if (qEn.isNotEmpty() && qHi.isNotEmpty() && optsEn.all { it.isNotEmpty() } && optsHi.all { it.isNotEmpty() }) {
                parsed.add(
                    QuizQuestion(
                        id = "${batchPrefix}_${i.toString().padStart(2, '0')}",
                        category = category,
                        questionEn = qEn,
                        questionHi = qHi,
                        optionsEn = optsEn,
                        optionsHi = optsHi,
                        correctIndex = correctIdx,
                        explanationEn = expEn.ifBlank { optsEn[correctIdx] },
                        explanationHi = expHi.ifBlank { optsHi[correctIdx] }
                    )
                )
            }
        }

        if (parsed.size < count.coerceAtMost(5)) {
            return Result.failure(IllegalStateException("AI generated too few valid questions (${parsed.size}). Please try again."))
        }
        val selected = parsed.take(count)
        val rng = Random(System.nanoTime() xor System.currentTimeMillis())
        val targetSlots = List(selected.size) { it % 4 }.shuffled(rng)
        val balanced = selected.mapIndexed { idx, q ->
            q.withBalancedShuffledOptions(targetSlots[idx], rng)
        }
        Result.success(balanced)
    } catch (e: TimeoutCancellationException) {
        Log.e(AI_TAG, "AI question generation timed out after fallback", e)
        Result.failure(Exception("AI took too long to generate questions. Check internet and retry or play Classic."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(AI_TAG, "AI generation failed [${e::class.simpleName}]: ${e.message}", e)
        val detail = e.message?.trim().orEmpty()
        val raw = detail.lowercase()
        val friendly = when {
            "app check" in raw || "403" in raw || "attestation" in raw || "permission" in raw ->
                "AI blocked (403): $detail"
            "quota" in raw || "429" in raw || "resource_exhausted" in raw ->
                "AI quota busy (429): $detail"
            else -> detail.ifBlank { "AI question generation failed." }
        }
        Result.failure(Exception(friendly))
    }
}
