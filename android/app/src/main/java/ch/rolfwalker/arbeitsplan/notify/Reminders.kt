package ch.rolfwalker.arbeitsplan.notify

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import ch.rolfwalker.arbeitsplan.core.Api
import ch.rolfwalker.arbeitsplan.core.ApiJson
import ch.rolfwalker.arbeitsplan.core.Format
import ch.rolfwalker.arbeitsplan.core.Prefs
import ch.rolfwalker.arbeitsplan.core.Repo
import ch.rolfwalker.arbeitsplan.core.Shift
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * Reminders run on the device, not through a push service: the plan is already here, so an
 * alarm is both simpler and more reliable than Web Push was in the PWA.
 */
object Reminders {
    const val CHANNEL = "shifts"
    private const val WORK = "plan-sync"

    fun createChannels(context: Context) {
        val mgr = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(CHANNEL, "Schichten", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Erinnerung am Vortag und vor Dienstbeginn"
        }
        mgr.createNotificationChannel(channel)
    }

    /** Keeps the cached plan fresh so widgets and alarms have something to work with. */
    fun schedulePeriodicSync(context: Context) {
        val request = PeriodicWorkRequestBuilder<PlanSyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Reloads the plan and re-arms the next alarm. Safe to call often. */
    fun refresh(context: Context) {
        val app = context.applicationContext
        scope.launch {
            runCatching { syncPlan() }
            scheduleNext(app)
        }
    }

    /** Pulls the coming weeks into [Prefs.cachedPlan]. */
    suspend fun syncPlan(): List<Shift> {
        if (!Api.isConfigured || Prefs.sessionCookie == null) return cachedPlan()
        val today = Format.today()
        val shifts = Repo.shifts(today.minusDays(1), today.plusDays(45))
        Prefs.cachedPlan = ApiJson.encodeToString(ListSerializer(Shift.serializer()), shifts)
        return shifts
    }

    fun cachedPlan(): List<Shift> = Prefs.cachedPlan?.let {
        runCatching { ApiJson.decodeFromString(ListSerializer(Shift.serializer()), it) }.getOrNull()
    } ?: emptyList()

    fun shiftOn(date: LocalDate): Shift? {
        val key = Format.iso(date)
        return cachedPlan().firstOrNull { it.date == key }
    }

    /** The next shift from today on, for the widget. */
    fun nextShift(): Shift? {
        val today = Format.iso(Format.today())
        return cachedPlan().filter { it.date >= today }.minByOrNull { it.date }
    }

    /**
     * Arms a single exact alarm for the next due reminder. The receiver fires the notification
     * and then arms the one after it, so only one alarm is ever outstanding.
     */
    fun scheduleNext(context: Context) {
        val mgr = context.getSystemService(AlarmManager::class.java) ?: return
        val now = LocalDateTime.now(Format.zone)
        val next = upcoming(now).minByOrNull { it.at } ?: return

        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(AlarmReceiver.EXTRA_DATE, Format.iso(next.date))
            putExtra(AlarmReceiver.EXTRA_KIND, next.kind)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val millis = next.at.atZone(Format.zone).toInstant().toEpochMilli()

        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || mgr.canScheduleExactAlarms()
        if (canExact) {
            mgr.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending)
        } else {
            mgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending)
        }
    }

    data class Due(val at: LocalDateTime, val date: LocalDate, val kind: String)

    /** Every reminder still ahead of [now], for the shifts we know about. */
    fun upcoming(now: LocalDateTime): List<Due> {
        val out = mutableListOf<Due>()
        for (shift in cachedPlan()) {
            val date = Format.parse(shift.date) ?: continue
            if (Prefs.remindDayBefore) {
                val at = date.minusDays(1).atTime(Prefs.remindHour, 0)
                if (at.isAfter(now)) out += Due(at, date, AlarmReceiver.KIND_DAY_BEFORE)
            }
            if (Prefs.remindBeforeStart && !shift.shiftType.allDay) {
                Format.localTime(shift.shiftType.startTime)?.let { start ->
                    val at = date.atTime(start).minusMinutes(Prefs.remindLeadMinutes.toLong())
                    if (at.isAfter(now)) out += Due(at, date, AlarmReceiver.KIND_BEFORE_START)
                }
            }
        }
        return out
    }
}
