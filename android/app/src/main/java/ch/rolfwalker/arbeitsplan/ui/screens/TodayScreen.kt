package ch.rolfwalker.arbeitsplan.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ch.rolfwalker.arbeitsplan.core.Format
import ch.rolfwalker.arbeitsplan.core.OnResume
import ch.rolfwalker.arbeitsplan.core.Repo
import ch.rolfwalker.arbeitsplan.ui.ShiftFacts
import ch.rolfwalker.arbeitsplan.ui.ShiftPhotoCard
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val BACK_DAYS = 60
private const val FORWARD_DAYS = 180

/** Swipe through the days, one photo card each - the PWA's "Tag" view. */
@Composable
fun TodayScreen(focus: LocalDate?, onFocusHandled: () -> Unit) {
    val first = remember { Format.today().minusDays(BACK_DAYS.toLong()) }
    val count = BACK_DAYS + FORWARD_DAYS + 1
    val plan = rememberPlan(first, first.plusDays((count - 1).toLong()))
    val scope = rememberCoroutineScope()

    val startPage = remember(focus) {
        val target = focus ?: Format.today()
        java.time.temporal.ChronoUnit.DAYS.between(first, target).toInt().coerceIn(0, count - 1)
    }
    val pager = rememberPagerState(initialPage = startPage) { count }

    OnResume(Unit) { plan.load() }

    LaunchedEffect(focus) {
        if (focus != null) {
            pager.scrollToPage(startPage)
            onFocusHandled()
        }
    }

    val current by remember { derivedDate(pager, first) }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            val date = first.plusDays(page.toLong())
            ShiftPhotoCard(date, plan.type(date), Modifier.fillMaxSize().padding(vertical = 8.dp))
        }

        val type = plan.type(current)
        val tomorrow = plan.type(current.plusDays(1))
        Card(
            Modifier.fillMaxWidth().padding(bottom = 10.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ShiftFacts(type)
                Text(
                    "Morgen: " + (tomorrow?.let { t ->
                        if (t.allDay || Format.time(t.startTime) == null) t.code
                        else "${t.code} · ${Format.time(t.startTime)}"
                    } ?: "frei"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (plan.on(current).isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val shift = plan.on(current).first()
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    runCatching { Repo.deleteShift(shift.id) }
                                    plan.load()
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("Löschen") }
                    }
                } else {
                    Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
                        Text("Unter Einteilen eine Schicht legen")
                    }
                }
            }
        }
    }
}

/** Current page as a date, without recomposing the pager on every pixel of the swipe. */
private fun derivedDate(
    pager: androidx.compose.foundation.pager.PagerState,
    first: LocalDate,
) = androidx.compose.runtime.derivedStateOf { first.plusDays(pager.currentPage.toLong()) }
