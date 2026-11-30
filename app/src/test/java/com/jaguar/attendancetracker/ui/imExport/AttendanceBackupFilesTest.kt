package com.jaguar.attendancetracker.ui.imExport

import com.jaguar.attendancetracker.backend.entities.Semester
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.charset.CharacterCodingException
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AttendanceBackupFilesTest {
    private val testBackup = BackupData(
        semesters = listOf(Semester(name = "Résumé �", startDate = LocalDate.of(2025, 1, 1), endDate = null)),
        subjects = emptyList(),
        schedule = null,
        attendance = null,
    )

    @Test fun validUtf8RoundTripClosesStreamAndKeepsSelectedScope() {
        var outputClosed = false
        val output = object : ByteArrayOutputStream() {
            override fun close() { outputClosed = true }
        }
        AttendanceBackupFiles.write(testBackup) { output }
        assertTrue(outputClosed)
        assertEquals(testBackup, AttendanceBackupFiles.read { output.toByteArray().inputStream() })
    }

    @Test fun nullMalformedAndCloseFailuresAreNotSuccessfulTransfers() {
        assertThrows(IOException::class.java) { AttendanceBackupFiles.read { null } }
        assertThrows(IOException::class.java) { AttendanceBackupFiles.write(testBackup) { null } }
        val output = ByteArrayOutputStream()
        AttendanceBackupFiles.write(testBackup) { output }
        val malformed = output.toByteArray()
        val i = malformed.indexOf(0xEF.toByte())
        assertTrue(i >= 0)
        malformed[i + 1] = 0x28
        val failure = assertThrows(Exception::class.java) {
            AttendanceBackupFiles.read { malformed.inputStream() }
        }
        // Gson may wrap the decoder's I/O exception in a JSON parsing exception.
        assertTrue(
            "Expected a UTF-8 decoder error, got $failure",
            generateSequence<Throwable>(failure) { it.cause }.any { it is CharacterCodingException },
        )
        assertThrows(IOException::class.java) {
            AttendanceBackupFiles.read {
                object : ByteArrayInputStream(output.toByteArray()) {
                    override fun close() { throw IOException("fixture") }
                }
            }
        }
        assertThrows(IOException::class.java) {
            AttendanceBackupFiles.write(testBackup) {
                object : ByteArrayOutputStream() {
                    override fun close() { throw IOException("fixture") }
                }
            }
        }
    }
}
