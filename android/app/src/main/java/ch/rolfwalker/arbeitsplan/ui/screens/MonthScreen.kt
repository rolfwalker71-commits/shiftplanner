package ch.rolfwalker.arbeitsplan.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import ch.rolfwalker.arbeitsplan.core.Format
import ch.rolfwalker.arbeitsplan.core.OnResume
import ch.rolfwalker.arbeitsplan.ui.Tok
import java.time.LocalDate

/** The month as a seven-column grid, like the desktop calendar of the web app. */
@Composable
fun MonthScreen(onOpenDay: (LocalDate) -> Unit) {
    var anchor by remember { mutableStateOf(Format.today().withDayOfMonth(1)) }
    val grid = remember(anchor) { Format.monthGrid(anchor) }
    val plan = rememberPlan(grid.first(), grid.last())

    OnResume(anchor) { plan.load() }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = { anchor = anchor.minusMonths(1) }) {
                Icon(Icons.Filled.ChevronLeft, contentDescription = "Vorheriger Monat")
            }
            Text(Format.monthTitle(anchor), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            IconButton(onClick = { anchor = anchor.plusMonths(1) }) {
                Icon(Icons.Filled.ChevronRight, contentDescription = "Nächster Monat")
            }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So").forEach {
                Text(
                    it,
                    Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(7),
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(grid) { day -> DayCell(day, anchor, plan, onOpenDay) }
        }
    }
}

@Composable
private fun DayCell(day: LocalDate, anchor: LocalDate, plan: PlanData, onOpen: (LocalDate) -> Unit) {
    val type = plan.type(day)
    val outside = day.monthValue != anchor.monthValue
    val today = day == Format.today()
    val shape = RoundedCornerShape(12.dp)

    Box(
        Modifier.aspectRatio(0.82f)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .then(if (today) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .clickable { onOpen(day) },
    ) {
        type?.imageUrl?.let {
            AsyncImage(
                model = it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(
            day.dayOfMonth.toString(),
            Modifier.align(Alignment.TopStart)
                .padding(3.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                .padding(horizontal = 4.dp, vertical = 1.dp),
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (outside) Tok.fg3 else MaterialTheme.colorScheme.onSurface,
        )
        type?.let {
            Text(
                it.code,
                Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
    }
}
