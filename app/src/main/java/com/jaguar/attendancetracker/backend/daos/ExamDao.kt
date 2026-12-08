package com.jaguar.attendancetracker.backend.daos

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.jaguar.attendancetracker.backend.entities.Exam
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.util.UUID

@Dao
interface ExamDao {
    @Insert
    suspend fun insert(exam: Exam)

    @Query("UPDATE Exams SET title = :title, date = :date, semesterId = :semesterId WHERE id = :id")
    suspend fun edit(id: UUID, title: String, date: LocalDate?, semesterId: UUID?): Int

    @Query("SELECT id, date FROM Exams WHERE id = :id")
    suspend fun reminderExam(id: UUID): ExamReminderDate?

    @Query("SELECT * FROM Exams WHERE date >= :today AND (:semesterId IS NULL OR semesterId IS NULL OR semesterId = :semesterId) ORDER BY date, id LIMIT 1")
    fun observeUpcomingExam(today: LocalDate, semesterId: UUID? = null): Flow<Exam?>

    @Query("SELECT * FROM Exams ORDER BY id")
    fun observeAll(): Flow<List<Exam>>
}

data class ExamReminderDate(val id: UUID, val date: LocalDate?)
