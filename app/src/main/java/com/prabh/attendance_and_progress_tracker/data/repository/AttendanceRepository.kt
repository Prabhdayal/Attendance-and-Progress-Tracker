package com.prabh.attendance_and_progress_tracker.data.repository

import com.prabh.attendance_and_progress_tracker.data.local.AttendanceDao
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceLogEntity
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceStatus
import com.prabh.attendance_and_progress_tracker.data.local.MstExamEntity
import com.prabh.attendance_and_progress_tracker.data.local.SubjectEntity
import com.prabh.attendance_and_progress_tracker.data.local.TimetableEntity
import kotlinx.coroutines.flow.Flow

class AttendanceRepository(private val dao: AttendanceDao) {

    fun observeSubjects(): Flow<List<SubjectEntity>> = dao.observeAllSubjects()
    fun observeAllLogs(): Flow<List<AttendanceLogEntity>> = dao.observeAllLogs()
    fun observeLogsForSubject(subjectId: Long): Flow<List<AttendanceLogEntity>> =
        dao.observeLogsForSubject(subjectId)
    fun observeSlotsForDay(dayOfWeek: Int): Flow<List<TimetableEntity>> =
        dao.observeSlotsForDay(dayOfWeek)
    fun observeAllSlots(): Flow<List<TimetableEntity>> = dao.observeAllSlots()
    fun observeMstExams(): Flow<List<MstExamEntity>> = dao.observeAllMstExams()

    suspend fun addSubject(subject: SubjectEntity): Long = dao.insertSubject(subject)

    suspend fun updateMarks(
        subjectId: Long,
        mst1: Double?,
        mst2: Double?,
        quiz1: Double?,
        quiz2: Double?,
        assignment: Double?
    ) = dao.updateSubjectMarks(
        subjectId = subjectId,
        mst1 = mst1,
        mst2 = mst2,
        quiz1 = quiz1,
        quiz2 = quiz2,
        assignment = assignment
    )

    suspend fun recordAttendance(
        subjectId: Long,
        epochDay: Long,
        status: AttendanceStatus,
        isMstBenefit: Boolean = false,
        note: String = ""
    ) {
        dao.insertAttendanceLog(
            AttendanceLogEntity(
                subjectId = subjectId,
                epochDay = epochDay,
                status = status,
                isLocked = true,
                isMstBenefit = isMstBenefit,
                note = note
            )
        )
    }

    suspend fun markWholeDayAbsent(subjectIds: List<Long>, epochDay: Long) {
        val logs = subjectIds.distinct().map { id ->
            AttendanceLogEntity(
                subjectId = id,
                epochDay = epochDay,
                status = AttendanceStatus.ABSENT,
                isLocked = true,
                note = "Auto-marked absent (morning check-in timeout)"
            )
        }
        dao.insertAttendanceLogs(logs)
    }

    suspend fun addTimetableSlot(slot: TimetableEntity): Long = dao.insertTimetableSlot(slot)
    suspend fun addMstExam(exam: MstExamEntity): Long = dao.insertMstExam(exam)
    suspend fun hasExamOnDate(epochDay: Long): Boolean = dao.getExamsOnDate(epochDay).isNotEmpty()

    suspend fun updateTimetableSlot(slot: TimetableEntity){
        dao.updateTimetableSlot(slot)
    }

    suspend fun deleteTimetableSlot(slot: TimetableEntity){
        dao.deleteTimetableSlot(slot)
    }

    suspend fun deleteSubject(subject: SubjectEntity){
        dao.deleteSubject(subject)
    }

    suspend fun deleteSubjectCascade(subject: SubjectEntity) {
        dao.deleteLogsForSubject(subjectId = subject.id)
        dao.deleteSlotsForSubject(subjectId = subject.id)
        dao.deleteMstExamsForSubject(subjectId = subject.id)
        dao.deleteSubject(subject)
    }
}