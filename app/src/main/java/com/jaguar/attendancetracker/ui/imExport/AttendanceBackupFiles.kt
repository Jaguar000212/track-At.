package com.jaguar.attendancetracker.ui.imExport

import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.nio.charset.CodingErrorAction

/** File transport for the existing attendance-only format. Call on the I/O dispatcher. */
internal object AttendanceBackupFiles {
    fun read(open: () -> InputStream?): BackupData {
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val stream = open() ?: throw IOException("Missing attendance input stream")
        // A close failure must prevent the caller from starting a database transaction.
        return InputStreamReader(stream, decoder).use(AttendanceBackupFormat::read)
    }

    fun write(backup: BackupData, open: () -> OutputStream?) {
        val encoder = Charsets.UTF_8.newEncoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        val stream = open() ?: throw IOException("Missing attendance output stream")
        OutputStreamWriter(stream, encoder).use { writer ->
            AttendanceBackupFormat.write(backup, writer)
            writer.flush()
        }
    }
}
