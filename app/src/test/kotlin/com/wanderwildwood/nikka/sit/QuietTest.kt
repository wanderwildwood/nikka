package com.wanderwildwood.nikka.sit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuietTest {

    private val mine = "condition://com.wanderwildwood.nikka/sitting"

    @Test fun theSavedRuleIsKeptWhenItIsStillThere() {
        val p = QuietRules.pick("a", mapOf("a" to mine), mine)
        assertEquals("a", p.keep)
        assertEquals(emptyList<String>(), p.drop)
    }

    @Test fun aLostIdFindsTheRuleAgainRatherThanMakingAnother() {
        val p = QuietRules.pick(null, mapOf("b" to mine), mine)
        assertEquals("b", p.keep)
        assertEquals(emptyList<String>(), p.drop)
    }

    @Test fun aRuleTakenAwayLeavesNothingToKeep() {
        val p = QuietRules.pick("a", emptyMap(), mine)
        assertNull(p.keep)
        assertEquals(emptyList<String>(), p.drop)
    }

    @Test fun copiesAreDroppedAndTheSavedOneKept() {
        val p = QuietRules.pick("c", mapOf("a" to mine, "c" to mine, "b" to mine), mine)
        assertEquals("c", p.keep)
        assertEquals(listOf("a", "b"), p.drop)
    }

    @Test fun rulesUnderAnotherConditionAreNeverTouched() {
        val p = QuietRules.pick("x", mapOf("x" to "condition://android/other", "y" to null), mine)
        assertNull(p.keep)
        assertEquals(emptyList<String>(), p.drop)
    }

    @Test fun aFilterAnOlderVersionLeftIsPutBackWhileStillInForce() {
        assertEquals(1, QuietRules.putBack(held = 1, granted = true, now = QuietRules.ALARMS))
        assertEquals(2, QuietRules.putBack(held = 2, granted = true, now = QuietRules.ALARMS))
    }

    @Test fun whatTheOwnerChangedSinceStands() {
        for (theirs in listOf(0, 1, 2, 3)) assertNull(QuietRules.putBack(held = 1, granted = true, now = theirs))
    }

    @Test fun nothingSavedNoLeaveOrAlarmsOnlyAlreadyMeansNothingIsWritten() {
        assertNull(QuietRules.putBack(held = -1, granted = true, now = QuietRules.ALARMS))
        assertNull(QuietRules.putBack(held = 0, granted = true, now = QuietRules.ALARMS))
        assertNull(QuietRules.putBack(held = 1, granted = false, now = QuietRules.ALARMS))
        assertNull(QuietRules.putBack(held = QuietRules.ALARMS, granted = true, now = QuietRules.ALARMS))
    }
}
