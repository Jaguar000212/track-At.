package com.jaguar.attendancetracker.ui.timetableImport

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import com.jaguar.attendancetracker.ui.imExport.BoundedIntegerJson
import java.io.Reader
import java.util.Locale

internal data class TimetableStarter(
    val courses: List<StarterCourse>,
    val slots: List<StarterSlot>,
    val unresolved: List<String>,
)

internal data class StarterCourse(val key: String, val name: String)
internal data class StarterSlot(val courseKey: String, val weekday: Int, val order: Int)

/** Parses a draft only. It does not create IDs, select a term, or write to the database. */
internal object TimetableStarterFormat {
    private const val FORMAT = "track-at-timetable"
    private const val VERSION = 1
    private const val MAX_CHARS = 64 * 1024
    private const val MAX_COURSES = 50
    private const val MAX_SLOTS_PER_DAY = 20
    private val keyPattern = Regex("[a-z][a-z0-9_-]{0,31}")

    fun decode(source: Reader): TimetableStarter {
        val root = BoundedIntegerJson.read(source, MAX_CHARS, 5, "Timetable starter")
        root.fields("format", "version", "courses", "slots", "unresolved")
        require(root["format"].text(32) == FORMAT && root["version"].integer() == VERSION) {
            "Unsupported timetable format or version"
        }
        val courses = root["courses"].rows(MAX_COURSES).map {
            it.fields("key", "name")
            StarterCourse(it["key"].text(32), it["name"].text(100)).also { course ->
                require(keyPattern.matches(course.key)) { "Invalid course key" }
            }
        }
        require(courses.isNotEmpty()) { "Add at least one course" }
        val keys = courses.map { it.key }.toSet()
        require(keys.size == courses.size) { "Duplicate course key" }
        require(courses.map { it.name.lowercase(Locale.ROOT) }.distinct().size == courses.size) {
            "Duplicate course name"
        }
        val slots = root["slots"].rows(MAX_SLOTS_PER_DAY * 7).map {
            it.fields("course", "weekday", "order")
            StarterSlot(it["course"].text(32), it["weekday"].integer(), it["order"].integer()).also { slot ->
                require(slot.courseKey in keys) { "A slot refers to an unknown course" }
                require(slot.weekday in 1..7 && slot.order in 1..MAX_SLOTS_PER_DAY) {
                    "A slot has an invalid day or order"
                }
            }
        }
        require(slots.distinctBy { it.weekday to it.order }.size == slots.size) {
            "Two slots have the same daily order"
        }
        val unresolved = root["unresolved"]
        require(unresolved is JsonArray && unresolved.size() <= 50) { "Invalid unresolved list" }
        return TimetableStarter(courses, slots.sortedWith(compareBy({ it.weekday }, { it.order })),
            unresolved.map { it.text(200) })
    }

    private fun JsonObject.fields(vararg names: String) {
        require(keySet() == names.toSet()) { "Unexpected or missing timetable fields" }
    }

    private fun JsonElement?.rows(limit: Int): List<JsonObject> {
        require(this is JsonArray && size() <= limit) { "Invalid timetable list" }
        return map {
            require(it is JsonObject) { "Expected a timetable row" }
            it
        }
    }

    private fun JsonElement?.text(max: Int): String {
        require(this is JsonPrimitive && isString) { "Expected text" }
        val value = asString
        require(value.isNotBlank() && value.length <= max && value.none { it.isISOControl() }) {
            "Invalid timetable text"
        }
        return value.trim()
    }

    private fun JsonElement?.integer(): Int {
        require(this is JsonPrimitive && isNumber) { "Expected a whole number" }
        return asString.toIntOrNull() ?: throw IllegalArgumentException("Invalid timetable number")
    }
}
