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
private const val PRIMARY_TIMEOUT_MS = 28_000L
private const val FALLBACK_TIMEOUT_MS = 30_000L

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
                        "questionEn" to Schema.string(description = "Short funny Hinglish (Roman) roast MCQ about the friends"),
                        "questionHi" to Schema.string(description = "Same short funny Hindi/Hinglish (Devanagari) roast MCQ"),
                        "optionsEn" to Schema.array(
                            items = Schema.string(),
                            description = "4 short funny distinct Roman Hinglish options"
                        ),
                        "optionsHi" to Schema.array(
                            items = Schema.string(),
                            description = "4 matching Devanagari Hindi options in exact same order"
                        ),
                        "correctIndex" to Schema.integer(description = "0, 1, 2, or 3"),
                        "explanationEn" to Schema.string(description = "Short funny 1-line punchline in Roman Hinglish"),
                        "explanationHi" to Schema.string(description = "Short funny 1-line punchline in Devanagari Hindi")
                    )
                ),
                description = "Unique playful roast quiz questions for friends"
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
            val snippets = avoidPrompts.takeLast(12).joinToString("; ") { it.take(45) }
            "Avoid repeating these recent jokes: $snippets."
        } else {
            "Mix fun scenarios: WhatsApp chat, chai tapri, awards, fake news, horoscope, courtroom."
        }

        val scenarioTwist = listOf(
            "WhatsApp group leak & late-night typing comedy",
            "Breaking news studio debate & fake press conference",
            "Chai tapri panchayat & funny courtroom hearing",
            "Annual friends awards & honest report cards",
            "Secret diary & future horoscope predictions",
            "Emergency hotline & creative excuse generator"
        ).random()

        val prompt = """
            You are a hilarious, witty Hindi comedy quiz writer creating friendly roast MCQs ("बॉयज की मज़ेदार टांग-खिंचाई और फुल मस्ती") for a group of adult friends.
            Generate exactly $count fresh, laugh-out-loud, unpredictable multiple-choice comedy questions.
            Seed: ${roundNumber}_${Random.nextInt(10000, 99999)}. Theme hint: $scenarioTwist.
            $avoidBlock

            RULES:
            1. NO video games, sports, movies, coding, history, or general knowledge.
            2. NEVER mention सनन (Sanan/Sana), अल्तमश (Altamash), आसिफ (Asif), or politics/politicians.
            3. Focus ONLY on the 4 character sets below, spread evenly across the $count questions.
            4. Tone: Sharp, cheeky, hilarious desi WhatsApp-group teasing — friendly comedy only (no profanity, slurs, or explicit content).
            5. Keep answers short & fast: question <= 115 chars, each option <= 45 chars, explanation (1-line funny punchline) <= 95 chars.
            6. Provide BOTH Devanagari Hindi/Hinglish (*Hi) and matching Roman Hinglish (*En) with 4 options in the exact same order.
            7. Never use "All of the above", "None of the above", "Both A and B", "उपर्युक्त सभी", or letter references (A/B/C/D).
            8. Vary correctIndex evenly across 0, 1, 2, 3.

            CHARACTERS & INSIDE JOKES:
            - धर्मेंद्र (Dharmendra) & उसकी गर्लफ्रेंड अजमेरी (Ajmeri): ब्रेकअप के बाद धर्मेंद्र की ओवरथिंकिंग, रात 2 बजे के सैड स्टेटस, डिलीटेड मैसेज, और "I am fine भाई" वाला फनी रिकवरी ड्रामा।
            - श्लोक "टावर" (Shlok / Tower): इसकी लंबी हाइट और "टावर" निकनेम — फ्री 5G सिग्नल, पंखे/दरवाज़े से बचना, बादलों का मौसम बताना, ग्रुप फोटो से सिर कटना।
            - आशिर (Ashir) & उसकी गर्लफ्रेंड फरीदा (Farida): फरीदा के एक "हम्म" पर आशिर का हिल जाना, हीरो बनने के चक्कर में फनी फेल होना, ओवर-रोमांटिक मैसेज और फिल्मी ड्रामा।
            - निहाल (Nihal): ग्रुप का "ओवर-एक्टिंग और फिल्मी ड्रामा किंग" — हर अनजान मैसेज पर दिल दे बैठना, घटिया पिकअप लाइन्स जो हमेशा सीन-ज़ोन हो जाती हैं, और ज़बरदस्त कॉन्फिडेंस वाली मस्ती।
        """.trimIndent()

        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            return Result.failure(IllegalStateException("AI returned empty response (possible safety filter). Please retry."))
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
            val qEn = obj.getString("questionEn").trim().take(240)
            val qHi = obj.getString("questionHi").trim().take(240)
            val expEn = obj.getString("explanationEn").trim().take(180)
            val expHi = obj.getString("explanationHi").trim().take(180)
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
        val typeName = e::class.simpleName ?: "Error"
        val detail = e.message?.trim().orEmpty()
        val raw = detail.lowercase()
        val isAppCheckError = "app check" in raw || "403" in raw || "attestation" in raw || "permission" in raw
        val friendly = when {
            isAppCheckError -> {
                val diag = probeAppCheckToken(forceRefresh = false)
                "AI blocked (403): $detail\n[$diag]"
            }
            "quota" in raw || "429" in raw || "resource_exhausted" in raw ->
                "AI quota busy (429): $detail"
            "safety" in raw || "blocked" in raw ->
                "AI blocked ($typeName): Safety filter triggered. Please retry."
            else -> "[$typeName] ${detail.ifBlank { "AI question generation failed." }}"
        }
        Result.failure(Exception(friendly))
    }
}
