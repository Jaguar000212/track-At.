# Track-At timetable starter v1

This is an offline draft format, not a Planner backup. This change defines and tests the format; it does not yet expose an importer in the app.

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
