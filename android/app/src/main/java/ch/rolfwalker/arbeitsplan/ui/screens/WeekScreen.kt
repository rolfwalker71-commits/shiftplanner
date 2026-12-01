package ch.rolfwalker.arbeitsplan.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ch.rolfwalker.arbeitsplan.core.Format
import ch.rolfwalker.arbeitsplan.core.OnResume
import ch.rolfwalker.arbeitsplan.ui.ShiftArt
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private const val BACK_WEEKS = 16
private const val FORWARD_WEEKS = 36

/** Seven rows per page, swipe for the next week. */
@Composable
fun WeekScreen(onOpenDay: (LocalDate) -> Unit) {
    val firstWeek = remember { Format.weekStart(Format.today()).minusWeeks(BACK_WEEKS.toLong()) }
    val count = BACK_WEEKS + FORWARD_WEEKS + 1
    val plan = rememberPlan(firstWeek, firstWeek.plusWeeks(count.toLong()))
    val pager = rememberPagerState(initialPage = BACK_WEEKS) { count }

    OnResume(Unit) { plan.load() }

    val current by remember {
        androidx.compose.runtime.derivedStateOf { firstWeek.plusWeeks(pager.currentPage.toLong()) }
    }

    Column(Modifier.fillMaxSize()) {
        Text(
            Format.weekTitle(current),
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            fontWeight = FontWeight.Bold,
        )
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            val start = firstWeek.plusWeeks(page.toLong())
            Column(
                Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Format.weekDays(start).forEach { day ->
                    WeekRow(day, plan, Modifier.weight(1f), onOpenDay)
                }
            }
        }
    }
}

@Composable
private fun WeekRow(day: LocalDate, plan: PlanData, modifier: Modifier, onOpen: (LocalDate) -> Unit) {
    val type = plan.type(day)
    val today = day == Format.today()
    Card(
        modifier.fillMaxWidth().clickable { onOpen(day) },
        colors = CardDefaults.cardColors(
            containerColor = if (today) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Row(Modifier.fillMaxSize().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ShiftArt(type, Modifier.size(52.dp), corner = 12)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(
                    "${Format.weekdayShort(day)} ${day.dayOfMonth}.",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
                Text(
                    type?.let { Format.timeRange(it) } ?: "Frei",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            }
            if (type != null) {
                Text(type.code, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
            }
        }
    }
}
