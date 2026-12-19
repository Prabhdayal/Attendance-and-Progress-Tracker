package com.prabh.attendance_and_progress_tracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.prabh.attendance_and_progress_tracker.data.local.AppPreferences
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceDatabase
import com.prabh.attendance_and_progress_tracker.data.repository.AttendanceRepository
import com.prabh.attendance_and_progress_tracker.ui.screens.DashboardScreen
import com.prabh.attendance_and_progress_tracker.ui.screens.ScheduleAndMstScreen
import com.prabh.attendance_and_progress_tracker.ui.screens.SubjectDetailScreen
import com.prabh.attendance_and_progress_tracker.ui.screens.WeeklyTimetableScreen
import com.prabh.attendance_and_progress_tracker.ui.theme.AttendanceAndProgressTrackerTheme
import com.prabh.attendance_and_progress_tracker.ui.theme.BackgroundDark
import com.prabh.attendance_and_progress_tracker.viewmodel.AttendanceViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = AttendanceDatabase.getInstance(applicationContext)
        val repository = AttendanceRepository(database.attendanceDao())
        val appPreferences = AppPreferences(applicationContext)

        setContent {
            val viewModel: AttendanceViewModel = viewModel(
                factory = AttendanceViewModel.Factory(repository, appPreferences)
            )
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
                        composable("dashboard") {
                            DashboardScreen(
                                viewModel = viewModel,
                                onSubjectClick = { id -> navController.navigate("subject/$id") },
                                onOpenScheduleAndMst = { navController.navigate("schedule_mst") }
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
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    AttendanceAndProgressTrackerTheme {
        Greeting("Android")
    }
}
