package com.example.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeithPagesTest {

    @Test
    fun scoopLogIsCenteredAndDefault() {
        assertEquals(3, KeithPages.COUNT)
        assertEquals(1, KeithPages.SCOOPLOG)
        assertTrue(KeithPages.COMING_SOON < KeithPages.SCOOPLOG)
        assertTrue(KeithPages.GARBAGE > KeithPages.SCOOPLOG)
        assertEquals(KeithPages.COUNT / 2, KeithPages.SCOOPLOG)
    }
}
