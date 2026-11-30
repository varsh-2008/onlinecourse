package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.db.ActivityLogEntity
import com.example.data.db.CourseEntity
import com.example.data.db.CourseHubDatabase
import com.example.data.db.EnrollmentEntity
import com.example.data.db.EnrollmentStatus
import com.example.data.db.SeedCourses
import com.example.data.db.UserEntity
import com.example.data.db.UserRole
import com.example.data.ds.DataStructuresSnapshot
import com.example.security.InputValidator
import com.example.security.PasswordHasher
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface AuthResult {
    data class Success(val user: UserEntity) : AuthResult
    data class Error(val message: String) : AuthResult
}

sealed interface EnrollmentActionResult {
    data class Enrolled(
        val course: CourseEntity,
        val confirmationCode: String
    ) : EnrollmentActionResult

    data class Waitlisted(
        val course: CourseEntity,
        val position: Int
    ) : EnrollmentActionResult

    data class CourseFull(
        val course: CourseEntity
    ) : EnrollmentActionResult

    data class DuplicateBlocked(
        val course: CourseEntity,
        val existingStatus: String
    ) : EnrollmentActionResult

    data class Error(val message: String) : EnrollmentActionResult
}

sealed interface OperationResult {
    data class Success(val message: String) : OperationResult
    data class Error(val message: String) : OperationResult
}

data class ConcurrencyTestReport(
    val courseCode: String,
    val initialSeatsAvailable: Int,
    val request1Result: String,
    val request2Result: String,
    val finalEnrolledCount: Int,
    val capacity: Int
)

class CourseHubRepository(private val db: CourseHubDatabase) {
    private val userDao = db.userDao()
    private val courseDao = db.courseDao()
    private val enrollmentDao = db.enrollmentDao()
    private val activityLogDao = db.activityLogDao()

    // Mutex serializes critical enrollment/cancellation sections alongside SQLite transactions
    // so two concurrent requests can never claim the same final seat.
    private val enrollmentMutex = Mutex()

    val coursesFlow: Flow<List<CourseEntity>> = courseDao.observeAllCourses()
    val studentsFlow: Flow<List<UserEntity>> = userDao.observeAllStudents()
    val allUsersFlow: Flow<List<UserEntity>> = userDao.observeAllUsers()
    val enrollmentsFlow: Flow<List<EnrollmentEntity>> = enrollmentDao.observeAllEnrollments()
    val activitiesFlow: Flow<List<ActivityLogEntity>> = activityLogDao.observeRecentActivities()
    val adminCountFlow: Flow<Int> = userDao.observeAdminCount()

    val dataStructuresFlow: Flow<DataStructuresSnapshot> = combine(
        coursesFlow,
        allUsersFlow,
        enrollmentsFlow,
        activitiesFlow
    ) { courses, users, enrollments, activities ->
        DataStructuresSnapshot.buildFromDatabase(
            courses = courses,
            users = users,
            enrollments = enrollments,
            activitiesDesc = activities
        )
    }

    suspend fun initializeSampleCoursesIfEmpty() {
        val existing = courseDao.getAllCoursesOnce()
        if (existing.isEmpty()) {
            courseDao.insertCoursesIgnore(SeedCourses.defaultCourses)
        }
    }

    suspend fun registerStudent(
        fullName: String,
        email: String,
        password: String
    ): AuthResult {
        val validationError = InputValidator.validateRegistration(fullName, email, password)
        if (validationError != null) return AuthResult.Error(validationError)

        val cleanEmail = email.trim().lowercase()
        val cleanName = fullName.trim()
        val existing = userDao.getByEmail(cleanEmail)
        if (existing != null) {
            return AuthResult.Error("An account with this email already exists.")
        }

        val hashed = PasswordHasher.hashPassword(password)
        val newUser = UserEntity(
            fullName = cleanName,
            email = cleanEmail,
            role = UserRole.STUDENT.name,
            passwordSalt = hashed.saltBase64,
            passwordHash = hashed.hashBase64
        )
        val id = userDao.insertUser(newUser)
        val saved = newUser.copy(id = id)
        activityLogDao.insertActivity(
            ActivityLogEntity(
                userId = id,
                userName = cleanName,
                courseId = 0L,
                courseCode = "ACCOUNT",
                courseTitle = "Student Registration",
                action = "REGISTERED",
                details = "$cleanName created a CourseHub student account"
            )
        )
        return AuthResult.Success(saved)
    }

    /**
     * One-time Admin claim when no Admin account exists in SQLite yet.
     * Avoids hardcoded admin credentials in source code.
     */
    suspend fun claimInitialAdminAccount(
        fullName: String,
        email: String,
        password: String
    ): AuthResult {
        val validationError = InputValidator.validateRegistration(fullName, email, password)
        if (validationError != null) return AuthResult.Error(validationError)

        val cleanEmail = email.trim().lowercase()
        val cleanName = fullName.trim()

        return db.withTransaction {
            if (userDao.countAdmins() > 0) {
                return@withTransaction AuthResult.Error("An Admin account has already been claimed. Please sign in.")
            }
            if (userDao.getByEmail(cleanEmail) != null) {
                return@withTransaction AuthResult.Error("This email is already registered as a student.")
            }
            val hashed = PasswordHasher.hashPassword(password)
            val adminUser = UserEntity(
                fullName = cleanName,
                email = cleanEmail,
                role = UserRole.ADMIN.name,
                passwordSalt = hashed.saltBase64,
                passwordHash = hashed.hashBase64
            )
            val id = userDao.insertUser(adminUser)
            val saved = adminUser.copy(id = id)
            activityLogDao.insertActivity(
                ActivityLogEntity(
                    userId = id,
                    userName = cleanName,
                    courseId = 0L,
                    courseCode = "ADMIN",
                    courseTitle = "Admin Setup",
                    action = "ADMIN_CLAIMED",
                    details = "$cleanName initialized the Admin portal"
                )
            )
            AuthResult.Success(saved)
        }
    }

    suspend fun loginUser(
        email: String,
        password: String,
        expectedRole: UserRole
    ): AuthResult {
        val cleanEmail = email.trim().lowercase()
        if (!InputValidator.validateEmail(cleanEmail)) {
            return AuthResult.Error("Please enter a valid email address.")
        }
        if (password.isEmpty()) {
            return AuthResult.Error("Please enter your password.")
        }
        val user = userDao.getByEmail(cleanEmail)
            ?: return AuthResult.Error("Invalid email or password.")

        if (user.role != expectedRole.name) {
            return AuthResult.Error(
                if (expectedRole == UserRole.ADMIN) {
                    "This account does not have Admin privileges."
                } else {
                    "Please use the Admin portal to sign in with an Admin account."
                }
            )
        }

        val valid = PasswordHasher.verifyPassword(password, user.passwordSalt, user.passwordHash)
        if (!valid) {
            return AuthResult.Error("Invalid email or password.")
        }
        return AuthResult.Success(user)
    }

    suspend fun getUserById(userId: Long): UserEntity? = userDao.getById(userId)

    /**
     * Enrolls a student in a course with:
     * - Set-style duplicate check (active ENROLLED or WAITLISTED check)
     * - Mutex + SQLite Transaction
     * - Atomic conditional seat update (`enrolled_count < capacity`)
     * - Optional automatic waitlist queueing if `joinWaitlistIfFull` is true
     */
    suspend fun enrollInCourse(
        studentId: Long,
        courseId: Long,
        joinWaitlistIfFull: Boolean = false
    ): EnrollmentActionResult = enrollmentMutex.withLock {
        val student = userDao.getById(studentId)
            ?: return@withLock EnrollmentActionResult.Error("Please sign in as a student to enroll.")
        if (student.role != UserRole.STUDENT.name) {
            return@withLock EnrollmentActionResult.Error("Only student accounts can enroll in courses.")
        }

        return@withLock db.withTransaction {
            val course = courseDao.getById(courseId)
                ?: return@withTransaction EnrollmentActionResult.Error("Course not found.")

            // Duplicate prevention (matches Set<studentId:courseId> invariant)
            val existing = enrollmentDao.getActiveEnrollment(studentId, courseId)
            if (existing != null) {
                return@withTransaction EnrollmentActionResult.DuplicateBlocked(
                    course = course,
                    existingStatus = existing.status
                )
            }

            // Atomic conditional SQL increment prevents two requests from taking the last seat
            val rowsReserved = courseDao.incrementEnrolledIfAvailable(courseId)
            if (rowsReserved == 1) {
                val confCode = generateConfirmationCode(course.code)
                val now = System.currentTimeMillis()
                enrollmentDao.insertEnrollment(
                    EnrollmentEntity(
                        studentId = studentId,
                        courseId = courseId,
                        status = EnrollmentStatus.ENROLLED.name,
                        waitlistPosition = null,
                        confirmationCode = confCode,
                        enrolledAt = now,
                        updatedAt = now
                    )
                )
                activityLogDao.insertActivity(
                    ActivityLogEntity(
                        userId = studentId,
                        userName = student.fullName,
                        courseId = courseId,
                        courseCode = course.code,
                        courseTitle = course.title,
                        action = "ENROLLED",
                        details = "${student.fullName} enrolled in ${course.code} ($confCode)"
                    )
                )
                val updatedCourse = courseDao.getById(courseId) ?: course.copy(enrolledCount = course.enrolledCount + 1)
                return@withTransaction EnrollmentActionResult.Enrolled(updatedCourse, confCode)
            }

            // Course has 0 seats left
            if (!joinWaitlistIfFull) {
                return@withTransaction EnrollmentActionResult.CourseFull(course)
            }

            // Enqueue at tail of FIFO Waiting List Queue
            val nextPosition = enrollmentDao.getMaxWaitlistPosition(courseId) + 1
            val waitCode = generateConfirmationCode("WL")
            val now = System.currentTimeMillis()
            enrollmentDao.insertEnrollment(
                EnrollmentEntity(
                    studentId = studentId,
                    courseId = courseId,
                    status = EnrollmentStatus.WAITLISTED.name,
                    waitlistPosition = nextPosition,
                    confirmationCode = waitCode,
                    enrolledAt = now,
                    updatedAt = now
                )
            )
            activityLogDao.insertActivity(
                ActivityLogEntity(
                    userId = studentId,
                    userName = student.fullName,
                    courseId = courseId,
                    courseCode = course.code,
                    courseTitle = course.title,
                    action = "WAITLISTED",
                    details = "${student.fullName} joined ${course.code} waitlist at #$nextPosition"
                )
            )
            EnrollmentActionResult.Waitlisted(course, nextPosition)
        }
    }

    /**
     * Cancels a student's enrollment or waitlist entry.
     * If an enrolled seat opens and a FIFO waitlist queue exists, automatically promotes the front student!
     */
    suspend fun cancelEnrollment(studentId: Long, courseId: Long): OperationResult = enrollmentMutex.withLock {
        val student = userDao.getById(studentId)
            ?: return@withLock OperationResult.Error("Student account not found.")

        return@withLock db.withTransaction {
            val course = courseDao.getById(courseId)
                ?: return@withTransaction OperationResult.Error("Course not found.")
            val active = enrollmentDao.getActiveEnrollment(studentId, courseId)
                ?: return@withTransaction OperationResult.Error("No active enrollment found for this course.")

            val now = System.currentTimeMillis()
            val wasEnrolled = active.status == EnrollmentStatus.ENROLLED.name
            enrollmentDao.updateEnrollment(
                active.copy(
                    status = EnrollmentStatus.CANCELLED.name,
                    waitlistPosition = null,
                    updatedAt = now
                )
            )

            activityLogDao.insertActivity(
                ActivityLogEntity(
                    userId = studentId,
                    userName = student.fullName,
                    courseId = courseId,
                    courseCode = course.code,
                    courseTitle = course.title,
                    action = "CANCELLED",
                    details = "${student.fullName} cancelled ${if (wasEnrolled) "enrollment" else "waitlist"} for ${course.code}"
                )
            )

            if (wasEnrolled) {
                courseDao.decrementEnrolledIfPositive(courseId)
                val promotedCount = promoteWaitlistLocked(courseId, spots = 1)
                if (promotedCount > 0) {
                    return@withTransaction OperationResult.Success(
                        "Enrollment cancelled. Next student in the FIFO waitlist was automatically promoted!"
                    )
                }
            } else {
                reindexWaitlistLocked(courseId)
            }

            OperationResult.Success("Enrollment cancelled successfully.")
        }
    }

    suspend fun addCourse(
        adminId: Long,
        code: String,
        title: String,
        category: String,
        description: String,
        instructor: String,
        duration: String,
        schedule: String,
        feeText: String,
        capacityText: String,
        isFeatured: Boolean
    ): OperationResult {
        val admin = userDao.getById(adminId)
        if (admin == null || admin.role != UserRole.ADMIN.name) {
            return OperationResult.Error("Admin authorization required.")
        }
        val err = InputValidator.validateCourseInput(code, title, instructor, duration, feeText, capacityText)
        if (err != null) return OperationResult.Error(err)

        val cleanCode = code.trim().uppercase()
        if (courseDao.getByCode(cleanCode) != null) {
            return OperationResult.Error("Course code $cleanCode already exists.")
        }

        val course = CourseEntity(
            code = cleanCode,
            title = title.trim(),
            category = category.trim().ifEmpty { "Computer Science" },
            description = description.trim().ifEmpty { "Comprehensive instructor-led course." },
            instructor = instructor.trim(),
            duration = duration.trim(),
            schedule = schedule.trim().ifEmpty { "Flexible Online" },
            fee = feeText.toDouble(),
            capacity = capacityText.toInt(),
            enrolledCount = 0,
            isFeatured = isFeatured
        )
        val id = courseDao.insertCourse(course)
        activityLogDao.insertActivity(
            ActivityLogEntity(
                userId = admin.id,
                userName = admin.fullName,
                courseId = id,
                courseCode = cleanCode,
                courseTitle = course.title,
                action = "COURSE_ADDED",
                details = "Admin added $cleanCode (Capacity: ${course.capacity})"
            )
        )
        return OperationResult.Success("Course $cleanCode added.")
    }

    suspend fun updateCourse(
        adminId: Long,
        courseId: Long,
        code: String,
        title: String,
        category: String,
        description: String,
        instructor: String,
        duration: String,
        schedule: String,
        feeText: String,
        capacityText: String,
        isFeatured: Boolean
    ): OperationResult = enrollmentMutex.withLock {
        val admin = userDao.getById(adminId)
        if (admin == null || admin.role != UserRole.ADMIN.name) {
            return@withLock OperationResult.Error("Admin authorization required.")
        }
        val err = InputValidator.validateCourseInput(code, title, instructor, duration, feeText, capacityText)
        if (err != null) return@withLock OperationResult.Error(err)

        val cleanCode = code.trim().uppercase()
        val newCapacity = capacityText.toInt()

        return@withLock db.withTransaction {
            val existing = courseDao.getById(courseId)
                ?: return@withTransaction OperationResult.Error("Course not found.")
            val codeConflict = courseDao.getByCode(cleanCode)
            if (codeConflict != null && codeConflict.id != courseId) {
                return@withTransaction OperationResult.Error("Another course already uses code $cleanCode.")
            }
            if (newCapacity < existing.enrolledCount) {
                return@withTransaction OperationResult.Error(
                    "Capacity cannot be less than currently enrolled count (${existing.enrolledCount})."
                )
            }

            courseDao.updateCourse(
                existing.copy(
                    code = cleanCode,
                    title = title.trim(),
                    category = category.trim().ifEmpty { existing.category },
                    description = description.trim().ifEmpty { existing.description },
                    instructor = instructor.trim(),
                    duration = duration.trim(),
                    schedule = schedule.trim().ifEmpty { existing.schedule },
                    fee = feeText.toDouble(),
                    capacity = newCapacity,
                    isFeatured = isFeatured
                )
            )

            val extraSeats = newCapacity - existing.enrolledCount
            val promoted = if (extraSeats > 0) promoteWaitlistLocked(courseId, extraSeats) else 0

            activityLogDao.insertActivity(
                ActivityLogEntity(
                    userId = admin.id,
                    userName = admin.fullName,
                    courseId = courseId,
                    courseCode = cleanCode,
                    courseTitle = title.trim(),
                    action = "COURSE_UPDATED",
                    details = if (promoted > 0) {
                        "Updated $cleanCode capacity to $newCapacity; auto-promoted $promoted from waitlist"
                    } else {
                        "Updated $cleanCode details (Capacity: $newCapacity)"
                    }
                )
            )

            OperationResult.Success(
                if (promoted > 0) "Course updated and $promoted waitlisted student(s) promoted!"
                else "Course updated successfully."
            )
        }
    }

    suspend fun deleteCourse(adminId: Long, courseId: Long): OperationResult = enrollmentMutex.withLock {
        val admin = userDao.getById(adminId)
        if (admin == null || admin.role != UserRole.ADMIN.name) {
            return@withLock OperationResult.Error("Admin authorization required.")
        }
        return@withLock db.withTransaction {
            val existing = courseDao.getById(courseId)
                ?: return@withTransaction OperationResult.Error("Course not found.")
            enrollmentDao.deleteEnrollmentsForCourse(courseId)
            courseDao.deleteCourseById(courseId)
            activityLogDao.insertActivity(
                ActivityLogEntity(
                    userId = admin.id,
                    userName = admin.fullName,
                    courseId = courseId,
                    courseCode = existing.code,
                    courseTitle = existing.title,
                    action = "COURSE_DELETED",
                    details = "Admin deleted course ${existing.code}"
                )
            )
            OperationResult.Success("Course ${existing.code} deleted.")
        }
    }

    suspend fun adminPromoteNextWaitlisted(adminId: Long, courseId: Long): OperationResult = enrollmentMutex.withLock {
        val admin = userDao.getById(adminId)
        if (admin == null || admin.role != UserRole.ADMIN.name) {
            return@withLock OperationResult.Error("Admin authorization required.")
        }
        return@withLock db.withTransaction {
            val course = courseDao.getById(courseId)
                ?: return@withTransaction OperationResult.Error("Course not found.")
            val waitlist = enrollmentDao.getWaitlistForCourse(courseId)
            if (waitlist.isEmpty()) {
                return@withTransaction OperationResult.Error("Waitlist queue is empty.")
            }
            if (course.enrolledCount >= course.capacity) {
                return@withTransaction OperationResult.Error(
                    "Course is at full capacity (${course.enrolledCount}/${course.capacity}). Increase capacity first."
                )
            }
            val promoted = promoteWaitlistLocked(courseId, 1)
            if (promoted > 0) {
                OperationResult.Success("Promoted next student from ${course.code} FIFO waitlist queue.")
            } else {
                OperationResult.Error("Unable to promote student.")
            }
        }
    }

    suspend fun adminRemoveFromWaitlist(adminId: Long, enrollmentId: Long): OperationResult = enrollmentMutex.withLock {
        val admin = userDao.getById(adminId)
        if (admin == null || admin.role != UserRole.ADMIN.name) {
            return@withLock OperationResult.Error("Admin authorization required.")
        }
        return@withLock db.withTransaction {
            val enrollment = enrollmentDao.getById(enrollmentId)
                ?: return@withTransaction OperationResult.Error("Waitlist entry not found.")
            if (enrollment.status != EnrollmentStatus.WAITLISTED.name) {
                return@withTransaction OperationResult.Error("Entry is not in waitlist.")
            }
            val course = courseDao.getById(enrollment.courseId)
            val student = userDao.getById(enrollment.studentId)
            enrollmentDao.updateEnrollment(
                enrollment.copy(
                    status = EnrollmentStatus.CANCELLED.name,
                    waitlistPosition = null,
                    updatedAt = System.currentTimeMillis()
                )
            )
            reindexWaitlistLocked(enrollment.courseId)
            activityLogDao.insertActivity(
                ActivityLogEntity(
                    userId = admin.id,
                    userName = admin.fullName,
                    courseId = enrollment.courseId,
                    courseCode = course?.code ?: "COURSE",
                    courseTitle = course?.title ?: "",
                    action = "WAITLIST_REMOVED",
                    details = "Admin removed ${student?.fullName ?: "student"} from ${course?.code ?: "course"} waitlist"
                )
            )
            OperationResult.Success("Removed student from waitlist queue.")
        }
    }

    /**
     * Demonstrates race-condition protection by firing two simultaneous coroutine enrollment attempts
     * for a temporary or target 1-seat scenario inside Dispatchers.IO.
     */
    suspend fun runConcurrentFinalSeatSimulation(
        studentAId: Long,
        studentBId: Long,
        courseId: Long
    ): ConcurrencyTestReport = coroutineScope {
        val courseBefore = courseDao.getById(courseId)
            ?: throw IllegalStateException("Course not found")
        val seatsBefore = courseBefore.availableSeats

        val job1 = async(Dispatchers.IO) { enrollInCourse(studentAId, courseId, joinWaitlistIfFull = true) }
        val job2 = async(Dispatchers.IO) { enrollInCourse(studentBId, courseId, joinWaitlistIfFull = true) }

        val res1 = formatSimResult(job1.await())
        val res2 = formatSimResult(job2.await())
        val courseAfter = courseDao.getById(courseId) ?: courseBefore

        ConcurrencyTestReport(
            courseCode = courseAfter.code,
            initialSeatsAvailable = seatsBefore,
            request1Result = res1,
            request2Result = res2,
            finalEnrolledCount = courseAfter.enrolledCount,
            capacity = courseAfter.capacity
        )
    }

    private fun formatSimResult(result: EnrollmentActionResult): String = when (result) {
        is EnrollmentActionResult.Enrolled -> "ENROLLED (${result.confirmationCode})"
        is EnrollmentActionResult.Waitlisted -> "WAITLISTED (Queue #${result.position})"
        is EnrollmentActionResult.CourseFull -> "REJECTED (Course Full)"
        is EnrollmentActionResult.DuplicateBlocked -> "BLOCKED (Duplicate ${result.existingStatus})"
        is EnrollmentActionResult.Error -> "ERROR (${result.message})"
    }

    private suspend fun promoteWaitlistLocked(courseId: Long, spots: Int): Int {
        var promoted = 0
        val queue = enrollmentDao.getWaitlistForCourse(courseId)
        val course = courseDao.getById(courseId) ?: return 0

        for (entry in queue) {
            if (promoted >= spots) break
            val reserved = courseDao.incrementEnrolledIfAvailable(courseId)
            if (reserved != 1) break

            val newConf = generateConfirmationCode(course.code)
            enrollmentDao.updateEnrollment(
                entry.copy(
                    status = EnrollmentStatus.ENROLLED.name,
                    waitlistPosition = null,
                    confirmationCode = newConf,
                    updatedAt = System.currentTimeMillis()
                )
            )
            val student = userDao.getById(entry.studentId)
            activityLogDao.insertActivity(
                ActivityLogEntity(
                    userId = entry.studentId,
                    userName = student?.fullName ?: "Student",
                    courseId = courseId,
                    courseCode = course.code,
                    courseTitle = course.title,
                    action = "PROMOTED",
                    details = "${student?.fullName ?: "Student"} promoted from ${course.code} waitlist ($newConf)"
                )
            )
            promoted++
        }
        reindexWaitlistLocked(courseId)
        return promoted
    }

    private suspend fun reindexWaitlistLocked(courseId: Long) {
        val remaining = enrollmentDao.getWaitlistForCourse(courseId)
        remaining.forEachIndexed { idx, entry ->
            val targetPos = idx + 1
            if (entry.waitlistPosition != targetPos) {
                enrollmentDao.updateEnrollment(entry.copy(waitlistPosition = targetPos))
            }
        }
    }

    private fun generateConfirmationCode(prefix: String): String {
        val suffix = UUID.randomUUID().toString().substring(0, 6).uppercase()
        return "$prefix-$suffix"
    }
}
