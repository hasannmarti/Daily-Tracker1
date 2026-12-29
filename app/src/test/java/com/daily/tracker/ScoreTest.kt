package com.daily.tracker

import org.junit.Assert.assertEquals
import org.junit.Test

class ScoreTest {
    @Test fun examples() {
        assertEquals(60, score(8, 8, 0, 0, false, 0).total)
        assertEquals(20, score(6, 8, 2, 1, false, 0).total)
        assertEquals(70, score(8, 8, 0, 0, true, 2).total)
        assertEquals(0, score(0, 8, 3, 4, true, 1).total)
        assertEquals(100, score(8, 8, 0, 0, false, 5).total)
        assertEquals(75, score(6, 8, 0, 0, false, 0).percent)
        assertEquals(listOf(7, 7, 6, 8, 8, 7, 8), TASKS.map { it.size })
    }
}
