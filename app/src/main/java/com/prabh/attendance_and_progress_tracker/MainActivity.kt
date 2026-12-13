package com.prabh.attendance_and_progress_tracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceDatabase
import com.prabh.attendance_and_progress_tracker.data.repository.AttendanceRepository
import com.prabh.attendance_and_progress_tracker.ui.screens.DashboardScreen
import com.prabh.attendance_and_progress_tracker.ui.theme.AttendanceAndProgressTrackerTheme
import com.prabh.attendance_and_progress_tracker.viewmodel.AttendanceViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = AttendanceDatabase.getInstance(applicationContext)
        val repository = AttendanceRepository(database.attendanceDao())
        setContent {
            val viewModel: AttendanceViewModel = viewModel(
                factory = AttendanceViewModel.Factory(repository)
            )
            AttendanceAndProgressTrackerTheme {
                DashboardScreen(viewModel = viewModel)
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Greeting(
                        name = "Android",
                        modifier = Modifier.padding(innerPadding)
                    )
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