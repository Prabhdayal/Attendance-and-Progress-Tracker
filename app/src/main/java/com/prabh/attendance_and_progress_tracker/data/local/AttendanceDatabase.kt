package com.prabh.attendance_and_progress_tracker.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
    version = 2,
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
                )
                    .addMigrations(MIGRATION_1_2)
                    .build().also { INSTANCE = it}
            }
        }
        val MIGRATION_1_2 = object : Migration(1,2){
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE timetable ADD COLUMN lectureNumber INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE timetable ADD COLUMN roomLocation TEXT NOT NULL DEFAULT"
                )
            }
        }
    }
}