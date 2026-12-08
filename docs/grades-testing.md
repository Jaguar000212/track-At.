# Grades smoke test

Open Today → Insights → Grades on Dev. Enter 24 credits at 9 points, then add a prior semester of 16 credits at 7 GPA on the same 10-point scale. SGPA should be 9.00 and CGPA 8.20. Confirm fractional credits and zero-point grades; exclude an ungraded course and verify it no longer makes the result provisional. Try changing the scale to 4 without altering the input: out-of-range points must stop calculation rather than silently converting. Try empty credits, rotation, dark mode and 200% text. Course names can be copied from a semester but no course data is edited. Verify explicit local Save, Load, Delete and cancellation with synthetic data, including replacement confirmation, and verify the calculator is not part of Planner backup. No grade entry changes attendance.

## Saved drafts across languages

On a disposable Dev install, use French number formatting. Enter 3,5 credits
and 8,0 points on a 10-point scale, then save the draft. Switch to English
(US) and load it. The credits should still be 3.5 and SGPA should be 8.00.
Keep a second row excluded with an incomplete value such as `3,`; that row
and its editable text should survive without affecting the result.

Older drafts don't record their original decimal separator. If an older
value no longer parses, switch back to its original locale, load it, and
save again. Loading alone does not rewrite the draft. Neither the draft
file format nor Planner backup changes.
