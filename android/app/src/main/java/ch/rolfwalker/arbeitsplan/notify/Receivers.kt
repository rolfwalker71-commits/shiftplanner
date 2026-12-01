package ch.rolfwalker.arbeitsplan.notify

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import ch.rolfwalker.arbeitsplan.ArbeitsplanApp
import ch.rolfwalker.arbeitsplan.R
import ch.rolfwalker.arbeitsplan.core.Art
import ch.rolfwalker.arbeitsplan.core.Format
import ch.rolfwalker.arbeitsplan.core.Shift
import ch.rolfwalker.arbeitsplan.widget.ShiftWidgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

/** Fires the due reminder, then arms the next one. */
class AlarmReceiver : BroadcastReceiver() {
    companion object {
        const val EXTRA_DATE = "date"
        const val EXTRA_KIND = "kind"
        const val KIND_DAY_BEFORE = "day_before"
        const val KIND_BEFORE_START = "before_start"
    }

    override fun onReceive(context: Context, intent: Intent) {
        ArbeitsplanApp.ensureInit(context)
        val iso = intent.getStringExtra(EXTRA_DATE) ?: return
        val kind = intent.getStringExtra(EXTRA_KIND) ?: KIND_DAY_BEFORE
        val date = Format.parse(iso) ?: return
        val shift = Reminders.shiftOn(date)

        if (shift != null) notify(context, shift, kind)
        Reminders.scheduleNext(context)
    }

    private fun notify(context: Context, shift: Shift, kind: String) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        val type = shift.shiftType
        val date = Format.parse(shift.date)
        val title = when (kind) {
            KIND_BEFORE_START -> "Dienstbeginn ${Format.time(type.startTime) ?: ""}".trim()
            else -> "Morgen: ${type.code}"
        }
        val text = buildString {
            date?.let { append(Format.weekdayLong(it)).append(", ") }
            append(Format.workFacts(type))
        }

        val open = PendingIntent.getActivity(
            context,
            shift.date.hashCode(),
            Intent(Intent.ACTION_VIEW, "arbeitsplan://tag/${shift.date}".toUri()).setPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val art = runCatching { runBlocking { Art.get(type) } }.getOrNull()

        val builder = NotificationCompat.Builder(context, Reminders.CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_shift)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
        art?.let { builder.setLargeIcon(it) }

        NotificationManagerCompat.from(context).notify(shift.date.hashCode(), builder.build())
    }
}

/** After a restart or an app update the alarms are gone - arm them again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ArbeitsplanApp.ensureInit(context)
        Reminders.scheduleNext(context)
        Reminders.schedulePeriodicSync(context)
    }
}

/** Safety net: refreshes the cached plan, the alarms and the widgets. */
class PlanSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        ArbeitsplanApp.ensureInit(applicationContext)
        return try {
            Reminders.syncPlan()
            withContext(Dispatchers.Main) { Reminders.scheduleNext(applicationContext) }
            ShiftWidgets.updateAll(applicationContext)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
