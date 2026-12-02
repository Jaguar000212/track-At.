# Roadmap regression gates

Baseline: Dev `d03ced1`; public main `97d15e9`. These are acceptance checks, not device-test results. Use synthetic records on a disposable Dev install. See [testing](testing.md), [transfer checks](attendance-transfer-testing.md), and [release prerequisites](releases.md).

| Area | Baseline and regression gate |
| --- | --- |
| Today and attendance | With no timetable, create one course and log an extra. With two active semesters sharing a course name, verify the right course gets the mark. Cancel quick entry on a date with an unmaterialized recurring slot; require no writes from quick entry. Retain ordinary Day View behavior. Check double submission and intentionally adding a second extra. |
| Pause and resume | Seed past/future recurring slots and marked/unmarked extras. Preserve past records and saved extras; no newly generated occurrences during the pause, no duplicates on resume. |
| Timetable starter import | Preview weekly rows without writes. Reimport without duplicates; malformed files and cancellation do not change existing data. Test with airplane mode and a synthetic timetable. |
| GPA and CGPA | Compare with hand-calculated unequal-credit semesters, missing grades, excluded credits, and zero counted credits. Confirm no attendance writes. |
| Planner and transfer | Test v1–v3 Planner input and independent attendance transfer, inspect conflicts and actual stored data, and exercise stale preview, null provider streams and failed close. |
| Android and release | Check large text, TalkBack, reminder denial and launcher entry on Dev. Keep signed-device verification and any public in-place upgrade rehearsal separate from PR compile results. |

Use the existing dev PR workflow. A documentation-only check does not run Android tests; a ready Android PR must pass its applicable build, JVM, lint and instrumentation gates. No new scheduled workflow, APK publication or change to main is required.

## Direct manual class editor

In Today, open **Quick Add → Log class**. Check an unmarked save and a Present/Absent save without leaving Today. Confirm Undo removes only the saved extra. On an untouched timetable day, opening and cancelling the editor must not materialize regular attendance. With two identically named courses in different active terms, select each labelled choice and check the intended course in Day View. Check rotation with an open draft, Save double-tap, and intentionally logging a second class on the same date.

## Scheduled quick mark

With exactly one eligible scheduled class pending today, select Present or Absent on the Today card. Verify no other occurrences are created, rapid repeat taps do not add a mark, and Undo restores an existing unmarked row or removes only the new row. With multiple pending classes or an unscheduled class, use Day View instead. Test a stale Today card after archiving the term or changing the occurrence.
