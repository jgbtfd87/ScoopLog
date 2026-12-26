package com.example.drawer

import java.util.Locale

object ColorPick {
    fun hex(color: Int): String {
        return String.format(Locale.US, "#%06X", 0xFFFFFF and color)
    }

    fun isLight(color: Int): Boolean {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        return (r * 299 + g * 587 + b * 114) / 1000 >= 160
    }

    fun bitmapPoint(
        viewX: Float,
        viewY: Float,
        viewWidth: Int,
        viewHeight: Int,
        bitmapWidth: Int,
        bitmapHeight: Int
    ): Pair<Int, Int> {
        if (viewWidth <= 0 || viewHeight <= 0 || bitmapWidth <= 0 || bitmapHeight <= 0) {
            return 0 to 0
        }
        val x = ((viewX / viewWidth) * bitmapWidth).toInt().coerceIn(0, bitmapWidth - 1)
        val y = ((viewY / viewHeight) * bitmapHeight).toInt().coerceIn(0, bitmapHeight - 1)
        return x to y
    }
}
