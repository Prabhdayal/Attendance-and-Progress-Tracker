package com.prabh.attendance_and_progress_tracker.data.repository

import androidx.room.withTransaction
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceDao
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceDatabase
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceLogEntity
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceStatus
import com.prabh.attendance_and_progress_tracker.data.local.HolidayDao
import com.prabh.attendance_and_progress_tracker.data.local.HolidayEntity
import com.prabh.attendance_and_progress_tracker.data.local.MstExamEntity
import com.prabh.attendance_and_progress_tracker.data.local.SubjectEntity
import com.prabh.attendance_and_progress_tracker.data.local.TimetableEntity
import kotlinx.coroutines.flow.Flow

data class RestoreCounts(
    val subjects: Int,
    val slots: Int,
    val mstExams: Int,
    val logs: Int,
    val holidays: Int
)

class AttendanceRepository(
    private val dao: AttendanceDao,
    private val database: AttendanceDatabase,
    private val holidayDao: HolidayDao
) {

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
        isLocked: Boolean = true,
        isMstBenefit: Boolean = false,
        note: String = ""
    ) {
        dao.insertAttendanceLog(
            AttendanceLogEntity(
                subjectId = subjectId,
                epochDay = epochDay,
                status = status,
                isLocked = isLocked,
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

    suspend fun updateTimetableSlot(slot: TimetableEntity) {
        dao.updateTimetableSlot(slot)
    }

    suspend fun deleteTimetableSlot(slot: TimetableEntity) {
        dao.deleteTimetableSlot(slot)
    }

    suspend fun deleteSubject(subject: SubjectEntity) {
        dao.deleteSubject(subject)
    }

    suspend fun deleteSubjectCascade(subject: SubjectEntity) {
        dao.deleteLogsForSubject(subjectId = subject.id)
        dao.deleteSlotsForSubject(subjectId = subject.id)
        dao.deleteMstExamsForSubject(subjectId = subject.id)
        dao.deleteSubject(subject)
    }

    suspend fun replaceAllFromBackup(
        subjects: List<Pair<Long, SubjectEntity>>,
        slots: List<Pair<Long, TimetableEntity>>,
        mstExams: List<Pair<Long, MstExamEntity>>,
        logs: List<Pair<Long, AttendanceLogEntity>>,
        holidays: List<HolidayEntity>?
    ): RestoreCounts = database.withTransaction {
        // FK-safe order: child tables first, then subjects
        dao.deleteAllLogs()
        dao.deleteAllMstExams()
        dao.deleteAllTimetableSlots()
        dao.deleteAllSubjects()

        val idMap = mutableMapOf<Long, Long>()
        var restoredSubjects = 0
        for ((oldId, subject) in subjects) {
            val newId = dao.insertSubject(subject.copy(id = 0L))
            restoredSubjects++
            if (oldId != -1L) {
                idMap.putIfAbsent(oldId, newId)
            }
        }

        val mappedSlots = slots.mapNotNull { (oldSubjectId, slot) ->
            val mappedId = idMap[oldSubjectId] ?: return@mapNotNull null
            slot.copy(id = 0L, subjectId = mappedId)
        }
        if (mappedSlots.isNotEmpty()) dao.insertTimetableSlots(mappedSlots)

        val mappedExams = mstExams.mapNotNull { (oldSubjectId, exam) ->
            val mappedId = idMap[oldSubjectId] ?: return@mapNotNull null
            exam.copy(id = 0L, subjectId = mappedId)
        }
        if (mappedExams.isNotEmpty()) dao.insertMstExams(mappedExams)

        val mappedLogs = logs
            .mapNotNull { (oldSubjectId, log) ->
                val mappedId = idMap[oldSubjectId] ?: return@mapNotNull null
                log.copy(id = 0L, subjectId = mappedId)
            }
            .distinctBy { it.subjectId to it.epochDay }
        if (mappedLogs.isNotEmpty()) dao.insertAttendanceLogs(mappedLogs)

        var restoredHolidays = 0
        if (holidays != null) {
            holidayDao.deleteAll()
            val distinctHolidays = holidays.distinctBy { it.epochDay }
            if (distinctHolidays.isNotEmpty()) {
                holidayDao.upsertAll(distinctHolidays)
                restoredHolidays = distinctHolidays.size
            }
        }

        RestoreCounts(
            subjects = restoredSubjects,
            slots = mappedSlots.size,
            mstExams = mappedExams.size,
            logs = mappedLogs.size,
            holidays = restoredHolidays
        )
    }
}