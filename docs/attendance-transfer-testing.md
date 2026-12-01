# Attendance transfer: file and privacy checks

This check is for **Attendance transfer**, not **Planner Backup**. The formats and existing legacy
upsert behavior are unchanged. Use a disposable Dev install and synthetic records, not personal data.

1. Export Subjects only. Verify the resulting JSON includes semesters and subjects but not timetable
   or attendance. Try again with all three selected, and restore into an isolated fixture.
2. Turn Subjects off: the export action is disabled before a destination file can be created.
   Cancel an export or import picker. No transfer should be reported. Rotate with an export picker
   open, then choose a destination and confirm it still writes only the originally selected sections.
3. Try a provider that returns a null stream or fails while closing. Export must warn that the
   destination may contain an incomplete file; do not delete or overwrite it automatically.
   Import must leave existing data untouched if reading, decoding, closing or applying fails.
4. Verify an older supported attendance file and a valid name with non-ASCII characters. Corrupt a
   UTF-8 byte inside otherwise-valid JSON and check that no row is imported. A Planner file
   should direct the student to Planner Backup.
5. With TalkBack, select a file, check that the busy state prevents duplicate actions, and verify
   the final result is available in the screen after the transfer ends, not just in a toast.

JVM regression: `bash ./gradlew :app:testDebugUnitTest --tests '*AttendanceBackupFilesTest'`.
For actual picker recreation and provider behavior, run the steps on an Android device.

The attendance-transfer landing screen describes selective content and warns that its import can
update matching records. **Planner backup** is for the whole planner and uses a separate,
keep-local restore preview and receipt.

## Before recording a result

Start from the [Dev smoke test](testing.md#current-dev-smoke-test) and use two separate synthetic
fixtures for attendance transfer and Planner Backup. For each file test, record the Dev build SHA,
Android version, provider, transfer options and outcome. Do not attach a transfer file or screenshot
containing real student data. A JVM or emulator pass does not confirm a phone's provider behavior.
