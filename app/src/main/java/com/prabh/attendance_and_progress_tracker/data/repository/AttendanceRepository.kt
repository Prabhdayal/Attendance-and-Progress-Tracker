package com.prabh.attendance_and_progress_tracker.data.repository

import androidx.room.withTransaction
import com.prabh.attendance_and_progress_tracker.data.local.AssignmentDao
import com.prabh.attendance_and_progress_tracker.data.local.AssignmentEntity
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
    val holidays: Int,
    val assignments: Int = 0
)

class AttendanceRepository(
    private val dao: AttendanceDao,
    private val database: AttendanceDatabase,
    private val holidayDao: HolidayDao,
    private val assignmentDao: AssignmentDao
) {

    fun observeSubjects(): Flow<List<SubjectEntity>> = dao.observeAllSubjects()
    fun observeAllLogs(): Flow<List<AttendanceLogEntity>> = dao.observeAllLogs()
    fun observeAllSlots(): Flow<List<TimetableEntity>> = dao.observeAllSlots()
    fun observeMstExams(): Flow<List<MstExamEntity>> = dao.observeAllMstExams()
    fun observeAllAssignments(): Flow<List<AssignmentEntity>> = assignmentDao.observeAll()

    suspend fun addSubject(subject: SubjectEntity): Long = dao.insertSubject(subject)

    suspend fun updateSubjectDetails(
        subjectId: Long,
        name: String,
        code: String,
        roomLocation: String,
        colorHex: Long,
        targetPercentage: Double,
        isLab: Boolean,
        credits: Int = 3,
        hasTutes: Boolean = false
    ) = dao.updateSubjectDetails(
        subjectId = subjectId,
        name = name,
        code = code,
        roomLocation = roomLocation,
        colorHex = colorHex,
        targetPercentage = targetPercentage,
        isLab = isLab,
        credits = credits.coerceIn(1, 10),
        hasTutes = hasTutes
    )

    suspend fun updateSubjectTutes(
        subjectId: Long,
        tutesAttended: Int,
        tutesConducted: Int
    ) = dao.updateSubjectTutes(
        subjectId = subjectId,
        tutesAttended = tutesAttended.coerceAtLeast(0),
        tutesConducted = tutesConducted.coerceAtLeast(0)
    )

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

    suspend fun upsertAssignment(assignment: AssignmentEntity): Long =
        assignmentDao.upsert(assignment)

    suspend fun recordAttendance(
        subjectId: Long,
        epochDay: Long,
        status: AttendanceStatus,
        isLocked: Boolean = true,
        isMstBenefit: Boolean = false,
        note: String = ""
    ): Boolean {
        if (dao.getAttendanceLog(subjectId, epochDay) != null) return false
        val insertedId = dao.insertAttendanceLog(
            AttendanceLogEntity(
                subjectId = subjectId,
                epochDay = epochDay,
                status = status,
                isLocked = isLocked,
                isMstBenefit = isMstBenefit,
                note = note
            )
        )
        return insertedId != -1L
    }

    suspend fun deleteAttendanceLog(subjectId: Long, epochDay: Long) {
        dao.deleteAttendanceLog(subjectId, epochDay)
    }

    suspend fun addTimetableSlot(slot: TimetableEntity): Long = dao.insertTimetableSlot(slot)
    suspend fun addMstExam(exam: MstExamEntity): Long = dao.insertMstExam(exam)
    suspend fun updateMstExam(exam: MstExamEntity) {
        dao.updateMstExam(exam)
    }
    suspend fun deleteMstExam(exam: MstExamEntity) {
        dao.deleteMstExam(exam)
    }

    suspend fun hasExamOnDate(epochDay: Long): Boolean =
        dao.getExamsOnDate(epochDay).isNotEmpty()

    suspend fun hasSubjectExamOnDate(subjectId: Long, epochDay: Long): Boolean =
        dao.getExamsOnDate(epochDay).any { it.subjectId == subjectId }

    suspend fun updateTimetableSlot(slot: TimetableEntity) {
        dao.updateTimetableSlot(slot)
    }

    suspend fun deleteTimetableSlot(slot: TimetableEntity) {
        dao.deleteTimetableSlot(slot)
    }

    suspend fun deleteSubjectCascade(subject: SubjectEntity) = database.withTransaction {
        assignmentDao.deleteForSubject(subjectId = subject.id)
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
        holidays: List<HolidayEntity>?,
        assignments: List<Pair<Long, AssignmentEntity>>? = null
    ): RestoreCounts = database.withTransaction {
        // FK-safe order: child tables first, then subjects
        assignmentDao.deleteAll()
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

        var restoredAssignments = 0
        if (assignments != null) {
            val mappedAssignments = assignments
                .mapNotNull { (oldSubjectId, a) ->
                    val mappedId = idMap[oldSubjectId] ?: return@mapNotNull null
                    a.copy(id = 0L, subjectId = mappedId)
                }
                .distinctBy { it.subjectId to it.assignmentNumber }
            if (mappedAssignments.isNotEmpty()) {
                assignmentDao.upsertAll(mappedAssignments)
                restoredAssignments = mappedAssignments.size
            }
        }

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
            holidays = restoredHolidays,
            assignments = restoredAssignments
        )
    }
}
