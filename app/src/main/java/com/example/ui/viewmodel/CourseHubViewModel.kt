package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.ActivityLogEntity
import com.example.data.db.CourseEntity
import com.example.data.db.CourseHubDatabase
import com.example.data.db.EnrollmentEntity
import com.example.data.db.EnrollmentStatus
import com.example.data.db.UserEntity
import com.example.data.db.UserRole
import com.example.data.ds.CourseAlgorithms
import com.example.data.ds.DataStructuresSnapshot
import com.example.data.ds.SearchBenchmarkResult
import com.example.data.ds.SortAlgorithm
import com.example.data.ds.SortBenchmarkResult
import com.example.data.ds.SortField
import com.example.data.repository.AuthResult
import com.example.data.repository.CourseHubRepository
import com.example.data.repository.EnrollmentActionResult
import com.example.data.repository.OperationResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StudentEnrollmentDetail(
    val enrollment: EnrollmentEntity,
    val course: CourseEntity?
)

data class AdminEnrollmentDetail(
    val enrollment: EnrollmentEntity,
    val student: UserEntity?,
    val course: CourseEntity?
)

data class EnrollmentReceipt(
    val courseCode: String,
    val courseTitle: String,
    val instructor: String,
    val fee: Double,
    val confirmationCode: String,
    val isWaitlisted: Boolean,
    val waitlistPosition: Int? = null,
    val timestamp: Long = System.currentTimeMillis()
)

data class CourseHubUiState(
    val isInitialized: Boolean = false,
    val allCourses: List<CourseEntity> = emptyList(),
    val filteredCourses: List<CourseEntity> = emptyList(),
    val featuredCourses: List<CourseEntity> = emptyList(),
    val categories: List<String> = listOf("All"),
    val selectedCategory: String = "All",
    val searchQuery: String = "",
    val sortField: SortField = SortField.FEATURED,
    val sortAlgorithm: SortAlgorithm = SortAlgorithm.QUICK_SORT,
    val searchBenchmark: SearchBenchmarkResult? = null,
    val sortBenchmark: SortBenchmarkResult? = null,
    val binarySearchQuery: String = "",
    val binarySearchResult: SearchBenchmarkResult? = null,
    val currentUser: UserEntity? = null,
    val adminAccountExists: Boolean = false,
    val students: List<UserEntity> = emptyList(),
    val allEnrollments: List<AdminEnrollmentDetail> = emptyList(),
    val currentStudentEnrollments: List<StudentEnrollmentDetail> = emptyList(),
    val recentActivities: List<ActivityLogEntity> = emptyList(),
    val dsSnapshot: DataStructuresSnapshot = DataStructuresSnapshot(),
    val authError: String? = null,
    val bannerMessage: String? = null,
    val isBannerError: Boolean = false,
    val enrollmentReceipt: EnrollmentReceipt? = null,
    val waitlistOfferCourse: CourseEntity? = null,
    val promptStudentAuthForCourseId: Long? = null
)

private data class FilterState(
    val query: String = "",
    val category: String = "All",
    val sortField: SortField = SortField.FEATURED,
    val sortAlgorithm: SortAlgorithm = SortAlgorithm.QUICK_SORT,
    val binarySearchQuery: String = ""
)

private data class SessionState(
    val currentUser: UserEntity? = null,
    val authError: String? = null,
    val bannerMessage: String? = null,
    val isBannerError: Boolean = false,
    val receipt: EnrollmentReceipt? = null,
    val waitlistOfferCourse: CourseEntity? = null,
    val promptStudentAuthForCourseId: Long? = null,
    val initialized: Boolean = false
)

class CourseHubViewModel(application: Application) : AndroidViewModel(application) {
    private val database = CourseHubDatabase.getInstance(application)
    private val repository = CourseHubRepository(database)

    private val filterState = MutableStateFlow(FilterState())
    private val sessionState = MutableStateFlow(SessionState())

    init {
        viewModelScope.launch {
            repository.initializeSampleCoursesIfEmpty()
            sessionState.update { it.copy(initialized = true) }
        }
    }

    val uiState: StateFlow<CourseHubUiState> = combine(
        repository.coursesFlow,
        repository.studentsFlow,
        repository.enrollmentsFlow,
        repository.activitiesFlow,
        repository.adminCountFlow,
        repository.dataStructuresFlow,
        filterState,
        sessionState
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val courses = values[0] as List<CourseEntity>
        @Suppress("UNCHECKED_CAST")
        val students = values[1] as List<UserEntity>
        @Suppress("UNCHECKED_CAST")
        val enrollments = values[2] as List<EnrollmentEntity>
        @Suppress("UNCHECKED_CAST")
        val activities = values[3] as List<ActivityLogEntity>
        val adminCount = values[4] as Int
        val dsSnapshot = values[5] as DataStructuresSnapshot
        val filters = values[6] as FilterState
        val session = values[7] as SessionState

        val categories = listOf("All") + courses.map { it.category }.distinct().sorted()
        val categoryFiltered = if (filters.category == "All") {
            courses
        } else {
            courses.filter { it.category == filters.category }
        }

        val searchResult = CourseAlgorithms.linearSearch(categoryFiltered, filters.query)
        val sortResult = CourseAlgorithms.sortCourses(
            courses = searchResult.matches,
            field = filters.sortField,
            algorithm = filters.sortAlgorithm
        )

        val binaryRes = if (filters.binarySearchQuery.isNotBlank()) {
            CourseAlgorithms.binarySearchByCode(courses, filters.binarySearchQuery)
        } else {
            null
        }

        val user = session.currentUser
        val studentEnrollments = if (user != null && user.role == UserRole.STUDENT.name) {
            enrollments
                .filter { it.studentId == user.id }
                .map { enrollment ->
                    StudentEnrollmentDetail(
                        enrollment = enrollment,
                        course = dsSnapshot.courseDictionary[enrollment.courseId]
                    )
                }
        } else {
            emptyList()
        }

        val adminEnrollments = enrollments.map { enrollment ->
            AdminEnrollmentDetail(
                enrollment = enrollment,
                student = dsSnapshot.studentDictionary[enrollment.studentId],
                course = dsSnapshot.courseDictionary[enrollment.courseId]
            )
        }

        CourseHubUiState(
            isInitialized = session.initialized,
            allCourses = courses,
            filteredCourses = sortResult.sortedCourses,
            featuredCourses = courses.filter { it.isFeatured },
            categories = categories,
            selectedCategory = filters.category,
            searchQuery = filters.query,
            sortField = filters.sortField,
            sortAlgorithm = filters.sortAlgorithm,
            searchBenchmark = searchResult,
            sortBenchmark = sortResult,
            binarySearchQuery = filters.binarySearchQuery,
            binarySearchResult = binaryRes,
            currentUser = user,
            adminAccountExists = adminCount > 0,
            students = students,
            allEnrollments = adminEnrollments,
            currentStudentEnrollments = studentEnrollments,
            recentActivities = activities,
            dsSnapshot = dsSnapshot,
            authError = session.authError,
            bannerMessage = session.bannerMessage,
            isBannerError = session.isBannerError,
            enrollmentReceipt = session.receipt,
            waitlistOfferCourse = session.waitlistOfferCourse,
            promptStudentAuthForCourseId = session.promptStudentAuthForCourseId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CourseHubUiState()
    )

    fun updateSearchQuery(query: String) {
        filterState.update { it.copy(query = query) }
    }

    fun selectCategory(category: String) {
        filterState.update { it.copy(category = category) }
    }

    fun selectSortField(field: SortField) {
        filterState.update { it.copy(sortField = field) }
    }

    fun selectSortAlgorithm(algorithm: SortAlgorithm) {
        filterState.update { it.copy(sortAlgorithm = algorithm) }
    }

    fun updateBinarySearchQuery(code: String) {
        filterState.update { it.copy(binarySearchQuery = code) }
    }

    fun clearMessages() {
        sessionState.update { it.copy(authError = null, bannerMessage = null, isBannerError = false) }
    }

    fun dismissReceipt() {
        sessionState.update { it.copy(receipt = null) }
    }

    fun dismissWaitlistOffer() {
        sessionState.update { it.copy(waitlistOfferCourse = null) }
    }

    fun dismissStudentAuthPrompt() {
        sessionState.update { it.copy(promptStudentAuthForCourseId = null) }
    }

    fun registerStudent(fullName: String, email: String, password: String) {
        viewModelScope.launch {
            when (val result = repository.registerStudent(fullName, email, password)) {
                is AuthResult.Success -> {
                    val pendingCourseId = sessionState.value.promptStudentAuthForCourseId
                    sessionState.update {
                        it.copy(
                            currentUser = result.user,
                            authError = null,
                            bannerMessage = "Welcome to CourseHub, ${result.user.fullName}!",
                            isBannerError = false,
                            promptStudentAuthForCourseId = null
                        )
                    }
                    if (pendingCourseId != null) {
                        enrollInCourse(pendingCourseId, joinWaitlistIfFull = false)
                    }
                }
                is AuthResult.Error -> {
                    sessionState.update { it.copy(authError = result.message) }
                }
            }
        }
    }

    fun loginStudent(email: String, password: String) {
        viewModelScope.launch {
            when (val result = repository.loginUser(email, password, UserRole.STUDENT)) {
                is AuthResult.Success -> {
                    val pendingCourseId = sessionState.value.promptStudentAuthForCourseId
                    sessionState.update {
                        it.copy(
                            currentUser = result.user,
                            authError = null,
                            bannerMessage = "Signed in as ${result.user.fullName}.",
                            isBannerError = false,
                            promptStudentAuthForCourseId = null
                        )
                    }
                    if (pendingCourseId != null) {
                        enrollInCourse(pendingCourseId, joinWaitlistIfFull = false)
                    }
                }
                is AuthResult.Error -> {
                    sessionState.update { it.copy(authError = result.message) }
                }
            }
        }
    }

    fun claimAdminAccount(fullName: String, email: String, password: String) {
        viewModelScope.launch {
            when (val result = repository.claimInitialAdminAccount(fullName, email, password)) {
                is AuthResult.Success -> {
                    sessionState.update {
                        it.copy(
                            currentUser = result.user,
                            authError = null,
                            bannerMessage = "Admin portal initialized for ${result.user.fullName}.",
                            isBannerError = false
                        )
                    }
                }
                is AuthResult.Error -> {
                    sessionState.update { it.copy(authError = result.message) }
                }
            }
        }
    }

    fun loginAdmin(email: String, password: String) {
        viewModelScope.launch {
            when (val result = repository.loginUser(email, password, UserRole.ADMIN)) {
                is AuthResult.Success -> {
                    sessionState.update {
                        it.copy(
                            currentUser = result.user,
                            authError = null,
                            bannerMessage = "Admin session active.",
                            isBannerError = false
                        )
                    }
                }
                is AuthResult.Error -> {
                    sessionState.update { it.copy(authError = result.message) }
                }
            }
        }
    }

    fun logout() {
        sessionState.update {
            it.copy(
                currentUser = null,
                authError = null,
                bannerMessage = "You have been signed out.",
                isBannerError = false
            )
        }
    }

    fun enrollInCourse(courseId: Long, joinWaitlistIfFull: Boolean = false) {
        val user = sessionState.value.currentUser
        if (user == null || user.role != UserRole.STUDENT.name) {
            sessionState.update {
                it.copy(
                    promptStudentAuthForCourseId = courseId,
                    authError = null
                )
            }
            return
        }

        viewModelScope.launch {
            when (val result = repository.enrollInCourse(user.id, courseId, joinWaitlistIfFull)) {
                is EnrollmentActionResult.Enrolled -> {
                    sessionState.update {
                        it.copy(
                            waitlistOfferCourse = null,
                            receipt = EnrollmentReceipt(
                                courseCode = result.course.code,
                                courseTitle = result.course.title,
                                instructor = result.course.instructor,
                                fee = result.course.fee,
                                confirmationCode = result.confirmationCode,
                                isWaitlisted = false
                            ),
                            bannerMessage = "Enrolled in ${result.course.code}!",
                            isBannerError = false
                        )
                    }
                }
                is EnrollmentActionResult.Waitlisted -> {
                    sessionState.update {
                        it.copy(
                            waitlistOfferCourse = null,
                            receipt = EnrollmentReceipt(
                                courseCode = result.course.code,
                                courseTitle = result.course.title,
                                instructor = result.course.instructor,
                                fee = result.course.fee,
                                confirmationCode = "WAITLIST-#${result.position}",
                                isWaitlisted = true,
                                waitlistPosition = result.position
                            ),
                            bannerMessage = "Added to ${result.course.code} FIFO Waitlist at position #${result.position}.",
                            isBannerError = false
                        )
                    }
                }
                is EnrollmentActionResult.CourseFull -> {
                    sessionState.update {
                        it.copy(waitlistOfferCourse = result.course)
                    }
                }
                is EnrollmentActionResult.DuplicateBlocked -> {
                    val label = if (result.existingStatus == EnrollmentStatus.WAITLISTED.name) {
                        "You are already on the waitlist for ${result.course.code}."
                    } else {
                        "Duplicate enrollment prevented: you are already enrolled in ${result.course.code}."
                    }
                    sessionState.update {
                        it.copy(
                            waitlistOfferCourse = null,
                            bannerMessage = label,
                            isBannerError = true
                        )
                    }
                }
                is EnrollmentActionResult.Error -> {
                    sessionState.update {
                        it.copy(
                            waitlistOfferCourse = null,
                            bannerMessage = result.message,
                            isBannerError = true
                        )
                    }
                }
            }
        }
    }

    fun cancelEnrollment(courseId: Long) {
        val user = sessionState.value.currentUser ?: return
        viewModelScope.launch {
            when (val res = repository.cancelEnrollment(user.id, courseId)) {
                is OperationResult.Success -> {
                    sessionState.update {
                        it.copy(bannerMessage = res.message, isBannerError = false)
                    }
                }
                is OperationResult.Error -> {
                    sessionState.update {
                        it.copy(bannerMessage = res.message, isBannerError = true)
                    }
                }
            }
        }
    }

    fun addCourse(
        code: String,
        title: String,
        category: String,
        description: String,
        instructor: String,
        duration: String,
        schedule: String,
        feeText: String,
        capacityText: String,
        isFeatured: Boolean,
        onSuccess: () -> Unit
    ) {
        val admin = sessionState.value.currentUser ?: return
        viewModelScope.launch {
            when (
                val res = repository.addCourse(
                    adminId = admin.id,
                    code = code,
                    title = title,
                    category = category,
                    description = description,
                    instructor = instructor,
                    duration = duration,
                    schedule = schedule,
                    feeText = feeText,
                    capacityText = capacityText,
                    isFeatured = isFeatured
                )
            ) {
                is OperationResult.Success -> {
                    sessionState.update { it.copy(bannerMessage = res.message, isBannerError = false) }
                    onSuccess()
                }
                is OperationResult.Error -> {
                    sessionState.update { it.copy(bannerMessage = res.message, isBannerError = true) }
                }
            }
        }
    }

    fun updateCourse(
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
        isFeatured: Boolean,
        onSuccess: () -> Unit
    ) {
        val admin = sessionState.value.currentUser ?: return
        viewModelScope.launch {
            when (
                val res = repository.updateCourse(
                    adminId = admin.id,
                    courseId = courseId,
                    code = code,
                    title = title,
                    category = category,
                    description = description,
                    instructor = instructor,
                    duration = duration,
                    schedule = schedule,
                    feeText = feeText,
                    capacityText = capacityText,
                    isFeatured = isFeatured
                )
            ) {
                is OperationResult.Success -> {
                    sessionState.update { it.copy(bannerMessage = res.message, isBannerError = false) }
                    onSuccess()
                }
                is OperationResult.Error -> {
                    sessionState.update { it.copy(bannerMessage = res.message, isBannerError = true) }
                }
            }
        }
    }

    fun deleteCourse(courseId: Long) {
        val admin = sessionState.value.currentUser ?: return
        viewModelScope.launch {
            when (val res = repository.deleteCourse(admin.id, courseId)) {
                is OperationResult.Success -> {
                    sessionState.update { it.copy(bannerMessage = res.message, isBannerError = false) }
                }
                is OperationResult.Error -> {
                    sessionState.update { it.copy(bannerMessage = res.message, isBannerError = true) }
                }
            }
        }
    }

    fun promoteNextWaitlisted(courseId: Long) {
        val admin = sessionState.value.currentUser ?: return
        viewModelScope.launch {
            when (val res = repository.adminPromoteNextWaitlisted(admin.id, courseId)) {
                is OperationResult.Success -> {
                    sessionState.update { it.copy(bannerMessage = res.message, isBannerError = false) }
                }
                is OperationResult.Error -> {
                    sessionState.update { it.copy(bannerMessage = res.message, isBannerError = true) }
                }
            }
        }
    }

    fun removeFromWaitlist(enrollmentId: Long) {
        val admin = sessionState.value.currentUser ?: return
        viewModelScope.launch {
            when (val res = repository.adminRemoveFromWaitlist(admin.id, enrollmentId)) {
                is OperationResult.Success -> {
                    sessionState.update { it.copy(bannerMessage = res.message, isBannerError = false) }
                }
                is OperationResult.Error -> {
                    sessionState.update { it.copy(bannerMessage = res.message, isBannerError = true) }
                }
            }
        }
    }
}
