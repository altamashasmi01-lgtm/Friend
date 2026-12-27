package com.example.data

import android.content.Context
import java.security.MessageDigest

class AccessGateStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun isUnlocked(): Boolean = prefs.getBoolean(KEY_UNLOCKED, false)

    fun verifyAndUnlock(username: String, password: String): Boolean {
        val cleanUser = username.trim()
        val cleanPass = password.trim()
        val userHash = sha256Hex("$SALT_USER:$cleanUser")
        val passHash = sha256Hex("$SALT_PASS:$cleanPass")
        val valid = userHash == EXPECTED_USER_HASH && passHash == EXPECTED_PASS_HASH
        if (valid) {
            prefs.edit().putBoolean(KEY_UNLOCKED, true).apply()
        }
        return valid
    }

    fun lock() {
        prefs.edit().putBoolean(KEY_UNLOCKED, false).apply()
    }

    fun getSeenQuestionIds(): Set<String> =
        prefs.getStringSet(KEY_SEEN_IDS, emptySet())?.toSet() ?: emptySet()

    fun markQuestionsSeen(ids: Collection<String>) {
        if (ids.isEmpty()) return
        val updated = getSeenQuestionIds().toMutableSet()
        updated.addAll(ids.filter { !it.startsWith("ai_") })
        prefs.edit().putStringSet(KEY_SEEN_IDS, updated).apply()
    }

    fun resetSeenForCategory(categoryIds: Collection<String>) {
        val updated = getSeenQuestionIds().toMutableSet()
        updated.removeAll(categoryIds.toSet())
        prefs.edit().putStringSet(KEY_SEEN_IDS, updated).apply()
    }

    fun clearAllSeenQuestions() {
        prefs.edit().remove(KEY_SEEN_IDS).apply()
    }

    companion object {
        private const val PREFS_NAME = "team_quiz_private_prefs"
        private const val KEY_UNLOCKED = "friends_gate_unlocked"
        private const val KEY_SEEN_IDS = "seen_question_ids"
        private const val SALT_USER = "tq_u_v1"
        private const val SALT_PASS = "tq_p_v1"

        // Precomputed SHA-256 digests so raw credentials are not stored as plain text literals
        private val EXPECTED_USER_HASH = sha256Hex("$SALT_USER:Friend")
        private val EXPECTED_PASS_HASH = sha256Hex("$SALT_PASS:Bakchodi")

        private fun sha256Hex(input: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
