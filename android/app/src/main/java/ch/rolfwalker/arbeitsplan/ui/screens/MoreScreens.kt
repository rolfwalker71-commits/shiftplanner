package ch.rolfwalker.arbeitsplan.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ch.rolfwalker.arbeitsplan.core.AppState
import ch.rolfwalker.arbeitsplan.core.CalendarEntry
import ch.rolfwalker.arbeitsplan.core.Prefs
import ch.rolfwalker.arbeitsplan.core.Repo
import ch.rolfwalker.arbeitsplan.notify.Reminders
import kotlinx.coroutines.launch

private enum class MorePage { ROOT, TYPES, SETTINGS, HELP }

@Composable
fun MoreScreen() {
    var page by remember { mutableStateOf(MorePage.ROOT) }

    when (page) {
        MorePage.ROOT -> MoreRoot(onOpen = { page = it })
        MorePage.TYPES -> SubPage("Schichtarten", { page = MorePage.ROOT }) { ShiftTypesScreen() }
        MorePage.SETTINGS -> SubPage("Einstellungen", { page = MorePage.ROOT }) { SettingsScreen() }
        MorePage.HELP -> SubPage("Hilfe", { page = MorePage.ROOT }) { HelpScreen() }
    }
}

@Composable
private fun SubPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
            }
            Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        content()
    }
}

@Composable
private fun MoreRoot(onOpen: (MorePage) -> Unit) {
    val scope = rememberCoroutineScope()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Konto", fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
        AppState.status.user?.let {
            Text(it.email, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        MoreRow("Schichtarten", "Codes, Zeiten und Bilder") { onOpen(MorePage.TYPES) }
        MoreRow("Einstellungen", "Server, Kalender, Erinnerungen, Darstellung") { onOpen(MorePage.SETTINGS) }
        MoreRow("Hilfe", "Kurztour und Tipps") { onOpen(MorePage.HELP) }

        OutlinedButton(
            onClick = { scope.launch { AppState.logout() } },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        ) { Text("Abmelden") }
    }
}

@Composable
private fun MoreRow(title: String, subtitle: String, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen() {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var dayBefore by remember { mutableStateOf(Prefs.remindDayBefore) }
    var beforeStart by remember { mutableStateOf(Prefs.remindBeforeStart) }
    var lead by remember { mutableStateOf(Prefs.remindLeadMinutes.toString()) }
    var theme by remember { mutableStateOf(Prefs.theme) }
    var calendars by remember { mutableStateOf<List<CalendarEntry>>(emptyList()) }
    var selected by remember { mutableStateOf(AppState.status.user?.selectedCalendarId ?: "") }
    var expanded by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        runCatching { Repo.calendars() }.getOrNull()?.let {
            calendars = it.items
            it.selectedCalendarId?.let { id -> selected = id }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Erinnerungen", fontWeight = FontWeight.Bold)
                Text(
                    "Die App erinnert selbst, ohne Push-Dienst. Dafür muss sie ab und zu laufen dürfen.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = dayBefore, onCheckedChange = {
                        dayBefore = it
                        Prefs.remindDayBefore = it
                        Reminders.refresh(context)
                    })
                    Text("Am Vortag um ${Prefs.remindHour}:00 Uhr")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = beforeStart, onCheckedChange = {
                        beforeStart = it
                        Prefs.remindBeforeStart = it
                        Reminders.refresh(context)
                    })
                    Text("Vor Dienstbeginn")
                }
                if (beforeStart) {
                    OutlinedTextField(
                        value = lead,
                        onValueChange = {
                            lead = it.filter { c -> c.isDigit() }.take(3)
                            lead.toIntOrNull()?.let { m ->
                                Prefs.remindLeadMinutes = m
                                Reminders.refresh(context)
                            }
                        },
                        label = { Text("Minuten vorher") },
                        singleLine = true,
                    )
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Zielkalender", fontWeight = FontWeight.Bold)
                Text(
                    "Der Server legt die Schichten in diesem Kalender ab. Wer den Kalender bei Google " +
                        "oder beim CalDAV-Anbieter freigibt, teilt damit den ganzen Plan.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                    OutlinedTextField(
                        value = calendars.firstOrNull { it.id == selected }?.summary ?: "Kein Kalender",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Kalender") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.menuAnchor(
                            androidx.compose.material3.MenuAnchorType.PrimaryNotEditable,
                        ).fillMaxWidth(),
                    )
                    androidx.compose.material3.ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                    ) {
                        calendars.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.summary) },
                                onClick = {
                                    selected = c.id
                                    expanded = false
                                    scope.launch {
                                        runCatching { Repo.selectCalendar(c.id) }
                                            .onSuccess { message = "Gespeichert" }
                                            .onFailure { message = it.message }
                                    }
                                },
                            )
                        }
                    }
                }
                TextButton(onClick = {
                    scope.launch {
                        runCatching { Repo.resync() }
                            .onSuccess { message = "Kalender neu abgeglichen" }
                            .onFailure { message = it.message }
                    }
                }) { Text("Kalender neu abgleichen") }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Darstellung", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("system" to "System", "light" to "Hell", "dark" to "Dunkel").forEach { (key, label) ->
                        FilterChip(
                            selected = theme == key,
                            onClick = { theme = key; AppState.setTheme(key) },
                            label = { Text(label) },
                        )
                    }
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Server", fontWeight = FontWeight.Bold)
                Text(Prefs.serverUrl.ifBlank { "nicht gesetzt" }, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "Zum Wechseln abmelden und beim Anmelden eine andere Adresse eintragen.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        message?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun HelpScreen() {
    val cards = listOf(
        "Schichtarten selbst festlegen" to
            "Code (F2, S1, N …), Start, Ende und Pause sind frei. Die Netto-Stunden rechnet die App.",
        "Einteilen" to
            "Unter Einteilen zuerst die Schichtart unten antippen, dann die Tage. Ein Tipp ersetzt, was auf dem Tag liegt.",
        "Kalender" to
            "Der Server legt jede Schicht sofort im gewählten Kalender ab. Das Schichtbild hängt als Anhang am Termin.",
        "Plan teilen" to
            "Den Zielkalender bei Google oder beim CalDAV-Anbieter freigeben — damit sieht die andere Person den " +
            "ganzen Plan, immer aktuell, ganz ohne zweite App.",
        "Erinnerungen" to
            "Die App erinnert am Vortag und auf Wunsch kurz vor Dienstbeginn. Das läuft lokal auf dem Gerät, " +
            "ohne Push-Dienst.",
        "Widgets" to
            "Auf den Startbildschirm legen: „Heute“ zeigt die nächste Schicht mit Bild, „Woche“ die sieben Tage.",
        "Offline" to
            "Zuletzt geladene Pläne bleiben sichtbar, auch ohne Verbindung. Änderungen brauchen den Server.",
    )
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        cards.forEach { (title, text) ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(Modifier.padding(16.dp)) {
                    Text(title, fontWeight = FontWeight.Bold)
                    Text(
                        text,
                        Modifier.padding(top = 4.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}
