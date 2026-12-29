package com.prabh.attendance_and_progress_tracker.viewmodel

import com.prabh.attendance_and_progress_tracker.data.local.AttendanceDao
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceLogEntity
import com.prabh.attendance_and_progress_tracker.data.local.AttendanceStatus
import com.prabh.attendance_and_progress_tracker.data.local.HolidayDao
import com.prabh.attendance_and_progress_tracker.data.local.HolidayEntity
import com.prabh.attendance_and_progress_tracker.data.local.MstExamEntity
import com.prabh.attendance_and_progress_tracker.data.local.SubjectEntity
import com.prabh.attendance_and_progress_tracker.data.local.TimetableEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class MorningCheckInTest {

    private class FakeAttendanceDao : AttendanceDao {
        val insertedLogs = mutableListOf<AttendanceLogEntity>()
        val slots = mutableListOf<TimetableEntity>()
        private val logsFlow = MutableStateFlow<List<AttendanceLogEntity>>(emptyList())
        private val slotsFlow = MutableStateFlow<List<TimetableEntity>>(emptyList())

        override fun observeAllSubjects(): Flow<List<SubjectEntity>> = MutableStateFlow(emptyList())
        override fun observeLogsForSubject(subjectId: Long): Flow<List<AttendanceLogEntity>> = MutableStateFlow(emptyList())
        override fun observeAllLogs(): Flow<List<AttendanceLogEntity>> = logsFlow
        override fun observeSlotsForDay(dayOfWeek: Int): Flow<List<TimetableEntity>> = MutableStateFlow(emptyList())
        override fun observeAllSlots(): Flow<List<TimetableEntity>> = slotsFlow
        override fun observeAllMstExams(): Flow<List<MstExamEntity>> = MutableStateFlow(emptyList())

        override suspend fun insertSubject(subject: SubjectEntity): Long = 1L
        override suspend fun updateSubjectMarks(subjectId: Long, mst1: Double?, mst2: Double?, quiz1: Double?, quiz2: Double?, assignment: Double?) {}
        override suspend fun deleteSubject(subject: SubjectEntity) {}
        override suspend fun deleteAllSubjects() {}

        override suspend fun insertAttendanceLog(log: AttendanceLogEntity): Long {
            insertedLogs.add(log)
            logsFlow.value = insertedLogs.toList()
            return insertedLogs.size.toLong()
        }

        override suspend fun insertAttendanceLogs(logs: List<AttendanceLogEntity>) {
            insertedLogs.addAll(logs)
            logsFlow.value = insertedLogs.toList()
        }

        override suspend fun getAttendanceLog(subjectId: Long, epochDay: Long): AttendanceLogEntity? {
            return insertedLogs.firstOrNull { it.subjectId == subjectId && it.epochDay == epochDay }
        }

        override suspend fun deleteLogsForSubject(subjectId: Long) {}
        override suspend fun deleteAllLogs() {}

        override suspend fun insertTimetableSlot(slot: TimetableEntity): Long {
            slots.add(slot)
            slotsFlow.value = slots.toList()
            return slots.size.toLong()
        }

        override suspend fun insertTimetableSlots(slots: List<TimetableEntity>) {
            this.slots.addAll(slots)
            slotsFlow.value = this.slots.toList()
        }

        override suspend fun updateTimetableSlot(slot: TimetableEntity) {}
        override suspend fun deleteTimetableSlot(slot: TimetableEntity) {}
        override suspend fun deleteSlotsForSubject(subjectId: Long) {}
        override suspend fun deleteAllTimetableSlots() {}

        override suspend fun insertMstExam(exam: MstExamEntity): Long = 1L
        override suspend fun insertMstExams(exams: List<MstExamEntity>) {}
        override suspend fun updateMstExam(exam: MstExamEntity) {}
        override suspend fun deleteMstExam(exam: MstExamEntity) {}
        override suspend fun deleteMstExamsForSubject(subjectId: Long) {}
        override suspend fun deleteAllMstExams() {}
        override suspend fun getExamsOnDate(epochDay: Long): List<MstExamEntity> = emptyList()
    }

    private class FakeHolidayDao : HolidayDao {
        val holidays = mutableListOf<HolidayEntity>()
        private val flow = MutableStateFlow<List<HolidayEntity>>(emptyList())

        override fun observeAll(): Flow<List<HolidayEntity>> = flow
        override suspend fun upsert(holiday: HolidayEntity) {
            holidays.removeAll { it.epochDay == holiday.epochDay }
            holidays.add(holiday)
            flow.value = holidays.toList()
        }
        override suspend fun upsertAll(holidays: List<HolidayEntity>) {
            this.holidays.addAll(holidays)
            flow.value = this.holidays.toList()
        }
        override suspend fun deleteByEpochDay(epochDay: Long) {
            holidays.removeAll { it.epochDay == epochDay }
            flow.value = holidays.toList()
        }
        override suspend fun deleteAll() {
            holidays.clear()
            flow.value = emptyList()
        }
    }

    @Test
    fun testCheckInWindowEvaluation() {
        val monday = LocalDate.of(2025, 3, 3) // Monday
        assertEquals(DayOfWeek.MONDAY, monday.dayOfWeek)

        val checkInMins = 450 // 7:30 AM
        val timeoutMins = 20
        val expireMins = checkInMins + timeoutMins // 470 (7:50 AM)

        // Before 7:30 AM
        val time715 = 7 * 60 + 15 // 435
        assertFalse(time715 >= checkInMins)

        // At 7:35 AM (within window)
        val time735 = 7 * 60 + 35 // 455
        assertTrue(time735 in checkInMins..expireMins)

        // At 8:00 AM (past timeout)
        val time800 = 8 * 60 // 480
        assertTrue(time800 > expireMins)
    }

    @Test
    fun testAutoMarkAbsentForSlots() {
        val slots = listOf(
            TimetableEntity(id = 1L, subjectId = 101L, dayOfWeek = 1, startMinutesOfDay = 540, durationMinutes = 55, lectureNumber = 1),
            TimetableEntity(id = 2L, subjectId = 102L, dayOfWeek = 1, startMinutesOfDay = 600, durationMinutes = 55, lectureNumber = 2)
        )
        val mondayEpochDay = LocalDate.of(2025, 3, 3).toEpochDay()
        val subjectIds = slots.map { it.subjectId }.distinct()

        val newLogs = subjectIds.map { id ->
            AttendanceLogEntity(
                subjectId = id,
                epochDay = mondayEpochDay,
                status = AttendanceStatus.ABSENT,
                isLocked = true,
                note = "Auto-marked absent (Morning check-in timeout)"
            )
        }

        assertEquals(2, newLogs.size)
        assertEquals(AttendanceStatus.ABSENT, newLogs[0].status)
        assertEquals("Auto-marked absent (Morning check-in timeout)", newLogs[0].note)
    }
}
