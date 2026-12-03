package com.jaguar.attendancetracker.ui.helpPage

import androidx.compose.runtime.Composable
import com.jaguar.attendancetracker.R

@Composable
fun HelpSchedule() {
    PlannerHelpTopic(
        R.string.nav_timetable,
        R.string.planner_help_timetable_optional,
        R.string.planner_help_timetable_add,
        R.string.planner_help_timetable_reorder,
    )
}
