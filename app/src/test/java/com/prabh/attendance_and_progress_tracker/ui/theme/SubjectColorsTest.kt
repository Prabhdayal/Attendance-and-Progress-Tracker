package com.prabh.attendance_and_progress_tracker.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubjectColorsTest {
    @Test
    fun testPaletteHasUniqueColorsAndAssignsNextUnused() {
        assertEquals(SubjectColorPalette.size, SubjectColorPalette.toSet().size)
        assertTrue(SubjectColorPalette.size >= 8)

        val used = mutableListOf<Long>()
        repeat(SubjectColorPalette.size) {
            val next = nextDistinctSubjectColorHex(used)
            assertFalse("Color should be unique before palette wraps", next in used)
            used.add(next)
        }
        assertEquals(SubjectColorPalette.size, used.toSet().size)
    }
}
