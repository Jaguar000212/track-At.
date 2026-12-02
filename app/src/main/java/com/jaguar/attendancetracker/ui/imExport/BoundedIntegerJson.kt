package com.jaguar.attendancetracker.ui.imExport

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.Reader
import java.io.StringReader

/** Strict, bounded JSON for the integer-only planner interchange formats. */
internal object BoundedIntegerJson {
    fun read(source: Reader, maxChars: Int, maxDepth: Int, label: String): JsonObject {
        val raw = StringBuilder()
        val buffer = CharArray(8192)
        while (true) {
            val count = source.read(buffer)
            if (count < 0) break
            require(count > 0) { "$label reader made no progress" }
            require(raw.length + count <= maxChars) { "$label is too large" }
            raw.append(buffer, 0, count)
        }
        try {
            val input = raw.toString()
            validateLexemes(input)
            JsonReader(StringReader(input)).use { reader ->
                reader.isLenient = false
                val root = reader.value(0, maxDepth, label) as? JsonObject
                    ?: errorFormat("Expected a JSON object")
                require(reader.peek() == JsonToken.END_DOCUMENT) { "Trailing $label content" }
                return root
            }
        } catch (e: java.io.IOException) {
            throw IllegalArgumentException("Malformed $label", e)
        } catch (e: IllegalStateException) {
            throw IllegalArgumentException("Malformed $label", e)
        }
    }

    // Gson 2.10 strict JsonReader still accepts some non-JSON string characters/escapes.
    // Reject those separately, without interpreting values or loosening the reader grammar.
    private fun validateLexemes(text: String) {
        var inString = false
        var escaped = false
        for (c in text) {
            if (inString) {
                require(c >= ' ') { "Invalid raw character in a JSON string" }
                if (escaped) {
                    require(c in "\"\\/bfnrtu") { "Invalid JSON escape" }
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == '"') {
                    inString = false
                }
            } else if (c == '"') {
                inString = true
            } else {
                // Gson 2.10 accepts mixed-case literals even when leniency is off.
                // Our wire format has only integer numbers, so no decimal/exponent symbols.
                require(c in "{}[]:,-0123456789truefalsn \t\r\n") { "Invalid JSON token" }
            }
        }
        require(!inString) { "Unterminated JSON string" }
    }

    private fun JsonReader.value(depth: Int, maxDepth: Int, label: String): JsonElement {
        require(depth <= maxDepth) { "$label is nested too deeply" }
        return when (peek()) {
            JsonToken.BEGIN_OBJECT -> JsonObject().also { obj ->
                beginObject()
                while (hasNext()) {
                    val name = nextName()
                    require(!obj.has(name)) { "Duplicate JSON field" }
                    obj.add(name, value(depth + 1, maxDepth, label))
                }
                endObject()
            }
            JsonToken.BEGIN_ARRAY -> JsonArray().also { array ->
                beginArray()
                while (hasNext()) array.add(value(depth + 1, maxDepth, label))
                endArray()
            }
            JsonToken.STRING -> JsonPrimitive(nextString())
            JsonToken.NUMBER -> JsonPrimitive(nextString().toLongOrNull() ?: errorFormat("Expected a whole number"))
            JsonToken.BOOLEAN -> JsonPrimitive(nextBoolean())
            JsonToken.NULL -> JsonNull.INSTANCE.also { nextNull() }
            else -> errorFormat("Malformed $label")
        }
    }

    private fun errorFormat(message: String): Nothing = throw IllegalArgumentException(message)
}
