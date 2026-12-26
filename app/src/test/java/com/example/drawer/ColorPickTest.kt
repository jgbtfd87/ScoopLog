package com.example.drawer

import org.junit.Assert.assertEquals
import org.junit.Test

class ColorPickTest {
    @Test
    fun hexDropsAlphaAndUsesUppercase() {
        assertEquals("#8EB4FF", ColorPick.hex(0xFF8EB4FF.toInt()))
        assertEquals("#000000", ColorPick.hex(0xFF000000.toInt()))
        assertEquals("#FFFFFF", ColorPick.hex(0x00FFFFFF))
        assertEquals(true, ColorPick.isLight(0xFFFFFFFF.toInt()))
        assertEquals(false, ColorPick.isLight(0xFF000000.toInt()))
    }

    @Test
    fun bitmapPointMapsViewCoordinatesAndClampsEdges() {
        assertEquals(0 to 0, ColorPick.bitmapPoint(0f, 0f, 100, 200, 50, 80))
        assertEquals(25 to 40, ColorPick.bitmapPoint(50f, 100f, 100, 200, 50, 80))
        assertEquals(49 to 79, ColorPick.bitmapPoint(100f, 200f, 100, 200, 50, 80))
        assertEquals(49 to 79, ColorPick.bitmapPoint(140f, 260f, 100, 200, 50, 80))
    }
}
