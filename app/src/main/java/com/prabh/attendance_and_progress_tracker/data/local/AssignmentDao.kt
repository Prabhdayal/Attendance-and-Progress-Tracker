package com.prabh.attendance_and_progress_tracker.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AssignmentDao {
    @Query("SELECT * FROM assignments ORDER BY subjectId ASC, assignmentNumber ASC")
    fun observeAll(): Flow<List<AssignmentEntity>>

    @Query("SELECT * FROM assignments ORDER BY subjectId ASC, assignmentNumber ASC")
    suspend fun getAll(): List<AssignmentEntity>

    @Query("SELECT * FROM assignments WHERE subjectId = :subjectId ORDER BY assignmentNumber ASC")
    fun observeForSubject(subjectId: Long): Flow<List<AssignmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(assignment: AssignmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(assignments: List<AssignmentEntity>)

    @Query("DELETE FROM assignments WHERE subjectId = :subjectId")
    suspend fun deleteForSubject(subjectId: Long)

    @Query("DELETE FROM assignments")
    suspend fun deleteAll()
}
