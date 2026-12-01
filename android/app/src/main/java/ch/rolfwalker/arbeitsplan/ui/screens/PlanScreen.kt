package ch.rolfwalker.arbeitsplan.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ch.rolfwalker.arbeitsplan.core.Format
import ch.rolfwalker.arbeitsplan.core.OnResume
import ch.rolfwalker.arbeitsplan.core.Repo
import ch.rolfwalker.arbeitsplan.notify.Reminders
import ch.rolfwalker.arbeitsplan.ui.ShiftArt
import ch.rolfwalker.arbeitsplan.ui.ShiftCodeChip
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val BACK_WEEKS = 8
private const val FORWARD_WEEKS = 36

/**
 * Pick a shift type below, then tap the days. Same idea as the PWA's "Einteilen":
 * one tap replaces whatever is on that day.
 */
@Composable
fun PlanScreen(focus: LocalDate?) {
    val firstWeek = remember { Format.weekStart(focus ?: Format.today()).minusWeeks(BACK_WEEKS.toLong()) }
    val count = BACK_WEEKS + FORWARD_WEEKS + 1
    val plan = rememberPlan(firstWeek, firstWeek.plusWeeks(count.toLong()))
    val pager = rememberPagerState(initialPage = BACK_WEEKS) { count }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    var picked by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    OnResume(Unit) { plan.load() }

    val current by remember {
        androidx.compose.runtime.derivedStateOf { firstWeek.plusWeeks(pager.currentPage.toLong()) }
    }

    fun act(block: suspend () -> Unit) {
        busy = true
        scope.launch {
            try {
                block()
                plan.load()
                Reminders.refresh(context)
                message = null
            } catch (e: Exception) {
                message = e.message ?: "Fehler"
            } finally {
                busy = false
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Text(
            Format.weekTitle(current),
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            fontWeight = FontWeight.Bold,
        )
        message?.let {
            Text(it, Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
        }

        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            val start = firstWeek.plusWeeks(page.toLong())
            Column(
                Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Format.weekDays(start).forEach { day ->
                    val shift = plan.on(day).firstOrNull()
                    Card(
                        Modifier.fillMaxWidth().weight(1f).alpha(if (busy) 0.6f else 1f).clickable(enabled = !busy) {
                            val typeId = picked
                            if (typeId == null) {
                                message = "Zuerst unten eine Schichtart antippen"
                            } else {
                                act {
                                    plan.on(day).forEach { Repo.deleteShift(it.id) }
                                    Repo.createShift(typeId, day)
                                }
                            }
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = if (day == Format.today()) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer,
                        ),
                    ) {
                        Row(Modifier.fillMaxSize().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            ShiftArt(shift?.shiftType, Modifier.size(48.dp), corner = 12)
                            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                Text(
                                    "${Format.weekdayShort(day)} ${day.dayOfMonth}.",
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    shift?.shiftType?.let { Format.timeRange(it) } ?: "frei",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 13.sp,
                                )
                            }
                            if (shift != null) {
                                IconButton(enabled = !busy, onClick = { act { Repo.deleteShift(shift.id) } }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Schicht löschen")
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            plan.types.value.orEmpty().forEach { type ->
                val on = picked == type.id
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ShiftCodeChip(
                        type,
                        Modifier.clickable { picked = if (on) null else type.id },
                    )
                    if (on) {
                        Text("gewählt", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
