package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.ai.CommerceAiService
import com.example.core.configureAppCheck
import com.example.domain.CommerceClass
import com.example.domain.CommerceCurriculum
import com.example.domain.EducationBoard
import com.example.domain.StudyLanguage
import com.google.firebase.FirebaseApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name and firebase configuration resources from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        val dbId = context.getString(R.string.firestore_database_id)
        val projectId = context.getString(R.string.project_id)
        val googleAppId = context.getString(R.string.google_app_id)
        val siteKey = context.getString(R.string.recaptcha_site_key)

        assertEquals("Commerce AI", appName)
        assertTrue(dbId.isNotBlank())
        assertEquals("gen-lang-client-0616521298", projectId)
        assertEquals("1:625705070477:android:7b55e8f13c37290d65d7c4", googleAppId)
        assertTrue(siteKey.isNotBlank())
    }

    @Test
    fun `configureAppCheck clears stale random debug secret when launched without harness intent token`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val debugPrefs = context.getSharedPreferences(
            "com.google.firebase.appcheck.debug.store.$persistenceKey",
            Context.MODE_PRIVATE
        )
        val harnessPrefs = context.getSharedPreferences(
            "commerce_ai_appcheck_prefs",
            Context.MODE_PRIVATE
        )
        debugPrefs.edit().putString("com.google.firebase.appcheck.debug.DEBUG_SECRET", "stale-uuid").commit()
        harnessPrefs.edit().clear().commit()

        configureAppCheck(context, Intent())

        assertFalse(debugPrefs.contains("com.google.firebase.appcheck.debug.DEBUG_SECRET"))
        assertFalse(harnessPrefs.getBoolean("harness_debug_token_configured", false))
    }

    @Test
    fun `configureAppCheck initializes firebase and persists intent debug secret synchronously`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val syntheticTestToken = "00000000-0000-0000-0000-000000000000"
        val intent = Intent().putExtra("FIREBASE_APPCHECK_DEBUG_TOKEN", syntheticTestToken)

        configureAppCheck(context, intent)

        assertTrue(FirebaseApp.getApps(context).isNotEmpty())
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val prefs = context.getSharedPreferences(
            "com.google.firebase.appcheck.debug.store.$persistenceKey",
            Context.MODE_PRIVATE
        )
        val harnessPrefs = context.getSharedPreferences(
            "commerce_ai_appcheck_prefs",
            Context.MODE_PRIVATE
        )
        assertEquals(
            syntheticTestToken,
            prefs.getString("com.google.firebase.appcheck.debug.DEBUG_SECRET", null)
        )
        assertTrue(harnessPrefs.getBoolean("harness_debug_token_configured", false))
    }

    @Test
    fun `commerce ai service treats app check and 403 failures as non-transient`() {
        val aiService = CommerceAiService()
        assertFalse(aiService.isTransientServerErrorMessage("Firebase App Check token is invalid."))
        assertFalse(aiService.isTransientServerErrorMessage("HTTP 403 Forbidden: attestation rejected"))
        assertFalse(aiService.isTransientAiFailure(IllegalStateException("Firebase App Check token is invalid.")))
        assertTrue(aiService.isTransientServerErrorMessage("HTTP 503 Service Unavailable"))
    }

    @Test
    fun `commerce curriculum covers Class 11 and 12 subjects and languages`() {
        assertTrue(CommerceCurriculum.subjects.size >= 8)
        val accountancy = CommerceCurriculum.findSubject("Accountancy")
        assertTrue(accountancy.chaptersFor(CommerceClass.CLASS_11).isNotEmpty())
        assertTrue(accountancy.chaptersFor(CommerceClass.CLASS_12).isNotEmpty())
        assertEquals(EducationBoard.HSC, EducationBoard.fromCode("HSC"))
        assertEquals(StudyLanguage.MARATHI, StudyLanguage.fromCode("MARATHI"))
    }
}
