package com.wanderwildwood.nikka.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mudita.mmd.components.text.TextMMD
import com.mudita.mmd.components.top_app_bar.TopAppBarMMD
import com.wanderwildwood.nikka.R
import com.wanderwildwood.nikka.data.Prefs
import com.wanderwildwood.nikka.data.Span
import com.wanderwildwood.nikka.data.Spans
import com.wanderwildwood.nikka.data.Stats
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * One habit's history: its current and longest streak, the days done in the last 30, totals for
 * this week, this month and all time, and its days as squares, a week, a month or a year of
 * them at a time: filled for done, outlined for not, a dash for a rest day. Meditation adds the
 * minutes sat on each of the last seven days. A habit you made can be archived from here, and
 * brought back.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitScreen(c: AppState, id: Long, onBack: () -> Unit) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val habit = remember(c.version, id) { c.store.habit(id) }
    if (habit == null) {
        androidx.compose.runtime.LaunchedEffect(Unit) { onBack() }
        return
    }
    val zone = ZoneId.systemDefault()
    val days = remember(c.version, id) { doneDays(c, habit) }
    val rest = remember(c.version, id) { c.store.rests(id) }
    val s = remember(days, rest, c.today, habit.perWeek) { Stats.summary(days, habit.perWeek, c.today, c.firstDay, rest) }
    val recent = remember(days, rest, c.today) { Stats.recent(days, c.today, rest) }
    val prefs = remember { Prefs(context) }
    val showStreaks = remember { prefs.showStreaks }
    val sessions = remember(c.version, habit.builtin) { if (habit.builtin) c.store.sessions() else emptyList() }
    // One day says what is in view: the week, month or year it is in. The span is remembered
    // from one habit and one visit to the next.
    var span by remember { mutableStateOf(Spans.of(prefs.habitSpan)) }
    var anchor by remember { mutableStateOf(c.today) }
    val step: (Int) -> Unit = { by -> anchor = Spans.step(span, anchor, by, c.today, c.firstDay) }
    val canPress: (LocalDate) -> Boolean = { d -> nextMark(markOf(d, days, rest), habit.builtin) != null }
    val onDay: (LocalDate) -> Unit = { d ->
        when (nextMark(markOf(d, days, rest), habit.builtin)) {
            DayMark.DONE -> c.store.setTick(habit.id, d, true)
            DayMark.RESTED -> c.store.setRest(habit.id, d, true)
            DayMark.NONE -> {
                c.store.setRest(habit.id, d, false)
                if (!habit.builtin) c.store.setTick(habit.id, d, false)
            }
            null -> Unit
        }
    }
    var editing by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBarMMD(
                title = { TextMMD(text = habitName(habit)) },
                navigationIcon = { BarButton(Icons.Back, stringResource(R.string.cd_back), onBack) },
                actions = { BarButton(Icons.Edit, stringResource(R.string.cd_edit)) { editing = true } },
            )
        },
    ) { padding ->
        val state = rememberLazyListState()
        PagedColumn(Modifier.padding(padding).fillMaxSize(), state = state, contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 12.dp), showCutRow = true) {
            item(key = "streaks") {
                Spacer(Modifier.height(12.dp))
                if (habit.archived) {
                    TextMMD(
                        text = stringResource(R.string.arrange_archived),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 4.dp).testTag("archived"),
                    )
                }
                // A run under way leads, with the last 30 days on a line beneath. With no run
                // under way, or streaks hidden, the last 30 days take the big figure: never a 0
                // in a row to look at.
                val running = showStreaks && s.streak > 0
                val longest = showStreaks && s.longest > 0
                if (!running && !longest && recent.done == 0) {
                    // Nothing done in the last 30 days, a new habit most often: a plain line,
                    // not a large 0.
                    TextMMD(
                        text = if (recent.rested == 0) stringResource(R.string.recent_none, recent.span.toString())
                        else pluralStringResource(R.plurals.recent_rested, recent.rested, stringResource(R.string.recent_none, recent.span.toString()), recent.rested.toString()),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.testTag("recent"),
                    )
                } else {
                    Row(Modifier.fillMaxWidth()) {
                        if (running) {
                            Figure(s.streak.toString(), streakWords(s.streak, s.inWeeks, current = true), Modifier.weight(1f), "streak")
                        } else {
                            Figure(recent.done.toString(), recentWords(null, recent), Modifier.weight(1f), "recent")
                        }
                        // Without a second figure the first has the width, so its label does not wrap early.
                        if (longest) {
                            Figure(s.longest.toString(), streakWords(s.longest, s.inWeeks, current = false), Modifier.weight(1f), "longest")
                        }
                    }
                }
                if (running) {
                    TextMMD(
                        text = recentWords(recent.done.toString(), recent),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 8.dp).testTag("recent_line"),
                    )
                }
                if (habit.cue.isNotBlank()) {
                    TextMMD(text = cueLabel(habit.cue), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                }
                if (!habit.daily) {
                    TextMMD(
                        text = pluralStringResource(R.plurals.times_a_week_goal, habit.perWeek, habit.perWeek.toString()),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
            item(key = "totals") {
                Heading(stringResource(R.string.stats_totals))
                val week = Stats.startOfWeek(c.today, c.firstDay)
                val monthStart = c.today.withDayOfMonth(1)
                TotalRow(stringResource(R.string.stats_this_week), s.thisWeek, if (habit.builtin) Stats.sat(sessions, zone, week, c.today) else null)
                TotalRow(stringResource(R.string.stats_this_month), s.thisMonth, if (habit.builtin) Stats.sat(sessions, zone, monthStart, c.today) else null)
                TotalRow(stringResource(R.string.stats_all_time), s.allTime, if (habit.builtin) Stats.sat(sessions, zone, LocalDate.MIN, c.today) else null)
            }
            item(key = "span") {
                Spacer(Modifier.height(12.dp))
                StoneTabs(
                    labels = listOf(stringResource(R.string.span_week), stringResource(R.string.span_month), stringResource(R.string.span_year)),
                    selected = span.ordinal,
                    onSelect = {
                        span = Spans.of(it)
                        prefs.habitSpan = it
                    },
                    rule = false,
                )
            }
            item(key = "grid") {
                val forward = Spans.canGoForward(span, anchor, c.today, c.firstDay)
                when (span) {
                    Span.WEEK -> WeekStrip(
                        anchor = anchor, today = c.today, firstDay = c.firstDay, done = days, rest = rest,
                        canGoForward = forward, onStep = step, canPress = canPress, onDay = onDay,
                    )
                    Span.MONTH -> MonthGrid(
                        month = YearMonth.from(anchor), firstDay = c.firstDay, today = c.today, done = days, rest = rest,
                        canGoForward = forward, onStep = step, canPress = canPress, onDay = onDay,
                    )
                    Span.YEAR -> YearGrid(
                        year = anchor.year, today = c.today, done = days, rest = rest,
                        canGoForward = forward, onStep = step,
                        onMonth = { m ->
                            // The month pressed, or today when it is this month, so a turn to the week view is this week.
                            anchor = if (m == YearMonth.from(c.today)) c.today else m.atDay(1)
                            span = Span.MONTH
                            prefs.habitSpan = Span.MONTH.ordinal
                        },
                    )
                }
                // What is in view, counted: "18 days, 2 rested".
                val tally = Spans.tally(Spans.range(span, anchor, c.firstDay), days, rest, c.today)
                val counted = pluralStringResource(R.plurals.days_count, tally.done, tally.done.toString())
                TextMMD(
                    text = if (tally.rested == 0) counted else pluralStringResource(R.plurals.recent_rested, tally.rested, counted, tally.rested.toString()),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp).testTag("span_tally"),
                )
                if (span != Span.YEAR) {
                    TextMMD(
                        text = stringResource(if (habit.builtin) R.string.stats_tap_a_day_meditation else R.string.stats_tap_a_day),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            // The year's key is its own item, so it moves whole to the next page rather than being cut.
            if (span == Span.YEAR) {
                item(key = "year_key") {
                    TextMMD(
                        text = stringResource(R.string.stats_year_key),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            if (habit.builtin) {
                item(key = "minutes") {
                    Heading(stringResource(R.string.stats_minutes_per_day), Modifier.padding(top = 8.dp))
                    val byDay = Stats.secondsByDay(sessions, zone)
                    val week = (6 downTo 0).map { c.today.minusDays(it.toLong()) }
                    val most = week.maxOf { byDay[it] ?: 0 }.coerceAtLeast(60)
                    for (d in week) MinutesRow(Words.shortDay(d), byDay[d] ?: 0, most)
                }
            }
            if (!habit.builtin) {
                // Archiving loses nothing and is undone on this same row, so it asks only once.
                item(key = "archive") {
                    Spacer(Modifier.height(16.dp))
                    if (habit.archived) {
                        SettingRow(stringResource(R.string.habit_unarchive), stringResource(R.string.habit_unarchive_note)) {
                            c.store.setArchived(habit.id, false)
                        }
                    } else {
                        SettingRow(stringResource(R.string.habit_archive), stringResource(R.string.habit_archive_note)) {
                            c.store.setArchived(habit.id, true)
                        }
                    }
                }
                item(key = "delete") {
                    ArmedRow(stringResource(R.string.habit_delete), stringResource(R.string.habit_delete_armed)) {
                        c.store.deleteHabit(habit.id)
                        onBack()
                    }
                }
            }
        }
    }
    if (editing) {
        HabitDialog(habit, onSave = { name, perWeek, cue -> c.store.updateHabit(habit.id, if (habit.builtin) "" else name, perWeek, cue) }, onDismiss = { editing = false },
            onDelete = {
                c.store.deleteHabit(habit.id)
                onBack()
            },
        )
    }
}

/**
 * "18 of the last 30 days, 2 rested", or with [count] null the label under the big figure:
 * "of the last 30 days, 2 rested".
 */
@Composable
private fun recentWords(count: String?, r: Stats.Recent): String {
    val base = if (count == null) stringResource(R.string.recent_label, r.span.toString())
    else stringResource(R.string.recent_line, count, r.span.toString())
    return if (r.rested == 0) base else pluralStringResource(R.plurals.recent_rested, r.rested, base, r.rested.toString())
}

@Composable
private fun streakWords(n: Int, weeks: Boolean, current: Boolean): String {
    val unit = pluralStringResource(if (weeks) R.plurals.weeks_word else R.plurals.days_word, n)
    return stringResource(if (current) R.string.stats_current else R.string.stats_longest, unit)
}

/** A number shown large, with what it counts beneath. */
@Composable
private fun Figure(value: String, label: String, modifier: Modifier, tag: String) {
    Column(modifier) {
        TextMMD(text = value, fontSize = 44.sp, fontWeight = FontWeight.Medium, modifier = Modifier.testTag(tag))
        TextMMD(text = label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun TotalRow(label: String, days: Int, sat: Pair<Int, Int>?) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        TextMMD(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        val value = if (sat == null) pluralStringResource(R.plurals.days_count, days, days.toString())
        else stringResource(
            R.string.stats_sittings_minutes,
            pluralStringResource(R.plurals.sittings_count, sat.first, sat.first.toString()),
            context.getString(R.string.minutes_short, (sat.second / 60).toString()),
        )
        TextMMD(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}

/** A day's minutes as a black bar: no colour needed, no axis to read. */
@Composable
private fun MinutesRow(day: String, seconds: Int, most: Int) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().height(30.dp), verticalAlignment = Alignment.CenterVertically) {
        TextMMD(text = day, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(96.dp))
        Box(Modifier.weight(1f).fillMaxHeight().padding(vertical = 9.dp)) {
            if (seconds > 0) {
                Box(Modifier.fillMaxWidth((seconds.toFloat() / most).coerceIn(0.03f, 1f)).fillMaxHeight().background(Color.Black))
            }
        }
        TextMMD(
            text = if (seconds == 0) "" else context.getString(R.string.minutes_short, (seconds / 60).toString()),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.width(64.dp).padding(start = 8.dp),
        )
    }
}

/**
 * A month as squares, one per day: filled where the habit was done, outlined where it was not,
 * outlined with a dash under the number where it was rested, and nothing drawn for days still
 * to come. Today's square has a heavier edge. [onDay] marks a day by hand, on the days
 * [canPress] allows; [onStep] turns to the month before (-1) or after (1).
 */
@Composable
fun MonthGrid(
    month: YearMonth,
    today: LocalDate,
    firstDay: DayOfWeek,
    done: Set<LocalDate>,
    rest: Set<LocalDate>,
    canGoForward: Boolean,
    onStep: (Int) -> Unit,
    canPress: (LocalDate) -> Boolean,
    onDay: (LocalDate) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        SpanHeader(
            title = Words.month(month.atDay(1)),
            previous = stringResource(R.string.cd_previous_month),
            next = stringResource(R.string.cd_next_month),
            tag = "grid_month",
            onPrevious = { onStep(-1) },
            onNext = if (canGoForward) ({ onStep(1) }) else null,
        )
        WeekdayRow(firstDay)
        for (week in Stats.monthGrid(month, firstDay)) {
            Row(Modifier.fillMaxWidth()) {
                for (day in week) {
                    Box(Modifier.weight(1f).height(48.dp)) {
                        if (day != null) DayCell(day, today, markOf(day, done, rest), if (canPress(day)) onDay else null)
                    }
                }
            }
        }
    }
}


@Composable
internal fun DayCell(day: LocalDate, today: LocalDate, mark: DayMark, onDay: ((LocalDate) -> Unit)?) {
    val shape = RoundedCornerShape(4.dp)
    val future = day.isAfter(today)
    val done = mark == DayMark.DONE
    val state = stringResource(
        when (mark) {
            DayMark.DONE -> R.string.day_done
            DayMark.RESTED -> R.string.day_rested
            DayMark.NONE -> R.string.day_not_done
        },
    )
    // The whole 48 dp cell is the target; the square drawn inside it is inset so squares keep their gap.
    Box(
        Modifier
            .fillMaxSize()
            .let { if (onDay != null && !future) it.clickable { onDay(day) } else it }
            .semantics { if (!future) stateDescription = state }
            .testTag("day_$day")
            .padding(3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .then(
                    when {
                        future -> Modifier
                        done -> Modifier.background(Color.Black, shape)
                        else -> Modifier.border(if (day == today) 3.dp else 1.5.dp, Color.Black, shape)
                    },
                )
                .then(if (done && day == today) Modifier.border(3.dp, Color.Black, shape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            TextMMD(
                text = day.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = if (done) Color.White else Color.Black,
            )
            if (mark == DayMark.RESTED && !future) {
                // Under the number rather than through it, so the date still reads.
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 5.dp)
                        .width(14.dp)
                        .height(2.5.dp)
                        .background(Color.Black),
                )
            }
        }
    }
}
