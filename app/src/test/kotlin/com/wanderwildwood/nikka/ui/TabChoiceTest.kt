package com.wanderwildwood.nikka.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TabChoiceTest {

    @Test
    fun allFourShowInOrderToBeginWith() {
        assertEquals(listOf(TabChoice.TODAY, TabChoice.SIT, TabChoice.BREATHE, TabChoice.LOG), TabChoice.shown(emptySet()))
    }

    @Test
    fun aHiddenTabIsLeftOutAndTheOrderKept() {
        assertEquals(listOf(TabChoice.SIT, TabChoice.LOG), TabChoice.shown(setOf(TabChoice.BREATHE, TabChoice.TODAY)))
    }

    @Test
    fun onAHiddenTabTheFirstShowingIsOpened() {
        assertEquals(TabChoice.SIT, TabChoice.current(TabChoice.TODAY, setOf(TabChoice.TODAY)))
        assertEquals(TabChoice.LOG, TabChoice.current(TabChoice.LOG, setOf(TabChoice.TODAY)))
    }

    @Test
    fun theLastTabShowingCannotBeHidden() {
        val three = setOf(TabChoice.TODAY, TabChoice.SIT, TabChoice.LOG)
        assertNull(TabChoice.switched(TabChoice.BREATHE, show = false, hidden = three))
        assertEquals(three - TabChoice.LOG, TabChoice.switched(TabChoice.LOG, show = true, hidden = three))
        assertEquals(setOf(TabChoice.LOG), TabChoice.switched(TabChoice.LOG, show = false, hidden = emptySet()))
    }

    @Test
    fun aBrokenSettingThatHidesEverythingShowsEverything() {
        assertEquals(TabChoice.ALL, TabChoice.shown(TabChoice.ALL.toSet()))
    }

    @Test
    fun darkIsAChoiceOnlyOnceItIsTheAppsOwn() {
        assertEquals(DarkChoice.FOLLOW, DarkChoice.of(own = false, on = true))
        assertEquals(DarkChoice.FOLLOW, DarkChoice.of(own = false, on = false))
        assertEquals(DarkChoice.ON, DarkChoice.of(own = true, on = true))
        assertEquals(DarkChoice.OFF, DarkChoice.of(own = true, on = false))
    }
}
