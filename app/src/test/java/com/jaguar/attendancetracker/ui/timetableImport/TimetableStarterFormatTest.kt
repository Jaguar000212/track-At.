package com.jaguar.attendancetracker.ui.timetableImport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TimetableStarterFormatTest {
    private val valid = """
        {
          "format": "track-at-timetable", "version": 1,
          "courses": [{"key":"math","name":"Math"}],
          "slots": [
            {"course":"math","weekday":5,"order":1},
            {"course":"math","weekday":1,"order":3},
            {"course":"math","weekday":1,"order":1}
          ],
          "unresolved": ["Unclear Thursday lab"]
        }
    """.trimIndent()

    @Test fun decodesSortedWeeklySlotsAndKeepsUncertainRowsSeparate() {
        val result = TimetableStarterFormat.decode(valid.reader())
        assertEquals(listOf(StarterCourse("math", "Math")), result.courses)
        assertEquals(listOf(1 to 1, 1 to 3, 5 to 1), result.slots.map { it.weekday to it.order })
        assertEquals(listOf("Unclear Thursday lab"), result.unresolved)
    }

    @Test fun rejectsUnsafeOrUnsupportedInput() {
        val bad = listOf(
            valid.replace("\"version\": 1", "\"version\": 2"),
            valid.replace("\"version\": 1", "\"version\": 1, \"version\": 1"),
            valid.replace("\"weekday\":5", "\"weekday\":8"),
            valid.replace("\"weekday\":5", "\"weekday\":1"),
            valid.replace("\"course\":\"math\"", "\"course\":\"missing\""),
            valid.replace("\"order\":1", "\"order\":1.5"),
            valid.replace("\"name\":\"Math\"", "\"name\":\"Math\",\"id\":\"unsafe\""),
            valid.replace("\"name\":\"Math\"", "\"name\":\"Math\\nname\""),
            valid.replace("Unclear Thursday lab", "x".repeat(65_536)),
            valid + "{}",
            valid.dropLast(1),
        )
        bad.forEach { json ->
            assertThrows(IllegalArgumentException::class.java) {
                TimetableStarterFormat.decode(json.reader())
            }
        }
    }
}
