package com.prabh.attendance_and_progress_tracker

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.prabh.attendance_and_progress_tracker.data.local.AppPreferences
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceDatabase
import com.prabh.attendance_and_progress_tracker.data.repository.AttendanceRepository
import com.prabh.attendance_and_progress_tracker.reminders.NotificationHelper
import com.prabh.attendance_and_progress_tracker.reminders.ReminderScheduler
import com.prabh.attendance_and_progress_tracker.ui.screens.CalendarScreen
import com.prabh.attendance_and_progress_tracker.ui.screens.DashboardScreen
import com.prabh.attendance_and_progress_tracker.ui.screens.ScheduleAndMstScreen
import com.prabh.attendance_and_progress_tracker.ui.screens.SubjectDetailScreen
import com.prabh.attendance_and_progress_tracker.ui.screens.WeeklyTimetableScreen
import com.prabh.attendance_and_progress_tracker.ui.theme.AttendanceAndProgressTrackerTheme
import com.prabh.attendance_and_progress_tracker.ui.theme.BackgroundDark
import com.prabh.attendance_and_progress_tracker.util.loadDeviceCalendarHolidayEpochDays
import com.prabh.attendance_and_progress_tracker.viewmodel.AttendanceViewModel
import kotlinx.coroutines.launch
import java.time.YearMonth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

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
            val viewModel: AttendanceViewModel = viewModel(
                factory = AttendanceViewModel.Factory(
                    repository = repository,
                    holidayDao = holidayDao,
                    preferences = appPreferences,
                    onScheduleChanged = { ReminderScheduler.scheduleAllAsync(applicationContext) }
                )
            )

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) {
                    ReminderScheduler.scheduleAllAsync(applicationContext)
                }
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
                if (granted) {
                    syncCalendarHolidays(calendarMonth)
                }
            }

            AttendanceAndProgressTrackerTheme {
                val navController = rememberNavController()
                val snackbarHostState = remember { SnackbarHostState() }
                var snackbarMessage by remember { mutableStateOf<String?>(null) }

                LaunchedEffect(snackbarMessage) {
                    val message = snackbarMessage ?: return@LaunchedEffect
                    snackbarHostState.showSnackbar(message)
                    snackbarMessage = null
                }

                Scaffold(
                    containerColor = BackgroundDark,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = "dashboard",
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable("weekly_grid") {
                            WeeklyTimetableScreen(
                                viewModel = viewModel,
                                onSubjectClick = { id -> navController.navigate("subject/$id") },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable("calendar") {
                            val hasPermission = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.READ_CALENDAR
                            ) == PackageManager.PERMISSION_GRANTED

                            LaunchedEffect(calendarMonth, hasPermission) {
                                if (hasPermission) {
                                    syncCalendarHolidays(calendarMonth)
                                }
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
                                    if (grantedNow) {
                                        syncCalendarHolidays(month)
                                    } else {
                                        calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                                    }
                                }
                            )
                        }
                        composable("dashboard") {
                            DashboardScreen(
                                viewModel = viewModel,
                                onSubjectClick = { id -> navController.navigate("subject/$id") },
                                onOpenScheduleAndMst = { navController.navigate("schedule_mst") },
                                onOpenCalendar = { navController.navigate("calendar") },
                                onShowMessage = { snackbarMessage = it }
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
                        composable("schedule_mst") {
                            ScheduleAndMstScreen(
                                viewModel = viewModel,
                                onOpenWeeklyGrid = { navController.navigate("weekly_grid") },
                                onBack = { navController.popBackStack() },
                                onShowMessage = { snackbarMessage = it }
                            )
                        }
                    }
                }
            }
        }
    }
}
