package com.prabh.attendance_and_progress_tracker.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.prabh.attendance_and_progress_tracker.ui.theme.SubjectColorPalette

class AttendanceConverters {
    @TypeConverter
    fun fromStatus(status: AttendanceStatus): String = status.name

    @TypeConverter
    fun toStatus(value: String): AttendanceStatus {
        val normalized = value.trim()
        return AttendanceStatus.entries.firstOrNull { it.name == normalized }
            ?: AttendanceStatus.PRESENT
    }
}

@Database(
    entities = [
        SubjectEntity::class,
        AttendanceLogEntity::class,
        TimetableEntity::class,
        MstExamEntity::class,
        HolidayEntity::class,
        AssignmentEntity::class
    ],
    version = 9,
    exportSchema = true
)
@TypeConverters(AttendanceConverters::class)
abstract class AttendanceDatabase : RoomDatabase() {
    abstract fun attendanceDao(): AttendanceDao
    abstract fun holidayDao(): HolidayDao
    abstract fun assignmentDao(): AssignmentDao

    companion object {
        @Volatile
        private var INSTANCE: AttendanceDatabase? = null

        fun getInstance(context: Context): AttendanceDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AttendanceDatabase::class.java,
                    "attendance_tracker.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9
                    )
                    .build().also { INSTANCE = it }
            }
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE timetable ADD COLUMN lectureNumber INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE timetable ADD COLUMN roomLocation TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Version bump from v2 to v3: No structural schema changes required.
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Version bump from v3 to v4: No structural schema changes required.
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Version bump from v4 to v5: No structural schema changes required.
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS holidays (
                        epochDay INTEGER NOT NULL PRIMARY KEY,
                        label TEXT NOT NULL,
                        isFromDeviceCalendar INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "ALTER TABLE subjects ADD COLUMN colorHex INTEGER NOT NULL DEFAULT ${0xFF4F8EF7}"
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    DELETE FROM attendance_logs
                    WHERE id NOT IN (
                        SELECT MAX(id)
                        FROM attendance_logs
                        GROUP BY subjectId, epochDay
                    )
                    """.trimIndent()
                )
                db.execSQL("DROP INDEX IF EXISTS index_attendance_logs_subjectId")
                db.execSQL("DROP INDEX IF EXISTS index_attendance_logs_epochDay")
                db.execSQL(
                    """
                    CREATE UNIQUE INDEX IF NOT EXISTS index_attendance_logs_subjectId_epochDay
                        ON attendance_logs(subjectId, epochDay)
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS assignments (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        subjectId INTEGER NOT NULL,
                        assignmentNumber INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        dueEpochDay INTEGER,
                        isSubmitted INTEGER NOT NULL,
                        marks REAL,
                        FOREIGN KEY(subjectId) REFERENCES subjects(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE UNIQUE INDEX IF NOT EXISTS index_assignments_subjectId_assignmentNumber
                        ON assignments(subjectId, assignmentNumber)
                    """.trimIndent()
                )

                // Assign distinct colors to existing subjects that are all stuck on the default blue
                val defaultBlue = 0xFF4F8EF7L
                val existingIds = mutableListOf<Long>()
                var allDefaultBlue = true
                db.query("SELECT id, colorHex FROM subjects ORDER BY id ASC").use { cursor ->
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(0)
                        val color = cursor.getLong(1)
                        existingIds.add(id)
                        if (color != defaultBlue) {
                            allDefaultBlue = false
                        }
                    }
                }
                if (allDefaultBlue && existingIds.size > 1) {
                    existingIds.forEachIndexed { index, id ->
                        val color = SubjectColorPalette[index % SubjectColorPalette.size]
                        db.execSQL(
                            "UPDATE subjects SET colorHex = ? WHERE id = ?",
                            arrayOf(color, id)
                        )
                    }
                }
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE subjects ADD COLUMN credits INTEGER NOT NULL DEFAULT 3")
                db.execSQL("ALTER TABLE subjects ADD COLUMN hasTutes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE subjects ADD COLUMN tutesAttended INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE subjects ADD COLUMN tutesConducted INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
