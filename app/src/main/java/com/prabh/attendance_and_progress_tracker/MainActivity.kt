package com.prabh.attendance_and_progress_tracker

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.prabh.attendance_and_progress_tracker.data.local.AppPreferences
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceDatabase
import com.prabh.attendance_and_progress_tracker.data.repository.AttendanceRepository
import com.prabh.attendance_and_progress_tracker.reminders.NotificationHelper
import com.prabh.attendance_and_progress_tracker.reminders.ReminderScheduler
import com.prabh.attendance_and_progress_tracker.ui.screens.CalendarScreen
import com.prabh.attendance_and_progress_tracker.ui.screens.DashboardScreen
import com.prabh.attendance_and_progress_tracker.ui.screens.ExamsScreen
import com.prabh.attendance_and_progress_tracker.ui.screens.SettingsScreen
import com.prabh.attendance_and_progress_tracker.ui.screens.SubjectDetailScreen
import com.prabh.attendance_and_progress_tracker.ui.screens.WeeklyTimetableScreen
import com.prabh.attendance_and_progress_tracker.ui.theme.AttendanceAndProgressTrackerTheme
import com.prabh.attendance_and_progress_tracker.util.loadDeviceCalendarHolidayEpochDays
import com.prabh.attendance_and_progress_tracker.viewmodel.AttendanceViewModel
import kotlinx.coroutines.launch
import java.time.YearMonth

private data class BottomNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val bottomTabs = listOf(
    BottomNavTab("dashboard", "Home", Icons.Default.Home),
    BottomNavTab("weekly_grid", "Timetable", Icons.Default.CalendarViewWeek),
    BottomNavTab("exams", "Exams", Icons.Default.EventNote),
    BottomNavTab("settings", "Settings", Icons.Default.Settings)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        NotificationHelper.ensureChannels(applicationContext)
        ReminderScheduler.scheduleAllAsync(applicationContext)

        val database = AttendanceDatabase.getInstance(applicationContext)
        val holidayDao = database.holidayDao()
        val assignmentDao = database.assignmentDao()
        val repository = AttendanceRepository(
            dao = database.attendanceDao(),
            database = database,
            holidayDao = holidayDao,
            assignmentDao = assignmentDao
        )
        val appPreferences = AppPreferences(applicationContext)

        setContent {
            val context = LocalContext.current
            val lifecycleOwner = LocalLifecycleOwner.current
            val viewModel: AttendanceViewModel = viewModel(
                factory = AttendanceViewModel.Factory(
                    repository = repository,
                    holidayDao = holidayDao,
                    preferences = appPreferences,
                    onScheduleChanged = { ReminderScheduler.scheduleAllAsync(applicationContext) }
                )
            )

            val themeMode by viewModel.themeMode.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (themeMode) {
                AppPreferences.THEME_LIGHT -> false
                AppPreferences.THEME_SYSTEM -> systemDark
                else -> true
            }

            DisposableEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
                onDispose {}
            }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        viewModel.refreshCurrentDate()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) ReminderScheduler.scheduleAllAsync(applicationContext)
            }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val hasNotifPerm = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!hasNotifPerm) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            val coroutineScope = rememberCoroutineScope()
            var deviceHolidayEpochDays by remember { mutableStateOf<Set<Long>>(emptySet()) }
            var calendarMonth by remember { mutableStateOf(YearMonth.now()) }

            fun syncCalendarHolidays(targetMonth: YearMonth) {
                coroutineScope.launch {
                    deviceHolidayEpochDays = loadDeviceCalendarHolidayEpochDays(
                        context = context,
                        month = targetMonth
                    )
                }
            }

            val calendarPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) syncCalendarHolidays(calendarMonth)
            }

            AttendanceAndProgressTrackerTheme(darkTheme = isDark) {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route
                val showBottomBar = currentRoute in bottomTabs.map { it.route }
                val snackbarHostState = remember { SnackbarHostState() }

                fun showSnackbar(message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
                    coroutineScope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val result = snackbarHostState.showSnackbar(
                            message = message,
                            actionLabel = actionLabel,
                            duration = if (actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            onAction?.invoke()
                        }
                    }
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets(0),
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (showBottomBar) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                bottomTabs.forEach { tab ->
                                    NavigationBarItem(
                                        selected = currentRoute == tab.route,
                                        onClick = {
                                            if (currentRoute != tab.route) {
                                                navController.navigate(tab.route) {
                                                    popUpTo("dashboard") { saveState = true }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            }
                                        },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label) }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = "dashboard",
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable("dashboard") {
                            DashboardScreen(
                                viewModel = viewModel,
                                onSubjectClick = { id -> navController.navigate("subject/$id") },
                                onOpenCalendar = { navController.navigate("calendar") },
                                onShowMessage = { showSnackbar(it) },
                                onShowUndoMessage = { msg, onUndo ->
                                    showSnackbar(msg, actionLabel = "Undo", onAction = onUndo)
                                }
                            )
                        }
                        composable("weekly_grid") {
                            WeeklyTimetableScreen(
                                viewModel = viewModel,
                                onSubjectClick = { id -> navController.navigate("subject/$id") },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable("exams") {
                            ExamsScreen(
                                viewModel = viewModel,
                                onShowMessage = { showSnackbar(it) }
                            )
                        }
                        composable("settings") {
                            SettingsScreen(
                                viewModel = viewModel,
                                onShowMessage = { showSnackbar(it) }
                            )
                        }
                        composable("calendar") {
                            val hasPermission = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.READ_CALENDAR
                            ) == PackageManager.PERMISSION_GRANTED

                            LaunchedEffect(calendarMonth, hasPermission) {
                                if (hasPermission) syncCalendarHolidays(calendarMonth)
                            }
                            CalendarScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                deviceHolidayEpochDays = deviceHolidayEpochDays,
                                currentMonth = calendarMonth,
                                onMonthChange = { calendarMonth = it },
                                onRequestCalendarSync = { month ->
                                    calendarMonth = month
                                    val grantedNow = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.READ_CALENDAR
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (grantedNow) syncCalendarHolidays(month)
                                    else calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                                }
                            )
                        }
                        composable("subject/{id}") { backStackEntry ->
                            val id = backStackEntry.arguments?.getString("id")?.toLongOrNull() ?: return@composable
                            SubjectDetailScreen(
                                subjectId = id,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
