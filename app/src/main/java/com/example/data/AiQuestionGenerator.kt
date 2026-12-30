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
                        "questionEn" to Schema.string(description = "Hilarious desi Hinglish (Roman script) roast MCQ question strictly about the friends"),
                        "questionHi" to Schema.string(description = "Same hilarious desi Hindi/Hinglish (Devanagari script) roast MCQ question strictly about the friends"),
                        "optionsEn" to Schema.array(
                            items = Schema.string(),
                            description = "Exactly 4 funny, distinct Roman Hinglish options"
                        ),
                        "optionsHi" to Schema.array(
                            items = Schema.string(),
                            description = "Exactly 4 corresponding Devanagari Hindi/Hinglish options in the exact same order"
                        ),
                        "correctIndex" to Schema.integer(description = "Zero-based index (0, 1, 2, or 3) of the 1 hilarious correct answer"),
                        "explanationEn" to Schema.string(description = "Crisp 1-line funny punchline/roast explanation in Roman Hinglish"),
                        "explanationHi" to Schema.string(description = "Crisp 1-line funny punchline/roast explanation in Devanagari Hindi/Hinglish")
                    )
                ),
                description = "List of fresh, unpredictable boys-group roast quiz questions"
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
            val snippets = avoidPrompts.takeLast(16).joinToString("; ") { it.take(55) }
            "Do NOT repeat the same joke structure, scenario, or wording as these recent questions: $snippets."
        } else {
            "Use totally different scenarios (WhatsApp chat leak, chai tapri debate, fake award show, breaking news, night call, doctor report, astrological prediction, courtroom trial, excuse note, etc.)."
        }

        val scenarioTwist = listOf(
            "WhatsApp group leak & late-night typing drama",
            "Breaking news studio debate & fake press conference",
            "Chai tapri panchayat & emotional courtroom hearing",
            "Annual boys-group awards & brutally honest report cards",
            "Secret diary entry & future horoscope predictions",
            "Emergency hotline call & hilarious excuse generator",
            "Fake reality show elimination & savage roast battle",
            "CCTV footage leak & mohalla aunties gossip report"
        ).random()

        val prompt = """
            You are the MOST savage, ruthless-yet-friendly Hindi roast-master quiz generator made purely for "बॉयज की फुल खिल्सानी, ज़बरदस्त रोस्ट और गजब बकचोदी".
            Generate exactly $count completely fresh, laugh-out-loud, savage, unpredictable multiple-choice roast questions.
            Round seed: ${roundNumber}_${Random.nextInt(10000, 99999)}.
            Creative angle hint for variety: $scenarioTwist (mix with other wild angles across questions).
            $avoidBlock

            STRICT RULES:
            1. NEVER generate boring questions about video games, sports, movies, coding, history, or general knowledge.
            2. NEVER mention सनन (Sanan/Sana), अल्तमश (Altamash), आसिफ (Asif), or राजनीति/मोदी.
            3. Every single question MUST be a razor-sharp, hilarious, savage roast revolving ONLY around the friends below. Spread questions evenly across ALL 4 characters/pairs (no single one dominates).
            4. Comedy standard: Make every question feel like a viral WhatsApp group burn — brutal honesty, dramatic exaggeration, iconic one-liners, and unexpected punchlines! ZERO soft or boring questions. Keep it strictly friendly banter (no hateful slurs, threats, or explicit sexual content).
            5. Output BOTH:
               - questionHi, optionsHi, explanationHi in punchy, natural casual Hindi/Hinglish (Devanagari script)
               - questionEn, optionsEn, explanationEn as the exact matching punchy casual Hinglish (Roman script) version (same 4 options in the EXACT same order)
            6. Make ALL 4 options hilarious, roast-heavy, and believable for the group, with 1 ultimate savage "correct" answer.
            7. Never use positional options like "All of the above", "None of the above", "Both A and B", "उपर्युक्त सभी", or "इनमें से कोई नहीं", and never refer to option letters A/B/C/D in options or explanations.
            8. Vary correctIndex across 0, 1, 2, and 3 (never default to 0).
            9. Keep each question under 180 characters, each option under 70 characters, and each explanation (savage 1-line punchline/burn) under 150 characters.

            ONLY USE THESE CHARACTERS & INSIDE JOKES:
            - धर्मेंद्र (Dharmendra) और उसकी बंदी अजमेरी (Ajmeri): धर्मेंद्र का कितना गंदा कटा, अजमेरी के सामने उसकी बेइज्जती, 2 बजे रात की ओवरथिंकिंग, रोने वाले सैड स्टेटस, डिलीटेड मैसेज, और "आई एम फाइन भाई" वाला झूठा रिकवरी ड्रामा।
            - श्लोक "टावर" (Shlok / Tower): इसकी खंभे जैसी हाइट और "टावर" निकनेम पर खतरनाक रोस्ट — फ्री 5G सिग्नल, पंखे/छत से सिर टकराना, हवाई जहाज़ को रास्ता दिखाना, बादलों का मौसम बताना, और नीचे खड़े दोस्तों को दूरबीन से देखना।
            - आशिर (Ashir) और उसकी बंदी फरीदा (Farida): फरीदा के एक "हम्म" पर आशिर का हिल जाना, हीरो बनने के चक्कर में फुल कचरा होना, नकली अमीर/रोमांटिक डायलॉग, और दोनों का हद से ज़्यादा फिल्मी ड्रामा।
            - निहाल (Nihal): ग्रुप का घोषित "सस्ता ड्रामा और ओवर-एक्टिंग किंग" — हर अनजान मैसेज पर दिल दे बैठना, घटिया फ्लर्टिंग, ताबड़तोड़ फिल्मी पंच जो हमेशा उल्टे पड़ते हैं, और 0% रिज़ (rizz) के साथ 100% कॉन्फिडेंस वाली बकचोदी।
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
