package com.wanderwildwood.nikka.data

/**
 * The order of the habits and which of them are put away, kept apart from the database so every
 * case can be tested without a phone.
 *
 * The list is ordered by [Habit.position], then by id where two share a place (an old backup can
 * bring that). An archived habit keeps its place, so it comes back where it was.
 */
object HabitOrder {

    fun sorted(habits: List<Habit>): List<Habit> = habits.sortedWith(compareBy({ it.position }, { it.id }))

    /** The habits Today shows, in order. */
    fun active(habits: List<Habit>): List<Habit> = sorted(habits).filter { !it.archived }

    /** The habits put away, in order. */
    fun archived(habits: List<Habit>): List<Habit> = sorted(habits).filter { it.archived }

    /** Whether there is a habit on the list above (or below) this one to change places with. */
    fun canMove(habits: List<Habit>, id: Long, up: Boolean): Boolean = neighbour(sorted(habits), id, up) != null

    /**
     * Every habit after [id] has moved one place up or down the list Today shows: it changes
     * places with the nearest habit in that direction that is not archived, and every habit is
     * given its place in the new order as its position (0, 1, 2 and so on). Nothing moves, and
     * the habits come back exactly as they were, when it is already first or last, is archived,
     * or is not there.
     */
    fun moved(habits: List<Habit>, id: Long, up: Boolean): List<Habit> {
        val list = sorted(habits)
        val (from, to) = neighbour(list, id, up) ?: return habits
        val order = list.toMutableList()
        order[from] = list[to]
        order[to] = list[from]
        return order.mapIndexed { place, h -> if (h.position == place) h else h.copy(position = place) }
    }

    private fun neighbour(list: List<Habit>, id: Long, up: Boolean): Pair<Int, Int>? {
        val from = list.indexOfFirst { it.id == id }
        if (from < 0 || list[from].archived) return null
        val places = if (up) (from - 1 downTo 0) else (from + 1 until list.size)
        val to = places.firstOrNull { !list[it].archived } ?: return null
        return from to to
    }
}
