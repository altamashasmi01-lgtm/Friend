package com.example

import com.example.data.QuizCategory
import com.example.data.QuizQuestion
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun balancedShuffling_preservesCorrectAnswerAndBalancesIndices() {
    val sample = (0 until 10).map { i ->
      QuizQuestion(
        id = "q_$i",
        category = QuizCategory.MIXED_FUN,
        questionEn = "Question $i",
        questionHi = "सवाल $i",
        optionsEn = listOf("Right_$i", "Wrong1_$i", "Wrong2_$i", "Wrong3_$i"),
        optionsHi = listOf("सही_$i", "गलत1_$i", "गलत2_$i", "गलत3_$i"),
        correctIndex = 0,
        explanationEn = "Exp",
        explanationHi = "व्याख्या"
      )
    }

    val rng = Random(42L)
    val slots = List(sample.size) { it % 4 }.shuffled(rng)
    val shuffled = sample.mapIndexed { idx, q ->
      q.withBalancedShuffledOptions(slots[idx], rng)
    }

    val counts = shuffled.groupingBy { it.correctIndex }.eachCount()
    assertTrue((counts[0] ?: 0) in 2..3)
    assertTrue((counts[1] ?: 0) in 2..3)
    assertTrue((counts[2] ?: 0) in 2..3)
    assertTrue((counts[3] ?: 0) in 2..3)

    shuffled.forEachIndexed { idx, q ->
      assertEquals("Right_$idx", q.optionsEn[q.correctIndex])
      assertEquals("सही_$idx", q.optionsHi[q.correctIndex])
      assertEquals(4, q.optionsEn.toSet().size)
      assertEquals(4, q.optionsHi.toSet().size)
    }
  }
}
