package com.example.data

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

@Volatile
private var isProviderInstalled: Boolean = false

@Volatile
private var activeBuildMode: String = if (BuildConfig.DEBUG) "DEBUG" else "RELEASE"

@Volatile
private var activeProvider: String = "UNSET"

@Volatile
private var activeInitStatus: String = "PENDING"

@Volatile
private var firstTokenResult: String = "PENDING"

fun configureAppCheck(context: Context, intent: Intent?) {
    if (isProviderInstalled) return
    activeBuildMode = if (BuildConfig.DEBUG) "DEBUG" else "RELEASE"
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val persistenceKey = FirebaseApp.getInstance().persistenceKey

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrEmpty()) {
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // Synchronous commit ensures token is persisted before provider factory reads it
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                activeProvider = "Debug(intent)"
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                activeProvider = "Debug(auto)"
                Log.w(TAG, "No debug token found in Intent extra.")
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            isProviderInstalled = true
            activeInitStatus = "OK"
            captureFirstTokenAttempt()
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            // Clean up any leftover debug secret if this device upgraded from a Debug APK in place
            context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            ).edit().remove(DEBUG_SECRET_KEY).commit()

            val resId = context.resources.getIdentifier(
                RECAPTCHA_SITE_KEY_RES,
                "string",
                context.packageName
            )
            if (resId != 0) {
                val siteKey = context.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    isProviderInstalled = true
                    activeProvider = "reCAPTCHA(${siteKey.take(8)}...)"
                    activeInitStatus = "OK"
                    captureFirstTokenAttempt()
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                } else {
                    activeProvider = "reCAPTCHA(blank)"
                    activeInitStatus = "BLANK_KEY"
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                }
            } else {
                activeProvider = "reCAPTCHA(missing)"
                activeInitStatus = "MISSING_RES"
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
            }
        }
    } catch (e: Exception) {
        activeInitStatus = "ERR[${e::class.simpleName}]: ${e.message?.take(120)}"
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

private fun captureFirstTokenAttempt() {
    try {
        FirebaseAppCheck.getInstance()
            .getAppCheckToken(false)
            .addOnSuccessListener { result ->
                if (firstTokenResult == "PENDING") {
                    val ttlSec = ((result.expireTimeMillis - System.currentTimeMillis()) / 1000L)
                    firstTokenResult = "OK(ttl=${ttlSec}s)"
                    Log.d(TAG, "First App Check token: $firstTokenResult")
                }
            }
            .addOnFailureListener { e ->
                if (firstTokenResult == "PENDING") {
                    val type = e::class.simpleName ?: "Error"
                    val msg = e.message?.replace("\n", " ")?.take(220).orEmpty()
                    val cause = e.cause?.let { " cause=[${it::class.simpleName}: ${it.message?.replace("\n", " ")?.take(120)}]" }.orEmpty()
                    firstTokenResult = "ERR[$type]: $msg$cause"
                    Log.e(TAG, "First App Check token failed: $firstTokenResult", e)
                }
            }
    } catch (e: Exception) {
        if (firstTokenResult == "PENDING") {
            val type = e::class.simpleName ?: "Error"
            val msg = e.message?.replace("\n", " ")?.take(220).orEmpty()
            firstTokenResult = "EXC[$type]: $msg"
            Log.e(TAG, "First App Check token threw: $firstTokenResult", e)
        }
    }
}

suspend fun probeAppCheckToken(forceRefresh: Boolean = false): String {
    val header = "mode=$activeBuildMode | prov=$activeProvider | init=$activeInitStatus"
    val tokenResult = withTimeoutOrNull(8_000L) {
        suspendCancellableCoroutine { cont ->
            try {
                FirebaseAppCheck.getInstance()
                    .getAppCheckToken(forceRefresh)
                    .addOnSuccessListener { result ->
                        if (cont.isActive) {
                            val ttlSec = ((result.expireTimeMillis - System.currentTimeMillis()) / 1000L)
                            cont.resume("OK(ttl=${ttlSec}s)")
                        }
                    }
                    .addOnFailureListener { e ->
                        if (cont.isActive) {
                            val type = e::class.simpleName ?: "Error"
                            val msg = e.message?.replace("\n", " ")?.take(160).orEmpty()
                            cont.resume("ERR[$type]: $msg")
                        }
                    }
            } catch (e: Exception) {
                if (cont.isActive) {
                    val type = e::class.simpleName ?: "Error"
                    val msg = e.message?.replace("\n", " ")?.take(160).orEmpty()
                    cont.resume("EXC[$type]: $msg")
                }
            }
        }
    } ?: "TIMEOUT(8s)"
    val summary = "$header | first=$firstTokenResult | now=$tokenResult"
    Log.e(TAG, "AppCheck probe: $summary")
    return summary
}
