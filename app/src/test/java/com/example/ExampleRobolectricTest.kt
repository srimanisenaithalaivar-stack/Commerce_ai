package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.CommerceClass
import com.example.domain.CommerceCurriculum
import com.example.domain.EducationBoard
import com.example.domain.StudyLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name and firestore database id from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        val dbId = context.getString(R.string.firestore_database_id)
        assertEquals("Commerce AI", appName)
        assertTrue(dbId.isNotBlank())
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
