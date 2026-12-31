package com.prabh.attendance_and_progress_tracker.reminders

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.prabh.attendance_and_progress_tracker.data.local.AppPreferences
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceDatabase
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceLogEntity
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceStatus
import com.prabh.attendance_and_progress_tracker.ui.theme.AccentPrimary
import com.prabh.attendance_and_progress_tracker.ui.theme.AttendanceAndProgressTrackerTheme
import com.prabh.attendance_and_progress_tracker.ui.theme.BackgroundDark
import com.prabh.attendance_and_progress_tracker.ui.theme.DangerRed
import com.prabh.attendance_and_progress_tracker.ui.theme.OnSafeGreen
import com.prabh.attendance_and_progress_tracker.ui.theme.SafeGreen
import com.prabh.attendance_and_progress_tracker.ui.theme.SurfaceDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextPrimaryDark
import com.prabh.attendance_and_progress_tracker.ui.theme.TextSecondaryDark
import com.prabh.attendance_and_progress_tracker.ui.theme.WarningAmber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

class ReminderPopupActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        val mode = intent.getStringExtra(ReminderContract.EXTRA_MODE) ?: ReminderContract.MODE_PRE_CLASS
        val title = intent.getStringExtra(ReminderContract.EXTRA_TITLE) ?: "Class Reminder"
        val body = intent.getStringExtra(ReminderContract.EXTRA_BODY).orEmpty()
        val subjectId = intent.getLongExtra(ReminderContract.EXTRA_SUBJECT_ID, -1L)
        val epochDay = intent.getLongExtra(ReminderContract.EXTRA_EPOCH_DAY, LocalDate.now().toEpochDay())
        val notificationId = intent.getIntExtra(ReminderContract.EXTRA_NOTIFICATION_ID, 0)

        setContent {
            val scope = rememberCoroutineScope()
            AttendanceAndProgressTrackerTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = BackgroundDark) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = SurfaceDark)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Alarm,
                                    contentDescription = null,
                                    tint = if (mode == ReminderContract.MODE_POST_CLASS) WarningAmber else AccentPrimary
                                )
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimaryDark,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = body,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextSecondaryDark,
                                    textAlign = TextAlign.Center
                                )

                                when (mode) {
                                    ReminderContract.MODE_POST_CLASS -> {
                                        fun saveStatus(status: AttendanceStatus) {
                                            scope.launch(Dispatchers.IO) {
                                                val db = AttendanceDatabase.getInstance(applicationContext)
                                                if (subjectId > 0L && db.attendanceDao().getAttendanceLog(subjectId, epochDay) == null) {
                                                    db.attendanceDao().insertAttendanceLog(
                                                        AttendanceLogEntity(
                                                            subjectId = subjectId,
                                                            epochDay = epochDay,
                                                            status = status,
                                                            isLocked = true,
                                                            note = "Logged from post-class popup"
                                                        )
                                                    )
                                                }
                                                if (notificationId != 0) NotificationHelper.cancel(applicationContext, notificationId)
                                                finish()
                                            }
                                        }
                                        Button(
                                            onClick = { saveStatus(AttendanceStatus.PRESENT) },
                                            colors = ButtonDefaults.buttonColors(containerColor = SafeGreen, contentColor = OnSafeGreen),
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                        ) { Text("Present (Locked)", fontWeight = FontWeight.Bold) }
                                        OutlinedButton(
                                            onClick = { saveStatus(AttendanceStatus.ABSENT) },
                                            border = BorderStroke(1.dp, DangerRed),
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                        ) { Text("Absent (Locked)", color = DangerRed, fontWeight = FontWeight.SemiBold) }
                                        OutlinedButton(
                                            onClick = { saveStatus(AttendanceStatus.CANCELLED) },
                                            border = BorderStroke(1.dp, WarningAmber),
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                        ) { Text("Lecture Cancelled", color = WarningAmber, fontWeight = FontWeight.SemiBold) }
                                    }

                                    ReminderContract.MODE_CHECK_IN -> {
                                        Button(
                                            onClick = {
                                                AppPreferences(applicationContext).setLastCheckInDismissedEpochDay(epochDay)
                                                if (notificationId != 0) NotificationHelper.cancel(applicationContext, notificationId)
                                                finish()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = SafeGreen, contentColor = OnSafeGreen),
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                        ) { Text("Attending Today", fontWeight = FontWeight.Bold) }
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch(Dispatchers.IO) {
                                                    val db = AttendanceDatabase.getInstance(applicationContext)
                                                    val dow = LocalDate.ofEpochDay(epochDay).dayOfWeek.value
                                                    db.attendanceDao().getAllSlots()
                                                        .filter { it.dayOfWeek == dow }
                                                        .map { it.subjectId }
                                                        .distinct()
                                                        .forEach { id ->
                                                            if (db.attendanceDao().getAttendanceLog(id, epochDay) == null) {
                                                                db.attendanceDao().insertAttendanceLog(
                                                                    AttendanceLogEntity(
                                                                        subjectId = id,
                                                                        epochDay = epochDay,
                                                                        status = AttendanceStatus.ABSENT,
                                                                        isLocked = true,
                                                                        note = "Marked absent (morning check-in)"
                                                                    )
                                                                )
                                                            }
                                                        }
                                                    AppPreferences(applicationContext).setLastCheckInDismissedEpochDay(epochDay)
                                                    if (notificationId != 0) NotificationHelper.cancel(applicationContext, notificationId)
                                                    finish()
                                                }
                                            },
                                            border = BorderStroke(1.dp, DangerRed),
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                        ) { Text("Mark All Absent", color = DangerRed, fontWeight = FontWeight.SemiBold) }
                                        TextButton(
                                            onClick = { finish() },
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                        ) { Text("Later", color = TextSecondaryDark) }
                                    }

                                    else -> {
                                        Button(
                                            onClick = {
                                                if (notificationId != 0) NotificationHelper.cancel(applicationContext, notificationId)
                                                finish()
                                            },
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                        ) { Text("Got It", fontWeight = FontWeight.Bold) }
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
