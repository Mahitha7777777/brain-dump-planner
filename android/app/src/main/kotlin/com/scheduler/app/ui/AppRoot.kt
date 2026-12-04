package com.scheduler.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import com.scheduler.app.ui.calendar.CalendarScreen
import com.scheduler.app.ui.calendar.CalendarViewModel
import com.scheduler.app.ui.search.SearchScreen
import com.scheduler.app.ui.search.SearchViewModel
import com.scheduler.app.ui.settings.SettingsPage
import com.scheduler.app.ui.settings.SettingsScreen
import com.scheduler.app.ui.settings.SettingsViewModel
import com.scheduler.app.ui.stats.StatsScreen
import com.scheduler.app.ui.stats.StatsViewModel
import com.scheduler.app.ui.theme.LocalPalette
import com.scheduler.app.ui.tonight.TonightScreen
import com.scheduler.app.ui.tonight.TonightViewModel

enum class Destination(val label: String, val glyph: String) {
    Calendar("Calendar", "📅"),
    Tonight("Tonight", "🌙"),
    Search("Search", "🔍"),
    Stats("Stats", "📊"),
    Settings("Settings", "⚙️"),
}

/** Screens at least this wide get the side rail and the two-pane calendar. */
private const val WIDE_DP = 840

@Composable
fun AppRoot(openTonightSignal: Int) {
    val p = LocalPalette.current
    val wide = LocalConfiguration.current.screenWidthDp >= WIDE_DP

    val calendarVm = appViewModel { CalendarViewModel(it) }
    val tonightVm = appViewModel { TonightViewModel(it) }
    val searchVm = appViewModel { SearchViewModel(it) }
    val statsVm = appViewModel { StatsViewModel(it) }
    val settingsVm = appViewModel { SettingsViewModel(it) }

    var destination by rememberSaveable { mutableStateOf(Destination.Calendar) }
    var settingsPage by rememberSaveable { mutableStateOf(SettingsPage.MAIN) }

    // The nightly notification asks to open the Tonight flow.
    LaunchedEffect(openTonightSignal) {
        if (openTonightSignal > 0) {
            tonightVm.reset()
            destination = Destination.Tonight
        }
    }

    BackHandler(enabled = destination == Destination.Settings && settingsPage != SettingsPage.MAIN) {
        settingsPage = SettingsPage.MAIN
    }
    BackHandler(enabled = destination != Destination.Calendar && !(destination == Destination.Settings && settingsPage != SettingsPage.MAIN)) {
        destination = Destination.Calendar
    }

    val content: @Composable (Modifier) -> Unit = { modifier ->
        when (destination) {
            Destination.Calendar -> CalendarScreen(calendarVm, wide, modifier)
            Destination.Tonight -> TonightScreen(tonightVm, onClose = { destination = Destination.Calendar }, modifier = modifier)
            Destination.Search -> SearchScreen(searchVm, calendarVm, modifier)
            Destination.Stats -> StatsScreen(statsVm, modifier)
            Destination.Settings -> SettingsScreen(settingsVm, settingsPage, { settingsPage = it }, modifier)
        }
    }

    if (wide) {
        Row(Modifier.fillMaxSize()) {
            NavigationRail(containerColor = p.surface) {
                Destination.entries.forEach { d ->
                    NavigationRailItem(
                        selected = destination == d,
                        onClick = { destination = d },
                        icon = { Text(d.glyph) },
                        label = { Text(d.label) },
                    )
                }
            }
            Scaffold(containerColor = p.bg) { padding -> content(Modifier.padding(padding)) }
        }
    } else {
        Scaffold(
            containerColor = p.bg,
            bottomBar = {
                NavigationBar(containerColor = p.surface) {
                    Destination.entries.forEach { d ->
                        NavigationBarItem(
                            selected = destination == d,
                            onClick = { destination = d },
                            icon = { Text(d.glyph) },
                            label = { Text(d.label) },
                        )
                    }
                }
            },
        ) { padding -> content(Modifier.padding(padding)) }
    }
}
