package com.wanderwildwood.nikka.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class TextSizeTest {
    @Test
    fun normalIsThePhonesOwnSize() {
        for (phone in listOf(0.85f, 1f, 1.3f, 2f)) assertEquals(phone, TextSize.scale(phone, TextSize.NORMAL), 0f)
    }

    @Test
    fun theChoiceGrowsWithThePhone() {
        assertEquals(1.3f, TextSize.scale(1f, TextSize.LARGER), 0.001f)
        assertEquals(1.495f, TextSize.scale(1.3f, TextSize.LARGE), 0.001f)
    }

    @Test
    fun itStopsWhereTheScreenRunsOutButNeverShrinksThePhonesOwn() {
        assertEquals(TextSize.MOST, TextSize.scale(1.3f, TextSize.LARGER), 0f)
        assertEquals(2f, TextSize.scale(2f, TextSize.LARGER), 0f)
    }

    @Test
    fun anUnknownNameIsNormal() {
        assertEquals(TextSize.NORMAL, TextSize.named(null))
        assertEquals(TextSize.NORMAL, TextSize.named("HUGE"))
        assertEquals(TextSize.LARGE, TextSize.named("LARGE"))
    }
}
