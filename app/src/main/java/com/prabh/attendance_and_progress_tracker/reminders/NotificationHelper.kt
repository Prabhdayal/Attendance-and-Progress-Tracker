package com.prabh.attendance_and_progress_tracker.reminders

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.prabh.attendance_and_progress_tracker.MainActivity
import com.prabh.attendance_and_progress_tracker.R

object NotificationHelper {
    const val CHANNEL_CHECK_IN = "morning_checkin"
    const val CHANNEL_PRE_CLASS = "pre_class"
    const val CHANNEL_POST_CLASS_SILENT = "post_class_silent"
    const val CHANNEL_MST_EVE = "mst_eve"
    const val CHANNEL_LAB_EVE = "lab_eve"
    const val CHANNEL_ASSIGNMENT_DUE = "assignment_due"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channels = listOf(
            NotificationChannel(
                CHANNEL_CHECK_IN,
                "Morning Check-In",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Daily morning attendance check-in prompt" },
            NotificationChannel(
                CHANNEL_PRE_CLASS,
                "Upcoming Class Alert",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "5-minute pre-class reminder with room location" },
            NotificationChannel(
                CHANNEL_POST_CLASS_SILENT,
                "Post-Class Attendance (Silent)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Silent 30-minute attendance marking prompt"
                setSound(null, null)
                enableVibration(false)
            },
            NotificationChannel(
                CHANNEL_MST_EVE,
                "MST Exam Eve Reminder",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Reminder one day before scheduled MST exams" },
            NotificationChannel(
                CHANNEL_LAB_EVE,
                "Lab Practical File Reminder",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Reminder one day before lab sessions to bring practical file" },
            NotificationChannel(
                CHANNEL_ASSIGNMENT_DUE,
                "Assignment Deadline Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Reminders before unsubmitted assignment deadlines" }
        )
        channels.forEach(nm::createNotificationChannel)
    }

    fun showSimpleNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        silent: Boolean = false
    ) {
        ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .setPriority(
                if (channelId == CHANNEL_LAB_EVE) NotificationCompat.PRIORITY_DEFAULT
                else NotificationCompat.PRIORITY_HIGH
            )

        if (silent) {
            builder.setSilent(true)
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(notificationId, builder.build())
    }

    fun showMorningCheckInNotification(
        context: Context,
        notificationId: Int,
        epochDay: Long,
        timeoutMinutes: Int,
        summaryText: String
    ) {
        ensureChannels(context)
        val popupIntent = Intent(context, ReminderPopupActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ReminderContract.EXTRA_MODE, ReminderContract.MODE_CHECK_IN)
            putExtra(ReminderContract.EXTRA_EPOCH_DAY, epochDay)
            putExtra(ReminderContract.EXTRA_TITLE, "Morning Check-In")
            putExtra(ReminderContract.EXTRA_BODY, summaryText)
            putExtra(ReminderContract.EXTRA_TIMEOUT_MINUTES, timeoutMinutes)
            putExtra(ReminderContract.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val fullScreenPi = PendingIntent.getActivity(
            context,
            notificationId,
            popupIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val attendingPi = PendingIntent.getBroadcast(
            context,
            notificationId + 1,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderContract.ACTION_CHECK_IN_ATTENDING
                putExtra(ReminderContract.EXTRA_EPOCH_DAY, epochDay)
                putExtra(ReminderContract.EXTRA_NOTIFICATION_ID, notificationId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val absentPi = PendingIntent.getBroadcast(
            context,
            notificationId + 2,
            Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderContract.ACTION_CHECK_IN_ABSENT_ALL
                putExtra(ReminderContract.EXTRA_EPOCH_DAY, epochDay)
                putExtra(ReminderContract.EXTRA_NOTIFICATION_ID, notificationId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_CHECK_IN)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Are you attending classes today?")
            .setContentText("$summaryText • Auto-absent after $timeoutMinutes min if unanswered")
            .setStyle(NotificationCompat.BigTextStyle().bigText("$summaryText\nAuto-absent after $timeoutMinutes min if unanswered."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(fullScreenPi)
            .setFullScreenIntent(fullScreenPi, true)
            .addAction(0, "Attending", attendingPi)
            .addAction(0, "Mark All Absent", absentPi)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(notificationId, notification)
    }

    fun showPreClassNotification(
        context: Context,
        notificationId: Int,
        subjectName: String,
        roomLabel: String,
        timeLabel: String
    ) {
        ensureChannels(context)
        val body = "Room: ${roomLabel.ifBlank { "TBA" }} • Starts at $timeLabel"
        val popupIntent = Intent(context, ReminderPopupActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ReminderContract.EXTRA_MODE, ReminderContract.MODE_PRE_CLASS)
            putExtra(ReminderContract.EXTRA_TITLE, "Starting in 5 min: $subjectName")
            putExtra(ReminderContract.EXTRA_BODY, body)
            putExtra(ReminderContract.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val fullScreenPi = PendingIntent.getActivity(
            context,
            notificationId,
            popupIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_PRE_CLASS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Next class in 5 min: $subjectName")
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(fullScreenPi)
            .setFullScreenIntent(fullScreenPi, true)
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(notificationId, notification)
    }

    fun showPostClassSilentNotification(
        context: Context,
        notificationId: Int,
        subjectId: Long,
        subjectName: String,
        epochDay: Long,
        timeLabel: String
    ) {
        ensureChannels(context)
        val body = "Did you attend $subjectName ($timeLabel)?"
        val popupIntent = Intent(context, ReminderPopupActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ReminderContract.EXTRA_MODE, ReminderContract.MODE_POST_CLASS)
            putExtra(ReminderContract.EXTRA_SUBJECT_ID, subjectId)
            putExtra(ReminderContract.EXTRA_EPOCH_DAY, epochDay)
            putExtra(ReminderContract.EXTRA_TITLE, "Mark Attendance: $subjectName")
            putExtra(ReminderContract.EXTRA_BODY, body)
            putExtra(ReminderContract.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val fullScreenPi = PendingIntent.getActivity(
            context,
            notificationId,
            popupIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        fun actionPi(action: String, codeOffset: Int) = PendingIntent.getBroadcast(
            context,
            notificationId + codeOffset,
            Intent(context, ReminderReceiver::class.java).apply {
                this.action = action
                putExtra(ReminderContract.EXTRA_SUBJECT_ID, subjectId)
                putExtra(ReminderContract.EXTRA_EPOCH_DAY, epochDay)
                putExtra(ReminderContract.EXTRA_NOTIFICATION_ID, notificationId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_POST_CLASS_SILENT)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Mark Attendance: $subjectName")
            .setContentText(body)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(fullScreenPi)
            .setFullScreenIntent(fullScreenPi, true)
            .addAction(0, "Present", actionPi(ReminderContract.ACTION_MARK_PRESENT, 1))
            .addAction(0, "Absent", actionPi(ReminderContract.ACTION_MARK_ABSENT, 2))
            .addAction(0, "No class", actionPi(ReminderContract.ACTION_MARK_CANCELLED, 3))
            .build()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(notificationId, notification)
    }

    fun cancel(context: Context, notificationId: Int) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(notificationId)
    }
}
