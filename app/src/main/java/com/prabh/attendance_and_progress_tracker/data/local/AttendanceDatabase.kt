package com.prabh.attendance_and_progress_tracker.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class AttendanceConverters {
    @TypeConverter
    fun fromStatus(status: AttendanceStatus): String= status.name

    @TypeConverter
    fun toStatus(value: String): AttendanceStatus = AttendanceStatus.valueOf(value)
}

@Database(
    entities = [
        SubjectEntity::class,
        AttendanceLogEntity::class,
        TimetableEntity::class,
        MstExamEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(AttendanceConverters::class)
abstract class AttendanceDatabase : RoomDatabase() {
    abstract  fun attendanceDao() : AttendanceDao
    companion  object {
        @Volatile
        private var INSTANCE: AttendanceDatabase? = null

        fun getInstance(context: Context): AttendanceDatabase{
            return INSTANCE ?: synchronized(this){
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AttendanceDatabase::class.java,
                    "attendance_tracker.db"
                ).build().also { INSTANCE = it}
            }
        }
    }
}