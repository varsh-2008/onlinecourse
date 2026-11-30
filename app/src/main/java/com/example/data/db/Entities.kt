package com.example.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class UserRole {
    STUDENT,
    ADMIN
}

enum class EnrollmentStatus {
    ENROLLED,
    WAITLISTED,
    CANCELLED
}

@Entity(
    tableName = "users",
    indices = [Index(value = ["email"], unique = true)]
)
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "full_name") val fullName: String,
    @ColumnInfo(name = "email") val email: String,
    @ColumnInfo(name = "role") val role: String = UserRole.STUDENT.name,
    @ColumnInfo(name = "password_salt") val passwordSalt: String,
    @ColumnInfo(name = "password_hash") val passwordHash: String,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "courses",
    indices = [Index(value = ["code"], unique = true)]
)
data class CourseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "code") val code: String,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "category") val category: String,
    @ColumnInfo(name = "description") val description: String,
    @ColumnInfo(name = "instructor") val instructor: String,
    @ColumnInfo(name = "duration") val duration: String,
    @ColumnInfo(name = "schedule") val schedule: String,
    @ColumnInfo(name = "fee") val fee: Double,
    @ColumnInfo(name = "capacity") val capacity: Int,
    @ColumnInfo(name = "enrolled_count") val enrolledCount: Int = 0,
    @ColumnInfo(name = "is_featured") val isFeatured: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
) {
    val availableSeats: Int
        get() = (capacity - enrolledCount).coerceAtLeast(0)

    val isFull: Boolean
        get() = enrolledCount >= capacity
}

@Entity(
    tableName = "enrollments",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["student_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["course_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["student_id"]),
        Index(value = ["course_id"])
    ]
)
data class EnrollmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "student_id") val studentId: Long,
    @ColumnInfo(name = "course_id") val courseId: Long,
    @ColumnInfo(name = "status") val status: String,
    @ColumnInfo(name = "waitlist_position") val waitlistPosition: Int? = null,
    @ColumnInfo(name = "confirmation_code") val confirmationCode: String,
    @ColumnInfo(name = "enrolled_at") val enrolledAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "activity_logs")
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "user_id") val userId: Long,
    @ColumnInfo(name = "user_name") val userName: String,
    @ColumnInfo(name = "course_id") val courseId: Long,
    @ColumnInfo(name = "course_code") val courseCode: String,
    @ColumnInfo(name = "course_title") val courseTitle: String,
    @ColumnInfo(name = "action") val action: String,
    @ColumnInfo(name = "details") val details: String,
    @ColumnInfo(name = "timestamp") val timestamp: Long = System.currentTimeMillis()
)
