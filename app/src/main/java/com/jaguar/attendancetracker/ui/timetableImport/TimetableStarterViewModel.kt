package com.jaguar.attendancetracker.ui.timetableImport

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaguar.attendancetracker.R
import com.jaguar.attendancetracker.backend.AttendanceDatabase
import com.jaguar.attendancetracker.backend.repositories.ScheduleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStreamReader
import java.nio.charset.CodingErrorAction
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

internal data class TimetableStarterUi(
    val draft: TimetableStarterDraft? = null,
    val review: TimetableStarterPreview? = null,
    val busy: Boolean = false,
    val message: Int? = null,
)

@HiltViewModel
internal class TimetableStarterViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    db: AttendanceDatabase,
    schedule: ScheduleRepository,
) : ViewModel() {
    private val importer = TimetableStarterImport(db)
    val terms = schedule.getActiveSemesters().map { rows -> rows.map { it.semester } }
    private val _ui = MutableStateFlow(TimetableStarterUi())
    val ui = _ui.asStateFlow()
    private var pending: PreparedTimetableStarter? = null

    fun read(uri: Uri) {
        if (_ui.value.busy) return
        pending = null
        _ui.value = TimetableStarterUi(busy = true)
        viewModelScope.launch {
            _ui.value = try {
                val proposal = withContext(Dispatchers.IO) {
                    require(uri.scheme == "content")
                    val decoder = Charsets.UTF_8.newDecoder()
                        .onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT)
                    val input = requireNotNull(context.contentResolver.openInputStream(uri))
                    InputStreamReader(input, decoder).use(TimetableStarterFormat::decode)
                }
                TimetableStarterUi(draft = TimetableStarterDraft.from(proposal))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                TimetableStarterUi(message = R.string.starter_invalid_file)
            }
        }
    }

    fun pickerUnavailable() {
        _ui.value = _ui.value.copy(message = R.string.starter_picker_unavailable)
    }

    fun clearReview() {
        if (_ui.value.busy) return
        pending = null
        _ui.value = _ui.value.copy(review = null, message = null)
    }

    fun renameCourse(key: String, name: String) = editDraft { it.renameCourse(key, name) }

    fun editSlot(id: Int, slot: StarterSlot) = editDraft { it.editSlot(id, slot) }

    fun includeSlot(id: Int, include: Boolean) = editDraft { it.includeSlot(id, include) }

    private fun editDraft(edit: (TimetableStarterDraft) -> TimetableStarterDraft) {
        val state = _ui.value
        val draft = state.draft ?: return
        if (state.busy) return
        val revised = edit(draft)
        if (revised == draft) return
        pending = null
        _ui.value = state.copy(draft = revised, review = null, message = null)
    }

    fun preview(term: UUID?, start: LocalDate, newTermName: String = "") {
        val state = _ui.value
        val draft = state.draft ?: return
        if (state.busy) return
        val selected = draft.selection() ?: return
        pending = null
        _ui.value = TimetableStarterUi(draft = draft, busy = true)
        viewModelScope.launch {
            try {
                pending = if (term == null) importer.prepareFirstSemester(selected, newTermName, start)
                else importer.prepare(selected, term, start)
                _ui.value = TimetableStarterUi(
                    draft = draft,
                    review = pending?.preview,
                    message = if (pending == null) R.string.starter_ineligible else null,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _ui.value = TimetableStarterUi(draft = draft, message = R.string.starter_ineligible)
            }
        }
    }

    fun apply() {
        val plan = pending ?: return
        if (_ui.value.busy || !plan.preview.hasChanges) return
        val before = _ui.value
        _ui.value = before.copy(busy = true, message = null)
        pending = null
        viewModelScope.launch {
            val message = try {
                when (plan.apply()) {
                    TimetableStarterResult.APPLIED -> R.string.starter_applied
                    TimetableStarterResult.NOTHING_TO_ADD -> R.string.starter_nothing
                    TimetableStarterResult.STALE -> R.string.starter_stale
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                R.string.starter_apply_failed
            }
            _ui.value = if (message == R.string.starter_applied) TimetableStarterUi(message = message)
                else TimetableStarterUi(draft = before.draft, message = message)
        }
    }
}
