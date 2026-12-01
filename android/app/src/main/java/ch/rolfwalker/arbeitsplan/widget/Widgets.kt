package ch.rolfwalker.arbeitsplan.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.action.actionStartActivity
import android.content.Intent
import androidx.core.net.toUri
import ch.rolfwalker.arbeitsplan.ArbeitsplanApp
import ch.rolfwalker.arbeitsplan.core.Art
import ch.rolfwalker.arbeitsplan.core.Format
import ch.rolfwalker.arbeitsplan.core.Shift
import ch.rolfwalker.arbeitsplan.notify.Reminders
import ch.rolfwalker.arbeitsplan.ui.MainActivity
import java.time.LocalDate

object ShiftWidgets {
    suspend fun updateAll(context: Context) {
        TodayWidget().updateAll(context)
        WeekWidget().updateAll(context)
    }
}

private fun openDay(context: Context, date: LocalDate) = actionStartActivity(
    Intent(context, MainActivity::class.java)
        .setAction(Intent.ACTION_VIEW)
        .setData("arbeitsplan://tag/${Format.iso(date)}".toUri()),
)

/** The next shift with its illustration, code and working time. */
class TodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        ArbeitsplanApp.ensureInit(context)
        runCatching { Reminders.syncPlan() }
        val today = Format.today()
        val shift = Reminders.shiftOn(today) ?: Reminders.nextShift()
        val bitmap = shift?.shiftType?.let { runCatching { Art.get(it) }.getOrNull() }

        provideContent {
            GlanceTheme {
                Box(
                    GlanceModifier.fillMaxSize()
                        .background(GlanceTheme.colors.widgetBackground)
                        .cornerRadius(18.dp)
                        .clickable(openDay(context, Format.parse(shift?.date ?: "") ?: today)),
                ) {
                    if (bitmap != null) {
                        Image(
                            provider = ImageProvider(bitmap),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = GlanceModifier.fillMaxSize(),
                        )
                    }
                    Column(
                        GlanceModifier.fillMaxSize().padding(8.dp),
                        verticalAlignment = Alignment.Vertical.Bottom,
                    ) {
                        val date = Format.parse(shift?.date ?: "")
                        Text(
                            text = when {
                                shift == null -> "Frei"
                                date == today -> "Heute"
                                date != null -> "${Format.weekdayShort(date)} ${Format.dateShort(date)}"
                                else -> ""
                            },
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurface,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                        Text(
                            text = shift?.shiftType?.code ?: "–",
                            style = TextStyle(
                                color = GlanceTheme.colors.onSurface,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                        shift?.shiftType?.let {
                            Text(
                                text = Format.timeRange(it),
                                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 12.sp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Seven columns, one per day of the current week. */
class WeekWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        ArbeitsplanApp.ensureInit(context)
        runCatching { Reminders.syncPlan() }
        val days = Format.weekDays(Format.today())
        val plan = days.map { it to Reminders.shiftOn(it) }

        provideContent {
            GlanceTheme {
                Column(
                    GlanceModifier.fillMaxSize()
                        .background(GlanceTheme.colors.widgetBackground)
                        .cornerRadius(18.dp)
                        .padding(8.dp),
                ) {
                    Text(
                        text = Format.weekTitle(days.first()),
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Row(GlanceModifier.fillMaxWidth().padding(top = 6.dp)) {
                        plan.forEach { (day, shift) ->
                            DayColumn(context, day, shift, GlanceModifier.defaultWeight())
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun DayColumn(context: Context, day: LocalDate, shift: Shift?, modifier: GlanceModifier) {
        val today = day == Format.today()
        Column(
            modifier.padding(horizontal = 2.dp).clickable(openDay(context, day)),
            horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
        ) {
            Text(
                text = Format.weekdayShort(day),
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                    fontWeight = if (today) FontWeight.Bold else FontWeight.Normal,
                ),
            )
            Box(
                GlanceModifier.size(28.dp).cornerRadius(8.dp).background(
                    shift?.shiftType?.let { Color(Format.color(it.color, 0xFFE8A87C.toInt())) }
                        ?: Color(0x00000000),
                ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = shift?.shiftType?.code ?: "·",
                    style = TextStyle(
                        color = androidx.glance.unit.ColorProvider(Color(0xFF11151C)),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    ),
                )
            }
        }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget get() = TodayWidget()
}

class WeekWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget get() = WeekWidget()
}
