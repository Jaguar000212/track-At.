# Track-At timetable starter v1

This is an offline draft format, not a Planner backup.

```json
{
  "format": "track-at-timetable",
  "version": 1,
  "courses": [{"key": "math", "name": "Math"}],
  "slots": [{"course": "math", "weekday": 1, "order": 1}],
  "unresolved": []
}
```

Use Monday=1 through Sunday=7. Order is the position among that day's classes, from 1 through 20. Each day/order combination is unique, even when a course repeats. Use lowercase ASCII keys, beginning with a letter, and refer to those keys from slots. A course can have no slots. A file can have up to 50 courses.

List uncertain source rows in `unresolved`; these are notes, not rows to import. Do not include attendance records, learner identities, accounts, clock times, or rotating-week rules. Do not provide a real backup to an assistant. The app will choose local IDs and let the user review the term and start date before any write.

## Import review

Open Timetable → Import timetable. Select a JSON file and the active destination semester, or enter the first semester name when no active semester exists. Confirm the start date and select the rows to review. A first semester is created only with the confirmed import. Course matching is by name within that term. Duplicate local names and paused schedules are not altered. Existing occurrences count toward matching same-course/day slots, and new slots append without moving existing ones. Unresolved notes never become classes. Selecting a file or leaving preview does not write. Verify the applied timetable and import the same file again to confirm the no-change result.

### Correct a draft before reviewing

Use **Edit course names** to fix a name, or the edit action beside a slot to
change its course, weekday, or order within the file. A deselected slot stays
deselected when moved. Duplicate selected day/order pairs and duplicate course
names must be resolved before review. Draft corrections do not edit saved
classes: the confirmation marks new slots that append after existing classes.
Use **Back to draft** to revise the proposal and generate a new review.
Unresolved notes stay notes rather than becoming guessed classes. Deselecting
a slot skips only that slot; check the course list for courses to be added.
Reimporting the same corrected draft proposes no duplicate additions.

For Dev QA, seed Monday Physics, move a proposed Algebra slot to Monday order
1, and move a deselected slot to Monday order 2. Review should include only
Algebra and say it appends. Return to the draft, reselect the other slot and
move it to Monday order 1; the duplicate should block review. Fix the draft,
confirm once, and repeat the corrected import. Existing timetable and
attendance records must remain unchanged.
