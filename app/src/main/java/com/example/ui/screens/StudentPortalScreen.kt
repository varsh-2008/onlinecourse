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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.db.EnrollmentStatus
import com.example.data.db.UserRole
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyContainer
import com.example.ui.theme.SkySurface
import com.example.ui.viewmodel.CourseHubUiState
import com.example.ui.viewmodel.StudentEnrollmentDetail

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentPortalScreen(
    uiState: CourseHubUiState,
    onLoginStudent: (String, String) -> Unit,
    onRegisterStudent: (String, String, String) -> Unit,
    onLogout: () -> Unit,
    onClearError: () -> Unit,
    onOpenCourse: (Long) -> Unit,
    onCancelEnrollment: (Long) -> Unit,
    onBrowseCoursesClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val user = uiState.currentUser
    if (user == null || user.role != UserRole.STUDENT.name) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            StudentAuthCard(
                authError = uiState.authError,
                isAdminCurrentlySignedIn = user?.role == UserRole.ADMIN.name,
                onLogoutAdminFirst = onLogout,
                onLogin = onLoginStudent,
                onRegister = onRegisterStudent,
                onClearError = onClearError
            )
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var cancelTargetCourseId by remember { mutableStateOf<Long?>(null) }

    val enrolledList = remember(uiState.currentStudentEnrollments) {
        uiState.currentStudentEnrollments.filter { it.enrollment.status == EnrollmentStatus.ENROLLED.name }
    }
    val waitlistedList = remember(uiState.currentStudentEnrollments) {
        uiState.currentStudentEnrollments.filter { it.enrollment.status == EnrollmentStatus.WAITLISTED.name }
    }
    val historyList = uiState.currentStudentEnrollments

    val totalFees = remember(enrolledList) {
        enrolledList.sumOf { it.course?.fee ?: 0.0 }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("student_dashboard"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = RoyalBlue)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = user.fullName.firstOrNull()?.uppercase() ?: "S",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = user.fullName,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Text(
                                text = user.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onLogout,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier.testTag("student_logout_button")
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StudentKpiCard(
                    label = "Enrolled",
                    value = "${enrolledList.size}",
                    accent = EmeraldSuccess,
                    modifier = Modifier.weight(1f)
                )
                StudentKpiCard(
                    label = "Waitlisted",
                    value = "${waitlistedList.size}",
                    accent = AmberWarning,
                    modifier = Modifier.weight(1f)
                )
                StudentKpiCard(
                    label = "Tuition",
                    value = formatCurrency(totalFees),
                    accent = RoyalBlue,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            SecondaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Enrolled (${enrolledList.size})") },
                    modifier = Modifier.testTag("student_tab_enrolled")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Waitlist (${waitlistedList.size})") },
                    modifier = Modifier.testTag("student_tab_waitlist")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("History (${historyList.size})") },
                    modifier = Modifier.testTag("student_tab_history")
                )
            }
        }

        val displayed = when (selectedTab) {
            0 -> enrolledList
            1 -> waitlistedList
            else -> historyList
        }

        if (displayed.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (selectedTab == 2) Icons.Filled.History else Icons.Filled.School,
                            contentDescription = null,
                            tint = RoyalBlue,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = when (selectedTab) {
                                0 -> "No active course enrollments yet"
                                1 -> "You are not on any waiting lists"
                                else -> "No enrollment history yet"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Button(
                            onClick = onBrowseCoursesClick,
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)
                        ) {
                            Text("Explore Course Catalog")
                        }
                    }
                }
            }
        } else {
            items(displayed, key = { it.enrollment.id }) { item ->
                StudentEnrollmentCard(
                    item = item,
                    onOpenCourse = { item.course?.let { onOpenCourse(it.id) } },
                    onCancelClick = { cancelTargetCourseId = item.enrollment.courseId }
                )
            }
        }
    }

    if (cancelTargetCourseId != null) {
        AlertDialog(
            onDismissRequest = { cancelTargetCourseId = null },
            title = { Text("Cancel Enrollment?") },
            text = {
                Text("This will free your seat (or remove you from the waitlist) and automatically promote the next student in line.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = cancelTargetCourseId!!
                        cancelTargetCourseId = null
                        onCancelEnrollment(id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonError),
                    modifier = Modifier.testTag("student_confirm_cancel_button")
                ) {
                    Text("Confirm Cancel")
                }
            },
            dismissButton = {
                TextButton(onClick = { cancelTargetCourseId = null }) {
                    Text("Keep")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentAuthCard(
    authError: String?,
    isAdminCurrentlySignedIn: Boolean = false,
    onLogoutAdminFirst: () -> Unit = {},
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String) -> Unit,
    onClearError: () -> Unit
) {
    var modeTab by remember { mutableIntStateOf(0) } // 0 = Login, 1 = Register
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
            Text(
                text = "Student Portal",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Sign in or create an account to enroll in courses and track your schedule.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isAdminCurrentlySignedIn) {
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
                            text = "Currently signed in as Admin.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onLogoutAdminFirst) {
                            Text("Switch")
                        }
                    }
                }
            }

            SecondaryTabRow(
                selectedTabIndex = modeTab,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = modeTab == 0,
                    onClick = {
                        modeTab = 0
                        localError = null
                        onClearError()
                    },
                    text = { Text("Sign In") },
                    modifier = Modifier.testTag("auth_tab_login")
                )
                Tab(
                    selected = modeTab == 1,
                    onClick = {
                        modeTab = 1
                        localError = null
                        onClearError()
                    },
                    text = { Text("Register") },
                    modifier = Modifier.testTag("auth_tab_register")
                )
            }

            val displayError = localError ?: authError
            if (displayError != null) {
                Surface(
                    color = CrimsonContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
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

            if (modeTab == 1) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; localError = null; onClearError() },
                    label = { Text("Full Name") },
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_name_input")
                )
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it; localError = null; onClearError() },
                label = { Text("Student Email") },
                leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_email_input")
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
                    .testTag("student_password_input")
            )

            if (modeTab == 1) {
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it; localError = null; onClearError() },
                    label = { Text("Confirm Password") },
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    supportingText = { Text("At least 8 characters with letters & numbers") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_confirm_password_input")
                )
            }

            Button(
                onClick = {
                    if (modeTab == 0) {
                        onLogin(email, password)
                    } else {
                        if (password != confirmPassword) {
                            localError = "Passwords do not match."
                        } else {
                            onRegister(fullName, email, password)
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = RoyalBlue,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag(if (modeTab == 0) "student_login_submit" else "student_register_submit")
            ) {
                Text(if (modeTab == 0) "Sign In to CourseHub" else "Create Student Account")
            }
        }
    }
}

@Composable
fun StudentAuthPromptDialog(
    authError: String?,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String, String) -> Unit,
    onClearError: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
        text = {
            StudentAuthCard(
                authError = authError,
                onLogin = onLogin,
                onRegister = onRegister,
                onClearError = onClearError
            )
        }
    )
}

@Composable
private fun StudentKpiCard(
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
        Column(modifier = Modifier.padding(12.dp)) {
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
private fun StudentEnrollmentCard(
    item: StudentEnrollmentDetail,
    onOpenCourse: () -> Unit,
    onCancelClick: () -> Unit
) {
    val enrollment = item.enrollment
    val course = item.course
    val isActive = enrollment.status == EnrollmentStatus.ENROLLED.name ||
        enrollment.status == EnrollmentStatus.WAITLISTED.name

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("enrollment_card_${enrollment.id}"),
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
                Surface(
                    color = SkyContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = course?.code ?: "COURSE #${enrollment.courseId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = RoyalBlue,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                StatusBadge(status = enrollment.status)
            }

            Text(
                text = course?.title ?: "Course Record",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (course != null) {
                Text(
                    text = "${course.instructor} · ${course.schedule} · ${formatCurrency(course.fee)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (enrollment.status == EnrollmentStatus.WAITLISTED.name) {
                        "Queue Position: #${enrollment.waitlistPosition ?: "-"}"
                    } else {
                        "Ref: ${enrollment.confirmationCode}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = RoyalBlue
                )
                Text(
                    text = formatTimestamp(enrollment.updatedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenCourse,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                ) {
                    Text("Details")
                }
                if (isActive) {
                    OutlinedButton(
                        onClick = onCancelClick,
                        border = BorderStroke(1.dp, CrimsonError),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("cancel_enrollment_${enrollment.id}")
                    ) {
                        Text(
                            text = if (enrollment.status == EnrollmentStatus.WAITLISTED.name) "Leave Queue" else "Cancel",
                            color = CrimsonError
                        )
                    }
                }
            }
        }
    }
}
