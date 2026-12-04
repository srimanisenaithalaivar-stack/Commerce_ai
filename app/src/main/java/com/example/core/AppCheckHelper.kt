package com.example.core

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val HARNESS_PREFS = "commerce_ai_appcheck_prefs"
private const val HARNESS_DEBUG_CONFIGURED_KEY = "harness_debug_token_configured"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

private fun resolveRecaptchaSiteKey(context: Context): String? {
    val resId = context.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        context.packageName
    )
    if (resId == 0) return null
    return context.getString(resId).trim().takeIf { it.isNotEmpty() }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    val appContext = context.applicationContext ?: context
    try {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }

        val appCheck = FirebaseAppCheck.getInstance()
        appCheck.setTokenAutoRefreshEnabled(true)
        val siteKey = resolveRecaptchaSiteKey(appContext)

        if (BuildConfig.DEBUG) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val debugPrefs = appContext.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            val harnessPrefs = appContext.getSharedPreferences(
                HARNESS_PREFS,
                Context.MODE_PRIVATE
            )
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()

            when {
                !debugToken.isNullOrEmpty() -> {
                    // Synchronous commit() is required before DebugAppCheckProviderFactory initializes.
                    debugPrefs.edit()
                        .putString(DEBUG_SECRET_KEY, debugToken)
                        .commit()
                    harnessPrefs.edit()
                        .putBoolean(HARNESS_DEBUG_CONFIGURED_KEY, true)
                        .commit()
                    appCheck.installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance()
                    )
                    Log.d(TAG, "DebugAppCheckProviderFactory installed with harness Intent debug secret.")
                }

                harnessPrefs.getBoolean(HARNESS_DEBUG_CONFIGURED_KEY, false) -> {
                    appCheck.installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance()
                    )
                    Log.d(TAG, "DebugAppCheckProviderFactory installed using persisted harness debug secret.")
                }

                !siteKey.isNullOrEmpty() -> {
                    // Sideloaded APK opened from device launcher without an Intent debug token:
                    // clear any unallowlisted random debug UUID and use reCAPTCHA Enterprise attestation.
                    if (debugPrefs.contains(DEBUG_SECRET_KEY)) {
                        debugPrefs.edit().remove(DEBUG_SECRET_KEY).commit()
                    }
                    appCheck.installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed for standalone device testing.")
                }

                else -> {
                    appCheck.installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance()
                    )
                    Log.w(TAG, "recaptcha_site_key unavailable; falling back to DebugAppCheckProviderFactory.")
                }
            }
        } else {
            if (!siteKey.isNullOrEmpty()) {
                appCheck.installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed with token auto-refresh enabled.")
            } else {
                Log.e(TAG, "recaptcha_site_key string resource is missing or blank in release build.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
