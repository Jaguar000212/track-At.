package com.jaguar.attendancetracker.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.jaguar.attendancetracker.R
import com.jaguar.attendancetracker.backend.entities.Semester
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.UUID

internal data class SemesterCaption(val name: String, val disambiguatingStart: LocalDate? = null)

internal fun semesterCaptionsFor(semesters: List<Semester>): Map<UUID, SemesterCaption> {
    val counts = semesters.groupingBy { it.name.trim().lowercase(Locale.ROOT) }.eachCount()
    return semesters.associate { term ->
        val name = term.name.trim()
        term.id to SemesterCaption(name, term.startDate.takeIf { counts[name.lowercase(Locale.ROOT)] != 1 })
    }
}

/** Keep this optional UI context separate from class queries, eligibility and writes. */
internal fun Flow<List<Semester>>.asSemesterCaptions(): Flow<Map<UUID, SemesterCaption>> =
    map(::semesterCaptionsFor).catch { cause ->
        if (cause !is Exception) throw cause
        emit(emptyMap())
    }

@Composable
internal fun semesterCaptionLabel(caption: SemesterCaption?): String? {
    if (caption == null) return null
    val start = caption.disambiguatingStart ?: return caption.name
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val formatted = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(start)
    return stringResource(R.string.semester_context_name_date, caption.name, formatted)
}
