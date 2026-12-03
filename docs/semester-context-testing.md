# Semester captions on class cards

On a clean Dev install, create two active semesters with the same name but
different start dates. Add the same subject name to each, with an eligible
class on the same weekday. Then check:

- **Today:** The first class to mark and the class list show semester context.
  The quick-mark rules are unchanged. Two eligible unmarked classes still
  require choosing in Day rather than guessing.
- **Day:** Both cards are visible and their labels distinguish the two
  semesters. Mark one class and verify the other record is unchanged.
- **Timetable:** Both rows keep their existing order and behavior. Collapse,
  expand and enter reorder mode. Archive one semester and verify archived row
  behavior and existing records stay unchanged.
- **Readability:** With a long semester name, RTL and 200% text, the caption
  wraps without hiding the class action. Captions are informational only:
  there is no default semester, global filter or data migration in this pass.
