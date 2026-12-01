package ch.rolfwalker.arbeitsplan.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ch.rolfwalker.arbeitsplan.core.AppState
import ch.rolfwalker.arbeitsplan.core.Format
import ch.rolfwalker.arbeitsplan.core.OnResume
import ch.rolfwalker.arbeitsplan.core.Repo
import ch.rolfwalker.arbeitsplan.core.ShiftType
import ch.rolfwalker.arbeitsplan.core.ShiftTypeBody
import ch.rolfwalker.arbeitsplan.core.rememberResource
import ch.rolfwalker.arbeitsplan.ui.ShiftArt
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer

/** Same palette as the web app (frontend/src/pages/ShiftTypesPage.tsx). */
private val COLORS = listOf("#E8A87C", "#E8B4B8", "#C4B5E8", "#8FA8D8", "#7DCEA0", "#E8D48A", "#C5CCD6")

@Composable
fun ShiftTypesScreen() {
    val types = rememberResource("api/shift-types", ListSerializer(ShiftType.serializer()))
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<ShiftType?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    OnResume(Unit) { types.load() }

    Box(Modifier.fillMaxWidth()) {
        LazyColumn(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 90.dp),
        ) {
            error?.let { msg -> item { Text(msg, color = MaterialTheme.colorScheme.error) } }
            items(types.value.orEmpty()) { type ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        ShiftArt(type, Modifier.size(56.dp), corner = 12)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(type.code, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                            Text(type.name, fontSize = 14.sp)
                            Text(
                                Format.workFacts(type),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp,
                            )
                        }
                        IconButton(onClick = { editing = type }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Bearbeiten")
                        }
                        IconButton(onClick = {
                            scope.launch {
                                runCatching { Repo.deleteType(type.id) }.onFailure { error = it.message }
                                types.load()
                            }
                        }) { Icon(Icons.Filled.Delete, contentDescription = "Löschen") }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { editing = ShiftType(startTime = "06:30", endTime = "15:00", breakMinutes = 30) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("Neue Schichtart") },
        )
    }

    editing?.let { type ->
        TypeEditor(
            type = type,
            onClose = { editing = null },
            onSaved = { scope.launch { types.load() } },
            onError = { error = it },
        )
    }
}

@Composable
private fun TypeEditor(
    type: ShiftType,
    onClose: () -> Unit,
    onSaved: () -> Unit,
    onError: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf(type.code) }
    var name by remember { mutableStateOf(type.name) }
    var start by remember { mutableStateOf(type.startTime ?: "06:30") }
    var end by remember { mutableStateOf(type.endTime ?: "15:00") }
    var pause by remember { mutableStateOf(type.breakMinutes.toString()) }
    var allDay by remember { mutableStateOf(type.allDay) }
    var color by remember { mutableStateOf(type.color) }
    var description by remember { mutableStateOf(type.description) }
    var showCode by remember { mutableStateOf(type.showCodeInImage) }
    var busy by remember { mutableStateOf(false) }

    fun body() = ShiftTypeBody(
        code = code.trim(),
        name = name.trim(),
        startTime = if (allDay) null else Format.time(start),
        endTime = if (allDay) null else Format.time(end),
        breakMinutes = pause.toIntOrNull() ?: 0,
        allDay = allDay,
        color = color,
        description = description,
        showCodeInImage = showCode,
    )

    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text(if (type.id.isBlank()) "Neue Schichtart" else "Schichtart bearbeiten") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Kurztitel") },
                    placeholder = { Text("z. B. F2") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Bezeichnung") },
                    singleLine = true,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = allDay, onCheckedChange = { allDay = it })
                    Text("Ganztägig")
                }
                if (!allDay) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = start,
                            onValueChange = { start = it },
                            label = { Text("Start") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = end,
                            onValueChange = { end = it },
                            label = { Text("Ende") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedTextField(
                        value = pause,
                        onValueChange = { pause = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Pause (Min)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                Text("Farbe", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    COLORS.forEach { hex ->
                        val picked = color.equals(hex, true)
                        Box(
                            Modifier.size(30.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(Format.color(hex, 0xFFE8A87C.toInt())))
                                .then(
                                    if (picked) {
                                        Modifier.border(
                                            3.dp,
                                            MaterialTheme.colorScheme.primary,
                                            RoundedCornerShape(50),
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable { color = hex },
                        )
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Bildbeschreibung") },
                    placeholder = { Text("z. B. Tablett ins Zimmer, Abendlicht") },
                    minLines = 2,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = showCode, onCheckedChange = { showCode = it })
                    Text("Schichtcode im Bild", fontSize = 14.sp)
                }
                if (AppState.status.openaiConfigured && type.id.isNotBlank()) {
                    TextButton(
                        enabled = !busy,
                        onClick = {
                            busy = true
                            scope.launch {
                                runCatching {
                                    Repo.updateType(type.id, body())
                                    Repo.generateImage(type.id)
                                }.onFailure { onError(it.message ?: "Bild fehlgeschlagen") }
                                busy = false
                                onSaved()
                            }
                        },
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                        Text("  Illustration erzeugen")
                    }
                }
                if (busy) CircularProgressIndicator(Modifier.size(24.dp))
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && code.isNotBlank() && name.isNotBlank(),
                onClick = {
                    busy = true
                    scope.launch {
                        runCatching {
                            if (type.id.isBlank()) Repo.createType(body()) else Repo.updateType(type.id, body())
                        }.onFailure { onError(it.message ?: "Speichern fehlgeschlagen") }
                        busy = false
                        onSaved()
                        onClose()
                    }
                },
            ) { Text("Speichern") }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onClose) { Text("Abbrechen") }
        },
    )
}
