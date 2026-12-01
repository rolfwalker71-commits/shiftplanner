package ch.rolfwalker.arbeitsplan.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

/** Dates, times and work maths. Port of frontend/src/lib/dates.ts (de-CH, Europe/Zurich). */
object Format {
    val locale: Locale = Locale.forLanguageTag("de-CH")
    val zone: java.time.ZoneId = java.time.ZoneId.of("Europe/Zurich")

    private val isoFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val dayFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")
    private val shortDayFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.")
    private val monthFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")

    fun today(): LocalDate = LocalDate.now(zone)

    /** "2026-11-23" – the key the backend uses. */
    fun iso(date: LocalDate): String = date.format(isoFmt)

    fun parse(iso: String): LocalDate? = runCatching { LocalDate.parse(iso, isoFmt) }.getOrNull()

    fun date(date: LocalDate): String = date.format(dayFmt)

    fun dateShort(date: LocalDate): String = date.format(shortDayFmt)

    fun monthTitle(date: LocalDate): String = date.format(monthFmt.withLocale(locale))

    fun weekdayShort(date: LocalDate): String =
        date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).trimEnd('.')

    fun weekdayLong(date: LocalDate): String = date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)

    /** Monday of the week that [date] falls in. */
    fun weekStart(date: LocalDate): LocalDate = date.with(DayOfWeek.MONDAY)

    fun weekDays(start: LocalDate): List<LocalDate> = (0..6).map { weekStart(start).plusDays(it.toLong()) }

    fun weekNumber(date: LocalDate): Int = date.get(WeekFields.ISO.weekOfWeekBasedYear())

    fun weekTitle(start: LocalDate): String {
        val days = weekDays(start)
        return "KW ${weekNumber(days[0])} · ${dateShort(days[0])}–${date(days[6])}"
    }

    /** All day cells of the month grid, Monday-first, including the leading and trailing days. */
    fun monthGrid(anchor: LocalDate): List<LocalDate> {
        val first = anchor.withDayOfMonth(1)
        val start = weekStart(first)
        val last = anchor.withDayOfMonth(anchor.lengthOfMonth())
        val end = weekStart(last).plusDays(6)
        val out = mutableListOf<LocalDate>()
        var d = start
        while (!d.isAfter(end)) { out += d; d = d.plusDays(1) }
        return out
    }

    fun monthDays(anchor: LocalDate): List<LocalDate> =
        (1..anchor.lengthOfMonth()).map { anchor.withDayOfMonth(it) }

    /** "06:30" from whatever the backend stored; null when there is nothing usable. */
    fun time(value: String?): String? {
        val t = value?.trim().orEmpty()
        if (t.isEmpty()) return null
        val m = Regex("^(\\d{1,2})[:.]?(\\d{2})$").find(t) ?: return null
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: return null
        if (h > 23 || min > 59) return null
        return "%02d:%02d".format(h, min)
    }

    fun localTime(value: String?): LocalTime? = time(value)?.let { runCatching { LocalTime.parse(it) }.getOrNull() }

    /** "06:30–15:00" or "ganztags". */
    fun timeRange(type: ShiftType): String {
        if (type.allDay) return "ganztags"
        val s = time(type.startTime)
        val e = time(type.endTime)
        return when {
            s != null && e != null -> "$s–$e"
            s != null -> "ab $s"
            else -> "ohne Zeit"
        }
    }

    /** Net working time in minutes, nights across midnight included. */
    fun netMinutes(type: ShiftType): Int? {
        if (type.allDay) return null
        val s = localTime(type.startTime) ?: return null
        val e = localTime(type.endTime) ?: return null
        var minutes = (e.toSecondOfDay() - s.toSecondOfDay()) / 60
        if (minutes <= 0) minutes += 24 * 60
        return (minutes - type.breakMinutes).coerceAtLeast(0)
    }

    /** "7 h 45" for the net time, null when the type has no times. */
    fun netHours(type: ShiftType): String? {
        val m = netMinutes(type) ?: return null
        val h = m / 60
        val rest = m % 60
        return if (rest == 0) "$h h" else "$h h $rest"
    }

    /** One line with range, break and net time, as on the day screen. */
    fun workFacts(type: ShiftType): String {
        if (type.allDay) return "ganztags"
        val parts = mutableListOf(timeRange(type))
        if (type.breakMinutes > 0) parts += "Pause ${type.breakMinutes} Min"
        netHours(type)?.let { parts += "Netto $it" }
        return parts.joinToString(" · ")
    }

    /** Colour of a shift type as an ARGB int; falls back to the app accent. */
    fun color(hex: String?, fallback: Int): Int {
        val h = hex?.trim()?.removePrefix("#") ?: return fallback
        val v = when (h.length) {
            6 -> h
            3 -> h.map { "$it$it" }.joinToString("")
            else -> return fallback
        }
        return runCatching { (0xFF000000L or v.toLong(16)).toInt() }.getOrDefault(fallback)
    }
}
