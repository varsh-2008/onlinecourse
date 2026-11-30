package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.db.CourseEntity
import com.example.data.db.EnrollmentStatus
import com.example.data.db.UserRole
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.SkyContainer
import com.example.ui.theme.SkySurface
import com.example.ui.viewmodel.CourseHubUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPortalScreen(
    uiState: CourseHubUiState,
    onClaimAdmin: (String, String, String) -> Unit,
    onLoginAdmin: (String, String) -> Unit,
    onLogout: () -> Unit,
    onClearError: () -> Unit,
    onAddCourse: (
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
    ) -> Unit,
    onUpdateCourse: (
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
    ) -> Unit,
    onDeleteCourse: (Long) -> Unit,
    onPromoteNextWaitlisted: (Long) -> Unit,
    onRemoveFromWaitlist: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val user = uiState.currentUser
    if (user == null || user.role != UserRole.ADMIN.name) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            AdminAuthCard(
                adminExists = uiState.adminAccountExists,
                authError = uiState.authError,
                isStudentSignedIn = user?.role == UserRole.STUDENT.name,
                onLogoutStudentFirst = onLogout,
                onClaimAdmin = onClaimAdmin,
                onLoginAdmin = onLoginAdmin,
                onClearError = onClearError
            )
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingCourse by remember { mutableStateOf<CourseEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var deleteConfirmCourse by remember { mutableStateOf<CourseEntity?>(null) }

    val activeEnrollments = remember(uiState.allEnrollments) {
        uiState.allEnrollments.filter { it.enrollment.status == EnrollmentStatus.ENROLLED.name }
    }
    val waitlistedEntries = remember(uiState.allEnrollments) {
        uiState.allEnrollments.filter { it.enrollment.status == EnrollmentStatus.WAITLISTED.name }
    }
    val totalRevenue = remember(activeEnrollments) {
        activeEnrollments.sumOf { it.course?.fee ?: 0.0 }
    }
    val totalCapacity = remember(uiState.allCourses) {
        uiState.allCourses.sumOf { it.capacity }.coerceAtLeast(1)
    }
    val totalSeatsTaken = remember(uiState.allCourses) {
        uiState.allCourses.sumOf { it.enrolledCount }
    }
    val utilizationPercent = (totalSeatsTaken * 100) / totalCapacity

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("admin_dashboard"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = RoyalBlueDeep)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Filled.AdminPanelSettings,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Admin Dashboard",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Text(
                                text = "${user.fullName} · ${user.email}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onLogout,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier.testTag("admin_logout_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign out",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sign Out")
                    }
                }
            }
        }

        item {
            SecondaryScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                edgePadding = 0.dp
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Statistics") },
                    modifier = Modifier.testTag("admin_tab_stats")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Courses (${uiState.allCourses.size})") },
                    modifier = Modifier.testTag("admin_tab_courses")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Students (${uiState.students.size})") },
                    modifier = Modifier.testTag("admin_tab_students")
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("Waitlists (${waitlistedEntries.size})") },
                    modifier = Modifier.testTag("admin_tab_waitlists")
                )
            }
        }

        when (selectedTab) {
            0 -> {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AdminStatCard("Active Enrollments", "${activeEnrollments.size}", RoyalBlue, Modifier.weight(1f))
                            AdminStatCard("Registered Students", "${uiState.students.size}", EmeraldSuccess, Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AdminStatCard("Waitlist Queue", "${waitlistedEntries.size}", AmberWarning, Modifier.weight(1f))
                            AdminStatCard("Revenue ($utilizationPercent% cap)", formatCurrency(totalRevenue), RoyalBlueDeep, Modifier.weight(1f))
                        }
                    }
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Course Capacity Utilization",
                                style = MaterialTheme.typography.titleMedium
                            )
                            uiState.allCourses.forEach { course ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "${course.code} · ${course.title}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    SeatAvailabilityBar(
                                        enrolledCount = course.enrolledCount,
                                        capacity = course.capacity,
                                        waitlistCount = uiState.dsSnapshot.getWaitlistForCourse(course.id).size
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Enrollment Records (${uiState.allEnrollments.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (uiState.allEnrollments.isEmpty()) {
                                Text(
                                    text = "No student enrollments recorded yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                uiState.allEnrollments.take(15).forEach { record ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${record.student?.fullName ?: "Student"} -> ${record.course?.code ?: "Course"}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = "${record.enrollment.confirmationCode} · ${formatTimestamp(record.enrollment.updatedAt)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusBadge(status = record.enrollment.status)
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                item {
                    Button(
                        onClick = { showAddDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("admin_add_course_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add New Course")
                    }
                }

                items(uiState.allCourses, key = { "admin_course_${it.id}" }) { course ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(color = SkyContainer, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        text = "${course.code} · ${formatCurrency(course.fee)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RoyalBlue,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Row {
                                    IconButton(
                                        onClick = { editingCourse = course },
                                        modifier = Modifier.testTag("admin_edit_course_${course.code}")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit ${course.code}", tint = RoyalBlue)
                                    }
                                    IconButton(
                                        onClick = { deleteConfirmCourse = course },
                                        modifier = Modifier.testTag("admin_delete_course_${course.code}")
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete ${course.code}", tint = CrimsonError)
                                    }
                                }
                            }
                            Text(text = course.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${course.instructor} · ${course.duration}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            SeatAvailabilityBar(
                                enrolledCount = course.enrolledCount,
                                capacity = course.capacity,
                                waitlistCount = uiState.dsSnapshot.getWaitlistForCourse(course.id).size
                            )
                        }
                    }
                }
            }

            2 -> {
                if (uiState.students.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = "No students registered yet. Students appear here as soon as they create an account.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(uiState.students, key = { "student_${it.id}" }) { student ->
                        val activeCount = uiState.allEnrollments.count {
                            it.enrollment.studentId == student.id &&
                                it.enrollment.status == EnrollmentStatus.ENROLLED.name
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = student.fullName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = student.email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Joined ${formatTimestamp(student.createdAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(color = SkyContainer, shape = RoundedCornerShape(50)) {
                                    Text(
                                        text = "$activeCount enrolled",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = RoyalBlue,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                val coursesWithWaitlist = uiState.allCourses.filter {
                    uiState.dsSnapshot.getWaitlistForCourse(it.id).isNotEmpty()
                }
                if (coursesWithWaitlist.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = "All course waiting list queues are currently empty.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(coursesWithWaitlist, key = { "wl_course_${it.id}" }) { course ->
                        val queue = uiState.dsSnapshot.getWaitlistForCourse(course.id)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${course.code} · ${course.title}",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = "Capacity ${course.enrolledCount}/${course.capacity} · ${queue.size} waiting",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Button(
                                        onClick = { onPromoteNextWaitlisted(course.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                                        modifier = Modifier.testTag("admin_promote_${course.code}")
                                    ) {
                                        Icon(Icons.Filled.Upgrade, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Promote #1")
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                                queue.forEach { entry ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "#${entry.position} · ${entry.studentName}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = entry.studentEmail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        TextButton(onClick = { onRemoveFromWaitlist(entry.enrollmentId) }) {
                                            Text("Remove", color = CrimsonError)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        CourseEditorDialog(
            existing = null,
            onDismiss = { showAddDialog = false },
            onSave = { code, title, category, desc, instructor, duration, schedule, fee, cap, featured ->
                onAddCourse(code, title, category, desc, instructor, duration, schedule, fee, cap, featured) {
                    showAddDialog = false
                }
            }
        )
    }

    if (editingCourse != null) {
        val target = editingCourse!!
        CourseEditorDialog(
            existing = target,
            onDismiss = { editingCourse = null },
            onSave = { code, title, category, desc, instructor, duration, schedule, fee, cap, featured ->
                onUpdateCourse(
                    target.id, code, title, category, desc, instructor, duration, schedule, fee, cap, featured
                ) {
                    editingCourse = null
                }
            }
        )
    }

    if (deleteConfirmCourse != null) {
        val target = deleteConfirmCourse!!
        AlertDialog(
            onDismissRequest = { deleteConfirmCourse = null },
            title = { Text("Delete ${target.code}?") },
            text = { Text("This removes ${target.title} and all associated enrollment records from SQLite.") },
            confirmButton = {
                Button(
                    onClick = {
                        deleteConfirmCourse = null
                        onDeleteCourse(target.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonError)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmCourse = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminAuthCard(
    adminExists: Boolean,
    authError: String?,
    isStudentSignedIn: Boolean,
    onLogoutStudentFirst: () -> Unit,
    onClaimAdmin: (String, String, String) -> Unit,
    onLoginAdmin: (String, String) -> Unit,
    onClearError: () -> Unit
) {
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    var showPassword by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(SkyContainer, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = RoyalBlue)
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (adminExists) "Admin Sign In" else "Initialize Admin Account",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = if (adminExists) {
                            "Sign in to manage courses, capacities, students, and waitlists."
                        } else {
                            "First-run setup: create the administrator account securely."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isStudentSignedIn) {
                Surface(
                    color = SkySurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Signed in as a student. Sign out to use Admin.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onLogoutStudentFirst) { Text("Sign Out") }
                    }
                }
            }

            val displayError = localError ?: authError
            if (displayError != null) {
                Surface(color = CrimsonContainer, shape = RoundedCornerShape(10.dp)) {
                    Text(
                        text = displayError,
                        style = MaterialTheme.typography.bodySmall,
                        color = CrimsonError,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    )
                }
            }

            if (!adminExists) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; localError = null; onClearError() },
                    label = { Text("Administrator Name") },
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_claim_name_input")
                )
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it; localError = null; onClearError() },
                label = { Text("Admin Email") },
                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_email_input")
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it; localError = null; onClearError() },
                label = { Text("Password") },
                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = "Toggle password visibility"
                        )
                    }
                },
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_password_input")
            )

            if (!adminExists) {
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it; localError = null; onClearError() },
                    label = { Text("Confirm Password") },
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    supportingText = { Text("Stored hashed with PBKDF2-HMAC-SHA256") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_confirm_password_input")
                )
            }

            Button(
                onClick = {
                    if (adminExists) {
                        onLoginAdmin(email, password)
                    } else {
                        if (password != confirmPassword) {
                            localError = "Passwords do not match."
                        } else {
                            onClaimAdmin(fullName, email, password)
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("admin_auth_submit")
            ) {
                Text(if (adminExists) "Sign In as Admin" else "Create & Claim Admin Portal")
            }
        }
    }
}

@Composable
private fun AdminStatCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CourseEditorDialog(
    existing: CourseEntity?,
    onDismiss: () -> Unit,
    onSave: (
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
    ) -> Unit
) {
    var code by remember { mutableStateOf(existing?.code ?: "") }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "Computer Science") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var instructor by remember { mutableStateOf(existing?.instructor ?: "") }
    var duration by remember { mutableStateOf(existing?.duration ?: "8 Weeks") }
    var schedule by remember { mutableStateOf(existing?.schedule ?: "Mon & Wed · 18:00") }
    var feeText by remember { mutableStateOf(existing?.fee?.toInt()?.toString() ?: "149") }
    var capacityText by remember { mutableStateOf(existing?.capacity?.toString() ?: "25") }
    var isFeatured by remember { mutableStateOf(existing?.isFeatured ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add New Course" else "Edit ${existing.code}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Course Code (e.g. CS301)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("course_form_code")
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Course Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("course_form_title")
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = instructor,
                    onValueChange = { instructor = it },
                    label = { Text("Instructor") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("course_form_instructor")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = feeText,
                        onValueChange = { feeText = it },
                        label = { Text("Fee ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("course_form_fee")
                    )
                    OutlinedTextField(
                        value = capacityText,
                        onValueChange = { capacityText = it },
                        label = { Text("Capacity") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("course_form_capacity")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = duration,
                        onValueChange = { duration = it },
                        label = { Text("Duration") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = schedule,
                        onValueChange = { schedule = it },
                        label = { Text("Schedule") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isFeatured, onCheckedChange = { isFeatured = it })
                    Text("Feature in Hero Carousel", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(code, title, category, description, instructor, duration, schedule, feeText, capacityText, isFeatured)
                },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue),
                modifier = Modifier.testTag("course_form_save")
            ) {
                Text(if (existing == null) "Create Course" else "Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
