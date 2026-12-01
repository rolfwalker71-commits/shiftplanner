package ch.rolfwalker.arbeitsplan.core

import kotlinx.serialization.Serializable

/**
 * Mirrors the backend JSON (frontend/src/types.ts and backend/prisma/schema.prisma).
 * Unknown values stay null, never invented. Pull backend changes through to here.
 */

@Serializable
data class ShiftType(
    val id: String = "",
    val code: String = "",
    val name: String = "",
    val startTime: String? = null,
    val endTime: String? = null,
    val breakMinutes: Int = 0,
    val allDay: Boolean = false,
    val color: String = "#E8A87C",
    val description: String = "",
    val showCodeInImage: Boolean = false,
    val imagePath: String? = null,
    val sortOrder: Int = 0,
) {
    /** Absolute URL of the illustration, or null when the type has none. */
    val imageUrl: String? get() = Api.absolute(imagePath)
}

@Serializable
data class Shift(
    val id: String = "",
    val shiftTypeId: String = "",
    val date: String = "",
    val shiftType: ShiftType = ShiftType(),
)

@Serializable
data class AuthUser(
    val id: String = "",
    val email: String = "",
    val name: String? = null,
    val selectedCalendarId: String? = null,
    val calendarProvider: String? = null,
    val timezone: String = "Europe/Zurich",
    val googleConnected: Boolean = false,
    val caldavConnected: Boolean = false,
    val caldavUsername: String? = null,
    val caldavServerUrl: String? = null,
)

@Serializable
data class Status(
    val demoMode: Boolean = false,
    val googleConfigured: Boolean = false,
    val caldavLoginConfigured: Boolean = false,
    val caldavServerUrl: String? = null,
    val openaiConfigured: Boolean = false,
    val user: AuthUser? = null,
)

@Serializable
data class CalendarEntry(val id: String = "", val summary: String = "")

@Serializable
data class CalendarList(
    val items: List<CalendarEntry> = emptyList(),
    val selectedCalendarId: String? = null,
    val provider: String? = null,
)

@Serializable
data class OkResponse(val ok: Boolean = false)

/** Body of POST /api/shift-types and PATCH /api/shift-types/:id. */
@Serializable
data class ShiftTypeBody(
    val code: String,
    val name: String,
    val startTime: String? = null,
    val endTime: String? = null,
    val breakMinutes: Int = 0,
    val allDay: Boolean = false,
    val color: String = "#E8A87C",
    val description: String = "",
    val showCodeInImage: Boolean = false,
)

@Serializable
data class CreateShiftBody(val shiftTypeId: String, val date: String)

@Serializable
data class MoveShiftBody(val date: String)

@Serializable
data class CaldavLoginBody(val serverUrl: String? = null, val username: String, val password: String)

@Serializable
data class SettingsBody(val selectedCalendarId: String? = null)
