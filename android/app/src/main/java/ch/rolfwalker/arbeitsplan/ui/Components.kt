package ch.rolfwalker.arbeitsplan.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import ch.rolfwalker.arbeitsplan.core.ShiftType
import java.time.LocalDate

/** Small round swatch in the colour of a shift type. */
@Composable
fun ShiftDot(type: ShiftType, size: Int = 10) {
    Box(Modifier.size(size.dp).clip(RoundedCornerShape(50)).background(Tok.shift(type.color)))
}

/** The code of a shift on its own colour, as in the web app's plan chips. */
@Composable
fun ShiftCodeChip(type: ShiftType, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(50)).background(Tok.shift(type.color)).padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(type.code, color = Tok.onShift(), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
    }
}

/** Square illustration of a shift type; falls back to the code on its colour. */
@Composable
fun ShiftArt(type: ShiftType?, modifier: Modifier = Modifier, corner: Int = 16) {
    val shape = RoundedCornerShape(corner.dp)
    Box(modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
        val url = type?.imageUrl
        when {
            url != null -> AsyncImage(
                model = url,
                contentDescription = type.code,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            type != null -> Box(Modifier.fillMaxSize().background(Tok.shift(type.color)), contentAlignment = Alignment.Center) {
                Text(type.code, color = Tok.onShift(), fontWeight = FontWeight.ExtraBold)
            }
            else -> Text("–", color = Tok.fg3)
        }
    }
}

/** Big photo card with the weekday, the date and the shift name, like the PWA's day view. */
@Composable
fun ShiftPhotoCard(date: LocalDate, type: ShiftType?, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Box(Modifier.fillMaxSize()) {
            if (type?.imageUrl != null) {
                AsyncImage(
                    model = type.imageUrl,
                    contentDescription = type.code,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Keine Schicht", color = Tok.fg3, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
            // Date plate, top left
            Column(
                Modifier.padding(12.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.78f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(Format.weekdayLong(date), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Text(Format.date(date), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            }
            if (type != null) {
                Box(
                    Modifier.align(Alignment.BottomCenter).padding(12.dp).fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.78f))
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val label = if (type.name.isNotBlank() && !type.name.equals(type.code, true)) {
                        "${type.code} · ${type.name}"
                    } else {
                        type.code
                    }
                    Text(label, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
fun Loading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@Composable
fun EmptyHint(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Tok.fg2, textAlign = TextAlign.Center)
    }
}

/** One line of facts about a shift: times, break, net hours. */
@Composable
fun ShiftFacts(type: ShiftType?, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            type?.let { Format.workFacts(it) } ?: "Keine Schicht",
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
        )
    }
}

@Composable
fun SquareArt(type: ShiftType?, modifier: Modifier = Modifier) {
    ShiftArt(type, modifier.aspectRatio(1f))
}
