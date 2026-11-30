package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserEntity::class,
        CourseEntity::class,
        EnrollmentEntity::class,
        ActivityLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class CourseHubDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun courseDao(): CourseDao
    abstract fun enrollmentDao(): EnrollmentDao
    abstract fun activityLogDao(): ActivityLogDao

    companion object {
        @Volatile
        private var INSTANCE: CourseHubDatabase? = null

        fun getInstance(context: Context): CourseHubDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CourseHubDatabase::class.java,
                    "coursehub_sqlite.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

object SeedCourses {
    val defaultCourses: List<CourseEntity> = listOf(
        CourseEntity(
            code = "CS201",
            title = "Python Data Structures & Algorithms",
            category = "Computer Science",
            description = "Master lists, dictionaries, sets, queues, stacks, trees, graphs, and sorting/searching algorithms with real-world problem solving.",
            instructor = "Dr. Ananya Rao",
            duration = "10 Weeks",
            schedule = "Mon & Wed · 18:00",
            fee = 149.0,
            capacity = 30,
            enrolledCount = 0,
            isFeatured = true
        ),
        CourseEntity(
            code = "WEB305",
            title = "Full-Stack Flask & SQLite Systems",
            category = "Web & Backend",
            description = "Design secure RESTful web apps using Python Flask, parameterized SQLite queries, password hashing, and responsive HTML/CSS/JS interfaces.",
            instructor = "Prof. Marcus Vance",
            duration = "8 Weeks",
            schedule = "Tue & Thu · 19:00",
            fee = 179.0,
            capacity = 25,
            enrolledCount = 0,
            isFeatured = true
        ),
        CourseEntity(
            code = "AI410",
            title = "Applied Machine Learning Foundations",
            category = "Data & AI",
            description = "Hands-on supervised and unsupervised learning, feature engineering, model evaluation metrics, and neural network essentials.",
            instructor = "Dr. Priya Nair",
            duration = "12 Weeks",
            schedule = "Sat · 10:00",
            fee = 249.0,
            capacity = 20,
            enrolledCount = 0,
            isFeatured = true
        ),
        CourseEntity(
            code = "MOB240",
            title = "Modern Android & Jetpack Compose",
            category = "Mobile",
            description = "Build reactive Material 3 Android apps using Kotlin Coroutines, StateFlow, Room SQLite persistence, and adaptive responsive layouts.",
            instructor = "Elena Rostova",
            duration = "8 Weeks",
            schedule = "Tue & Thu · 17:30",
            fee = 199.0,
            capacity = 24,
            enrolledCount = 0,
            isFeatured = true
        ),
        CourseEntity(
            code = "CS299",
            title = "Final-Seat Concurrency & Waitlist Lab",
            category = "Computer Science",
            description = "Intensive 1-seat cohort workshop designed to demonstrate atomic SQLite seat locking, race-condition prevention, and FIFO waiting list queues.",
            instructor = "Dr. Kenji Takahashi",
            duration = "4 Weeks",
            schedule = "Fri · 16:00",
            fee = 99.0,
            capacity = 1,
            enrolledCount = 0,
            isFeatured = false
        ),
        CourseEntity(
            code = "CLD310",
            title = "Cloud Architecture & DevOps Pipelines",
            category = "Web & Backend",
            description = "Containers, CI/CD automation, observability, database scaling, and zero-downtime deployment patterns.",
            instructor = "David Chen",
            duration = "6 Weeks",
            schedule = "Mon & Thu · 20:00",
            fee = 165.0,
            capacity = 35,
            enrolledCount = 0,
            isFeatured = false
        ),
        CourseEntity(
            code = "SEC220",
            title = "Secure Coding & App Authentication",
            category = "Computer Science",
            description = "Threat modeling, PBKDF2/bcrypt password hashing, SQL injection defense, session hygiene, and role-based access control.",
            instructor = "Nadia Al-Mansoor",
            duration = "6 Weeks",
            schedule = "Wed · 19:30",
            fee = 139.0,
            capacity = 28,
            enrolledCount = 0,
            isFeatured = false
        ),
        CourseEntity(
            code = "UX150",
            title = "Product UI Systems & Accessibility",
            category = "Design",
            description = "Craft crisp typography scales, Material 3 color systems, WCAG contrast compliance, and multi-device component libraries.",
            instructor = "Sofia Alvarez",
            duration = "5 Weeks",
            schedule = "Sat · 14:00",
            fee = 119.0,
            capacity = 30,
            enrolledCount = 0,
            isFeatured = false
        )
    )
}
