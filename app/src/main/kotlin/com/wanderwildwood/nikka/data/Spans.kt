package com.wanderwildwood.nikka.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/** How much of a habit's history its page shows at once. */
enum class Span { WEEK, MONTH, YEAR }

/**
 * The dates behind the week, month and year views of one habit. Pure, on calendar days only
 * (never on instants, so a day the clocks change is a day like any other), with "today" and
 * the first day of the week passed in.
 *
 * The page keeps one day, the anchor, and shows the week, month or year that day is in, so a
 * change of span stays on the same stretch of time.
 */
object Spans {

    fun of(index: Int): Span = Span.values().getOrElse(index) { Span.MONTH }

    /** A run of days, both ends included. */
    data class Range(val from: LocalDate, val to: LocalDate) {
        operator fun contains(day: LocalDate): Boolean = !day.isBefore(from) && !day.isAfter(to)
    }

    /** The week, month or year [anchor] is in. A week starts on [firstDay]. */
    fun range(span: Span, anchor: LocalDate, firstDay: DayOfWeek): Range = when (span) {
        Span.WEEK -> Stats.startOfWeek(anchor, firstDay).let { Range(it, it.plusDays(6)) }
        Span.MONTH -> Range(anchor.withDayOfMonth(1), anchor.with(TemporalAdjusters.lastDayOfMonth()))
        Span.YEAR -> Range(anchor.withDayOfYear(1), anchor.with(TemporalAdjusters.lastDayOfYear()))
    }

    /** The seven days of the week [anchor] is in, from [firstDay]. */
    fun week(anchor: LocalDate, firstDay: DayOfWeek): List<LocalDate> {
        val start = Stats.startOfWeek(anchor, firstDay)
        return (0L until 7L).map { start.plusDays(it) }
    }

    /** The twelve months of [year], January first. */
    fun months(year: Int): List<YearMonth> = (1..12).map { YearMonth.of(year, it) }

    /**
     * The anchor [by] weeks, months or years on (back, when negative). Never past today: a
     * step that reaches the week, month or year today is in, or goes beyond it, lands on today.
     */
    fun step(span: Span, anchor: LocalDate, by: Int, today: LocalDate, firstDay: DayOfWeek): LocalDate {
        val moved = when (span) {
            Span.WEEK -> anchor.plusWeeks(by.toLong())
            Span.MONTH -> anchor.plusMonths(by.toLong())
            Span.YEAR -> anchor.plusYears(by.toLong())
        }
        return if (range(span, moved, firstDay).to.isBefore(today)) moved else today
    }

    /** Whether there is a later week, month or year to turn to: none once today is in view. */
    fun canGoForward(span: Span, anchor: LocalDate, today: LocalDate, firstDay: DayOfWeek): Boolean =
        range(span, anchor, firstDay).to.isBefore(today)

    /** The days done and rested in a run of days, counting nothing after today. */
    data class Tally(val done: Int, val rested: Int)

    fun tally(range: Range, done: Set<LocalDate>, rest: Set<LocalDate>, today: LocalDate): Tally {
        fun counts(d: LocalDate) = d in range && !d.isAfter(today)
        return Tally(done.count(::counts), rest.count { counts(it) && it !in done })
    }

    /**
     * The width in pixels each day gets in a month's row of the year view: [room] shared among
     * the 31 days of the longest month, in whole pixels so every square is the same size.
     */
    fun cell(room: Int, columns: Int = 31): Int = if (room <= 0 || columns <= 0) 0 else room / columns
}
