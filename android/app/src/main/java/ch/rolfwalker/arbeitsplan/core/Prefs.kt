package ch.rolfwalker.arbeitsplan.core

import android.content.Context
import android.content.SharedPreferences

/**
 * App settings and credentials. Widgets, workers and the alarm receiver run in the same process
 * and read the same file, so the session cookie is shared.
 */
object Prefs {
    private lateinit var sp: SharedPreferences

    fun init(context: Context) {
        if (!::sp.isInitialized) sp = context.applicationContext.getSharedPreferences("arbeitsplan", Context.MODE_PRIVATE)
    }

    /** Address of the self-hosted backend, e.g. https://arbeitsplan.example.ch */
    var serverUrl: String
        get() = sp.getString("server-url", "") ?: ""
        set(v) = sp.edit().putString("server-url", v.trim().trimEnd('/')).apply()

    var sessionCookie: String?
        get() = sp.getString("session-cookie", null)
        set(v) = sp.edit().apply { if (v == null) remove("session-cookie") else putString("session-cookie", v) }.apply()

    var userEmail: String
        get() = sp.getString("user-email", "") ?: ""
        set(v) = sp.edit().putString("user-email", v).apply()

    /** "system" | "light" | "dark" */
    var theme: String
        get() = sp.getString("theme", "system") ?: "system"
        set(v) = sp.edit().putString("theme", v).apply()

    /** Reminder on the evening before a shift. */
    var remindDayBefore: Boolean
        get() = sp.getBoolean("remind-day-before", true)
        set(v) = sp.edit().putBoolean("remind-day-before", v).apply()

    /** Hour of the day-before reminder (backend default is 18:00). */
    var remindHour: Int
        get() = sp.getInt("remind-hour", 18)
        set(v) = sp.edit().putInt("remind-hour", v).apply()

    /** Reminder shortly before the shift starts. */
    var remindBeforeStart: Boolean
        get() = sp.getBoolean("remind-before-start", false)
        set(v) = sp.edit().putBoolean("remind-before-start", v).apply()

    /** Minutes before the start time for that second reminder. */
    var remindLeadMinutes: Int
        get() = sp.getInt("remind-lead", 60)
        set(v) = sp.edit().putInt("remind-lead", v).apply()

    /** Last plan the widgets and reminders were built from (JSON list of Shift). */
    var cachedPlan: String?
        get() = sp.getString("cached-plan", null)
        set(v) = sp.edit().apply { if (v == null) remove("cached-plan") else putString("cached-plan", v) }.apply()

    fun signOut() {
        sessionCookie = null
        userEmail = ""
        cachedPlan = null
    }
}
