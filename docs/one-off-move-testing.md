# One-off class move verification

A move applies only to an unmarked scheduled occurrence. It keeps the original
attendance record ID and recurring session ID, retains the original date, and
moves the unmarked record to the new date. No marked occurrence or weekly
slot changes. The write rechecks the same reviewed row, course eligibility,
and collisions. A moved class must not reappear at its original date.

## Keep this change in draft until the complete path is verified

- Wire Day's date picker and explicit review to the transactional move. Allow
  the destination's usual attendance actions, with a clear original-date label
  and a non-destructive message for a stale or conflicting selection.
- Today, Week, Leave and the attendance widget must suppress the original
  occurrence and show or account for the destination. Next week's recurring
  slot must still exist. Do not replace the move with cancellation plus extra.
- Verify migration from populated Room databases and an export/restore
  round trip. The Planner and selective attendance codecs currently define
  strict row shapes; verify safe compatibility and conflicts before permitting
  a move through the UI. Do not silently drop the original date.
- Test a Monday-to-Wednesday move, a marked next Monday, a stale click after
  moving, a duplicate move, and a destination with the same recurring session.
  Reopening Monday must not recreate the moved row or alter the marked class.
