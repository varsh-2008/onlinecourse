package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.CourseHubDatabase
import com.example.data.db.EnrollmentStatus
import com.example.data.ds.CourseAlgorithms
import com.example.data.ds.SortField
import com.example.data.repository.AuthResult
import com.example.data.repository.CourseHubRepository
import com.example.data.repository.EnrollmentActionResult
import com.example.security.PasswordHasher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var db: CourseHubDatabase
    private lateinit var repository: CourseHubRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, CourseHubDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = CourseHubRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `app name matches CourseHub`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("CourseHub", context.getString(R.string.app_name))
    }

    @Test
    fun `password hashing hides plaintext and verifies accurately`() {
        val raw = "CourseHub2026!"
        val hashed = PasswordHasher.hashPassword(raw)
        assertNotEquals(raw, hashed.hashBase64)
        assertTrue(PasswordHasher.verifyPassword(raw, hashed.saltBase64, hashed.hashBase64))
        assertFalse(PasswordHasher.verifyPassword("WrongPass1", hashed.saltBase64, hashed.hashBase64))
    }

    @Test
    fun `concurrent final seat enrollment prevents race condition and promotes fifo waitlist on cancel`() = runBlocking {
        repository.initializeSampleCoursesIfEmpty()
        val courses = repository.coursesFlow.first()
        val oneSeatCourse = courses.first { it.code == "CS299" }
        assertEquals(1, oneSeatCourse.capacity)

        val s1 = (repository.registerStudent("Alice One", "alice@test.edu", "Pass1234!") as AuthResult.Success).user
        val s2 = (repository.registerStudent("Bob Two", "bob@test.edu", "Pass1234!") as AuthResult.Success).user

        // Duplicate prevention check
        val report = repository.runConcurrentFinalSeatSimulation(s1.id, s2.id, oneSeatCourse.id)
        assertEquals(1, report.finalEnrolledCount)
        assertEquals(1, report.capacity)

        val duplicateAttempt = repository.enrollInCourse(s1.id, oneSeatCourse.id, joinWaitlistIfFull = true)
        assertTrue(duplicateAttempt is EnrollmentActionResult.DuplicateBlocked)

        // Identify who enrolled and who is waitlisted, then cancel enrolled student
        val allEnrollments = repository.enrollmentsFlow.first()
        val enrolledRecord = allEnrollments.first { it.courseId == oneSeatCourse.id && it.status == EnrollmentStatus.ENROLLED.name }
        val waitlistedRecord = allEnrollments.first { it.courseId == oneSeatCourse.id && it.status == EnrollmentStatus.WAITLISTED.name }

        repository.cancelEnrollment(enrolledRecord.studentId, oneSeatCourse.id)

        val updatedEnrollments = repository.enrollmentsFlow.first()
        val promoted = updatedEnrollments.first { it.id == waitlistedRecord.id }
        assertEquals(EnrollmentStatus.ENROLLED.name, promoted.status)
    }

    @Test
    fun `searching and sorting algorithms produce accurate results`() = runBlocking {
        repository.initializeSampleCoursesIfEmpty()
        val courses = repository.coursesFlow.first()

        val sortedByFee = CourseAlgorithms.quickSort(courses, SortField.FEE_LOW_HIGH).sortedCourses
        for (i in 0 until sortedByFee.lastIndex) {
            assertTrue(sortedByFee[i].fee <= sortedByFee[i + 1].fee)
        }

        val mergeSortedByTitle = CourseAlgorithms.mergeSort(courses, SortField.TITLE_ASC).sortedCourses
        for (i in 0 until mergeSortedByTitle.lastIndex) {
            assertTrue(mergeSortedByTitle[i].title.compareTo(mergeSortedByTitle[i + 1].title, ignoreCase = true) <= 0)
        }

        val binaryRes = CourseAlgorithms.binarySearchByCode(courses, "CS201")
        assertEquals(1, binaryRes.matches.size)
        assertEquals("CS201", binaryRes.matches.first().code)
    }
}
