package com.jaguar.attendancetracker.ui.grades

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaguar.attendancetracker.R
import com.jaguar.attendancetracker.ui.components.PlannerEditorGuide
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.UUID

internal const val MAX_GRADE_ROWS = 50
private val decimalPattern = Regex("(?:[0-9]+(?:[.][0-9]+)?|[.][0-9]+)")

internal data class GradeDraft(
    val id: String = UUID.randomUUID().toString(),
    val prior: Boolean = false,
    val label: String = "",
    val credits: String = "",
    val points: String = "",
    val counts: Boolean = true,
)

private val DraftSaver = listSaver<List<GradeDraft>, String>(
    save = { rows -> rows.flatMap { listOf(it.id, it.prior.toString(), it.label, it.credits, it.points, it.counts.toString()) } },
    restore = { values -> values.chunked(6).map {
        GradeDraft(it[0], it[1].toBoolean(), it[2], it[3], it[4], it[5].toBoolean())
    } },
)

@Composable
internal fun GradesScreen(viewModel: GradesViewModel = hiltViewModel()) {
    val terms by viewModel.terms.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var chooseTerm by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<GradeFileAction?>(null) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<Int?>(null) }
    var rows by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf(listOf(GradeDraft())) }
    var scaleText by rememberSaveable { mutableStateOf("10") }
    val separator = DecimalFormatSymbols.getInstance().decimalSeparator
    val scale = decimal(scaleText, separator)?.takeIf { it > BigDecimal.ZERO && it <= BigDecimal("100") }
    val invalid = rows.filter { row ->
        row.counts && (badNumber(row.credits, separator, BigDecimal("1000")) ||
            badNumber(row.points, separator, scale))
    }.mapTo(hashSetOf()) { it.id }
    val weights = rows.map { row ->
        GradeWeight(decimal(row.credits, separator), decimal(row.points, separator), row.counts)
    }
    val resultsAvailable = scale != null && invalid.isEmpty()
    val all = if (resultsAvailable) GradeCalculation.calculate(weights, requireNotNull(scale)) else null
    val semester = if (resultsAvailable) GradeCalculation.calculate(
        weights.filterIndexed { index, _ -> !rows[index].prior }, requireNotNull(scale),
    ) else null
    fun update(row: GradeDraft) { rows = rows.map { if (it.id == row.id) row else it } }
    fun fileAction(action: GradeFileAction) {
        if (busy) return
        val snapshot = GradeSnapshot(scaleText, rows)
        busy = true
        scope.launch {
            try {
                notice = when (action) {
                    GradeFileAction.SAVE -> { viewModel.save(snapshot); R.string.grades_saved }
                    GradeFileAction.LOAD -> {
                        val restored = viewModel.load()
                        if (restored == null) R.string.grades_no_saved_draft else {
                            scaleText = restored.scale
                            rows = restored.rows
                            R.string.grades_loaded
                        }
                    }
                    GradeFileAction.CLEAR -> { viewModel.clear(); R.string.grades_saved_cleared }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                notice = R.string.grades_file_error
            } finally {
                busy = false
            }
        }
    }
    val decimalKeyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(stringResource(R.string.grades_title), style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.semantics { heading() })
                PlannerEditorGuide(stringResource(R.string.grades_guide_title), stringResource(R.string.grades_guide))
            }
            item {
                OutlinedTextField(
                    value = scaleText, onValueChange = { if (it.length <= 7) scaleText = it },
                    label = { Text(stringResource(R.string.grades_scale)) },
                    singleLine = true, isError = scale == null,
                    keyboardOptions = decimalKeyboard, modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Surface(color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer, shape = MaterialTheme.shapes.large) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GradeResult(stringResource(R.string.grades_sgpa), semester)
                        GradeResult(stringResource(R.string.grades_cgpa), all)
                        if (!resultsAvailable) Text(stringResource(R.string.grades_invalid))
                    }
                }
            }
            if (terms.any { it.subjects.isNotEmpty() }) item {
                OutlinedButton(enabled = !busy && rows.size < MAX_GRADE_ROWS, onClick = { chooseTerm = true }) {
                    Text(stringResource(R.string.grades_use_term))
                }
            }
            items(rows, key = { it.id }) { row ->
                Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(if (row.prior) R.string.grades_prior else R.string.grades_course),
                            style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = row.label, onValueChange = { update(row.copy(label = it.take(80))) },
                            label = { Text(stringResource(R.string.grades_name)) }, singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = row.credits, onValueChange = { if (it.length <= 10) update(row.copy(credits = it)) },
                            label = { Text(stringResource(R.string.grades_credits)) },
                            singleLine = true, enabled = row.counts,
                            isError = row.counts && badNumber(row.credits, separator, BigDecimal("1000")),
                            keyboardOptions = decimalKeyboard, modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = row.points, onValueChange = { if (it.length <= 9) update(row.copy(points = it)) },
                            label = { Text(stringResource(if (row.prior) R.string.grades_prior_gpa else R.string.grades_points)) },
                            singleLine = true, enabled = row.counts,
                            isError = row.counts && badNumber(row.points, separator, scale),
                            keyboardOptions = decimalKeyboard, modifier = Modifier.fillMaxWidth(),
                        )
                        androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = row.counts,
                                onCheckedChange = { update(row.copy(counts = it)) },
                            )
                            Text(stringResource(R.string.grades_count))
                        }
                        TextButton(onClick = { rows = rows.filterNot { it.id == row.id } },
                            modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.grades_remove))
                        }
                    }
                }
            }
            item {
                OutlinedButton(enabled = rows.size < MAX_GRADE_ROWS, onClick = { rows = rows + GradeDraft() }) {
                    Text(stringResource(R.string.grades_add_course))
                }
            }
            item {
                OutlinedButton(enabled = rows.size < MAX_GRADE_ROWS, onClick = { rows = rows + GradeDraft(prior = true) }) {
                    Text(stringResource(R.string.grades_add_prior))
                }
            }
            item {
                Text(stringResource(R.string.grades_draft_privacy), style = MaterialTheme.typography.bodyMedium)
                notice?.let { Text(stringResource(it)) }
            }
            item {
                OutlinedButton(enabled = !busy, onClick = { confirm = GradeFileAction.SAVE }) {
                    Text(stringResource(R.string.grades_save_draft))
                }
            }
            item {
                OutlinedButton(enabled = !busy, onClick = { confirm = GradeFileAction.LOAD }) {
                    Text(stringResource(R.string.grades_load_draft))
                }
            }
            item {
                TextButton(enabled = !busy, onClick = { confirm = GradeFileAction.CLEAR }) {
                    Text(stringResource(R.string.grades_clear_draft))
                }
            }
        }
    }
    if (chooseTerm) AlertDialog(
        onDismissRequest = { chooseTerm = false },
        title = { Text(stringResource(R.string.grades_use_term)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 320.dp)) {
                items(terms.filter { it.subjects.isNotEmpty() }, key = { it.semester.id }) { term ->
                    TextButton(onClick = {
                        val kept = rows.filterNot { !it.prior && it.label.isBlank() &&
                            it.credits.isBlank() && it.points.isBlank() && it.counts }
                        val seenNames = kept.filterNot { it.prior }.map { it.label.trim().lowercase(java.util.Locale.ROOT) }.toMutableSet()
                        val additions = term.subjects.sortedBy { it.name }.filter {
                            seenNames.add(it.name.trim().lowercase(java.util.Locale.ROOT))
                        }.take(MAX_GRADE_ROWS - kept.size).map { GradeDraft(label = it.name.take(80)) }
                        rows = kept + additions
                        chooseTerm = false
                    }) { Text(stringResource(R.string.grades_term, term.semester.name, term.semester.startDate.toString())) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { chooseTerm = false }) { Text(stringResource(android.R.string.cancel)) }
        },
    )
    confirm?.let { action ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(stringResource(action.label)) },
            text = { Text(stringResource(action.explanation)) },
            confirmButton = {
                TextButton(onClick = { confirm = null; fileAction(action) }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirm = null }) { Text(stringResource(android.R.string.cancel)) }
            },
        )
    }

}

private enum class GradeFileAction(val label: Int, val explanation: Int) {
    SAVE(R.string.grades_save_draft, R.string.grades_save_explain),
    LOAD(R.string.grades_load_draft, R.string.grades_load_explain),
    CLEAR(R.string.grades_clear_draft, R.string.grades_clear_explain),
}

@Composable
private fun GradeResult(label: String, totals: GradeTotals?) {
    val formatter = NumberFormat.getNumberInstance().apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    val gpa = totals?.displayGpa()?.let(formatter::format)
        ?: stringResource(R.string.grades_no_result)
    Text(stringResource(R.string.grades_result, label, gpa), style = MaterialTheme.typography.titleLarge)
    if (totals?.isProvisional == true) Text(stringResource(R.string.grades_provisional))
}

private fun decimal(value: String, separator: Char): BigDecimal? {
    val ascii = value.trim().map { char ->
        when {
            char == separator -> '.'
            char.isDigit() -> char.digitToInt().digitToChar()
            else -> char
        }
    }.joinToString("")
    if (!ascii.matches(decimalPattern)) return null
    return ascii.toBigDecimalOrNull()
}

private fun badNumber(value: String, separator: Char, max: BigDecimal?): Boolean {
    if (value.isBlank()) return false
    val number = decimal(value, separator) ?: return true
    return max != null && number > max
}
