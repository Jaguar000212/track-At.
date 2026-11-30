package com.jaguar.attendancetracker.navigation

import java.util.UUID

/** An explicit tap, consumed by one live destination. Never restored or replayed. */
internal data class PlannerEntryRequest(val itemId: UUID? = null)
