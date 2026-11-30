package com.wanderwildwood.nikka.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class HabitOrderTest {

    private fun habit(id: Long, name: String, position: Int, archived: Boolean = false, builtin: Boolean = false) =
        Habit(id, name, 7, builtin, position, archived = archived)

    // Meditation first, then three of Ada Whitlock's own, the second of them put away.
    private val meditation = habit(1, "", 0, builtin = true)
    private val walk = habit(2, "Walk", 1)
    private val read = habit(3, "Read", 2, archived = true)
    private val stretch = habit(4, "Stretch", 3)
    private val all = listOf(stretch, read, meditation, walk)

    private fun names(list: List<Habit>) = list.map { it.name }

    @Test fun activeLeavesOutTheArchivedAndKeepsTheOrder() {
        assertEquals(listOf("", "Walk", "Stretch"), names(HabitOrder.active(all)))
    }

    @Test fun archivedIsOnlyTheArchived() {
        assertEquals(listOf("Read"), names(HabitOrder.archived(all)))
        assertTrue(HabitOrder.archived(listOf(meditation, walk)).isEmpty())
    }

    @Test fun aSharedPlaceIsSettledById() {
        // An old backup can give two habits the same place.
        val twins = listOf(habit(9, "Later", 1), habit(5, "Sooner", 1), meditation)
        assertEquals(listOf("", "Sooner", "Later"), names(HabitOrder.sorted(twins)))
    }

    @Test fun movingUpChangesPlacesWithTheOneAbove() {
        val after = HabitOrder.moved(all, walk.id, up = true)
        assertEquals(listOf("Walk", "", "Read", "Stretch"), names(HabitOrder.sorted(after)))
        assertEquals(listOf(0, 1, 2, 3), HabitOrder.sorted(after).map { it.position })
    }

    @Test fun movingPassesOverAnArchivedHabit() {
        val down = HabitOrder.moved(all, walk.id, up = false)
        assertEquals(listOf("", "Stretch", "Walk"), names(HabitOrder.active(down)))
        // The archived one has not moved from its own place.
        assertEquals(2, down.first { it.id == read.id }.position)
        val up = HabitOrder.moved(all, stretch.id, up = true)
        assertEquals(listOf("", "Stretch", "Walk"), names(HabitOrder.active(up)))
    }

    @Test fun theFirstCannotGoUpNorTheLastDown() {
        assertFalse(HabitOrder.canMove(all, meditation.id, up = true))
        assertFalse(HabitOrder.canMove(all, stretch.id, up = false))
        assertTrue(HabitOrder.canMove(all, meditation.id, up = false))
        assertSame(all, HabitOrder.moved(all, meditation.id, up = true))
        assertSame(all, HabitOrder.moved(all, stretch.id, up = false))
    }

    @Test fun anArchivedOrUnknownHabitDoesNotMove() {
        assertFalse(HabitOrder.canMove(all, read.id, up = true))
        assertSame(all, HabitOrder.moved(all, read.id, up = true))
        assertSame(all, HabitOrder.moved(all, 99, up = false))
    }

    @Test fun aMoveKeepsEveryHabitAndChangesOnlyPlaces() {
        val after = HabitOrder.moved(all, stretch.id, up = true)
        assertEquals(all.map { it.id }.toSet(), after.map { it.id }.toSet())
        assertEquals(all.associate { it.id to it.copy(position = 0) }, after.associate { it.id to it.copy(position = 0) })
    }

    @Test fun placesWithGapsAreClosedUpByAMove() {
        val gappy = listOf(habit(1, "", 0, builtin = true), habit(2, "Walk", 4), habit(3, "Read", 9))
        val after = HabitOrder.sorted(HabitOrder.moved(gappy, 3, up = true))
        assertEquals(listOf("", "Read", "Walk"), names(after))
        assertEquals(listOf(0, 1, 2), after.map { it.position })
    }

    @Test fun upThenDownIsWhereItStarted() {
        val there = HabitOrder.moved(all, stretch.id, up = true)
        val back = HabitOrder.moved(there, stretch.id, up = false)
        assertEquals(names(HabitOrder.sorted(all)), names(HabitOrder.sorted(back)))
    }

    @Test fun archivingOneHabitLeavesAnothersNumbersAlone() {
        // Tomas Reyes walks every day and has rested once; what Read is, archived or not, is
        // no part of Walk's sum.
        val today = LocalDate.of(2026, 10, 17)
        val days = setOf(today, today.minusDays(1), today.minusDays(3))
        val rest = setOf(today.minusDays(2))
        val before = Stats.summary(days, walk.perWeek, today, DayOfWeek.MONDAY, rest)
        val archived = all.map { if (it.id == read.id) it.copy(archived = true) else it }
        val stillWalk = HabitOrder.active(archived).first { it.id == walk.id }
        assertEquals(walk, stillWalk)
        assertEquals(before, Stats.summary(days, stillWalk.perWeek, today, DayOfWeek.MONDAY, rest))
        assertEquals(3, before.streak)
    }
}
