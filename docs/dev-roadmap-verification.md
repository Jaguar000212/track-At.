# Dev roadmap verification

Use a disposable Dev install and synthetic data. Record the exact Dev commit, APK identity, device/API, locale, launcher, pass/fail and steps to reproduce. Do not mark unchecked cases as passed. Public `main`, production signing, public version numbers and tags are outside this run.

| Check | Open this on Dev | Verify |
| --- | --- | --- |
| Empty start | Today, Board, Exams | Add a task or undated exam without any term or timetable. Run the [first-course checklist](first-course-testing.md). |
| Attendance | Today, Day View, Subjects | [Manual and scheduled exact-write checks](roadmap-regression-gates.md). Use same-name courses in two terms, a cancelled manual draft and an archive change. |
| Timetable | Timetable → Import timetable | [Starter file and review](timetable-starter-format.md). Airplane mode, malformed and old-version JSON, unresolved rows, repeated import, and empty or archived destination. |
| Planning | Week, Board, Exams, Leave, Insights | Optional timetable layer, date-specific cancellation, undated shelf, actionable links, [leave comparison](leave-comparison-testing.md), actual/estimated counts and no accidental attendance writes. |
| Grades | Today → Insights → Grades | [Weighted calculations, provisional states and local draft](grades-testing.md). Use synthetic names; confirm backup does not include the saved calculator. |
| Android surfaces | Notification, launcher, Sharesheet, Calendar | [Calendar handoff](calendar-handoff-testing.md), [Board share](board-share-testing.md), [launcher](launcher-shortcuts-testing.md), [reminder tap](exam-reminder-entry-testing.md), and Campus Brief counts. |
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

## Combined handset pass

Use two disposable installations or two Android test profiles. Use fictional
course and exam names. Do not clear a real installation or use a real backup
to reset either side.

1. **Import, then verify the first effective week.** Seed Monday Physics with
   a saved mark. Preview a starter file that adds Monday Algebra and moves a
   deselected row to Monday. Cancel once and check that nothing was written;
   then confirm, check Physics and its mark are unchanged, and repeat the
   import to confirm no additions. In a separate fixture, reuse a subject
   that starts later than the proposed import date. Compare the first eligible
   week in Week and Day View with the import preview and log any date
   difference; do not mark the class present just to check its visibility.
2. **Check a reminder before and after archiving.** Keep one dated exam without
   a semester as a control. Schedule another dated exam in an active term,
   then archive the term before the reminder window. Record whether the
   notice arrives and whether its tap highlights the exam or opens the list.
   The current [entry checklist](exam-reminder-entry-testing.md) expects
   list fallback for an archived term. Use a test exam not linked to a real
   deadline, allow for approximate delivery, and verify the lock-screen text
   stays generic. Keep scheduling and tap outcomes separate in the report.
3. **Restore Planner data without restoring opt-ins.** On the source, create a
   task, dated exam, and attendance mark; save a separate Grades draft and
   explicitly schedule an exam reminder. Export Planner Backup. On the fresh
   destination, preview and cancel once, then restore. Verify the task, exam
   and mark are present; the saved Grades draft and reminder consent must
   not appear. Repeat for Android backup and device transfer if available,
   recording those as separate results, not as part of the JSON restore.
4. **Check semester context without changing operational counts.** Use two
   terms with the same display name and different dates and give each a
   same-name subject. Compare the labels and target identities in Today,
   Day View and Timetable against the [semester checklist](semester-context-testing.md).
   Mark only the intended class in Day View and confirm the other term's
   marks and recurring schedule are unchanged.

Record unavailable device capabilities as **not tested**, with the reason.
A PR build or a sample notification tap does not establish signed upgrade,
real notification delivery, OS restore, or handset accessibility.

## Verification tiers

1. Ready PR: applicable build, JVM, lint and instrumentation checks on the reviewed SHA. Compilation is not instrumentation execution.
2. Merged Dev: repeat cross-feature and integration cases on the combined build. Real notification timing, launcher display and external app behavior require a device.
3. Public upgrade rehearsal: separate confirmation and isolated test. Use a previously released installation with synthetic history, a matching signer and an increased version code; do not uninstall to make an upgrade test pass. No promotion, signed build, tag or release is implied by this checklist.

## Handset UI polish regression pass

- **Day date picker:** Use Next to move to a different date, open the picker, and check both its heading and selected cell. Cancel, move again with Previous, and reopen. Confirm the date without changing it; Day must remain on the reviewed date.
- **Back to Today:** At the bottom of Today, open Exams, Insights and Leave Planner in separate attempts. Use toolbar Back and system Back; verify Today retains the scroll anchor instead of jumping to the top, including after waiting on a subpage. Confirm Grades returns to Insights.
- **Class and subject actions:** In Day verify that Present and Absent show the committed status, an acknowledgment and Undo. Undo should restore the prior status and totals (including a previous mark), never overwrite a newer record, and never offer to restore a removed extra. Move/cancel live in the row menu; use the separate Multiple classes menu for bulk changes. Verify no row controls or attendance rings are covered by an add action in Subjects or Timetable.
- **Visual hierarchy and motion:** On a phone in light and dark themes, check neutral cards, accent and status contrast, readable attendance totals, tab fades, and forward/back direction. Repeat at large text, in RTL, and with system animations disabled. Grades should place its first inputs ahead of empty results; Leave Planner should place date and missed-class inputs ahead of its longer explanatory copy.
