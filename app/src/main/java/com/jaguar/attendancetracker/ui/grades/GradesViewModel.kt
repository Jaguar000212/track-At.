package com.jaguar.attendancetracker.ui.grades

import android.content.Context
import android.util.AtomicFile
import androidx.lifecycle.ViewModel
import com.jaguar.attendancetracker.backend.repositories.ScheduleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.UUID
import javax.inject.Inject

internal data class GradeSnapshot(val scale: String, val rows: List<GradeDraft>)

@HiltViewModel
internal class GradesViewModel @Inject constructor(
    @param:ApplicationContext context: Context,
    schedule: ScheduleRepository,
) : ViewModel() {
    val terms = combine(schedule.getActiveSemesters(), schedule.getArchivedSemesters()) { active, archived ->
        active + archived
    }
    // The calculator draft is deliberately separate from the planner database and OS backups.
    private val file = AtomicFile(File(context.noBackupFilesDir, "grades-calculator-v1"))
    private companion object { val lock = Any() }

    suspend fun save(snapshot: GradeSnapshot) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            val output = file.startWrite()
            try {
                val data = DataOutputStream(output)
                data.writeInt(1)
                data.writeUTF(snapshot.scale)
                data.writeInt(snapshot.rows.size)
                snapshot.rows.forEach {
                    data.writeBoolean(it.prior)
                    data.writeUTF(it.label)
                    data.writeUTF(it.credits)
                    data.writeUTF(it.points)
                    data.writeBoolean(it.counts)
                }
                data.flush()
                file.finishWrite(output)
            } catch (e: Exception) {
                file.failWrite(output)
                throw e
            }
        }
    }

    suspend fun load(): GradeSnapshot? = withContext(Dispatchers.IO) {
        synchronized(lock) {
            if (!file.baseFile.exists()) return@synchronized null
            DataInputStream(file.openRead()).use { data ->
                require(data.readInt() == 1)
                val scale = data.readUTF().also { require(it.length <= 7) }
                val count = data.readInt().also { require(it in 0..MAX_GRADE_ROWS) }
                val rows = List(count) {
                    GradeDraft(
                        id = UUID.randomUUID().toString(),
                        prior = data.readBoolean(),
                        label = data.readUTF().also { require(it.length <= 80) },
                        credits = data.readUTF().also { require(it.length <= 10) },
                        points = data.readUTF().also { require(it.length <= 9) },
                        counts = data.readBoolean(),
                    )
                }
                require(data.read() == -1)
                GradeSnapshot(scale, rows)
            }
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        synchronized(lock) {
            file.delete()
            check(!file.baseFile.exists())
        }
    }
}
