package com.wanderwildwood.nikka.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.mudita.mmd.components.text.TextMMD
import com.mudita.mmd.components.top_app_bar.TopAppBarMMD
import com.wanderwildwood.nikka.R
import com.wanderwildwood.nikka.data.Prefs
import com.wanderwildwood.nikka.data.Store
import com.wanderwildwood.nikka.sit.Breathing
import com.wanderwildwood.nikka.sit.Sitting
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.temporal.WeekFields
import java.util.Locale
import kotlinx.coroutines.delay

/** The largest text scale the tabs in the bar are drawn at. */
private const val TABS_MOST = 1.3f

private sealed interface Screen {
    data object Tabs : Screen
    data object Settings : Screen
    data object Arrange : Screen
    /** One habit's page; [fromArrange] when it was opened from the page that orders them, where Back returns. */
    data class Habit(val id: Long, val fromArrange: Boolean = false) : Screen
}

private val ScreenSaver = Saver<Screen, String>(
    save = {
        when (it) {
            Screen.Tabs -> "tabs"
            Screen.Settings -> "settings"
            Screen.Arrange -> "arrange"
            is Screen.Habit -> if (it.fromArrange) "habit+:${it.id}" else "habit:${it.id}"
        }
    },
    restore = {
        when {
            it == "settings" -> Screen.Settings
            it == "arrange" -> Screen.Arrange
            it.startsWith("habit+:") -> it.removePrefix("habit+:").toLongOrNull()?.let { id -> Screen.Habit(id, fromArrange = true) } ?: Screen.Tabs
            it.startsWith("habit:") -> it.removePrefix("habit:").toLongOrNull()?.let(Screen::Habit) ?: Screen.Tabs
            else -> Screen.Tabs
        }
    },
)

/** What the screens share: the store, today, and the first day of the week where the phone is. */
class AppState(val store: Store, val today: LocalDate, val firstDay: DayOfWeek, val version: Int)

@Composable
fun PracticeApp() {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val version by store.version.collectAsState()
    val running by Sitting.running.collectAsState()
    val ended by Sitting.ended.collectAsState()
    val breathing by Breathing.running.collectAsState()
    val breathDone by Breathing.done.collectAsState()

    // Read again on every return to the app: the day may have turned, a sitting may have ended.
    var resumed by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        Sitting.load(context)
        resumed++
        onPauseOrDispose { Sitting.seen(context) }
    }
    // And again at midnight, for an app left open across it: a tick then is the new day's.
    var midnight by remember { mutableIntStateOf(0) }
    val today = remember(resumed, version, midnight) { LocalDate.now() }
    LaunchedEffect(today, midnight) {
        delay(msToNextDay(ZonedDateTime.now()))
        midnight++
    }
    val firstDay = remember(resumed) { WeekFields.of(Locale.getDefault()).firstDayOfWeek }
    val c = AppState(store, today, firstDay, version)

    // Saved, so Settings and its file pickers are back after Android stops the process while a
    // picker is open, and the picker's answer still arrives.
    var screen by rememberSaveable(stateSaver = ScreenSaver) { mutableStateOf<Screen>(Screen.Tabs) }
    var tab by rememberSaveable { mutableIntStateOf(0) }

    val plan = running
    val breath = breathing
    when {
        breath != null -> BreathingScreen(breath)
        plan != null -> SessionScreen(plan)
        ended >= 0 -> EndScreen(c, ended)
        breathDone >= 0 -> BreathDoneScreen(breathDone)
        else -> when (val s = screen) {
            Screen.Tabs -> Tabs(
                c, tab, onTab = { tab = it },
                onSettings = { screen = Screen.Settings },
                onHabit = { screen = Screen.Habit(it) },
                onArrange = { screen = Screen.Arrange },
            )
            Screen.Settings -> SettingsScreen(c, onBack = { screen = Screen.Tabs })
            Screen.Arrange -> ArrangeScreen(c, onBack = { screen = Screen.Tabs }, onHabit = { screen = Screen.Habit(it, fromArrange = true) })
            is Screen.Habit -> HabitScreen(c, s.id, onBack = { screen = if (s.fromArrange) Screen.Arrange else Screen.Tabs })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Tabs(c: AppState, tab: Int, onTab: (Int) -> Unit, onSettings: () -> Unit, onHabit: (Long) -> Unit, onArrange: () -> Unit) {
    // Read each time the tabs come back: Settings, where they are hidden, is a screen of its own.
    val context = LocalContext.current
    val hidden = remember { Prefs(context).hiddenTabs }
    val shown = TabChoice.shown(hidden)
    val current = TabChoice.current(tab, hidden)
    // Back from Sit, Breathe or the log goes to Today first (or the first tab that shows), as
    // from any tabbed screen of these apps.
    BackHandler(enabled = current != shown.first()) { onTab(shown.first()) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            // As Messaging's bar (12-21, forum review t/16213 #10): the tabs in the bar, beside the
            // cog, and no app title; Today first and the app opens on it, the log last. The bar
            // draws the rule beneath.
            TopAppBarMMD(
                title = {
                    // One row of words that cannot wrap well: past this size they break mid-word in a wide font.
                    val density = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(TABS_MOST))) {
                        StoneTabs(
                            labels = shown.map { tabName(it) },
                            selected = shown.indexOf(current),
                            onSelect = { onTab(shown[it]) },
                            rule = false,
                        )
                    }
                },
                actions = { BarButton(Icons.Settings, stringResource(R.string.cd_settings), onSettings) },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            when (current) {
                TabChoice.TODAY -> TodayTab(
                    c, onHabit = onHabit, onArrange = onArrange,
                    // Meditation's box goes to Sit; with Sit hidden, to meditation's own page.
                    onSit = {
                        if (TabChoice.SIT in shown) onTab(TabChoice.SIT)
                        else c.store.habits().firstOrNull { it.builtin }?.let { onHabit(it.id) }
                    },
                )
                TabChoice.SIT -> SitTab(c)
                TabChoice.BREATHE -> BreatheTab()
                else -> LogTab(c, onHabit = onHabit)
            }
        }
    }
}

@Composable
internal fun tabName(tab: Int): String = stringResource(
    when (tab) {
        TabChoice.TODAY -> R.string.tab_today
        TabChoice.SIT -> R.string.tab_sit
        TabChoice.BREATHE -> R.string.tab_breathe
        else -> R.string.tab_log
    },
)
