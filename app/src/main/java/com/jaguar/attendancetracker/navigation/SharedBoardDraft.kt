package com.jaguar.attendancetracker.navigation

import java.util.UUID

/** External content is never fetched or converted into a committed Board item. */
internal data class SharedBoardDraft(val title: String?, val requestId: UUID = UUID.randomUUID())

private val shareWhitespace = Regex("[\\s\\p{Z}]+")
internal fun normalizeSharedBoardTitle(text: CharSequence?): String? {
    if (text == null || text.length > 8_192) return null
    val normalized = shareWhitespace.replace(text, " ").trim()
    if (normalized.isEmpty() || normalized.length > 300 || normalized.any { it.isISOControl() }) return null
    return normalized
}
