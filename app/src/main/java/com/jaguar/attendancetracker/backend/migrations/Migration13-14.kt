package com.jaguar.attendancetracker.backend.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object Migration13TO14 : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `AttendanceRecords` ADD COLUMN `rescheduledFrom` INTEGER")
        db.execSQL(
            "CREATE UNIQUE INDEX `index_AttendanceRecords_sessionId_rescheduledFrom` " +
                "ON `AttendanceRecords` (`sessionId`, `rescheduledFrom`)"
        )
    }
}
