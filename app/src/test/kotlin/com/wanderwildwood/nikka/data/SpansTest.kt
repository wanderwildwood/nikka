package com.wanderwildwood.nikka.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

class SpansTest {

    // Saturday 17 October 2026.
    private val today = LocalDate.of(2026, 10, 17)
    private val monday = DayOfWeek.MONDAY
    private val sunday = DayOfWeek.SUNDAY

    // ---- the week

    @Test fun aWeekIsSevenDaysFromItsFirstDay() {
        val week = Spans.week(today, monday)
        assertEquals(7, week.size)
        assertEquals(LocalDate.of(2026, 10, 12), week.first())
        assertEquals(LocalDate.of(2026, 10, 18), week.last())
        assertEquals(Stats.weekDays(monday), week.map { it.dayOfWeek })
    }

    @Test fun theFirstDayOfTheWeekIsTheOneGiven() {
        assertEquals(LocalDate.of(2026, 10, 11), Spans.week(today, sunday).first())
        assertEquals(today, Spans.week(today, DayOfWeek.SATURDAY).first())
        // A day that is itself the first day starts its own week.
        assertEquals(LocalDate.of(2026, 10, 12), Spans.week(LocalDate.of(2026, 10, 12), monday).first())
    }

    @Test fun aWeekRunsAcrossTheEndOfAMonthAndAYear() {
        val week = Spans.week(LocalDate.of(2027, 1, 1), monday)
        assertEquals(LocalDate.of(2026, 12, 28), week.first())
        assertEquals(LocalDate.of(2027, 1, 3), week.last())
    }

    @Test fun aWeekWithAClockChangeStillHasSevenDays() {
        // In New York the clocks go forward on 8 March 2026 and back on 1 November 2026.
        for (day in listOf(LocalDate.of(2026, 3, 8), LocalDate.of(2026, 11, 1))) {
            val week = Spans.week(day, sunday)
            assertEquals(day, week.first())
            assertEquals(7, week.toSet().size)
            assertEquals((0L until 7L).map { day.plusDays(it) }, week)
        }
    }

    @Test fun anInstantOnAClockChangeDayIsThatDay() {
        val zone = ZoneId.of("America/New_York")
        val spring = LocalDate.of(2026, 3, 8)
        val fall = LocalDate.of(2026, 11, 1)
        fun at(day: LocalDate, hour: Int, minute: Int) = LocalDateTime.of(day, java.time.LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()
        // The 23-hour day: just after midnight and just before the next.
        assertEquals(spring, Stats.dayOf(at(spring, 0, 5), zone))
        assertEquals(spring, Stats.dayOf(at(spring, 23, 55), zone))
        // 02:30 does not exist that night; it is read as 03:30, still the same day.
        assertEquals(spring, Stats.dayOf(at(spring, 2, 30), zone))
        // The 25-hour day: 01:30 comes twice, and both are the same day.
        val first = LocalDateTime.of(2026, 11, 1, 1, 30).toInstant(ZoneOffset.ofHours(-4)).toEpochMilli()
        val second = LocalDateTime.of(2026, 11, 1, 1, 30).toInstant(ZoneOffset.ofHours(-5)).toEpochMilli()
        assertEquals(3_600_000L, second - first)
        assertEquals(fall, Stats.dayOf(first, zone))
        assertEquals(fall, Stats.dayOf(second, zone))
        assertEquals(fall, Stats.dayOf(at(fall, 23, 59), zone))
        assertEquals(fall.minusDays(1), Stats.dayOf(at(fall, 0, 0) - 1, zone))
    }

    // ---- the month

    @Test fun aMonthRunsFromItsFirstDayToItsLast() {
        assertEquals(Spans.Range(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31)), Spans.range(Span.MONTH, today, monday))
        assertEquals(LocalDate.of(2026, 4, 30), Spans.range(Span.MONTH, LocalDate.of(2026, 4, 2), monday).to)
    }

    @Test fun februaryIsLongerInALeapYear() {
        assertEquals(LocalDate.of(2026, 2, 28), Spans.range(Span.MONTH, LocalDate.of(2026, 2, 10), monday).to)
        assertEquals(LocalDate.of(2028, 2, 29), Spans.range(Span.MONTH, LocalDate.of(2028, 2, 10), monday).to)
        // A century is a leap year only when it divides by 400.
        assertEquals(LocalDate.of(2000, 2, 29), Spans.range(Span.MONTH, LocalDate.of(2000, 2, 1), monday).to)
        assertEquals(LocalDate.of(2100, 2, 28), Spans.range(Span.MONTH, LocalDate.of(2100, 2, 1), monday).to)
    }

    @Test fun theMonthGridHoldsEveryDayOnceUnderItsWeekday() {
        for (first in listOf(monday, sunday, DayOfWeek.SATURDAY)) {
            for (month in listOf(YearMonth.of(2026, 2), YearMonth.of(2028, 2), YearMonth.of(2026, 10), YearMonth.of(2026, 11))) {
                val grid = Stats.monthGrid(month, first)
                assertTrue(grid.all { it.size == 7 })
                assertEquals((1..month.lengthOfMonth()).map { month.atDay(it) }, grid.flatten().filterNotNull())
                val heads = Stats.weekDays(first)
                for (row in grid) row.forEachIndexed { column, day -> if (day != null) assertEquals(heads[column], day.dayOfWeek) }
            }
        }
    }

    @Test fun theMonthGridIsAsTallAsTheMonthNeeds() {
        // February 2027 starts on a Monday and is four weeks exactly.
        assertEquals(4, Stats.monthGrid(YearMonth.of(2027, 2), monday).size)
        assertEquals(5, Stats.monthGrid(YearMonth.of(2027, 2), sunday).size)
        // August 2026 starts on a Saturday: six rows from Monday or Sunday.
        assertEquals(6, Stats.monthGrid(YearMonth.of(2026, 8), monday).size)
        assertEquals(6, Stats.monthGrid(YearMonth.of(2026, 8), sunday).size)
        assertNull(Stats.monthGrid(YearMonth.of(2026, 10), monday).first().first())
    }

    // ---- the year

    @Test fun aYearIsTwelveMonthsAndAllItsDays() {
        val months = Spans.months(2026)
        assertEquals(12, months.size)
        assertEquals(YearMonth.of(2026, 1), months.first())
        assertEquals(YearMonth.of(2026, 12), months.last())
        assertEquals(365, months.sumOf { it.lengthOfMonth() })
        assertEquals(366, Spans.months(2028).sumOf { it.lengthOfMonth() })
        assertEquals(Spans.Range(LocalDate.of(2028, 1, 1), LocalDate.of(2028, 12, 31)), Spans.range(Span.YEAR, LocalDate.of(2028, 2, 29), monday))
    }

    @Test fun theYearsSquaresAreWholePixelsAndFitTheLongestMonth() {
        assertEquals(12, Spans.cell(372))
        assertEquals(12, Spans.cell(383))
        assertTrue(Spans.cell(372) * 31 <= 372)
        assertEquals(0, Spans.cell(0))
        assertEquals(0, Spans.cell(-5))
        assertEquals(1, Spans.cell(31))
    }

    // ---- turning back and forth

    @Test fun aStepBackIsOneWeekMonthOrYear() {
        assertEquals(LocalDate.of(2026, 10, 10), Spans.step(Span.WEEK, today, -1, today, monday))
        assertEquals(LocalDate.of(2026, 9, 17), Spans.step(Span.MONTH, today, -1, today, monday))
        assertEquals(LocalDate.of(2025, 10, 17), Spans.step(Span.YEAR, today, -1, today, monday))
    }

    @Test fun aStepFromALongMonthLandsInsideAShortOne() {
        val end = LocalDate.of(2026, 3, 31)
        assertEquals(LocalDate.of(2026, 2, 28), Spans.step(Span.MONTH, end, -1, today, monday))
        assertEquals(LocalDate.of(2027, 2, 28), Spans.step(Span.YEAR, LocalDate.of(2028, 2, 29), -1, LocalDate.of(2028, 6, 1), monday))
    }

    @Test fun twelveStepsBackByMonthIsTheSameMonthLastYear() {
        var day = today
        repeat(12) { day = Spans.step(Span.MONTH, day, -1, today, monday) }
        assertEquals(YearMonth.of(2025, 10), YearMonth.from(day))
    }

    @Test fun aStepForwardNeverPassesToday() {
        assertEquals(today, Spans.step(Span.WEEK, today, 1, today, monday))
        assertEquals(today, Spans.step(Span.MONTH, today, 1, today, monday))
        assertEquals(today, Spans.step(Span.YEAR, today, 1, today, monday))
        // Back into the month today is in, from early in the month before: today, not the 5th.
        assertEquals(today, Spans.step(Span.MONTH, LocalDate.of(2026, 9, 5), 1, today, monday))
        // An earlier month on the way is itself.
        assertEquals(LocalDate.of(2026, 9, 5), Spans.step(Span.MONTH, LocalDate.of(2026, 8, 5), 1, today, monday))
    }

    @Test fun thereIsNothingLaterOnceTodayIsInView() {
        assertFalse(Spans.canGoForward(Span.WEEK, today, today, monday))
        assertFalse(Spans.canGoForward(Span.WEEK, LocalDate.of(2026, 10, 12), today, monday))
        assertTrue(Spans.canGoForward(Span.WEEK, LocalDate.of(2026, 10, 11), today, monday))
        // With the week starting on Sunday, the 11th is in today's week.
        assertFalse(Spans.canGoForward(Span.WEEK, LocalDate.of(2026, 10, 11), today, sunday))
        assertFalse(Spans.canGoForward(Span.MONTH, LocalDate.of(2026, 10, 1), today, monday))
        assertTrue(Spans.canGoForward(Span.MONTH, LocalDate.of(2026, 9, 30), today, monday))
        assertFalse(Spans.canGoForward(Span.YEAR, LocalDate.of(2026, 1, 1), today, monday))
        assertTrue(Spans.canGoForward(Span.YEAR, LocalDate.of(2025, 12, 31), today, monday))
    }

    // ---- counting what is in view

    @Test fun theTallyCountsDoneAndRestedInsideTheRangeUpToToday() {
        val range = Spans.range(Span.WEEK, today, monday)
        val done = setOf(LocalDate.of(2026, 10, 11), LocalDate.of(2026, 10, 12), LocalDate.of(2026, 10, 14), LocalDate.of(2026, 10, 18))
        val rest = setOf(LocalDate.of(2026, 10, 13), LocalDate.of(2026, 10, 14), LocalDate.of(2026, 10, 5))
        // The 11th is last week, the 18th is tomorrow; the 14th is done, so it is not also rested.
        assertEquals(Spans.Tally(done = 2, rested = 1), Spans.tally(range, done, rest, today))
    }

    @Test fun aRangeHoldsBothItsEnds() {
        val range = Spans.range(Span.MONTH, LocalDate.of(2028, 2, 10), monday)
        assertTrue(LocalDate.of(2028, 2, 1) in range)
        assertTrue(LocalDate.of(2028, 2, 29) in range)
        assertFalse(LocalDate.of(2028, 3, 1) in range)
        assertFalse(LocalDate.of(2028, 1, 31) in range)
    }

    @Test fun aSpanOutOfRangeIsTheMonth() {
        assertEquals(Span.WEEK, Spans.of(0))
        assertEquals(Span.YEAR, Spans.of(2))
        assertEquals(Span.MONTH, Spans.of(7))
        assertEquals(Span.MONTH, Spans.of(-1))
    }
}
