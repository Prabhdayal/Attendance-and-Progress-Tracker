package com.prabh.attendance_and_progress_tracker.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM subjects ORDER BY name ASC")
    fun observeAllSubjects(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects ORDER BY id ASC")
    suspend fun getAllSubjects(): List<SubjectEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSubject(subject: SubjectEntity): Long

    @Query(
        """
            UPDATE subjects
            SET name = :name,
                code = :code,
                roomLocation = :roomLocation,
                colorHex = :colorHex,
                targetPercentage = :targetPercentage,
                isLab = :isLab,
                credits = :credits,
                hasTutes = :hasTutes
            WHERE id = :subjectId
        """
    )
    suspend fun updateSubjectDetails(
        subjectId: Long,
        name: String,
        code: String,
        roomLocation: String,
        colorHex: Long,
        targetPercentage: Double,
        isLab: Boolean,
        credits: Int,
        hasTutes: Boolean
    )

    @Query(
        """
            UPDATE subjects
            SET tutesAttended = :tutesAttended,
                tutesConducted = :tutesConducted
            WHERE id = :subjectId
        """
    )
    suspend fun updateSubjectTutes(
        subjectId: Long,
        tutesAttended: Int,
        tutesConducted: Int
    )

    @Query(
        """
            UPDATE subjects
            SET mst1Marks = :mst1,
                mst2Marks = :mst2,
                quiz1Marks = :quiz1,
                quiz2Marks = :quiz2,
                assignmentMarks = :assignment
            WHERE id = :subjectId
        """
    )
    suspend fun updateSubjectMarks(
        subjectId: Long,
        mst1: Double?,
        mst2: Double?,
        quiz1: Double?,
        quiz2: Double?,
        assignment: Double?
    )

    // --- Attendance Logs (Immutable once inserted) ---
    @Query("SELECT * FROM attendance_logs WHERE subjectId = :subjectId ORDER BY epochDay DESC, id DESC")
    fun observeLogsForSubject(subjectId: Long): Flow<List<AttendanceLogEntity>>

    @Query("SELECT * FROM attendance_logs ORDER BY epochDay DESC, id DESC")
    fun observeAllLogs(): Flow<List<AttendanceLogEntity>>

    @Query("SELECT * FROM attendance_logs ORDER BY epochDay DESC, id DESC")
    suspend fun getAllLogs(): List<AttendanceLogEntity>

    @Query("SELECT * FROM attendance_logs WHERE subjectId = :subjectId AND epochDay = :epochDay LIMIT 1")
    suspend fun getAttendanceLog(subjectId: Long, epochDay: Long): AttendanceLogEntity?

    @Query("DELETE FROM attendance_logs WHERE subjectId = :subjectId AND epochDay = :epochDay")
    suspend fun deleteAttendanceLog(subjectId: Long, epochDay: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAttendanceLog(log: AttendanceLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAttendanceLogs(logs: List<AttendanceLogEntity>)

    // --- Timetable ---
    @Query("SELECT * FROM timetable WHERE dayOfWeek = :dayOfWeek ORDER BY startMinutesOfDay ASC")
    fun observeSlotsForDay(dayOfWeek: Int): Flow<List<TimetableEntity>>

    @Query("SELECT * FROM timetable ORDER BY dayOfWeek ASC, startMinutesOfDay ASC")
    fun observeAllSlots(): Flow<List<TimetableEntity>>

    @Query("SELECT * FROM timetable ORDER BY dayOfWeek ASC, startMinutesOfDay ASC")
    suspend fun getAllSlots(): List<TimetableEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimetableSlot(slot: TimetableEntity): Long

    // --- MST Exams ---
    @Query("SELECT * FROM mst_exams ORDER BY examEpochDay ASC")
    fun observeAllMstExams(): Flow<List<MstExamEntity>>

    @Query("SELECT * FROM mst_exams ORDER BY examEpochDay ASC")
    suspend fun getAllMstExams(): List<MstExamEntity>

    @Query("SELECT * FROM mst_exams WHERE examEpochDay = :epochDay")
    suspend fun getExamsOnDate(epochDay: Long): List<MstExamEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMstExam(exam: MstExamEntity): Long

    @Update
    suspend fun updateMstExam(exam: MstExamEntity)

    @Delete
    suspend fun deleteMstExam(exam: MstExamEntity)

    @Update
    suspend fun updateTimetableSlot(slot: TimetableEntity)

    @Delete
    suspend fun deleteTimetableSlot(slot: TimetableEntity)

    @Delete
    suspend fun deleteSubject(subject: SubjectEntity)

    @Query("DELETE FROM attendance_logs WHERE subjectId = :subjectId")
    suspend fun deleteLogsForSubject(subjectId: Long)

    @Query("DELETE FROM timetable WHERE subjectId = :subjectId")
    suspend fun deleteSlotsForSubject(subjectId: Long)

    @Query("DELETE FROM mst_exams WHERE subjectId = :subjectId")
    suspend fun deleteMstExamsForSubject(subjectId: Long)


    // --- Bulk Backup Replace Helpers ---
    @Query("DELETE FROM attendance_logs")
    suspend fun deleteAllLogs()

    @Query("DELETE FROM mst_exams")
    suspend fun deleteAllMstExams()

    @Query("DELETE FROM timetable")
    suspend fun deleteAllTimetableSlots()

    @Query("DELETE FROM subjects")
    suspend fun deleteAllSubjects()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTimetableSlots(slots: List<TimetableEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMstExams(exams: List<MstExamEntity>)
}