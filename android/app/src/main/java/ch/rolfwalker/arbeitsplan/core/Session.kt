package ch.rolfwalker.arbeitsplan.core

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.JsonElement
import java.time.LocalDate

/** Login state, server address and app-wide settings. */
object AppState {
    enum class Login { UNKNOWN, LOGGED_OUT, LOGGED_IN }

    var login by mutableStateOf(Login.UNKNOWN)
        private set

    var status by mutableStateOf(Status())
        private set

    var theme by mutableStateOf("system")
        private set

    /** Set by a deep link from a widget or notification; consumed by the navigation. */
    var deepLink by mutableStateOf<LocalDate?>(null)

    fun init(context: Context) {
        Prefs.init(context)
        theme = Prefs.theme
    }

    fun setTheme(value: String) {
        Prefs.theme = value
        theme = value
    }

    /** Asks the backend who we are. Called at start-up and after every login. */
    suspend fun restore() {
        if (!Api.isConfigured) { login = Login.LOGGED_OUT; return }
        try {
            val s = Api.fetch("api/auth/status", Status.serializer())
            status = s
            Prefs.userEmail = s.user?.email ?: ""
            login = if (s.user != null) Login.LOGGED_IN else Login.LOGGED_OUT
        } catch (e: ApiException.Unauthorized) {
            login = Login.LOGGED_OUT
        } catch (e: Exception) {
            // Offline: keep the previous session so the cached plan stays visible.
            login = if (Prefs.sessionCookie != null) Login.LOGGED_IN else Login.LOGGED_OUT
        }
    }

    /** Reads the public part of the status before logging in (which methods the server offers). */
    suspend fun probe(serverUrl: String): Status {
        Prefs.serverUrl = serverUrl
        return Api.fetch("api/auth/status", Status.serializer())
    }

    suspend fun demoLogin() {
        Api.post("api/auth/demo", OkResponse.serializer())
        restore()
    }

    suspend fun caldavLogin(serverUrl: String?, username: String, password: String) {
        val body = ApiJson.encodeToJsonElement(
            CaldavLoginBody.serializer(),
            CaldavLoginBody(serverUrl?.ifBlank { null }, username, password),
        )
        Api.post("api/auth/caldav", OkResponse.serializer(), body)
        restore()
    }

    /** Google sign-in runs in a Custom Tab against the backend's OAuth route. */
    fun googleAuthUrl(): String = Api.url("api/auth/google").toString()

    suspend fun logout() {
        runCatching { Api.send("POST", "api/auth/logout") }
        Prefs.signOut()
        DiskCache.clear()
        Art.clear()
        status = Status()
        login = Login.LOGGED_OUT
    }

    /** Called from the 401 collector. */
    fun expire() {
        Prefs.sessionCookie = null
        login = Login.LOGGED_OUT
    }
}

/** Writes against the backend. Reads go through [Resource] so they get the offline fallback. */
object Repo {
    suspend fun shiftTypes(): List<ShiftType> =
        Api.fetch("api/shift-types", kotlinx.serialization.builtins.ListSerializer(ShiftType.serializer()))

    suspend fun shifts(from: LocalDate, to: LocalDate): List<Shift> = Api.fetch(
        "api/shifts",
        kotlinx.serialization.builtins.ListSerializer(Shift.serializer()),
        mapOf("from" to Format.iso(from), "to" to Format.iso(to)),
    )

    suspend fun createShift(shiftTypeId: String, date: LocalDate): Shift {
        val body = ApiJson.encodeToJsonElement(
            CreateShiftBody.serializer(),
            CreateShiftBody(shiftTypeId, Format.iso(date)),
        )
        return Api.post("api/shifts", Shift.serializer(), body)
    }

    suspend fun moveShift(id: String, date: LocalDate): Shift {
        val body = ApiJson.encodeToJsonElement(MoveShiftBody.serializer(), MoveShiftBody(Format.iso(date)))
        return Api.decode(Api.send("PATCH", "api/shifts/$id", body = body), Shift.serializer())
    }

    suspend fun deleteShift(id: String) { Api.send("DELETE", "api/shifts/$id") }

    suspend fun createType(body: ShiftTypeBody): ShiftType =
        Api.post("api/shift-types", ShiftType.serializer(), ApiJson.encodeToJsonElement(ShiftTypeBody.serializer(), body))

    suspend fun updateType(id: String, body: ShiftTypeBody): ShiftType = Api.decode(
        Api.send("PATCH", "api/shift-types/$id", body = ApiJson.encodeToJsonElement(ShiftTypeBody.serializer(), body)),
        ShiftType.serializer(),
    )

    suspend fun deleteType(id: String) { Api.send("DELETE", "api/shift-types/$id") }

    /** Server-side illustration; needs OPENAI_API_KEY on the backend. Takes a while. */
    suspend fun generateImage(id: String): ShiftType =
        Api.post("api/shift-types/$id/generate-image", ShiftType.serializer())

    suspend fun calendars(): CalendarList = Api.fetch("api/calendars", CalendarList.serializer())

    suspend fun selectCalendar(id: String) {
        val body: JsonElement = ApiJson.encodeToJsonElement(SettingsBody.serializer(), SettingsBody(id))
        Api.send("PUT", "api/settings", body = body)
    }

    suspend fun resync() { Api.send("POST", "api/calendar/resync") }
}
