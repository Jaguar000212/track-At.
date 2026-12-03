# Dev roadmap verification

Use a disposable Dev install and synthetic data. Record the exact Dev commit, APK identity, device/API, locale, launcher, pass/fail and steps to reproduce. Do not mark unchecked cases as passed. Public `main`, production signing, public version numbers and tags are outside this run.

| Check | Open this on Dev | Verify |
| --- | --- | --- |
| Empty start | Today, Board, Exams | Add a task or undated exam without any term or timetable. Run the [first-course checklist](first-course-testing.md) when its PR is in the build. |
| Attendance | Today, Day View, Subjects | [Manual and scheduled exact-write checks](roadmap-regression-gates.md). Use same-name courses in two terms, a cancelled manual draft and an archive change. |
| Timetable | Timetable → Import timetable | [Starter file and review](timetable-starter-format.md). Airplane mode, malformed and old-version JSON, unresolved rows, repeated import, and empty or archived destination. |
| Planning | Week, Board, Exams, Leave, Insights | Optional timetable layer, date-specific cancellation, undated shelf, actionable links, [leave comparison](leave-comparison-testing.md), actual/estimated counts and no accidental attendance writes. |
| Grades | Today → Insights → Grades | [Weighted calculations, provisional states and local draft](grades-testing.md). Use synthetic names; confirm backup does not include the saved calculator. |
| Android surfaces | Notification, launcher, Sharesheet, Calendar | [Calendar handoff](calendar-handoff-testing.md), [Board share](board-share-testing.md), [launcher](launcher-shortcuts-testing.md), [reminder tap](exam-reminder-entry-testing.md), and Campus Brief counts. Run the matching check once the feature is in the test build. |
| Data recovery | Planner Backup and selective Attendance Import | [Migration and transfer checks](testing.md#emulatordevice-boundary) and [file/provider failure checklist](attendance-transfer-testing.md). Compare row IDs, counts and history, not just success messages. |
| Accessibility | Core screens above | 200% text, TalkBack logical focus, RTL and long labels, dark/dynamic colors, keyboard, landscape and one tablet or resized emulator. |
| Performance | Today, Week, import preview | Record cold startup, first usable frame, scroll and preview latency against the same device and synthetic data. Do not enable additional recurring CI jobs. |

## Adaptive navigation

- At phone width, the five destinations stay in the bottom bar. On a wider,
  tall-enough window, the same destinations move to the leading edge. Resize
  across the boundary from Board or Day and verify the selected tab, scroll/date,
  and draft behavior do not reset. Short windows and especially large text
  retain the bottom bar where the rail would be cramped.
- Open Help from Board and data transfer from Dashboard. Use the toolbar Back
  action and Android Back in separate attempts. Confirm both return to the
  previous screen without jumping to Today. Repeat in RTL and landscape.

## Verification tiers

1. Ready PR: applicable build, JVM, lint and instrumentation checks on the reviewed SHA. Compilation is not instrumentation execution.
2. Merged Dev: repeat cross-feature and integration cases on the combined build. Real notification timing, launcher display and external app behavior require a device.
3. Public upgrade rehearsal: separate confirmation and isolated test. Use a previously released installation with synthetic history, a matching signer and an increased version code; do not uninstall to make an upgrade test pass. No promotion, signed build, tag or release is implied by this checklist.
