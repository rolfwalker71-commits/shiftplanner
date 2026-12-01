package ch.rolfwalker.arbeitsplan.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import ch.rolfwalker.arbeitsplan.core.Api
import ch.rolfwalker.arbeitsplan.core.AppState
import ch.rolfwalker.arbeitsplan.core.Prefs
import ch.rolfwalker.arbeitsplan.core.Status
import kotlinx.coroutines.launch

/**
 * The backend is self-hosted, so the address comes first. Once it answers, the screen only
 * offers the sign-in methods that server actually has configured.
 */
@Composable
fun LoginScreen() {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var server by remember { mutableStateOf(Prefs.serverUrl.ifBlank { "https://" }) }
    var status by remember { mutableStateOf<Status?>(null) }
    var user by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun run(block: suspend () -> Unit) {
        busy = true
        error = null
        scope.launch {
            try {
                block()
            } catch (e: Exception) {
                error = e.message ?: "Fehler"
            } finally {
                busy = false
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Arbeitsplan", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
        Text(
            "Persönliche Schichtplanung. Zuerst die Adresse des eigenen Servers eintragen.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = server,
                    onValueChange = { server = it },
                    label = { Text("Server-Adresse") },
                    singleLine = true,
                    placeholder = { Text("https://arbeitsplan.example.ch") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = { run { status = AppState.probe(server) } },
                    enabled = !busy && server.length > 8,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (status == null) "Verbinden" else "Erneut prüfen") }
            }
        }

        status?.let { s ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Anmelden", fontWeight = FontWeight.Bold)

                    if (s.googleConfigured) {
                        OutlinedButton(
                            onClick = {
                                CustomTabsIntent.Builder().build()
                                    .launchUrl(context, AppState.googleAuthUrl().toUri())
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Mit Google anmelden") }
                        Text(
                            "Nach der Google-Anmeldung zurück zur App wechseln.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = { run { AppState.restore() } },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Anmeldung übernehmen") }
                    }

                    if (s.caldavLoginConfigured) {
                        OutlinedTextField(
                            value = user,
                            onValueChange = { user = it },
                            label = { Text("Benutzername") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Passwort") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = { run { AppState.caldavLogin(s.caldavServerUrl, user.trim(), password) } },
                            enabled = !busy && user.isNotBlank() && password.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Mit CalDAV anmelden") }
                    }

                    if (s.demoMode) {
                        TextButton(
                            onClick = { run { AppState.demoLogin() } },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Lokal starten") }
                    }

                    if (!s.googleConfigured && !s.caldavLoginConfigured && !s.demoMode) {
                        Text(
                            "Dieser Server bietet keine Anmeldung an.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }

        if (!Api.isConfigured) {
            Text(
                "Self-hosted · die Daten bleiben auf dem eigenen Server.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
