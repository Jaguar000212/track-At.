# One-off class move verification

A move applies only to an unmarked scheduled occurrence. It keeps the original
attendance record ID and recurring session ID, retains the original date, and
moves the unmarked record to the new date. No marked occurrence or weekly
slot changes. The write rechecks the same reviewed row, course eligibility,
and collisions. A moved class must not reappear at its original date.

## Dev verification before merge or release

- Use Day's date picker and confirm the move. Allow
  the destination's usual attendance actions, with a clear original-date label
  and a non-destructive message for a stale or conflicting selection.
- Today, Week, Leave and the attendance widget must suppress the original
  occurrence and show or account for the destination. Next week's recurring
  slot must still exist. Do not replace the move with cancellation plus extra.
- Verify migration from populated Room databases and an export/restore
  round trip. Planner writes v4 only when a move is present; v1–v3 remain readable.
  Verify newer backups retain the original date and are rejected by older builds.
  Selective attendance export redirects moved records to Planner; selective
  import must not replace the moved row or recreate its source.
- Test a Monday-to-Wednesday move, a marked next Monday, a stale click after
  moving, a duplicate move, and a destination with the same recurring session.
  Reopening Monday must not recreate the moved row or alter the marked class.
