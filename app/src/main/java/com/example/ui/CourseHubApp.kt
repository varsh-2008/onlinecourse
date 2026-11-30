package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.screens.AdminPortalScreen
import com.example.ui.screens.CourseDetailScreen
import com.example.ui.screens.CourseHubTopBar
import com.example.ui.screens.DsLabScreen
import com.example.ui.screens.EnrollmentReceiptDialog
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.StudentAuthPromptDialog
import com.example.ui.screens.StudentPortalScreen
import com.example.ui.screens.WaitlistOfferDialog
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyContainer
import com.example.ui.viewmodel.CourseHubViewModel

object Routes {
    const val EXPLORE = "explore"
    const val MY_COURSES = "my_courses"
    const val ADMIN = "admin"
    const val DS_LAB = "ds_lab"
    const val COURSE_DETAIL = "course_detail/{courseId}"

    fun courseDetail(courseId: Long): String = "course_detail/$courseId"
}

private data class TopLevelTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TOP_TABS = listOf(
    TopLevelTab(Routes.EXPLORE, "Explore", Icons.Filled.Explore, Icons.Outlined.Explore, "nav_explore"),
    TopLevelTab(Routes.MY_COURSES, "My Courses", Icons.Filled.School, Icons.Outlined.School, "nav_my_courses"),
    TopLevelTab(Routes.ADMIN, "Admin", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "nav_admin"),
    TopLevelTab(Routes.DS_LAB, "DS Lab", Icons.Filled.Code, Icons.Outlined.Code, "nav_ds_lab")
)

@Composable
fun CourseHubApp(viewModel: CourseHubViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.EXPLORE
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.bannerMessage) {
        val msg = uiState.bannerMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessages()
        }
    }

    val isDetailRoute = currentRoute.startsWith("course_detail")

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(12.dp),
                        containerColor = if (uiState.isBannerError) CrimsonError else EmeraldSuccess,
                        contentColor = Color.White
                    )
                }
            },
            topBar = {
                AnimatedVisibility(visible = !isDetailRoute, enter = fadeIn(), exit = fadeOut()) {
                    CourseHubTopBar(
                        currentUser = uiState.currentUser,
                        onAuthChipClick = {
                            navController.navigate(Routes.MY_COURSES) { launchSingleTop = true }
                        },
                        onLogoutClick = viewModel::logout
                    )
                }
            },
            bottomBar = {
                if (!useRail && !isDetailRoute) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        TOP_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(Routes.EXPLORE) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = RoyalBlue,
                                    selectedTextColor = RoyalBlue,
                                    indicatorColor = SkyContainer
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !isDetailRoute) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        TOP_TABS.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(Routes.EXPLORE) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = RoyalBlue,
                                    selectedTextColor = RoyalBlue,
                                    indicatorColor = SkyContainer
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.EXPLORE,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(Routes.EXPLORE) {
                            ExploreScreen(
                                uiState = uiState,
                                onSearchChange = viewModel::updateSearchQuery,
                                onCategorySelect = viewModel::selectCategory,
                                onSortFieldSelect = viewModel::selectSortField,
                                onSortAlgorithmToggle = viewModel::selectSortAlgorithm,
                                onCourseClick = { id ->
                                    navController.navigate(Routes.courseDetail(id))
                                },
                                onNavigateToStudentPortal = {
                                    navController.navigate(Routes.MY_COURSES) { launchSingleTop = true }
                                }
                            )
                        }

                        composable(
                            route = Routes.COURSE_DETAIL,
                            arguments = listOf(navArgument("courseId") { type = NavType.LongType })
                        ) { entry ->
                            val courseId = entry.arguments?.getLong("courseId") ?: 0L
                            CourseDetailScreen(
                                courseId = courseId,
                                uiState = uiState,
                                onBack = { navController.popBackStack() },
                                onEnrollClick = viewModel::enrollInCourse,
                                onCancelEnrollmentClick = viewModel::cancelEnrollment,
                                onNavigateToStudentPortal = {
                                    navController.navigate(Routes.MY_COURSES) {
                                        popUpTo(Routes.EXPLORE) { saveState = true }
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }

                        composable(Routes.MY_COURSES) {
                            StudentPortalScreen(
                                uiState = uiState,
                                onLoginStudent = viewModel::loginStudent,
                                onRegisterStudent = viewModel::registerStudent,
                                onLogout = viewModel::logout,
                                onClearError = viewModel::clearMessages,
                                onOpenCourse = { id ->
                                    navController.navigate(Routes.courseDetail(id))
                                },
                                onCancelEnrollment = viewModel::cancelEnrollment,
                                onBrowseCoursesClick = {
                                    navController.navigate(Routes.EXPLORE) {
                                        popUpTo(Routes.EXPLORE) { inclusive = true }
                                    }
                                }
                            )
                        }

                        composable(Routes.ADMIN) {
                            AdminPortalScreen(
                                uiState = uiState,
                                onClaimAdmin = viewModel::claimAdminAccount,
                                onLoginAdmin = viewModel::loginAdmin,
                                onLogout = viewModel::logout,
                                onClearError = viewModel::clearMessages,
                                onAddCourse = viewModel::addCourse,
                                onUpdateCourse = viewModel::updateCourse,
                                onDeleteCourse = viewModel::deleteCourse,
                                onPromoteNextWaitlisted = viewModel::promoteNextWaitlisted,
                                onRemoveFromWaitlist = viewModel::removeFromWaitlist
                            )
                        }

                        composable(Routes.DS_LAB) {
                            DsLabScreen(
                                uiState = uiState,
                                onBinarySearchCodeChange = viewModel::updateBinarySearchQuery
                            )
                        }
                    }
                }
            }
        }
    }

    // Global Enrollment Confirmation Receipt Modal
    val receipt = uiState.enrollmentReceipt
    if (receipt != null) {
        EnrollmentReceiptDialog(
            receipt = receipt,
            onDismiss = viewModel::dismissReceipt,
            onViewMyCourses = {
                viewModel.dismissReceipt()
                navController.navigate(Routes.MY_COURSES) {
                    popUpTo(Routes.EXPLORE) { saveState = true }
                    launchSingleTop = true
                }
            }
        )
    }

    // Global Waitlist Offer Modal when course becomes full
    val waitlistCourse = uiState.waitlistOfferCourse
    if (waitlistCourse != null) {
        WaitlistOfferDialog(
            course = waitlistCourse,
            waitlistSize = uiState.dsSnapshot.getWaitlistForCourse(waitlistCourse.id).size,
            onConfirmJoinWaitlist = {
                viewModel.enrollInCourse(waitlistCourse.id, joinWaitlistIfFull = true)
            },
            onDismiss = viewModel::dismissWaitlistOffer
        )
    }

    // Inline Student Sign-In/Register Modal when Enroll clicked while signed out
    if (uiState.promptStudentAuthForCourseId != null) {
        StudentAuthPromptDialog(
            authError = uiState.authError,
            onLogin = viewModel::loginStudent,
            onRegister = viewModel::registerStudent,
            onClearError = viewModel::clearMessages,
            onDismiss = viewModel::dismissStudentAuthPrompt
        )
    }
}
