# Semester display filter

Track-At starts on **All semesters** on a new launch. The choice travels across
Today, Week, Day, Timetable and Exams. Board tasks and exams without a semester
remain global. This does not change class eligibility, backup, presets, launcher
widgets, or saved Board and exam data.

Use a disposable Dev installation with two semesters that have the same name;
give both a similarly named course, an unmarked class today, and a dated exam.
Add an earlier exam for the other term and a separate undated task.

- Select each term and compare Today, Day and Timetable. Today’s single-class
  action must not appear when filtering hides a second unmarked class. On Day,
  scoped lists keep their per-class actions; day-wide actions are only available
  in All semesters. Reordering the full timetable also requires All semesters.
- Switch terms while Week is open. Check the daily badges, weekly exam counts
  and undated shelf agree. Global tasks and unlinked exams stay visible. The
  upcoming exam on Today is chosen from the visible pool, not hidden by an
  earlier exam from a different term.
- Open an eligible reminder for an exam in the other term. Its exact focus
  card still appears without changing the selected semester.
- Rotate and navigate through Board and back. Check the choice survives and
  Board is unchanged. Delete the selected term only in the disposable fixture
  and check the picker returns to All semesters.
- Compare synthetic attendance and recurring rows before and after filter
  changes, without opening a new date or marking a class. Changing the filter
  itself must not write to the database.
