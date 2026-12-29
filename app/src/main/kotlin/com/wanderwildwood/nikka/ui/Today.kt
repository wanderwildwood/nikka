package com.wanderwildwood.nikka.ui

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mudita.mmd.components.checkbox.CheckboxMMD
import com.mudita.mmd.components.divider.HorizontalDividerMMD
import com.mudita.mmd.components.text.TextMMD
import com.wanderwildwood.nikka.R
import com.wanderwildwood.nikka.data.Habit
import com.wanderwildwood.nikka.data.HabitOrder
import com.wanderwildwood.nikka.data.Prefs
import com.wanderwildwood.nikka.data.Stats
import java.time.LocalDate
import java.time.ZoneId

/** The days a habit was done: ticked by hand, or for meditation, any day with a sitting. */
fun doneDays(c: AppState, h: Habit): Set<LocalDate> =
    if (h.builtin) Stats.sittingDays(c.store.sessions(), ZoneId.systemDefault()) else c.store.ticks(h.id)

/** One habit's row on Today, worked out once per change. */
private class TodayRow(val habit: Habit, val mark: DayMark, val line: String)

/**
 * The line under a habit: its cue, then its streak or the days done in the last 30 (see
 * [rateFor]). Empty when there is neither, and the row keeps the line's height all the same.
 */
fun habitLine(context: Context, h: Habit, s: Stats.Summary, recent: Stats.Recent, showStreaks: Boolean): String {
    val rate = when (val r = rateFor(showStreaks, h.daily, h.perWeek, s, recent)) {
        is Rate.Streak -> Words.streak(context, r.n, r.weeks)
        is Rate.Week -> context.getString(R.string.today_of_week, r.done.toString(), r.of.toString())
        is Rate.Recent -> context.getString(R.string.recent_line, r.done.toString(), r.span.toString())
        null -> ""
    }
    val cue = cueLabel(h.cue)
    return when {
        cue.isEmpty() -> rate
        rate.isEmpty() -> cue
        else -> context.getString(R.string.cue_and_rate, cue, rate)
    }
}

/**
 * Every habit that is not archived, with a box for today. Meditation's box is ticked by a sitting, not by hand, so a
 * press on it goes to the Sit tab; a press on any row opens its history. A long press on a row
 * marks today done, rested or neither. Under them, a way to the page where the habits are put
 * in order and the archived ones are kept.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TodayTab(c: AppState, onHabit: (Long) -> Unit, onSit: () -> Unit, onArrange: () -> Unit) {
    val context = LocalContext.current
    // Read on every return: Settings, where it is switched, is a screen of its own.
    val showStreaks = remember { Prefs(context).showStreaks }
    val showMeditation = remember { Prefs(context).showMeditation }
    val rows = remember(c.version, c.today, showStreaks, showMeditation) {
        HabitOrder.active(c.store.habits()).filter { showMeditation || !it.builtin }.map { h ->
            val days = doneDays(c, h)
            val rest = c.store.rests(h.id)
            val s = Stats.summary(days, h.perWeek, c.today, c.firstDay, rest)
            TodayRow(h, markOf(c.today, days, rest), habitLine(context, h, s, Stats.recent(days, c.today, rest), showStreaks))
        }
    }
    var adding by remember { mutableStateOf(false) }
    var marking by remember { mutableStateOf<TodayRow?>(null) }
    val state = rememberLazyListState()
    PagedColumn(Modifier.fillMaxSize(), state = state, showCutRow = true) {
        item(key = "day") {
            Heading(Words.longDay(c.today), Modifier.padding(horizontal = 20.dp))
        }
        for (row in rows) {
            val h = row.habit
            item(key = h.id) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .combinedClickable(onClick = { onHabit(h.id) }, onLongClick = { marking = row })
                        .testTag("habit_${h.id}")
                        .padding(start = 20.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        TextMMD(text = habitName(h), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        // Always drawn, empty or not, so every row is the same height and a tick
                        // that changes the line does not move the rows below it.
                        TextMMD(text = row.line, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    val done = row.mark == DayMark.DONE
                    val name = habitName(h)
                    val press = { if (h.builtin) onSit() else c.store.setTick(h.id, c.today, !done) }
                    // CheckboxMMD takes every press on itself even with no handler, so the
                    // handler goes to it as well as to the margin round it.
                    Box(
                        Modifier
                            .size(56.dp)
                            .combinedClickable(onClick = press, onLongClick = { marking = row })
                            .testTag("tick_${h.id}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (row.mark == DayMark.RESTED) RestBox(Modifier.clickable(onClick = press))
                        else CheckboxMMD(checked = done, onCheckedChange = { press() }, modifier = Modifier.semantics { contentDescription = name; toggleableState = ToggleableState(done) })
                    }
                    Spacer(Modifier.width(8.dp))
                }
                DottedRule(start = 20.dp, end = 20.dp)
            }
        }
        item(key = "add") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { adding = true }
                    .testTag("add_habit")
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                TextMMD(text = stringResource(R.string.today_add), style = MaterialTheme.typography.bodyMedium)
            }
        }
        item(key = "arrange") {
            // Its words start under "Add a habit", past where that row's plus is.
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onArrange)
                    .testTag("arrange_habits")
                    .padding(start = 52.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextMMD(text = stringResource(R.string.today_arrange), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    if (adding) HabitDialog(null, onSave = { name, perWeek, cue -> c.store.addHabit(name, perWeek, cue) }, onDismiss = { adding = false })
    marking?.let { row -> MarkTodayDialog(c, row.habit, row.mark, onDismiss = { marking = null }) }
}

/**
 * A rested day's box: an outline with a short dash across it, where a done day has a tick.
 * Plain enough to read at a glance on E Ink, and not to be mistaken for either.
 */
@Composable
fun RestBox(modifier: Modifier = Modifier) {
    val state = stringResource(R.string.day_rested)
    Box(
        modifier
            .size(22.dp)
            .border(2.dp, Color.Black, RoundedCornerShape(3.dp))
            .semantics { stateDescription = state },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.width(10.dp).height(2.5.dp).background(Color.Black))
    }
}

/**
 * Today, marked by hand: done, rested, or neither, the current one filled. Meditation is done by
 * a sitting, so it offers only a rest, and nothing at all once today has a sitting.
 */
@Composable
private fun MarkTodayDialog(c: AppState, h: Habit, mark: DayMark, onDismiss: () -> Unit) {
    fun set(to: DayMark) {
        when (to) {
            DayMark.DONE -> c.store.setTick(h.id, c.today, true)
            DayMark.RESTED -> c.store.setRest(h.id, c.today, true)
            DayMark.NONE -> {
                c.store.setRest(h.id, c.today, false)
                if (!h.builtin) c.store.setTick(h.id, c.today, false)
            }
        }
        onDismiss()
    }
    EInkDialog(onDismiss = onDismiss) {
        TextMMD(text = habitName(h), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(4.dp))
        if (h.builtin && mark == DayMark.DONE) {
            TextMMD(text = stringResource(R.string.mark_sat_today), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(12.dp))
            DialogButton(stringResource(R.string.close), onClick = onDismiss)
            return@EInkDialog
        }
        TextMMD(text = stringResource(R.string.mark_rest_note), style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(8.dp))
        if (!h.builtin) DialogButton(stringResource(R.string.mark_done_today), filled = mark == DayMark.DONE) { set(DayMark.DONE) }
        DialogButton(stringResource(R.string.mark_rest_today), filled = mark == DayMark.RESTED) { set(DayMark.RESTED) }
        // Clear only when there is something to clear: a filled Clear on an empty day read as the
        // thing to press.
        if (mark != DayMark.NONE) {
            DialogButton(stringResource(if (h.builtin) R.string.mark_clear_rest else R.string.mark_clear)) { set(DayMark.NONE) }
        }
        DialogButton(stringResource(R.string.cancel), onClick = onDismiss)
    }
}

@Composable
fun habitName(h: Habit): String = if (h.builtin) stringResource(R.string.meditation) else h.name

/** A new habit, or a change to one: its name, and every day or some days a week. */
@Composable
fun HabitDialog(habit: Habit?, onSave: (String, Int, String) -> Unit, onDismiss: () -> Unit, onDelete: (() -> Unit)? = null) {
    var name by remember { mutableStateOf(habit?.name.orEmpty()) }
    var daily by remember { mutableStateOf(habit?.daily ?: true) }
    var perWeek by remember { mutableStateOf(habit?.perWeek?.takeIf { it < 7 } ?: 3) }
    var cue by remember { mutableStateOf(habit?.cue.orEmpty()) }
    var tried by remember { mutableStateOf(false) }
    val nameField = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    EInkDialog(onDismiss = onDismiss) {
        // A new habit starts with its name: the field takes the focus as the dialog opens, asked
        // from inside the dialog a frame after it is drawn. A habit being changed opens as it is.
        if (habit == null) {
            LaunchedEffect(Unit) {
                withFrameNanos { }
                runCatching { nameField.requestFocus() }
                keyboard?.show()
            }
        }
        // Its own scope: the dialog is a window of its own, so a touch elsewhere in it disarms.
        ArmedScope(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth()) {
                TextMMD(
                    text = when {
                        habit == null -> stringResource(R.string.habit_new)
                        habit.builtin -> stringResource(R.string.meditation)
                        else -> stringResource(R.string.habit_edit)
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                // The fields scroll and the buttons stay: in a large phone font they are taller than the screen.
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    if (habit?.builtin != true) {
                        Field(stringResource(R.string.habit_name), name, { name = it.replace('\n', ' ').take(60) }, hint = stringResource(R.string.habit_name_hint), modifier = Modifier.focusRequester(nameField))
                    }
                    if (tried && name.isBlank() && habit?.builtin != true) {
                        TextMMD(text = stringResource(R.string.habit_name_needed), style = MaterialTheme.typography.labelSmall)
                    }
                    // When or after what it is done, in the person's own words; meditation's too.
                    Field(stringResource(R.string.habit_cue), cue, { cue = it.replace('\n', ' ').take(40) }, hint = stringResource(R.string.habit_cue_hint))
                    Spacer(Modifier.height(8.dp))
                    ChoiceRow(stringResource(R.string.habit_daily), daily) { daily = true }
                    ChoiceRow(stringResource(R.string.habit_weekly), !daily) { daily = false }
                    if (!daily) {
                        Row(Modifier.fillMaxWidth().padding(start = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                            StepButton("−", enabled = perWeek > 1) { perWeek-- }
                            TextMMD(
                                text = stringResource(R.string.habit_times_a_week, perWeek.toString()),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f, fill = false).padding(horizontal = 12.dp).testTag("per_week"),
                            )
                            StepButton("+", enabled = perWeek < 6) { perWeek++ }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                val ok = habit?.builtin == true || name.isNotBlank()
                DialogButton(stringResource(R.string.save), filled = true) {
                    if (ok) {
                        onSave(name.trim(), if (daily) 7 else perWeek, cue.trim())
                        onDismiss()
                    } else tried = true
                }
                DialogButton(stringResource(R.string.cancel), onClick = onDismiss)
                if (habit != null && !habit.builtin && onDelete != null) {
                    ArmedRow(stringResource(R.string.habit_delete), stringResource(R.string.habit_delete_armed)) {
                        onDelete()
                        onDismiss()
                    }
                }
            }
        }
    }
}

@Composable
internal fun StepButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).let { if (enabled) it.clickable(onClick = onClick) else it },
        contentAlignment = Alignment.Center,
    ) {
        TextMMD(
            text = label,
            style = MaterialTheme.typography.titleLarge,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surface,
        )
    }
}
