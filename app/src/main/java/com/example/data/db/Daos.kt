package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE role = 'STUDENT' ORDER BY created_at DESC")
    fun observeAllStudents(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users ORDER BY id ASC")
    fun observeAllUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun getByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): UserEntity?

    @Query("SELECT COUNT(*) FROM users WHERE role = 'ADMIN'")
    suspend fun countAdmins(): Int

    @Query("SELECT COUNT(*) FROM users WHERE role = 'ADMIN'")
    fun observeAdminCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUser(user: UserEntity): Long
}

@Dao
interface CourseDao {
    @Query("SELECT * FROM courses ORDER BY is_featured DESC, code ASC")
    fun observeAllCourses(): Flow<List<CourseEntity>>

    @Query("SELECT * FROM courses ORDER BY code ASC")
    suspend fun getAllCoursesOnce(): List<CourseEntity>

    @Query("SELECT * FROM courses WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CourseEntity?

    @Query("SELECT * FROM courses WHERE UPPER(code) = UPPER(:code) LIMIT 1")
    suspend fun getByCode(code: String): CourseEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCourse(course: CourseEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCoursesIgnore(courses: List<CourseEntity>)

    @Update
    suspend fun updateCourse(course: CourseEntity)

    @Query("DELETE FROM courses WHERE id = :courseId")
    suspend fun deleteCourseById(courseId: Long)

    /**
     * Atomic seat reservation at the SQLite row level.
     * Returns 1 if a seat was available and reserved, or 0 if course is full.
     */
    @Query("UPDATE courses SET enrolled_count = enrolled_count + 1 WHERE id = :courseId AND enrolled_count < capacity")
    suspend fun incrementEnrolledIfAvailable(courseId: Long): Int

    @Query("UPDATE courses SET enrolled_count = enrolled_count - 1 WHERE id = :courseId AND enrolled_count > 0")
    suspend fun decrementEnrolledIfPositive(courseId: Long): Int

    @Query("UPDATE courses SET capacity = :capacity, enrolled_count = :enrolledCount WHERE id = :courseId")
    suspend fun updateCapacityAndCount(courseId: Long, capacity: Int, enrolledCount: Int)
}

@Dao
interface EnrollmentDao {
    @Query("SELECT * FROM enrollments ORDER BY updated_at DESC")
    fun observeAllEnrollments(): Flow<List<EnrollmentEntity>>

    @Query("SELECT * FROM enrollments WHERE student_id = :studentId ORDER BY updated_at DESC")
    fun observeEnrollmentsForStudent(studentId: Long): Flow<List<EnrollmentEntity>>

    @Query("SELECT * FROM enrollments WHERE id = :enrollmentId LIMIT 1")
    suspend fun getById(enrollmentId: Long): EnrollmentEntity?

    @Query(
        "SELECT * FROM enrollments WHERE student_id = :studentId AND course_id = :courseId " +
            "AND status IN ('ENROLLED', 'WAITLISTED') LIMIT 1"
    )
    suspend fun getActiveEnrollment(studentId: Long, courseId: Long): EnrollmentEntity?

    @Query(
        "SELECT * FROM enrollments WHERE course_id = :courseId AND status = 'WAITLISTED' " +
            "ORDER BY waitlist_position ASC, enrolled_at ASC"
    )
    suspend fun getWaitlistForCourse(courseId: Long): List<EnrollmentEntity>

    @Query(
        "SELECT * FROM enrollments WHERE course_id = :courseId AND status = 'ENROLLED' " +
            "ORDER BY enrolled_at ASC"
    )
    suspend fun getEnrolledForCourse(courseId: Long): List<EnrollmentEntity>

    @Query(
        "SELECT COALESCE(MAX(waitlist_position), 0) FROM enrollments " +
            "WHERE course_id = :courseId AND status = 'WAITLISTED'"
    )
    suspend fun getMaxWaitlistPosition(courseId: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEnrollment(enrollment: EnrollmentEntity): Long

    @Update
    suspend fun updateEnrollment(enrollment: EnrollmentEntity)

    @Query("DELETE FROM enrollments WHERE course_id = :courseId")
    suspend fun deleteEnrollmentsForCourse(courseId: Long)
}

@Dao
interface ActivityLogDao {
    @Query("SELECT * FROM activity_logs ORDER BY id DESC LIMIT 100")
    fun observeRecentActivities(): Flow<List<ActivityLogEntity>>

    @Insert
    suspend fun insertActivity(activity: ActivityLogEntity): Long
}
