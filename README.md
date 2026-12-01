# Track-At

Track-At is an Android college planner for attendance, classes, tasks, and exams.
This README describes the `dev` branch. The public release may have an older feature set.

## Start without a timetable

Open **Today** to see what needs attention. Create a semester and subject, then log a
class in Day View as an **Extra Class**. Timetable setup is optional. If you add recurring
slots later, Pause keeps the timetable and attendance history but stops new automatic
occurrences until you Resume.

## What’s in Dev

| Area | What you can do |
| --- | --- |
| Today and attendance | See the daily brief and weekly overview, log classes, and review bulk attendance changes before applying them. |
| Semesters and timetable | Archive finished semesters, reuse selected subjects, and optionally copy selected timetable setup into a new semester. |
| Board and exams | Pin tasks, add checklist steps and optional dates, track exams with or without dates, and explicitly confirm reminders for eligible dated exams. |
| Leave Planner and Insights | Explore a what-if absence forecast without writing attendance. Review trends over the saved-record window and see the counts behind percentages. |
| Launcher widgets | Campus Brief shows counts without names or titles. Quick Pin opens a title-only task editor; Tracker is a separate detailed widget. |
| Local backup and transfer | Planner Backup previews the proposed restore and reports what actually changed. Attendance transfer is separate and can update matching records. |

## Install or build

- **Public app:** use [GitHub Releases](https://github.com/Jaguar000212/track-At./releases) for public APKs.
- **Dev:** use Android Studio with JDK 17, Android SDK 36 / Build Tools 36.0.0, and the
  checked-in Gradle 8.13 wrapper. Android 10 (API 29) or newer is required. Clone the
  repository, check out `dev`, then Run the `app` configuration or use
  `bash ./gradlew :app:assembleDebug`.
- Debug uses `com.jaguar.attendancetracker.dev` and a `-dev` version suffix. It can
  coexist with the public app (`com.jaguar.attendancetracker`), but a differently
  signed Dev APK cannot upgrade an existing Dev install. Do not uninstall to work around signing.

## Testing, releases, and contributing

- [Dev smoke test and detailed testing guide](docs/testing.md)
- [Attendance transfer and privacy checks](docs/attendance-transfer-testing.md)
- [Dev and public release gates](docs/releases.md)

Open feature pull requests against `dev`. Keep public promotion to `main` separate
and explicit. Docs-only PRs run the policy check; Android CI on ready code PRs is
selective, with focused emulator coverage when applicable.

## Screenshots

These are earlier attendance screens, not a current Dev walkthrough.

| Dashboard | Schedule |
| --- | --- |
| ![Dashboard](screenshots/dashboard.png) | ![Schedule](screenshots/schedule.png) |
| ![Day View](screenshots/day-view.png) | ![Subject details](screenshots/subject.png) |
| ![Attendance transfer](screenshots/iExport.png) | ![Help](screenshots/help.png) |

## License

[MIT](LICENSE).
