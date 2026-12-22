package com.wanderwildwood.nikka.ui

/**
 * Which of the four tabs show. Each can be hidden in Settings by someone who uses only part of
 * the app; a hidden tab keeps everything it holds, and the last one showing stays.
 */
object TabChoice {
    const val TODAY = 0
    const val SIT = 1
    const val BREATHE = 2
    const val LOG = 3

    /** In the order the bar shows them. */
    val ALL = listOf(TODAY, SIT, BREATHE, LOG)

    /** The tabs that show, in order. With every one of them hidden, which Settings does not allow, all show. */
    fun shown(hidden: Set<Int>): List<Int> = ALL.filter { it !in hidden }.ifEmpty { ALL }

    /** The tab to be on: the one asked for, or the first that shows when that one is hidden. */
    fun current(asked: Int, hidden: Set<Int>): Int = shown(hidden).let { if (asked in it) asked else it.first() }

    /** [hidden] after [tab]'s switch is pressed, or null where that would leave no tab at all. */
    fun switched(tab: Int, show: Boolean, hidden: Set<Int>): Set<Int>? = when {
        show -> hidden - tab
        shown(hidden).any { it != tab } -> hidden + tab
        else -> null
    }
}
