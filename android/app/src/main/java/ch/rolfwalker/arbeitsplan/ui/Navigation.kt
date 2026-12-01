package ch.rolfwalker.arbeitsplan.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import ch.rolfwalker.arbeitsplan.core.AppState
import ch.rolfwalker.arbeitsplan.ui.screens.MonthScreen
import ch.rolfwalker.arbeitsplan.ui.screens.MoreScreen
import ch.rolfwalker.arbeitsplan.ui.screens.PlanScreen
import ch.rolfwalker.arbeitsplan.ui.screens.TodayScreen
import ch.rolfwalker.arbeitsplan.ui.screens.WeekScreen
import java.time.LocalDate

enum class Tab(val label: String, val icon: ImageVector) {
    TODAY("Tag", Icons.Filled.Today),
    WEEK("Woche", Icons.Filled.CalendarViewWeek),
    MONTH("Monat", Icons.Filled.CalendarMonth),
    PLAN("Einteilen", Icons.Filled.EditCalendar),
    MORE("Konto", Icons.Filled.Person),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainTabs() {
    var tab by remember { mutableStateOf(Tab.WEEK) }
    var focusDate by remember { mutableStateOf<LocalDate?>(null) }

    // A widget or notification tap opens that day.
    LaunchedEffect(AppState.deepLink) {
        AppState.deepLink?.let {
            focusDate = it
            tab = Tab.TODAY
            AppState.deepLink = null
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Arbeitsplan", fontWeight = FontWeight.ExtraBold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = t.label) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            when (tab) {
                Tab.TODAY -> TodayScreen(focusDate) { focusDate = null }
                Tab.WEEK -> WeekScreen(onOpenDay = { focusDate = it; tab = Tab.TODAY })
                Tab.MONTH -> MonthScreen(onOpenDay = { focusDate = it; tab = Tab.TODAY })
                Tab.PLAN -> PlanScreen(focusDate)
                Tab.MORE -> MoreScreen()
            }
        }
    }
}
