package com.example

import com.example.domain.CommerceClass
import com.example.domain.CommerceCurriculum
import com.example.domain.DifficultyLevel
import com.example.domain.EducationBoard
import com.example.domain.NotesLength
import com.example.domain.ResponseDepth
import com.example.domain.StudentProfile
import com.example.domain.StudyLanguage
import com.example.domain.StudyNote
import com.example.domain.TestResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `curriculum supports Class 11 and 12 across all core commerce subjects`() {
        val expectedSubjects = listOf(
            "Accountancy & Bookkeeping",
            "Economics",
            "Organisation of Commerce & Management",
            "Mathematics & Statistics",
            "Business Communication",
            "Information Technology",
            "English",
            "Hindi"
        )
        val actualNames = CommerceCurriculum.subjects.map { it.name }
        assertTrue(actualNames.containsAll(expectedSubjects))

        CommerceCurriculum.subjects.forEach { subj ->
            assertTrue("${subj.name} missing Class 11 chapters", subj.chaptersFor(CommerceClass.CLASS_11).isNotEmpty())
            assertTrue("${subj.name} missing Class 12 chapters", subj.chaptersFor(CommerceClass.CLASS_12).isNotEmpty())
        }
    }

    @Test
    fun `boards languages depths and marks resolve safely with fallbacks`() {
        assertEquals(EducationBoard.HSC, EducationBoard.fromCode("HSC"))
        assertEquals(EducationBoard.CBSE, EducationBoard.fromCode("CBSE"))
        assertEquals(EducationBoard.HSC, EducationBoard.fromCode("UNKNOWN"))

        assertEquals(StudyLanguage.ENGLISH, StudyLanguage.fromCode("ENGLISH"))
        assertEquals(StudyLanguage.HINDI, StudyLanguage.fromCode("HINDI"))
        assertEquals(StudyLanguage.MARATHI, StudyLanguage.fromCode("MARATHI"))
        assertEquals(StudyLanguage.ENGLISH, StudyLanguage.fromCode("INVALID"))

        assertEquals(ResponseDepth.EXAM_FOCUSED, ResponseDepth.fromCode("EXAM_FOCUSED"))
        assertEquals(NotesLength.SHORT_REVISION, NotesLength.fromCode("SHORT_REVISION"))
        assertEquals(DifficultyLevel.BEGINNER, DifficultyLevel.fromCode("BEGINNER"))

        assertEquals(listOf(1, 2, 3, 4, 6, 8), CommerceCurriculum.markSchemes)
    }

    @Test
    fun `domain models have valid no-arg defaults for Firestore serialization`() {
        val profile = StudentProfile()
        assertEquals("HSC", profile.board)
        assertEquals("CLASS_12", profile.classLevel)
        assertEquals("DARK", profile.themeMode)
        assertTrue(profile.selectedSubjects.isNotEmpty())

        val note = StudyNote()
        assertFalse(note.pinned)
        assertEquals("", note.id)

        val result = TestResult(totalQuestions = 10, correctAnswers = 8, scorePercent = 80)
        assertEquals(80L, result.scorePercent)
    }
}
