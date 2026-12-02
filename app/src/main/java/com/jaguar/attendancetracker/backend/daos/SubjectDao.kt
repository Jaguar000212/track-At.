package com.jaguar.attendancetracker.backend.daos

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.jaguar.attendancetracker.backend.entities.Subject
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.util.UUID

@Dao
interface SubjectDao {
    @Upsert
    suspend fun upsertAll(subjects: List<Subject>)

    @Insert
    suspend fun insert(subject: Subject)

    @Update
    suspend fun update(subject: Subject)

    @Query("""
        UPDATE Subjects SET isEnded = :paused
        WHERE id = :subjectId AND semesterId IN (SELECT id FROM Semesters WHERE isArchived = 0)
    """)
    suspend fun setSchedulingPaused(subjectId: UUID, paused: Boolean): Int

    @Query("UPDATE Subjects SET totalClasses = :total, attendedClasses = :attended WHERE id = :subjectId")
    suspend fun updateAttendanceCounts(subjectId: UUID, total: Int, attended: Int)

    @Query("""
        UPDATE Subjects SET name = :name, semesterId = :semesterId, startDate = :startDate,
        color = :color, minAttendance = :target, professor = :professor, roomNo = :roomNo, notes = :notes
        WHERE id = :subjectId
    """)
    suspend fun updateDetails(
        subjectId: UUID, name: String, semesterId: UUID, startDate: LocalDate,
        color: String, target: Int, professor: String?, roomNo: String?, notes: String?,
    )

    @Delete
    suspend fun delete(subject: Subject)

    @Query("SELECT id, name, color FROM Subjects WHERE semesterId = :term ORDER BY name, id")
    suspend fun rolloverChoices(term: UUID): List<RolloverTemplateRow>

    @Query("SELECT id, name, color FROM Subjects WHERE semesterId = :term AND id IN (:ids)")
    suspend fun rolloverTemplates(term: UUID, ids: List<UUID>): List<RolloverTemplateRow>

    @Query("SELECT * FROM Subjects")
    fun getAll(): Flow<List<Subject>>

    @Query("SELECT * FROM Subjects WHERE semesterId = :semesterId")
    suspend fun readInSemester(semesterId: UUID): List<Subject>

    @Query("SELECT * FROM Subjects WHERE id = :subjectId")
    suspend fun getOne(subjectId: UUID): Subject

    @Query("SELECT * FROM Subjects WHERE id IN (SELECT subjectId FROM SessionRecords)")
    fun getScheduled(): Flow<List<Subject>>

    @Query("""
        SELECT s.* FROM Subjects s JOIN Semesters t ON t.id = s.semesterId
        WHERE t.isArchived = 0 ORDER BY s.name, s.id
    """)
    fun getActiveTermSubjects(): Flow<List<Subject>>

}
data class RolloverTemplateRow(val id: UUID, val name: String, val color: String)
