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

Open Timetable → Import timetable. Select a JSON file and the active destination semester, then confirm its start date and select the rows to review. Course matching is by name within that term. Duplicate local names and paused schedules are not altered. Existing occurrences count toward matching same-course/day slots, and new slots append without moving existing ones. Unresolved notes never become classes. Selecting a file or leaving preview does not write. Verify the applied timetable and import the same file again to confirm the no-change result.
