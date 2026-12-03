package com.jaguar.attendancetracker.ui.helpPage

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.jaguar.attendancetracker.R

@Composable
fun HelpDashboard() {
    PlannerHelpTopic(
        R.string.nav_subjects,
        R.string.planner_help_subjects_create,
        R.string.planner_help_subjects_pause,
        R.string.planner_help_subjects_backup,
    )
}

@Composable
internal fun PlannerHelpTopic(@StringRes title: Int, @StringRes vararg paragraphs: Int) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 72.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(title), style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() })
        paragraphs.forEach { paragraph ->
            Text(stringResource(paragraph), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
