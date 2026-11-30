package com.example.data.ds

import com.example.data.db.ActivityLogEntity
import com.example.data.db.CourseEntity
import com.example.data.db.EnrollmentEntity
import com.example.data.db.EnrollmentStatus
import com.example.data.db.UserEntity

data class WaitlistQueueItem(
    val enrollmentId: Long,
    val studentId: Long,
    val studentName: String,
    val studentEmail: String,
    val courseId: Long,
    val courseCode: String,
    val position: Int
)

/**
 * Live in-memory Data Structures snapshot synchronized with SQLite:
 * 1. List: courseCatalogList (ArrayList)
 * 2. Dictionary (HashMap): courseDictionary & studentDictionary for O(1) lookups
 * 3. Set (HashSet): activeEnrollmentKeys ("studentId:courseId") for O(1) duplicate prevention
 * 4. Queue (ArrayDeque FIFO): waitlistQueues keyed by courseId
 * 5. Stack (ArrayDeque LIFO): recentActivityStack (top = newest activity)
 */
data class DataStructuresSnapshot(
    val courseCatalogList: List<CourseEntity> = emptyList(),
    val courseDictionary: Map<Long, CourseEntity> = emptyMap(),
    val studentDictionary: Map<Long, UserEntity> = emptyMap(),
    val activeEnrollmentKeys: Set<String> = emptySet(),
    val waitlistQueues: Map<Long, ArrayDeque<WaitlistQueueItem>> = emptyMap(),
    val recentActivityStack: ArrayDeque<ActivityLogEntity> = ArrayDeque()
) {
    fun hasActiveEnrollment(studentId: Long, courseId: Long): Boolean {
        return activeEnrollmentKeys.contains(makeKey(studentId, courseId))
    }

    fun getWaitlistForCourse(courseId: Long): List<WaitlistQueueItem> {
        return waitlistQueues[courseId]?.toList() ?: emptyList()
    }

    fun getRecentStackAsList(): List<ActivityLogEntity> {
        // Stack LIFO: iterate from top (last added) down to bottom
        return recentActivityStack.toList().asReversed()
    }

    companion object {
        fun makeKey(studentId: Long, courseId: Long): String = "$studentId:$courseId"

        fun buildFromDatabase(
            courses: List<CourseEntity>,
            users: List<UserEntity>,
            enrollments: List<EnrollmentEntity>,
            activitiesDesc: List<ActivityLogEntity>
        ): DataStructuresSnapshot {
            // 1. List for course catalog
            val catalogList = ArrayList<CourseEntity>(courses)

            // 2. Dictionaries (HashMap) for O(1) course & student records
            val courseMap = HashMap<Long, CourseEntity>(courses.size)
            for (course in courses) {
                courseMap[course.id] = course
            }

            val studentMap = HashMap<Long, UserEntity>(users.size)
            for (user in users) {
                studentMap[user.id] = user
            }

            // 3. Set (HashSet) for O(1) duplicate enrollment prevention
            val activeSet = HashSet<String>()

            // 4. Queues (FIFO ArrayDeque) per course for waiting lists
            val queues = HashMap<Long, ArrayDeque<WaitlistQueueItem>>()
            val waitlistedSorted = enrollments
                .filter { it.status == EnrollmentStatus.WAITLISTED.name }
                .sortedWith(compareBy<EnrollmentEntity> { it.waitlistPosition ?: Int.MAX_VALUE }.thenBy { it.enrolledAt })

            for (enrollment in enrollments) {
                if (enrollment.status == EnrollmentStatus.ENROLLED.name ||
                    enrollment.status == EnrollmentStatus.WAITLISTED.name
                ) {
                    activeSet.add(makeKey(enrollment.studentId, enrollment.courseId))
                }
            }

            for (w in waitlistedSorted) {
                val student = studentMap[w.studentId]
                val course = courseMap[w.courseId]
                val queue = queues.getOrPut(w.courseId) { ArrayDeque() }
                queue.addLast(
                    WaitlistQueueItem(
                        enrollmentId = w.id,
                        studentId = w.studentId,
                        studentName = student?.fullName ?: "Student #${w.studentId}",
                        studentEmail = student?.email ?: "",
                        courseId = w.courseId,
                        courseCode = course?.code ?: "COURSE",
                        position = queue.size + 1
                    )
                )
            }

            // 5. Stack (LIFO ArrayDeque): push oldest -> newest so last() is top of stack
            val stack = ArrayDeque<ActivityLogEntity>()
            for (activity in activitiesDesc.asReversed()) {
                stack.addLast(activity)
            }

            return DataStructuresSnapshot(
                courseCatalogList = catalogList,
                courseDictionary = courseMap,
                studentDictionary = studentMap,
                activeEnrollmentKeys = activeSet,
                waitlistQueues = queues,
                recentActivityStack = stack
            )
        }
    }
}
