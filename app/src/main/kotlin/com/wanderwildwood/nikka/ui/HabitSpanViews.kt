package com.wanderwildwood.nikka.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mudita.mmd.components.text.TextMMD
import com.wanderwildwood.nikka.R
import com.wanderwildwood.nikka.data.Spans
import com.wanderwildwood.nikka.data.Stats
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/*
 * The week and year views of one habit's days, beside the month grid in HabitScreen.kt, and the
 * parts all three share: the line that names the stretch of time with an arrow either side, and
 * the row of weekday letters.
 */

/**
 * What is in view, with an arrow back and, while there is anything later, an arrow on.
 * [onNext] null leaves the arrow's place empty, so the title does not shift.
 */
@Composable
internal fun SpanHeader(title: String, previous: String, next: String, tag: String, onPrevious: () -> Unit, onNext: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BarButton(Icons.ChevronLeft, previous, onPrevious)
        TextMMD(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f).testTag(tag),
            textAlign = TextAlign.Center,
        )
        if (onNext != null) BarButton(Icons.ChevronRight, next, onNext) else Spacer(Modifier.width(48.dp))
    }
}

/** The days of the week over a row of seven, two letters each, from [firstDay]. */
@Composable
internal fun WeekdayRow(firstDay: DayOfWeek) {
    Row(Modifier.fillMaxWidth()) {
        for (d in Stats.weekDays(firstDay)) {
            TextMMD(
                text = d.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(2),
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).padding(vertical = 4.dp),
            )
        }
    }
}

/**
 * One week as seven squares, the same squares as the month grid's and pressed the same way.
 * [onStep] turns to the week before (-1) or after (1).
 */
@Composable
fun WeekStrip(
    anchor: LocalDate,
    today: LocalDate,
    firstDay: DayOfWeek,
    done: Set<LocalDate>,
    rest: Set<LocalDate>,
    canGoForward: Boolean,
    onStep: (Int) -> Unit,
    canPress: (LocalDate) -> Boolean,
    onDay: (LocalDate) -> Unit,
) {
    val week = Spans.week(anchor, firstDay)
    Column(Modifier.fillMaxWidth()) {
        SpanHeader(
            title = stringResource(R.string.span_week_title, Words.date(week.first())),
            previous = stringResource(R.string.cd_previous_week),
            next = stringResource(R.string.cd_next_week),
            tag = "grid_week",
            onPrevious = { onStep(-1) },
            onNext = if (canGoForward) ({ onStep(1) }) else null,
        )
        WeekdayRow(firstDay)
        Row(Modifier.fillMaxWidth()) {
            for (day in week) {
                Box(Modifier.weight(1f).height(48.dp)) {
                    DayCell(day, today, markOf(day, done, rest), if (canPress(day)) onDay else null)
                }
            }
        }
    }
}

/**
 * One year as twelve rows, a month each, a small mark for every day up to today: a black square
 * for done, an outlined one for not done, a short bar for a rest day. Pure black on white, drawn
 * on whole pixels, so nothing in it is a grey the panel would lose. A press on a month's row
 * opens that month ([onMonth]); [onStep] turns to the year before (-1) or after (1).
 */
@Composable
fun YearGrid(
    year: Int,
    today: LocalDate,
    done: Set<LocalDate>,
    rest: Set<LocalDate>,
    canGoForward: Boolean,
    onStep: (Int) -> Unit,
    onMonth: (YearMonth) -> Unit,
) {
    val thisMonth = YearMonth.from(today)
    Column(Modifier.fillMaxWidth()) {
        SpanHeader(
            title = year.toString(),
            previous = stringResource(R.string.cd_previous_year),
            next = stringResource(R.string.cd_next_year),
            tag = "grid_year",
            onPrevious = { onStep(-1) },
            onNext = if (canGoForward) ({ onStep(1) }) else null,
        )
        for (month in Spans.months(year)) {
            val count = Spans.tally(Spans.Range(month.atDay(1), month.atEndOfMonth()), done, rest, today).done
            val said = stringResource(
                R.string.year_month_said,
                Words.month(month.atDay(1)),
                pluralStringResource(R.plurals.days_count, count, count.toString()),
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    // The row is the press target and the twelve touch: 24 dp was easy to miss by a month.
                    .height(28.dp)
                    .let { if (month <= thisMonth) it.clickable { onMonth(month) } else it }
                    .semantics(mergeDescendants = true) { contentDescription = said }
                    .testTag("year_$month"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextMMD(
                    text = month.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    modifier = Modifier.width(40.dp),
                )
                Canvas(Modifier.weight(1f).fillMaxHeight()) {
                    val cell = Spans.cell(size.width.toInt())
                    // Two pixels between squares where there is room, one where there is not.
                    val side = (cell - if (cell >= 10) 2 else 1).coerceAtLeast(1).toFloat()
                    val top = ((size.height - side) / 2).toInt().toFloat()
                    val line = if (side >= 8f) 2f else 1f
                    val bar = (side / 3).toInt().coerceAtLeast(2).toFloat()
                    for (d in 1..month.lengthOfMonth()) {
                        val day = month.atDay(d)
                        if (day.isAfter(today)) break
                        val left = ((d - 1) * cell).toFloat()
                        when (markOf(day, done, rest)) {
                            DayMark.DONE -> drawRect(Color.Black, Offset(left, top), Size(side, side))
                            DayMark.RESTED -> drawRect(Color.Black, Offset(left, top + ((side - bar) / 2).toInt()), Size(side, bar))
                            DayMark.NONE -> drawRect(
                                Color.Black,
                                Offset(left + line / 2, top + line / 2),
                                Size(side - line, side - line),
                                style = Stroke(line),
                            )
                        }
                    }
                }
            }
        }
    }
}
